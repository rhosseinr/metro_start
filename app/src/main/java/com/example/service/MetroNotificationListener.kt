package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.domain.engine.RawNotificationEntry
import com.example.domain.engine.UnreadNotificationClassifier
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.MediaNowPlaying
import com.example.domain.model.NotificationGroup
import com.example.domain.model.PackageBadgeInfo
import com.example.domain.model.UnreadSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * In-process reactive bridge between [MetroNotificationListener] and the launcher UI/repositories.
 */
object NotificationBridge {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _notificationGroups = MutableStateFlow<List<NotificationGroup>>(emptyList())
    val notificationGroups: StateFlow<List<NotificationGroup>> = _notificationGroups.asStateFlow()

    private val _badgeCountsByPackage = MutableStateFlow<Map<String, Int>>(emptyMap())
    val badgeCountsByPackage: StateFlow<Map<String, Int>> = _badgeCountsByPackage.asStateFlow()

    private val _packageBadges = MutableStateFlow<Map<String, PackageBadgeInfo>>(emptyMap())
    val packageBadges: StateFlow<Map<String, PackageBadgeInfo>> = _packageBadges.asStateFlow()

    private val _unreadSummary = MutableStateFlow(UnreadSummary())
    val unreadSummary: StateFlow<UnreadSummary> = _unreadSummary.asStateFlow()

    private val _latestPayloadsByPackage = MutableStateFlow<Map<String, LiveTilePayload>>(emptyMap())
    val latestPayloadsByPackage: StateFlow<Map<String, LiveTilePayload>> = _latestPayloadsByPackage.asStateFlow()

    private val _nowPlayingMedia = MutableStateFlow<MediaNowPlaying?>(null)
    val nowPlayingMedia: StateFlow<MediaNowPlaying?> = _nowPlayingMedia.asStateFlow()

    private var serviceRef: WeakReference<MetroNotificationListener>? = null

    internal fun attach(service: MetroNotificationListener) {
        serviceRef = WeakReference(service)
        _isConnected.value = true
    }

    internal fun detach() {
        serviceRef = null
        _isConnected.value = false
        _notificationGroups.value = emptyList()
        _badgeCountsByPackage.value = emptyMap()
        _packageBadges.value = emptyMap()
        _unreadSummary.value = UnreadSummary()
        _latestPayloadsByPackage.value = emptyMap()
    }

    internal fun publishNotifications(
        groups: List<NotificationGroup>,
        badges: Map<String, Int>,
        packageBadges: Map<String, PackageBadgeInfo>,
        payloads: Map<String, LiveTilePayload>,
        summary: UnreadSummary
    ) {
        _notificationGroups.value = groups
        _badgeCountsByPackage.value = badges
        _packageBadges.value = packageBadges
        _latestPayloadsByPackage.value = payloads
        _unreadSummary.value = summary
    }

    internal fun publishMedia(media: MediaNowPlaying?) {
        _nowPlayingMedia.value = media
    }

    fun dismissNotification(key: String) {
        serviceRef?.get()?.cancelNotificationSafely(key)
    }

    fun dismissNotifications(keys: Collection<String>) {
        val service = serviceRef?.get() ?: return
        keys.forEach { key -> service.cancelNotificationSafely(key) }
    }

    fun clearAllNotifications() {
        serviceRef?.get()?.cancelAllSafely()
    }
}

/**
 * Event-driven NotificationListenerService powering:
 * - Action Center grouped notifications with live category unread counts (Messages, Missed calls, Apps)
 * - Per-app and folder Live Tile notification flips and badge counts
 * - Music Now Playing via MediaSessionManager
 */
class MetroNotificationListener : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        updateMediaNowPlaying(controllers)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationBridge.attach(this)
        refreshNotifications()
        registerMediaObserver()
    }

    override fun onListenerDisconnected() {
        unregisterMediaObserver()
        NotificationBridge.detach()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    fun cancelNotificationSafely(key: String) {
        runCatching { cancelNotification(key) }
    }

    fun cancelAllSafely() {
        runCatching { cancelAllNotifications() }
    }

    private fun refreshNotifications() {
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        val pm = packageManager
        val appNameCache = mutableMapOf<String, String>()

        val rawEntries = active.map { sbn ->
            val notification = sbn.notification
            val extras = notification.extras
            val flags = notification.flags
            val isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0

            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
                ?: ""

            val appName = appNameCache.getOrPut(sbn.packageName) {
                runCatching {
                    val info = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(sbn.packageName)
            }

            RawNotificationEntry(
                key = sbn.key,
                packageName = sbn.packageName,
                appName = appName,
                title = title,
                text = text,
                androidCategory = notification.category,
                number = notification.number.coerceAtLeast(0),
                isGroupSummary = isGroupSummary,
                postTimeMillis = sbn.postTime,
                isClearable = sbn.isClearable
            )
        }

        val processed = UnreadNotificationClassifier.process(
            entries = rawEntries,
            selfPackageName = packageName
        )

        NotificationBridge.publishNotifications(
            groups = processed.groups,
            badges = processed.badges,
            packageBadges = processed.packageBadges,
            payloads = processed.payloads,
            summary = processed.summary
        )
    }

    private fun registerMediaObserver() {
        runCatching {
            val mgr = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            mediaSessionManager = mgr
            val component = ComponentName(this, MetroNotificationListener::class.java)
            mgr.addOnActiveSessionsChangedListener(activeSessionsListener, component)
            updateMediaNowPlaying(mgr.getActiveSessions(component))
        }
    }

    private fun unregisterMediaObserver() {
        runCatching {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener)
        }
    }

    private fun updateMediaNowPlaying(controllers: List<MediaController>?) {
        val active = controllers.orEmpty().firstOrNull { controller ->
            val state = controller.playbackState?.state
            state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_PAUSED
        }
        if (active == null) {
            NotificationBridge.publishMedia(null)
            return
        }
        val meta = active.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        val isPlaying = active.playbackState?.state == PlaybackState.STATE_PLAYING
        if (title.isNotBlank() || artist.isNotBlank()) {
            NotificationBridge.publishMedia(
                MediaNowPlaying(
                    packageName = active.packageName,
                    title = title,
                    artist = artist,
                    isPlaying = isPlaying
                )
            )
        }
    }
}

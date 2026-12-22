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
import com.example.domain.model.ActionCenterNotification
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.LiveTileSource
import com.example.domain.model.MediaNowPlaying
import com.example.domain.model.NotificationGroup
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
    }

    internal fun publishNotifications(
        groups: List<NotificationGroup>,
        badges: Map<String, Int>,
        payloads: Map<String, LiveTilePayload>
    ) {
        _notificationGroups.value = groups
        _badgeCountsByPackage.value = badges
        _latestPayloadsByPackage.value = payloads
    }

    internal fun publishMedia(media: MediaNowPlaying?) {
        _nowPlayingMedia.value = media
    }

    fun dismissNotification(key: String) {
        serviceRef?.get()?.cancelNotificationSafely(key)
    }

    fun clearAllNotifications() {
        serviceRef?.get()?.cancelAllSafely()
    }
}

/**
 * Event-driven NotificationListenerService powering:
 * - Action Center grouped notifications with swipe-to-dismiss and Clear All
 * - Per-app Live Tile notification flips and badge counts (including Missed Calls & Unread SMS)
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

        val mapped = active
            .filter { sbn ->
                val flags = sbn.notification.flags
                val isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
                !isGroupSummary && sbn.packageName != packageName
            }
            .mapNotNull { sbn ->
                val extras = sbn.notification.extras
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                    ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                    ?: ""
                if (title.isBlank() && text.isBlank()) return@mapNotNull null

                val appName = runCatching {
                    val info = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(sbn.packageName)

                ActionCenterNotification(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appName = appName,
                    title = title,
                    text = text,
                    postTimeMillis = sbn.postTime,
                    isClearable = sbn.isClearable
                )
            }
            .sortedByDescending { it.postTimeMillis }

        val grouped = mapped
            .groupBy { it.packageName }
            .map { (pkg, list) ->
                NotificationGroup(
                    packageName = pkg,
                    appName = list.first().appName,
                    notifications = list
                )
            }
            .sortedByDescending { it.notifications.firstOrNull()?.postTimeMillis ?: 0L }

        val badges = grouped.associate { it.packageName to it.notifications.size }

        val payloads = grouped.associate { group ->
            val latest = group.notifications.first()
            val pkg = group.packageName
            val source = when {
                pkg.contains("dialer", true) || pkg.contains("telecom", true) -> LiveTileSource.PHONE
                pkg.contains("messaging", true) || pkg.contains("sms", true) || pkg.contains("mms", true) -> LiveTileSource.MESSAGES
                else -> LiveTileSource.NOTIFICATION
            }
            pkg to LiveTilePayload(
                key = pkg,
                title = latest.title.ifBlank { group.appName },
                body = latest.text,
                subtitle = if (group.notifications.size > 1) "+${group.notifications.size - 1} more" else "",
                badgeCount = group.notifications.size,
                animationType = LiveTileAnimationType.FLIP_3D,
                source = source,
                timestampMillis = latest.postTimeMillis
            )
        }

        NotificationBridge.publishNotifications(grouped, badges, payloads)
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

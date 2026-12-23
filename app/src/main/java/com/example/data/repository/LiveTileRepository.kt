package com.example.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.LiveTileCacheEntity
import com.example.data.local.LiveTileDao
import com.example.data.preferences.LauncherSettingsStore
import com.example.data.weather.OpenMeteoClient
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.LiveTileSource
import com.example.service.NotificationBridge
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Aggregates all Live Tile sources into a single reactive map keyed by package name or built-in tile key:
 * - Built-in Clock (minute-aligned live updates)
 * - Built-in Calendar (next event via CalendarContract when READ_CALENDAR granted, else date/day)
 * - Built-in Weather (Open-Meteo keyless API cached in Room)
 * - Built-in Photos (cycles user Photo Picker URIs or built-in gallery drawables)
 * - NotificationListenerService (app notifications, badge counts, missed calls, unread messages, Media now-playing)
 * - Public 3rd-party Live Tile ContentProvider / BroadcastReceiver API (persisted in Room)
 */
@Singleton
class LiveTileRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val liveTileDao: LiveTileDao,
    private val settingsStore: LauncherSettingsStore,
    private val openMeteoClient: OpenMeteoClient
) {
    private val builtinPhotoDrawables = listOf(
        R.drawable.img_wallpaper_hero,
        R.drawable.img_wallpaper_aurora,
        R.drawable.img_wallpaper_sunset
    )

    // Minute-aligned clock ticker (no high-frequency polling)
    private val clockTickerFlow: Flow<Long> = flow {
        while (true) {
            val now = System.currentTimeMillis()
            emit(now)
            val delayToNextMinute = (60_000L - (now % 60_000L)).coerceAtLeast(1000L)
            delay(delayToNextMinute)
        }
    }

    val livePayloadsFlow: Flow<Map<String, LiveTilePayload>> = combine(
        liveTileDao.observeAllPayloads(),
        NotificationBridge.latestPayloadsByPackage,
        NotificationBridge.badgeCountsByPackage,
        NotificationBridge.nowPlayingMedia,
        combine(clockTickerFlow, settingsStore.settingsFlow) { now, settings -> now to settings }
    ) { cachedEntities, notifPayloads, badges, media, (nowMillis, settings) ->
        val map = mutableMapOf<String, LiveTilePayload>()

        // 1. Persisted Room cache (Weather + Third-Party Live Tile API)
        for (entity in cachedEntities) {
            map[entity.key] = entity.toDomain()
        }

        // 2. Notification-driven live tiles & badges
        for ((pkg, notif) in notifPayloads) {
            if (pkg !in settings.disabledLiveTilePackages) {
                map[pkg] = notif.copy(badgeCount = badges[pkg] ?: notif.badgeCount)
            }
        }
        // Ensure badges propagate even if package has only badge counts
        for ((pkg, count) in badges) {
            if (count > 0 && !map.containsKey(pkg) && pkg !in settings.disabledLiveTilePackages) {
                map[pkg] = LiveTilePayload(
                    key = pkg,
                    title = "",
                    body = "",
                    badgeCount = count,
                    animationType = LiveTileAnimationType.STATIC,
                    source = LiveTileSource.NOTIFICATION
                )
            }
        }

        // 3. Music / MediaSession now playing
        if (media != null && media.packageName !in settings.disabledLiveTilePackages) {
            map[media.packageName] = LiveTilePayload(
                key = media.packageName,
                title = media.title.ifBlank { "Now Playing" },
                body = media.artist,
                subtitle = if (media.isPlaying) "Playing" else "Paused",
                animationType = LiveTileAnimationType.SLIDE_UP,
                source = LiveTileSource.MEDIA
            )
            map["builtin.music"] = map[media.packageName]!!
        }

        // 4. Built-in Clock Live Tile
        val date = Date(nowMillis)
        val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        val dayText = SimpleDateFormat("EEEE", Locale.getDefault()).format(date)
        val shortDate = SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        map["builtin.clock"] = LiveTilePayload(
            key = "builtin.clock",
            title = timeText,
            body = dayText,
            subtitle = shortDate,
            animationType = LiveTileAnimationType.FLIP_3D,
            source = LiveTileSource.CLOCK,
            timestampMillis = nowMillis
        )

        // 5. Built-in Calendar Live Tile
        val nextEvent = queryNextCalendarEventSafe(nowMillis)
        val dayOfMonth = SimpleDateFormat("d", Locale.getDefault()).format(date)
        map["builtin.calendar"] = LiveTilePayload(
            key = "builtin.calendar",
            title = dayOfMonth,
            body = nextEvent?.first ?: dayText,
            subtitle = nextEvent?.second ?: SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(date),
            animationType = LiveTileAnimationType.FLIP_3D,
            source = LiveTileSource.CALENDAR,
            timestampMillis = nowMillis
        )

        // 6. Built-in Photos Live Tile (Google Photos / Photo Picker durable cache)
        val minuteIndex = ((nowMillis / 60_000L) % 1000L).toInt()
        if (settings.photoTileUris.isNotEmpty()) {
            val orderedUris = if (settings.photoTileShuffle && settings.photoTileUris.size > 1) {
                val seed = (nowMillis / (60_000L * 15L)).toInt()
                settings.photoTileUris.shuffled(kotlin.random.Random(seed))
            } else {
                settings.photoTileUris
            }
            val uri = orderedUris[minuteIndex % orderedUris.size]
            map["builtin.photos"] = LiveTilePayload(
                key = "builtin.photos",
                title = "Google Photos",
                body = if (settings.photoTileUris.size == 1) {
                    "Google Photos · 1 photo"
                } else {
                    "Google Photos · ${settings.photoTileUris.size} photos"
                },
                subtitle = if (settings.photoTileShuffle) "Shuffled slideshow" else "Slideshow",
                imageUri = uri,
                animationType = LiveTileAnimationType.PEEK_CAROUSEL,
                source = LiveTileSource.PHOTOS,
                timestampMillis = nowMillis
            )
        } else {
            val resId = builtinPhotoDrawables[minuteIndex % builtinPhotoDrawables.size]
            map["builtin.photos"] = LiveTilePayload(
                key = "builtin.photos",
                title = "Google Photos",
                body = "Add photos from Google Photos",
                subtitle = "Long-press tile → Customize or Settings",
                drawableResId = resId,
                animationType = LiveTileAnimationType.PEEK_CAROUSEL,
                source = LiveTileSource.PHOTOS,
                timestampMillis = nowMillis
            )
        }

        // 7. Weather default placeholder if not yet fetched
        if (!map.containsKey("builtin.weather")) {
            map["builtin.weather"] = LiveTilePayload(
                key = "builtin.weather",
                title = "--°",
                body = settings.weatherCity,
                subtitle = "Tap to refresh weather",
                animationType = LiveTileAnimationType.FLIP_3D,
                source = LiveTileSource.WEATHER,
                timestampMillis = nowMillis
            )
        }

        map
    }

    suspend fun refreshWeatherNow(): Result<Unit> {
        val settings = settingsStore.settingsFlow.first()
        return openMeteoClient.fetchWeather(
            city = settings.weatherCity,
            lat = settings.weatherLat,
            lon = settings.weatherLon
        ).map { snapshot ->
            liveTileDao.upsert(
                LiveTileCacheEntity.fromDomain(
                    LiveTilePayload(
                        key = "builtin.weather",
                        title = "${snapshot.temperatureC}°",
                        body = snapshot.conditionLabel,
                        subtitle = "${snapshot.city} · H:${snapshot.highC}° L:${snapshot.lowC}°",
                        animationType = LiveTileAnimationType.FLIP_3D,
                        source = LiveTileSource.WEATHER,
                        timestampMillis = snapshot.fetchedAtMillis
                    )
                )
            )
        }
    }

    suspend fun upsertThirdPartyPayload(payload: LiveTilePayload) {
        liveTileDao.upsert(LiveTileCacheEntity.fromDomain(payload))
    }

    private suspend fun queryNextCalendarEventSafe(nowMillis: Long): Pair<String, String>? =
        withContext(Dispatchers.IO) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CALENDAR
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return@withContext null

            runCatching {
                val endMillis = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, 7)
                }.timeInMillis

                val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
                ContentUris.appendId(builder, nowMillis)
                ContentUris.appendId(builder, endMillis)

                val projection = arrayOf(
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN
                )
                context.contentResolver.query(
                    builder.build(),
                    projection,
                    null,
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC"
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val title = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: "Upcoming Event"
                        val begin = cursor.getLong(1)
                        val fmt = SimpleDateFormat("EEE · HH:mm", Locale.getDefault())
                        title to fmt.format(Date(begin))
                    } else {
                        null
                    }
                }
            }.getOrNull()
        }
}

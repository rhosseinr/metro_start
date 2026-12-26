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
import com.example.data.weather.CitySearchResult
import com.example.data.weather.DeviceLocationResult
import com.example.data.weather.OpenMeteoClient
import com.example.data.weather.WeatherLocationProvider
import com.example.data.weather.WeatherSnapshot
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.LiveTileSource
import com.example.service.NotificationBridge
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class WeatherLocationNotice {
    NONE,
    LOCATION_UPDATED,
    PERMISSION_DENIED,
    LOCATION_DISABLED,
    LOCATION_UNAVAILABLE
}

data class WeatherRefreshOutcome(
    val snapshot: WeatherSnapshot?,
    val locationNotice: WeatherLocationNotice = WeatherLocationNotice.NONE,
    val networkFailed: Boolean = false
)

/**
 * Aggregates all Live Tile sources into a single reactive map keyed by package name or built-in tile key:
 * - Built-in Clock (minute-aligned live updates)
 * - Built-in Calendar (next event via CalendarContract when READ_CALENDAR granted, else date/day)
 * - Built-in Weather (Open-Meteo keyless API + optional coarse device location cached in Room)
 * - Built-in Photos (cycles user Photo Picker URIs or built-in gallery drawables)
 * - NotificationListenerService (app notifications, badge counts, missed calls, unread messages, Media now-playing)
 * - Public 3rd-party Live Tile ContentProvider / BroadcastReceiver API (persisted in Room)
 */
@Singleton
class LiveTileRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val liveTileDao: LiveTileDao,
    private val settingsStore: LauncherSettingsStore,
    private val openMeteoClient: OpenMeteoClient,
    private val weatherLocationProvider: WeatherLocationProvider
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
        NotificationBridge.packageBadges,
        NotificationBridge.nowPlayingMedia,
        combine(clockTickerFlow, settingsStore.settingsFlow) { now, settings -> now to settings }
    ) { cachedEntities, notifPayloads, packageBadges, media, (nowMillis, settings) ->
        val map = mutableMapOf<String, LiveTilePayload>()

        // 1. Persisted Room cache (Weather + Third-Party Live Tile API)
        for (entity in cachedEntities) {
            map[entity.key] = entity.toDomain()
        }

        // 2. Notification-driven live tiles & badges (Messages, Missed Calls, App Notifications)
        for ((pkg, notif) in notifPayloads) {
            if (pkg !in settings.disabledLiveTilePackages) {
                val badgeInfo = packageBadges[pkg]
                val resolvedSource = when (badgeInfo?.category) {
                    com.example.domain.model.NotificationCategory.MISSED_CALL -> LiveTileSource.PHONE
                    com.example.domain.model.NotificationCategory.MESSAGE -> LiveTileSource.MESSAGES
                    else -> notif.source
                }
                map[pkg] = notif.copy(
                    badgeCount = badgeInfo?.count ?: notif.badgeCount,
                    source = resolvedSource
                )
            }
        }
        // Ensure badges propagate with their category even if package has only badge metadata
        for ((pkg, badgeInfo) in packageBadges) {
            if (badgeInfo.count > 0 && !map.containsKey(pkg) && pkg !in settings.disabledLiveTilePackages) {
                val source = when (badgeInfo.category) {
                    com.example.domain.model.NotificationCategory.MISSED_CALL -> LiveTileSource.PHONE
                    com.example.domain.model.NotificationCategory.MESSAGE -> LiveTileSource.MESSAGES
                    com.example.domain.model.NotificationCategory.APP -> LiveTileSource.NOTIFICATION
                }
                map[pkg] = LiveTilePayload(
                    key = pkg,
                    title = "",
                    body = "",
                    badgeCount = badgeInfo.count,
                    animationType = LiveTileAnimationType.STATIC,
                    source = source
                )
            }
        }

        // 3. Music / MediaSession now playing (preserve any unread badge count on the same package)
        if (media != null && media.packageName !in settings.disabledLiveTilePackages) {
            val existingBadge = packageBadges[media.packageName]?.count ?: 0
            map[media.packageName] = LiveTilePayload(
                key = media.packageName,
                title = media.title.ifBlank { "Now Playing" },
                body = media.artist,
                subtitle = if (media.isPlaying) "Playing" else "Paused",
                badgeCount = existingBadge,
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

        // 7. Weather payload kept unit-accurate whenever rich metadata is cached
        val metaEntity = cachedEntities.firstOrNull { it.key == WEATHER_META_KEY }
        val parsedSnapshot = metaEntity?.body?.let { WeatherSnapshot.fromJson(it) }
        map.remove(WEATHER_META_KEY)
        if (parsedSnapshot != null) {
            val tempStr = OpenMeteoClient.formatTempString(parsedSnapshot.temperatureC, settings.weatherUseFahrenheit)
            val highStr = OpenMeteoClient.formatTempString(parsedSnapshot.highC, settings.weatherUseFahrenheit)
            val lowStr = OpenMeteoClient.formatTempString(parsedSnapshot.lowC, settings.weatherUseFahrenheit)
            map[WEATHER_TILE_KEY] = LiveTilePayload(
                key = WEATHER_TILE_KEY,
                title = tempStr,
                body = parsedSnapshot.conditionLabel,
                subtitle = "${parsedSnapshot.city} · H:$highStr L:$lowStr",
                animationType = LiveTileAnimationType.FLIP_3D,
                source = LiveTileSource.WEATHER,
                timestampMillis = parsedSnapshot.fetchedAtMillis
            )
        } else if (!map.containsKey(WEATHER_TILE_KEY)) {
            map[WEATHER_TILE_KEY] = LiveTilePayload(
                key = WEATHER_TILE_KEY,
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

    val weatherSnapshotFlow: Flow<WeatherSnapshot?> = liveTileDao.observeAllPayloads()
        .map { entities ->
            entities.firstOrNull { it.key == WEATHER_META_KEY }
                ?.body
                ?.let { WeatherSnapshot.fromJson(it) }
        }
        .distinctUntilChanged()

    fun hasLocationPermission(): Boolean = weatherLocationProvider.hasLocationPermission()

    fun isLocationServiceEnabled(): Boolean = weatherLocationProvider.isLocationServiceEnabled()

    suspend fun searchWeatherCities(query: String): Result<List<CitySearchResult>> =
        openMeteoClient.searchCities(query)

    suspend fun refreshWeatherNow(forceDeviceLocation: Boolean = false): WeatherRefreshOutcome {
        var settings = settingsStore.settingsFlow.first()
        var city = settings.weatherCity
        var lat = settings.weatherLat
        var lon = settings.weatherLon
        var fromDeviceLocation = false
        var locationNotice = WeatherLocationNotice.NONE

        if (settings.weatherUseDeviceLocation || forceDeviceLocation) {
            when (val locResult = weatherLocationProvider.resolveCurrentLocation()) {
                is DeviceLocationResult.Success -> {
                    city = locResult.location.cityName
                    lat = locResult.location.latitude
                    lon = locResult.location.longitude
                    fromDeviceLocation = true
                    locationNotice = WeatherLocationNotice.LOCATION_UPDATED
                    settingsStore.update {
                        it.copy(
                            weatherCity = city,
                            weatherLat = lat,
                            weatherLon = lon,
                            weatherUseDeviceLocation = true
                        )
                    }
                    settings = settings.copy(
                        weatherCity = city,
                        weatherLat = lat,
                        weatherLon = lon,
                        weatherUseDeviceLocation = true
                    )
                }
                DeviceLocationResult.PermissionDenied -> {
                    locationNotice = WeatherLocationNotice.PERMISSION_DENIED
                }
                DeviceLocationResult.LocationServicesDisabled -> {
                    locationNotice = WeatherLocationNotice.LOCATION_DISABLED
                }
                DeviceLocationResult.Unavailable -> {
                    locationNotice = WeatherLocationNotice.LOCATION_UNAVAILABLE
                }
            }
        }

        val fetched = openMeteoClient.fetchWeather(
            city = city,
            lat = lat,
            lon = lon,
            isFromDeviceLocation = fromDeviceLocation
        )

        return fetched.fold(
            onSuccess = { snapshot ->
                val tempStr = OpenMeteoClient.formatTempString(snapshot.temperatureC, settings.weatherUseFahrenheit)
                val highStr = OpenMeteoClient.formatTempString(snapshot.highC, settings.weatherUseFahrenheit)
                val lowStr = OpenMeteoClient.formatTempString(snapshot.lowC, settings.weatherUseFahrenheit)
                liveTileDao.upsert(
                    LiveTileCacheEntity.fromDomain(
                        LiveTilePayload(
                            key = WEATHER_TILE_KEY,
                            title = tempStr,
                            body = snapshot.conditionLabel,
                            subtitle = "${snapshot.city} · H:$highStr L:$lowStr",
                            animationType = LiveTileAnimationType.FLIP_3D,
                            source = LiveTileSource.WEATHER,
                            timestampMillis = snapshot.fetchedAtMillis
                        )
                    )
                )
                liveTileDao.upsert(
                    LiveTileCacheEntity.fromDomain(
                        LiveTilePayload(
                            key = WEATHER_META_KEY,
                            title = snapshot.city,
                            body = snapshot.toJson(),
                            subtitle = "",
                            animationType = LiveTileAnimationType.STATIC,
                            source = LiveTileSource.WEATHER,
                            timestampMillis = snapshot.fetchedAtMillis
                        )
                    )
                )
                WeatherRefreshOutcome(
                    snapshot = snapshot,
                    locationNotice = locationNotice,
                    networkFailed = false
                )
            },
            onFailure = {
                WeatherRefreshOutcome(
                    snapshot = null,
                    locationNotice = locationNotice,
                    networkFailed = true
                )
            }
        )
    }

    suspend fun upsertThirdPartyPayload(payload: LiveTilePayload) {
        liveTileDao.upsert(LiveTileCacheEntity.fromDomain(payload))
    }

    companion object {
        const val WEATHER_TILE_KEY = "builtin.weather"
        const val WEATHER_META_KEY = "builtin.weather.meta"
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

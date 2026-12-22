package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTileEffectMode
import com.example.domain.model.LiveTileSpeed
import com.example.domain.model.QuickActionType
import com.example.domain.model.ThemeMode
import com.example.domain.model.WallpaperMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.metroDataStore: DataStore<Preferences> by preferencesDataStore(name = "metro_start_settings")

/**
 * DataStore-backed preferences repository for all Windows 10 Mobile launcher settings.
 */
@Singleton
class LauncherSettingsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val MEDIUM_COLUMNS = intPreferencesKey("medium_columns")
        val ACCENT_COLOR = longPreferencesKey("accent_color")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TRANSPARENT_TILES = booleanPreferencesKey("transparent_tiles")
        val TILE_OPACITY = floatPreferencesKey("tile_opacity")
        val SHOW_BG_PICTURE = booleanPreferencesKey("show_bg_picture")
        val WALLPAPER_MODE = stringPreferencesKey("wallpaper_mode")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val PARALLAX_ENABLED = booleanPreferencesKey("parallax_enabled")
        val HIDE_SMALL_LABELS = booleanPreferencesKey("hide_small_labels")
        val MONOCHROME_ICONS = booleanPreferencesKey("monochrome_icons")
        val LIVE_TILES_ENABLED = booleanPreferencesKey("live_tiles_enabled")
        val LIVE_TILE_SPEED = stringPreferencesKey("live_tile_speed")
        val LIVE_TILE_EFFECT_MODE = stringPreferencesKey("live_tile_effect_mode")
        val OVERRIDE_BATTERY_SAVER = booleanPreferencesKey("override_battery_saver")
        val SHOW_RECENTLY_ADDED = booleanPreferencesKey("show_recently_added")
        val SHOW_WINDOWS_STATUS_BAR = booleanPreferencesKey("show_windows_status_bar")
        val SHOW_WINDOWS_NAV_BAR = booleanPreferencesKey("show_windows_nav_bar")
        val DOUBLE_TAP_LOCK = booleanPreferencesKey("double_tap_lock")
        val PERFORMANCE_MODE = booleanPreferencesKey("performance_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val PHOTO_TILE_URIS = stringPreferencesKey("photo_tile_uris")
        val QUICK_ACTION_ORDER = stringPreferencesKey("quick_action_order")
        val DISABLED_LIVE_TILE_PACKAGES = stringSetPreferencesKey("disabled_live_tile_packages")
    }

    val settingsFlow: Flow<LauncherSettings> = context.metroDataStore.data.map { prefs ->
        val qaOrder = prefs[Keys.QUICK_ACTION_ORDER]
            ?.split(",")
            ?.mapNotNull { runCatching { QuickActionType.valueOf(it) }.getOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: QuickActionType.entries

        val photoUris = prefs[Keys.PHOTO_TILE_URIS]
            ?.split("\n")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        LauncherSettings(
            mediumColumns = (prefs[Keys.MEDIUM_COLUMNS] ?: 3).coerceIn(3, 4),
            accentColorHex = prefs[Keys.ACCENT_COLOR] ?: 0xFF0078D7,
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }
                .getOrDefault(ThemeMode.DARK),
            transparentTiles = prefs[Keys.TRANSPARENT_TILES] ?: true,
            tileOpacity = (prefs[Keys.TILE_OPACITY] ?: 0.78f).coerceIn(0.15f, 1.0f),
            showBackgroundPicture = prefs[Keys.SHOW_BG_PICTURE] ?: true,
            wallpaperMode = runCatching {
                WallpaperMode.valueOf(prefs[Keys.WALLPAPER_MODE] ?: WallpaperMode.BUILTIN_HERO.name)
            }.getOrDefault(WallpaperMode.BUILTIN_HERO),
            customWallpaperUri = prefs[Keys.CUSTOM_WALLPAPER_URI],
            parallaxEnabled = prefs[Keys.PARALLAX_ENABLED] ?: true,
            hideLabelsOnSmallTiles = prefs[Keys.HIDE_SMALL_LABELS] ?: false,
            monochromeIcons = prefs[Keys.MONOCHROME_ICONS] ?: true,
            liveTilesEnabled = prefs[Keys.LIVE_TILES_ENABLED] ?: true,
            liveTileSpeed = runCatching {
                LiveTileSpeed.valueOf(prefs[Keys.LIVE_TILE_SPEED] ?: LiveTileSpeed.NORMAL.name)
            }.getOrDefault(LiveTileSpeed.NORMAL),
            liveTileEffectMode = runCatching {
                LiveTileEffectMode.valueOf(
                    prefs[Keys.LIVE_TILE_EFFECT_MODE] ?: LiveTileEffectMode.WINDOWS_MIXED.name
                )
            }.getOrDefault(LiveTileEffectMode.WINDOWS_MIXED),
            overrideBatterySaverAnimations = prefs[Keys.OVERRIDE_BATTERY_SAVER] ?: false,
            showRecentlyAdded = prefs[Keys.SHOW_RECENTLY_ADDED] ?: true,
            showWindowsStatusBar = prefs[Keys.SHOW_WINDOWS_STATUS_BAR] ?: false,
            showWindowsNavBar = prefs[Keys.SHOW_WINDOWS_NAV_BAR] ?: false,
            doubleTapToLock = prefs[Keys.DOUBLE_TAP_LOCK] ?: true,
            performanceMode = prefs[Keys.PERFORMANCE_MODE] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            weatherCity = prefs[Keys.WEATHER_CITY] ?: "Seattle",
            weatherLat = prefs[Keys.WEATHER_LAT] ?: 47.6062,
            weatherLon = prefs[Keys.WEATHER_LON] ?: -122.3321,
            photoTileUris = photoUris,
            quickActionOrder = qaOrder,
            disabledLiveTilePackages = prefs[Keys.DISABLED_LIVE_TILE_PACKAGES] ?: emptySet()
        )
    }

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        context.metroDataStore.edit { prefs ->
            // Read current snapshot safely
            val current = LauncherSettings(
                mediumColumns = (prefs[Keys.MEDIUM_COLUMNS] ?: 3).coerceIn(3, 4),
                accentColorHex = prefs[Keys.ACCENT_COLOR] ?: 0xFF0078D7,
                themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }
                    .getOrDefault(ThemeMode.DARK),
                transparentTiles = prefs[Keys.TRANSPARENT_TILES] ?: true,
                tileOpacity = (prefs[Keys.TILE_OPACITY] ?: 0.78f).coerceIn(0.15f, 1.0f),
                showBackgroundPicture = prefs[Keys.SHOW_BG_PICTURE] ?: true,
                wallpaperMode = runCatching {
                    WallpaperMode.valueOf(prefs[Keys.WALLPAPER_MODE] ?: WallpaperMode.BUILTIN_HERO.name)
                }.getOrDefault(WallpaperMode.BUILTIN_HERO),
                customWallpaperUri = prefs[Keys.CUSTOM_WALLPAPER_URI],
                parallaxEnabled = prefs[Keys.PARALLAX_ENABLED] ?: true,
                hideLabelsOnSmallTiles = prefs[Keys.HIDE_SMALL_LABELS] ?: false,
                monochromeIcons = prefs[Keys.MONOCHROME_ICONS] ?: true,
                liveTilesEnabled = prefs[Keys.LIVE_TILES_ENABLED] ?: true,
                liveTileSpeed = runCatching {
                    LiveTileSpeed.valueOf(prefs[Keys.LIVE_TILE_SPEED] ?: LiveTileSpeed.NORMAL.name)
                }.getOrDefault(LiveTileSpeed.NORMAL),
                liveTileEffectMode = runCatching {
                    LiveTileEffectMode.valueOf(
                        prefs[Keys.LIVE_TILE_EFFECT_MODE] ?: LiveTileEffectMode.WINDOWS_MIXED.name
                    )
                }.getOrDefault(LiveTileEffectMode.WINDOWS_MIXED),
                overrideBatterySaverAnimations = prefs[Keys.OVERRIDE_BATTERY_SAVER] ?: false,
                showRecentlyAdded = prefs[Keys.SHOW_RECENTLY_ADDED] ?: true,
                showWindowsStatusBar = prefs[Keys.SHOW_WINDOWS_STATUS_BAR] ?: false,
                showWindowsNavBar = prefs[Keys.SHOW_WINDOWS_NAV_BAR] ?: false,
                doubleTapToLock = prefs[Keys.DOUBLE_TAP_LOCK] ?: true,
                performanceMode = prefs[Keys.PERFORMANCE_MODE] ?: false,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                weatherCity = prefs[Keys.WEATHER_CITY] ?: "Seattle",
                weatherLat = prefs[Keys.WEATHER_LAT] ?: 47.6062,
                weatherLon = prefs[Keys.WEATHER_LON] ?: -122.3321,
                photoTileUris = prefs[Keys.PHOTO_TILE_URIS]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList(),
                quickActionOrder = prefs[Keys.QUICK_ACTION_ORDER]
                    ?.split(",")
                    ?.mapNotNull { runCatching { QuickActionType.valueOf(it) }.getOrNull() }
                    ?.takeIf { it.isNotEmpty() }
                    ?: QuickActionType.entries,
                disabledLiveTilePackages = prefs[Keys.DISABLED_LIVE_TILE_PACKAGES] ?: emptySet()
            )
            val next = transform(current)
            prefs[Keys.MEDIUM_COLUMNS] = next.mediumColumns.coerceIn(3, 4)
            prefs[Keys.ACCENT_COLOR] = next.accentColorHex
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.TRANSPARENT_TILES] = next.transparentTiles
            prefs[Keys.TILE_OPACITY] = next.tileOpacity.coerceIn(0.15f, 1.0f)
            prefs[Keys.SHOW_BG_PICTURE] = next.showBackgroundPicture
            prefs[Keys.WALLPAPER_MODE] = next.wallpaperMode.name
            if (next.customWallpaperUri != null) {
                prefs[Keys.CUSTOM_WALLPAPER_URI] = next.customWallpaperUri
            } else {
                prefs.remove(Keys.CUSTOM_WALLPAPER_URI)
            }
            prefs[Keys.PARALLAX_ENABLED] = next.parallaxEnabled
            prefs[Keys.HIDE_SMALL_LABELS] = next.hideLabelsOnSmallTiles
            prefs[Keys.MONOCHROME_ICONS] = next.monochromeIcons
            prefs[Keys.LIVE_TILES_ENABLED] = next.liveTilesEnabled
            prefs[Keys.LIVE_TILE_SPEED] = next.liveTileSpeed.name
            prefs[Keys.LIVE_TILE_EFFECT_MODE] = next.liveTileEffectMode.name
            prefs[Keys.OVERRIDE_BATTERY_SAVER] = next.overrideBatterySaverAnimations
            prefs[Keys.SHOW_RECENTLY_ADDED] = next.showRecentlyAdded
            prefs[Keys.SHOW_WINDOWS_STATUS_BAR] = next.showWindowsStatusBar
            prefs[Keys.SHOW_WINDOWS_NAV_BAR] = next.showWindowsNavBar
            prefs[Keys.DOUBLE_TAP_LOCK] = next.doubleTapToLock
            prefs[Keys.PERFORMANCE_MODE] = next.performanceMode
            prefs[Keys.ONBOARDING_COMPLETED] = next.onboardingCompleted
            prefs[Keys.WEATHER_CITY] = next.weatherCity
            prefs[Keys.WEATHER_LAT] = next.weatherLat
            prefs[Keys.WEATHER_LON] = next.weatherLon
            prefs[Keys.PHOTO_TILE_URIS] = next.photoTileUris.joinToString("\n")
            prefs[Keys.QUICK_ACTION_ORDER] = next.quickActionOrder.joinToString(",") { it.name }
            prefs[Keys.DISABLED_LIVE_TILE_PACKAGES] = next.disabledLiveTilePackages
        }
    }
}

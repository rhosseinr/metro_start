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
import com.example.domain.model.BackgroundDisplayMode
import com.example.domain.model.ClockTileStyle
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTileEffectMode
import com.example.domain.model.LiveTileSpeed
import com.example.domain.model.MonochromeIconStyle
import com.example.domain.model.QuickActionType
import com.example.domain.model.SwipeDownAction
import com.example.domain.model.ThemeMode
import com.example.domain.model.WallpaperMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
        val USE_DYNAMIC_ACCENT_COLOR = booleanPreferencesKey("use_dynamic_accent_color")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TRANSPARENT_TILES = booleanPreferencesKey("transparent_tiles")
        val TILE_OPACITY = floatPreferencesKey("tile_opacity")
        val GLASS_MODE_ENABLED = booleanPreferencesKey("glass_mode_enabled")
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val SHOW_BG_PICTURE = booleanPreferencesKey("show_bg_picture")
        val WALLPAPER_MODE = stringPreferencesKey("wallpaper_mode")
        val BACKGROUND_DISPLAY_MODE = stringPreferencesKey("background_display_mode")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val PARALLAX_ENABLED = booleanPreferencesKey("parallax_enabled")
        val HIDE_SMALL_LABELS = booleanPreferencesKey("hide_small_labels")
        val MONOCHROME_ICONS = booleanPreferencesKey("monochrome_icons")
        val MONOCHROME_ICON_STYLE = stringPreferencesKey("monochrome_icon_style")
        val MONOCHROME_CONTRAST = floatPreferencesKey("monochrome_contrast")
        val MONOCHROME_APPLY_TO_ICON_PACK = booleanPreferencesKey("monochrome_apply_to_icon_pack")
        val ICON_PACK_PACKAGE = stringPreferencesKey("icon_pack_package")
        val SMALL_TILE_ICON_SCALE = floatPreferencesKey("small_tile_icon_scale")
        val MEDIUM_TILE_ICON_SCALE = floatPreferencesKey("medium_tile_icon_scale")
        val WIDE_TILE_ICON_SCALE = floatPreferencesKey("wide_tile_icon_scale")
        val LARGE_TILE_ICON_SCALE = floatPreferencesKey("large_tile_icon_scale")
        val LIVE_TILES_ENABLED = booleanPreferencesKey("live_tiles_enabled")
        val LIVE_TILE_SPEED = stringPreferencesKey("live_tile_speed")
        val LIVE_TILE_EFFECT_MODE = stringPreferencesKey("live_tile_effect_mode")
        val OVERRIDE_BATTERY_SAVER = booleanPreferencesKey("override_battery_saver")
        val SHOW_RECENTLY_ADDED = booleanPreferencesKey("show_recently_added")
        val SHOW_WINDOWS_STATUS_BAR = booleanPreferencesKey("show_windows_status_bar")
        val SHOW_WINDOWS_NAV_BAR = booleanPreferencesKey("show_windows_nav_bar")
        val DOUBLE_TAP_LOCK = booleanPreferencesKey("double_tap_lock")
        val SWIPE_DOWN_ACTION = stringPreferencesKey("swipe_down_action")
        val PERFORMANCE_MODE = booleanPreferencesKey("performance_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val WEATHER_USE_DEVICE_LOCATION = booleanPreferencesKey("weather_use_device_location")
        val WEATHER_USE_FAHRENHEIT = booleanPreferencesKey("weather_use_fahrenheit")
        val PHOTO_TILE_URIS = stringPreferencesKey("photo_tile_uris")
        val PHOTO_TILE_SHUFFLE = booleanPreferencesKey("photo_tile_shuffle")
        val PHOTO_TILE_SHOW_CAPTION = booleanPreferencesKey("photo_tile_show_caption")
        val QUICK_ACTION_ORDER = stringPreferencesKey("quick_action_order")
        val DISABLED_LIVE_TILE_PACKAGES = stringSetPreferencesKey("disabled_live_tile_packages")
        val HIDDEN_APP_KEYS = stringSetPreferencesKey("hidden_app_keys")
        val CLOCK_TILE_STYLE = stringPreferencesKey("clock_tile_style")
        val WINDOWS_11_MODE = booleanPreferencesKey("windows_11_mode")
        val WIN11_ACRYLIC_BLUR_INTENSITY = floatPreferencesKey("win11_acrylic_blur_intensity")
        val WIDGET_TILE_STYLE_MIGRATED = booleanPreferencesKey("widget_tile_style_migrated")
    }

    private fun readSettings(prefs: Preferences): LauncherSettings {
        val qaOrder = prefs[Keys.QUICK_ACTION_ORDER]
            ?.split(",")
            ?.mapNotNull { runCatching { QuickActionType.valueOf(it) }.getOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: QuickActionType.entries

        val photoUris = prefs[Keys.PHOTO_TILE_URIS]
            ?.split("\n")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        return LauncherSettings(
            mediumColumns = (prefs[Keys.MEDIUM_COLUMNS] ?: 3).coerceIn(3, 4),
            accentColorHex = prefs[Keys.ACCENT_COLOR] ?: 0xFF0078D7,
            useDynamicAccentColor = prefs[Keys.USE_DYNAMIC_ACCENT_COLOR] ?: false,
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }
                .getOrDefault(ThemeMode.DARK),
            transparentTiles = prefs[Keys.TRANSPARENT_TILES] ?: true,
            tileOpacity = (prefs[Keys.TILE_OPACITY] ?: 0.78f).coerceIn(0.15f, 1.0f),
            glassModeEnabled = prefs[Keys.GLASS_MODE_ENABLED] ?: false,
            glassIntensity = (prefs[Keys.GLASS_INTENSITY] ?: 0.65f).coerceIn(0.2f, 1.0f),
            showBackgroundPicture = prefs[Keys.SHOW_BG_PICTURE] ?: true,
            wallpaperMode = runCatching {
                WallpaperMode.valueOf(prefs[Keys.WALLPAPER_MODE] ?: WallpaperMode.SYSTEM_WALLPAPER.name)
            }.getOrDefault(WallpaperMode.SYSTEM_WALLPAPER),
            backgroundDisplayMode = runCatching {
                BackgroundDisplayMode.valueOf(
                    prefs[Keys.BACKGROUND_DISPLAY_MODE] ?: BackgroundDisplayMode.FULL_SCREEN.name
                )
            }.getOrDefault(BackgroundDisplayMode.FULL_SCREEN),
            customWallpaperUri = prefs[Keys.CUSTOM_WALLPAPER_URI],
            parallaxEnabled = prefs[Keys.PARALLAX_ENABLED] ?: true,
            hideLabelsOnSmallTiles = prefs[Keys.HIDE_SMALL_LABELS] ?: false,
            monochromeIcons = prefs[Keys.MONOCHROME_ICONS] ?: true,
            monochromeIconStyle = runCatching {
                MonochromeIconStyle.valueOf(
                    prefs[Keys.MONOCHROME_ICON_STYLE] ?: MonochromeIconStyle.CRISP_GLYPH.name
                )
            }.getOrDefault(MonochromeIconStyle.CRISP_GLYPH),
            monochromeContrast = (prefs[Keys.MONOCHROME_CONTRAST] ?: 1.0f).coerceIn(0.5f, 1.5f),
            monochromeApplyToIconPack = prefs[Keys.MONOCHROME_APPLY_TO_ICON_PACK] ?: true,
            iconPackPackage = prefs[Keys.ICON_PACK_PACKAGE]?.takeIf { it.isNotBlank() },
            smallTileIconScale = (prefs[Keys.SMALL_TILE_ICON_SCALE] ?: 1.0f).coerceIn(0.6f, 1.4f),
            mediumTileIconScale = (prefs[Keys.MEDIUM_TILE_ICON_SCALE] ?: 1.0f).coerceIn(0.6f, 1.4f),
            wideTileIconScale = (prefs[Keys.WIDE_TILE_ICON_SCALE] ?: 1.0f).coerceIn(0.6f, 1.4f),
            largeTileIconScale = (prefs[Keys.LARGE_TILE_ICON_SCALE] ?: 1.0f).coerceIn(0.6f, 1.4f),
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
            swipeDownAction = runCatching {
                SwipeDownAction.valueOf(
                    prefs[Keys.SWIPE_DOWN_ACTION] ?: SwipeDownAction.SYSTEM_NOTIFICATIONS.name
                )
            }.getOrDefault(SwipeDownAction.SYSTEM_NOTIFICATIONS),
            performanceMode = prefs[Keys.PERFORMANCE_MODE] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            weatherCity = prefs[Keys.WEATHER_CITY] ?: "Seattle",
            weatherLat = prefs[Keys.WEATHER_LAT] ?: 47.6062,
            weatherLon = prefs[Keys.WEATHER_LON] ?: -122.3321,
            weatherUseDeviceLocation = prefs[Keys.WEATHER_USE_DEVICE_LOCATION] ?: false,
            weatherUseFahrenheit = prefs[Keys.WEATHER_USE_FAHRENHEIT] ?: false,
            photoTileUris = photoUris,
            photoTileShuffle = prefs[Keys.PHOTO_TILE_SHUFFLE] ?: false,
            photoTileShowCaption = prefs[Keys.PHOTO_TILE_SHOW_CAPTION] ?: true,
            quickActionOrder = qaOrder,
            disabledLiveTilePackages = prefs[Keys.DISABLED_LIVE_TILE_PACKAGES] ?: emptySet(),
            hiddenAppKeys = prefs[Keys.HIDDEN_APP_KEYS] ?: emptySet(),
            clockTileStyle = runCatching {
                ClockTileStyle.valueOf(prefs[Keys.CLOCK_TILE_STYLE] ?: ClockTileStyle.FLIP_HYBRID.name)
            }.getOrDefault(ClockTileStyle.FLIP_HYBRID),
            windows11Mode = prefs[Keys.WINDOWS_11_MODE] ?: false,
            win11AcrylicBlurIntensity = (prefs[Keys.WIN11_ACRYLIC_BLUR_INTENSITY] ?: 0.60f).coerceIn(0.0f, 1.0f)
        )
    }

    val settingsFlow: Flow<LauncherSettings> = context.metroDataStore.data.map(::readSettings)

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        context.metroDataStore.edit { prefs ->
            val current = readSettings(prefs)
            val next = transform(current)
            prefs[Keys.MEDIUM_COLUMNS] = next.mediumColumns.coerceIn(3, 4)
            prefs[Keys.ACCENT_COLOR] = next.accentColorHex
            prefs[Keys.USE_DYNAMIC_ACCENT_COLOR] = next.useDynamicAccentColor
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.TRANSPARENT_TILES] = next.transparentTiles
            prefs[Keys.TILE_OPACITY] = next.tileOpacity.coerceIn(0.15f, 1.0f)
            prefs[Keys.GLASS_MODE_ENABLED] = next.glassModeEnabled
            prefs[Keys.GLASS_INTENSITY] = next.glassIntensity.coerceIn(0.2f, 1.0f)
            prefs[Keys.SHOW_BG_PICTURE] = next.showBackgroundPicture
            prefs[Keys.WALLPAPER_MODE] = next.wallpaperMode.name
            prefs[Keys.BACKGROUND_DISPLAY_MODE] = next.backgroundDisplayMode.name
            if (next.customWallpaperUri != null) {
                prefs[Keys.CUSTOM_WALLPAPER_URI] = next.customWallpaperUri
            } else {
                prefs.remove(Keys.CUSTOM_WALLPAPER_URI)
            }
            prefs[Keys.PARALLAX_ENABLED] = next.parallaxEnabled
            prefs[Keys.HIDE_SMALL_LABELS] = next.hideLabelsOnSmallTiles
            prefs[Keys.MONOCHROME_ICONS] = next.monochromeIcons
            prefs[Keys.MONOCHROME_ICON_STYLE] = next.monochromeIconStyle.name
            prefs[Keys.MONOCHROME_CONTRAST] = next.monochromeContrast.coerceIn(0.5f, 1.5f)
            prefs[Keys.MONOCHROME_APPLY_TO_ICON_PACK] = next.monochromeApplyToIconPack
            if (!next.iconPackPackage.isNullOrBlank()) {
                prefs[Keys.ICON_PACK_PACKAGE] = next.iconPackPackage
            } else {
                prefs.remove(Keys.ICON_PACK_PACKAGE)
            }
            prefs[Keys.SMALL_TILE_ICON_SCALE] = next.smallTileIconScale.coerceIn(0.6f, 1.4f)
            prefs[Keys.MEDIUM_TILE_ICON_SCALE] = next.mediumTileIconScale.coerceIn(0.6f, 1.4f)
            prefs[Keys.WIDE_TILE_ICON_SCALE] = next.wideTileIconScale.coerceIn(0.6f, 1.4f)
            prefs[Keys.LARGE_TILE_ICON_SCALE] = next.largeTileIconScale.coerceIn(0.6f, 1.4f)
            prefs[Keys.LIVE_TILES_ENABLED] = next.liveTilesEnabled
            prefs[Keys.LIVE_TILE_SPEED] = next.liveTileSpeed.name
            prefs[Keys.LIVE_TILE_EFFECT_MODE] = next.liveTileEffectMode.name
            prefs[Keys.OVERRIDE_BATTERY_SAVER] = next.overrideBatterySaverAnimations
            prefs[Keys.SHOW_RECENTLY_ADDED] = next.showRecentlyAdded
            prefs[Keys.SHOW_WINDOWS_STATUS_BAR] = next.showWindowsStatusBar
            prefs[Keys.SHOW_WINDOWS_NAV_BAR] = next.showWindowsNavBar
            prefs[Keys.DOUBLE_TAP_LOCK] = next.doubleTapToLock
            prefs[Keys.SWIPE_DOWN_ACTION] = next.swipeDownAction.name
            prefs[Keys.PERFORMANCE_MODE] = next.performanceMode
            prefs[Keys.ONBOARDING_COMPLETED] = next.onboardingCompleted
            prefs[Keys.WEATHER_CITY] = next.weatherCity
            prefs[Keys.WEATHER_LAT] = next.weatherLat
            prefs[Keys.WEATHER_LON] = next.weatherLon
            prefs[Keys.WEATHER_USE_DEVICE_LOCATION] = next.weatherUseDeviceLocation
            prefs[Keys.WEATHER_USE_FAHRENHEIT] = next.weatherUseFahrenheit
            prefs[Keys.PHOTO_TILE_URIS] = next.photoTileUris.joinToString("\n")
            prefs[Keys.PHOTO_TILE_SHUFFLE] = next.photoTileShuffle
            prefs[Keys.PHOTO_TILE_SHOW_CAPTION] = next.photoTileShowCaption
            prefs[Keys.QUICK_ACTION_ORDER] = next.quickActionOrder.joinToString(",") { it.name }
            prefs[Keys.DISABLED_LIVE_TILE_PACKAGES] = next.disabledLiveTilePackages
            prefs[Keys.HIDDEN_APP_KEYS] = next.hiddenAppKeys
            prefs[Keys.CLOCK_TILE_STYLE] = next.clockTileStyle.name
            prefs[Keys.WINDOWS_11_MODE] = next.windows11Mode
            prefs[Keys.WIN11_ACRYLIC_BLUR_INTENSITY] = next.win11AcrylicBlurIntensity.coerceIn(0.0f, 1.0f)
        }
    }

    suspend fun shouldMigrateWidgetTileStyle(): Boolean {
        return context.metroDataStore.data.first()[Keys.WIDGET_TILE_STYLE_MIGRATED] != true
    }

    suspend fun markWidgetTileStyleMigrated() {
        context.metroDataStore.edit { prefs ->
            prefs[Keys.WIDGET_TILE_STYLE_MIGRATED] = true
        }
    }
}

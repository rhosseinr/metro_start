package com.example.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * Tile sizes matching Windows 10 Mobile Creators Update (build 15254).
 *
 * Grid coordinates are expressed in base 1x1 unit cells:
 * - "3 columns" (standard) = 6 base unit columns (3 Medium tiles wide)
 * - "4 columns" (show more tiles) = 8 base unit columns (4 Medium tiles wide)
 */
@Serializable
enum class TileSize(val colSpan: Int, val rowSpan: Int, val displayName: String) {
    SMALL(colSpan = 1, rowSpan = 1, displayName = "Small"),
    MEDIUM(colSpan = 2, rowSpan = 2, displayName = "Medium"),
    WIDE(colSpan = 4, rowSpan = 2, displayName = "Wide"),
    LARGE(colSpan = 4, rowSpan = 4, displayName = "Large");

    fun nextForTile(unitColumns: Int): TileSize {
        val allowed = allowedForTile(unitColumns)
        val idx = allowed.indexOf(this)
        return allowed[(idx + 1) % allowed.size]
    }

    fun nextForFolder(): TileSize = if (this == SMALL) MEDIUM else SMALL

    companion object {
        fun allowedForTile(unitColumns: Int): List<TileSize> = when {
            unitColumns >= 4 -> listOf(SMALL, MEDIUM, WIDE, LARGE)
            else -> listOf(SMALL, MEDIUM)
        }

        fun allowedForFolder(): List<TileSize> = listOf(SMALL, MEDIUM)
    }
}

@Serializable
enum class TileType {
    APP,
    FOLDER,
    SHORTCUT,
    CONTACT,
    WEBSITE,
    WIDGET,
    CLOCK,
    WEATHER,
    PHOTOS,
    CALENDAR
}

@Serializable
enum class LiveTileAnimationType {
    FLIP_3D,
    SLIDE_UP,
    PEEK_CAROUSEL,
    PULSE,
    STATIC
}

@Serializable
enum class LiveTileEffectMode(val label: String, val description: String) {
    WINDOWS_MIXED("Windows Default", "Staggered 3D flips, photo peek slides & subtle live pulses"),
    FLIP_3D("3D Flip", "Signature Windows 10 Mobile 180° X-axis perspective flip"),
    PULSE("Live Pulse", "Rhythmic breathing scale pulse & luminous highlight sweep"),
    SLIDE_PEEK("Slide Peek", "Vertical slide-up transitions between front and live faces")
}

@Serializable
enum class LiveTileSource {
    CLOCK,
    CALENDAR,
    WEATHER,
    PHOTOS,
    NOTIFICATION,
    MEDIA,
    PHONE,
    MESSAGES,
    THIRD_PARTY
}

@Serializable
enum class ThemeMode {
    DARK,
    LIGHT,
    AUTO
}

@Serializable
enum class WallpaperMode {
    NONE,
    BUILTIN_HERO,
    BUILTIN_AURORA,
    BUILTIN_SUNSET,
    CUSTOM_URI
}

@Serializable
enum class LiveTileSpeed(val baseIntervalMs: Long, val label: String) {
    SLOW(9000L, "Slow"),
    NORMAL(5500L, "Normal"),
    FAST(3200L, "Fast")
}

/**
 * Immutable UI model for a Start screen tile or folder.
 */
@Immutable
data class TileItem(
    val id: String,
    val packageName: String,
    val className: String,
    val label: String,
    val size: TileSize,
    val row: Int,
    val col: Int,
    val tileType: TileType = TileType.APP,
    val folderId: String? = null,
    val customColorHex: Long? = null,
    val iconOverride: String? = null,
    val liveTileEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val widgetId: Int = -1,
    val shortcutId: String? = null,
    val uri: String? = null,
    val folderChildren: List<TileItem> = emptyList()
) {
    val isFolder: Boolean get() = tileType == TileType.FOLDER
}

/**
 * Immutable model for an installed launchable application.
 */
@Immutable
data class AppEntry(
    val packageName: String,
    val className: String,
    val label: String,
    val installTimeMillis: Long,
    val isRecentlyAdded: Boolean = false
) {
    val componentKey: String get() = "$packageName/$className"
}

/**
 * Immutable payload displayed on the back/live face of a Live Tile.
 */
@Immutable
data class LiveTilePayload(
    val key: String,
    val title: String,
    val body: String,
    val subtitle: String = "",
    val badgeCount: Int = 0,
    val imageUri: String? = null,
    val drawableResId: Int? = null,
    val animationType: LiveTileAnimationType = LiveTileAnimationType.FLIP_3D,
    val source: LiveTileSource = LiveTileSource.NOTIFICATION,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Serializable
enum class QuickActionType(val defaultLabel: String) {
    WIFI("Wi-Fi"),
    BLUETOOTH("Bluetooth"),
    FLASHLIGHT("Flashlight"),
    AIRPLANE("Airplane mode"),
    ROTATION_LOCK("Rotation lock"),
    LOCATION("Location"),
    DO_NOT_DISTURB("Quiet hours"),
    BRIGHTNESS("Brightness"),
    HOTSPOT("Mobile hotspot"),
    SETTINGS("All settings")
}

@Immutable
data class QuickActionState(
    val type: QuickActionType,
    val label: String = type.defaultLabel,
    val isActive: Boolean = false,
    val subtitle: String? = null
)

@Immutable
data class ActionCenterNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTimeMillis: Long,
    val isClearable: Boolean
)

@Immutable
data class NotificationGroup(
    val packageName: String,
    val appName: String,
    val notifications: List<ActionCenterNotification>
)

@Immutable
data class MediaNowPlaying(
    val packageName: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean
)

/**
 * Persisted user preferences for MetroStart.
 */
@Immutable
data class LauncherSettings(
    val mediumColumns: Int = 3, // 3 (default -> 6 base units) or 4 ("show more tiles" -> 8 base units)
    val accentColorHex: Long = 0xFF0078D7,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val transparentTiles: Boolean = true,
    val tileOpacity: Float = 0.78f,
    val showBackgroundPicture: Boolean = true,
    val wallpaperMode: WallpaperMode = WallpaperMode.BUILTIN_HERO,
    val customWallpaperUri: String? = null,
    val parallaxEnabled: Boolean = true,
    val hideLabelsOnSmallTiles: Boolean = false,
    val monochromeIcons: Boolean = true,
    val liveTilesEnabled: Boolean = true,
    val liveTileSpeed: LiveTileSpeed = LiveTileSpeed.NORMAL,
    val liveTileEffectMode: LiveTileEffectMode = LiveTileEffectMode.WINDOWS_MIXED,
    val overrideBatterySaverAnimations: Boolean = false,
    val showRecentlyAdded: Boolean = true,
    val showWindowsStatusBar: Boolean = false,
    val showWindowsNavBar: Boolean = false,
    val doubleTapToLock: Boolean = true,
    val performanceMode: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val weatherCity: String = "Seattle",
    val weatherLat: Double = 47.6062,
    val weatherLon: Double = -122.3321,
    val photoTileUris: List<String> = emptyList(),
    val quickActionOrder: List<QuickActionType> = QuickActionType.entries,
    val disabledLiveTilePackages: Set<String> = emptySet()
) {
    val unitColumns: Int get() = (mediumColumns.coerceIn(3, 4)) * 2
}

/**
 * Serializable JSON backup snapshot for Start layout Export / Import.
 */
@Serializable
data class StartLayoutBackup(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val mediumColumns: Int,
    val accentColorHex: Long,
    val folders: List<BackupFolder>,
    val tiles: List<BackupTile>
)

@Serializable
data class BackupFolder(
    val id: String,
    val title: String,
    val size: TileSize,
    val sortOrder: Int,
    val customColorHex: Long? = null
)

@Serializable
data class BackupTile(
    val id: String,
    val packageName: String,
    val className: String,
    val label: String,
    val size: TileSize,
    val tileType: TileType,
    val folderId: String? = null,
    val customColorHex: Long? = null,
    val iconOverride: String? = null,
    val liveTileEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val shortcutId: String? = null,
    val uri: String? = null
)

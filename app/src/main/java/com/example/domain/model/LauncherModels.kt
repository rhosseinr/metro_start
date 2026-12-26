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
    LARGE(colSpan = 4, rowSpan = 4, displayName = "Large"),
    FULL_WIDE(colSpan = 6, rowSpan = 2, displayName = "Full"),
    FULL_LARGE(colSpan = 6, rowSpan = 4, displayName = "Tall");

    fun nextForTile(unitColumns: Int): TileSize {
        val allowed = allowedForTile(unitColumns)
        val idx = allowed.indexOf(this)
        return allowed[(idx + 1) % allowed.size]
    }

    fun nextForWidget(): TileSize {
        val allowed = allowedForWidget()
        val idx = allowed.indexOf(this)
        return if (idx == -1) WIDE else allowed[(idx + 1) % allowed.size]
    }

    fun nextForFolder(): TileSize = if (this == SMALL) MEDIUM else SMALL

    companion object {
        fun allowedForTile(unitColumns: Int): List<TileSize> = when {
            unitColumns >= 4 -> listOf(SMALL, MEDIUM, WIDE, LARGE)
            else -> listOf(SMALL, MEDIUM)
        }

        fun allowedForWidget(): List<TileSize> =
            listOf(MEDIUM, WIDE, FULL_WIDE, LARGE, FULL_LARGE)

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
    SYSTEM_WALLPAPER,
    BUILTIN_HERO,
    BUILTIN_AURORA,
    BUILTIN_SUNSET,
    CUSTOM_URI
}

@Serializable
enum class BackgroundDisplayMode(val label: String, val description: String) {
    FULL_SCREEN("Behind everything", "Show the background across the entire Start screen"),
    TILES_ONLY("Inside tiles", "Windows Phone style: show the background only inside tiles")
}

@Serializable
enum class SwipeDownAction(val label: String, val description: String) {
    SYSTEM_NOTIFICATIONS("Android Notification Center", "Pull down to open Android's notification shade (falls back to Action Center if blocked)"),
    ACTION_CENTER("MetroStart Action Center", "Pull down to open the built-in Windows 10 Mobile Action Center")
}

@Serializable
enum class LiveTileSpeed(val baseIntervalMs: Long, val label: String) {
    SLOW(9000L, "Slow"),
    NORMAL(5500L, "Normal"),
    FAST(3200L, "Fast")
}

@Serializable
enum class FolderPreviewStyle(
    val displayName: String,
    val description: String,
    val maxPreviewItems: Int
) {
    GRID_2X2("2×2 Grid", "Classic 4-tile Windows mosaic", 4),
    GRID_3X3("3×3 Grid", "Compact 9-tile dense mosaic", 9),
    HERO_SPLIT("Hero + 2", "1 featured tile beside 2 mini tiles", 3),
    LIST_STACK("Stacked", "3 horizontal icon and name strips", 3),
    SINGLE_ICON("Single", "Lead app icon with item count", 1)
}

@Serializable
enum class MonochromeIconStyle(
    val displayName: String,
    val description: String
) {
    CRISP_GLYPH(
        "Crisp Glyph",
        "Removes uniform backgrounds and creates clean white silhouettes"
    ),
    EDGE_OUTLINE(
        "Outline",
        "Turns complex and colorful icons into minimalist white line contours"
    ),
    DUOTONE(
        "Shaded",
        "Preserves subtle shading depth inside the white monochrome glyph"
    )
}

@Serializable
enum class ClockTileStyle(
    val displayName: String,
    val description: String
) {
    FLIP_HYBRID(
        "Digital & Analog",
        "Alternates smoothly between digital readout and analog dial"
    ),
    DIGITAL(
        "Digital only",
        "Always shows the clean digital time readout"
    ),
    ANALOG(
        "Analog only",
        "Always shows the minimalist analog watch dial"
    ),
    DUAL(
        "Dual face",
        "Shows both digital time and analog dial together"
    )
}

@Immutable
data class IconPackInfo(
    val packageName: String,
    val label: String
)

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
    val folderChildren: List<TileItem> = emptyList(),
    val folderPreviewStyle: FolderPreviewStyle = FolderPreviewStyle.GRID_2X2,
    val folderPreviewUseChildColors: Boolean = false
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

@Serializable
enum class NotificationCategory {
    MESSAGE,
    MISSED_CALL,
    APP
}

@Immutable
data class ActionCenterNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTimeMillis: Long,
    val isClearable: Boolean,
    val category: NotificationCategory = NotificationCategory.APP,
    val unreadCount: Int = 1
)

@Immutable
data class NotificationGroup(
    val packageName: String,
    val appName: String,
    val notifications: List<ActionCenterNotification>,
    val unreadCount: Int = notifications.sumOf { it.unreadCount.coerceAtLeast(1) }
) {
    val primaryCategory: NotificationCategory
        get() = when {
            notifications.any { it.category == NotificationCategory.MISSED_CALL } -> NotificationCategory.MISSED_CALL
            notifications.any { it.category == NotificationCategory.MESSAGE } -> NotificationCategory.MESSAGE
            else -> NotificationCategory.APP
        }

    val latestPostTimeMillis: Long
        get() = notifications.maxOfOrNull { it.postTimeMillis } ?: 0L
}

@Immutable
data class UnreadSummary(
    val messages: Int = 0,
    val missedCalls: Int = 0,
    val appNotifications: Int = 0
) {
    val total: Int get() = messages + missedCalls + appNotifications

    fun countFor(category: NotificationCategory?): Int = when (category) {
        null -> total
        NotificationCategory.MESSAGE -> messages
        NotificationCategory.MISSED_CALL -> missedCalls
        NotificationCategory.APP -> appNotifications
    }
}

@Immutable
data class PackageBadgeInfo(
    val count: Int,
    val category: NotificationCategory = NotificationCategory.APP
)

@Immutable
data class MediaNowPlaying(
    val packageName: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean
)

@Immutable
data class ContactPreviewItem(
    val id: Long,
    val displayName: String,
    val photoThumbUri: String? = null,
    val lookupKey: String = ""
)

/**
 * Persisted user preferences for MetroStart.
 */
@Immutable
data class LauncherSettings(
    val mediumColumns: Int = 3, // 3 (default -> 6 base units) or 4 ("show more tiles" -> 8 base units)
    val accentColorHex: Long = 0xFF0078D7,
    val useDynamicAccentColor: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val transparentTiles: Boolean = true,
    val tileOpacity: Float = 0.78f,
    val glassModeEnabled: Boolean = false,
    val glassIntensity: Float = 0.65f,
    val showBackgroundPicture: Boolean = true,
    val wallpaperMode: WallpaperMode = WallpaperMode.SYSTEM_WALLPAPER,
    val backgroundDisplayMode: BackgroundDisplayMode = BackgroundDisplayMode.FULL_SCREEN,
    val customWallpaperUri: String? = null,
    val parallaxEnabled: Boolean = true,
    val hideLabelsOnSmallTiles: Boolean = false,
    val monochromeIcons: Boolean = true,
    val monochromeIconStyle: MonochromeIconStyle = MonochromeIconStyle.CRISP_GLYPH,
    val monochromeContrast: Float = 1.0f,
    val monochromeApplyToIconPack: Boolean = true,
    val iconPackPackage: String? = null,
    val smallTileIconScale: Float = 1.0f,
    val mediumTileIconScale: Float = 1.0f,
    val wideTileIconScale: Float = 1.0f,
    val largeTileIconScale: Float = 1.0f,
    val liveTilesEnabled: Boolean = true,
    val liveTileSpeed: LiveTileSpeed = LiveTileSpeed.NORMAL,
    val liveTileEffectMode: LiveTileEffectMode = LiveTileEffectMode.WINDOWS_MIXED,
    val overrideBatterySaverAnimations: Boolean = false,
    val showRecentlyAdded: Boolean = true,
    val showWindowsStatusBar: Boolean = false,
    val showWindowsNavBar: Boolean = false,
    val doubleTapToLock: Boolean = true,
    val swipeDownAction: SwipeDownAction = SwipeDownAction.SYSTEM_NOTIFICATIONS,
    val performanceMode: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val weatherCity: String = "Seattle",
    val weatherLat: Double = 47.6062,
    val weatherLon: Double = -122.3321,
    val weatherUseDeviceLocation: Boolean = false,
    val weatherUseFahrenheit: Boolean = false,
    val photoTileUris: List<String> = emptyList(),
    val photoTileShuffle: Boolean = false,
    val photoTileShowCaption: Boolean = true,
    val quickActionOrder: List<QuickActionType> = QuickActionType.entries,
    val disabledLiveTilePackages: Set<String> = emptySet(),
    val hiddenAppKeys: Set<String> = emptySet(),
    val clockTileStyle: ClockTileStyle = ClockTileStyle.FLIP_HYBRID,
    val windows11Mode: Boolean = false,
    val win11AcrylicBlurIntensity: Float = 0.60f
) {
    val unitColumns: Int get() = (mediumColumns.coerceIn(3, 4)) * 2

    fun iconScaleFor(size: TileSize): Float = when (size) {
        TileSize.SMALL -> smallTileIconScale
        TileSize.MEDIUM -> mediumTileIconScale
        TileSize.WIDE, TileSize.FULL_WIDE -> wideTileIconScale
        TileSize.LARGE, TileSize.FULL_LARGE -> largeTileIconScale
    }.coerceIn(0.6f, 1.4f)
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
    val customColorHex: Long? = null,
    val previewStyle: FolderPreviewStyle = FolderPreviewStyle.GRID_2X2,
    val previewUseChildColors: Boolean = false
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

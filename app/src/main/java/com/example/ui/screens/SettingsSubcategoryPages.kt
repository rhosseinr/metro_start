package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.icon.TileIconCache
import com.example.data.repository.PhotoTileRepository
import com.example.data.weather.CitySearchResult
import com.example.data.weather.WeatherSnapshot
import com.example.domain.model.BackgroundDisplayMode
import com.example.domain.model.IconPackInfo
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTileEffectMode
import com.example.domain.model.LiveTileSpeed
import com.example.domain.model.SwipeDownAction
import com.example.domain.model.ThemeMode
import com.example.domain.model.TileItem
import com.example.domain.model.TileType
import com.example.domain.model.WallpaperMode
import com.example.domain.model.WindowsAccentPalette
import com.example.ui.components.AccentColorPalettePicker
import java.util.Locale

/**
 * Renders the focused Windows 10 Mobile detail controls for a given [SettingsSubcategory].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSubcategoryContent(
    subcategory: SettingsSubcategory,
    settings: LauncherSettings,
    context: Context,
    accent: Color,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onUpdateWeatherCity: (String, Double, Double) -> Unit,
    onPickWallpaper: () -> Unit,
    onPickLivePhotos: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenPinWebsiteModal: () -> Unit,
    onExportBackup: () -> Unit,
    onOpenImportModal: () -> Unit,
    onResetLayout: () -> Unit,
    tiles: List<TileItem> = emptyList(),
    onOpenColorsSubcategory: () -> Unit = {},
    onCustomizeTile: (String) -> Unit = {},
    onResetAllTileColors: () -> Unit = {},
    onRequestContactsPermission: () -> Unit = {},
    hasContactsPermission: Boolean = false,
    contactsCount: Int = 0,
    onOpenContactsApp: () -> Unit = {},
    onToggleTileLive: (String, Boolean) -> Unit = { _, _ -> },
    isGooglePhotosInstalled: Boolean = false,
    isImportingPhotos: Boolean = false,
    onPickFromGooglePhotos: () -> Unit = {},
    onOpenGooglePhotosApp: () -> Unit = {},
    onRemoveLivePhoto: (String) -> Unit = {},
    onClearLivePhotos: () -> Unit = {},
    weatherSnapshot: WeatherSnapshot? = null,
    hasLocationPermission: Boolean = false,
    isLocationServiceEnabled: Boolean = false,
    isRefreshingWeather: Boolean = false,
    citySearchResults: List<CitySearchResult> = emptyList(),
    isSearchingCities: Boolean = false,
    onRequestLocationPermission: () -> Unit = {},
    onToggleWeatherUseLocation: (Boolean) -> Unit = {},
    onDetectWeatherLocation: () -> Unit = {},
    onRefreshWeatherNow: () -> Unit = {},
    onSearchWeatherCities: (String) -> Unit = {},
    onClearWeatherCitySearch: () -> Unit = {},
    installedIconPacks: List<IconPackInfo> = emptyList(),
    iconCache: TileIconCache? = null,
    onRefreshIconPacks: () -> Unit = {},
    onSelectIconPack: (String?) -> Unit = {},
    hiddenApps: List<com.example.domain.model.AppEntry> = emptyList(),
    onUnhideApp: (com.example.domain.model.AppEntry) -> Unit = {},
    onUnhideAllApps: () -> Unit = {},
    permissionsSnapshot: AppPermissionsSnapshot = AppPermissionsSnapshot(),
    onRefreshPermissions: () -> Unit = {},
    onRequestRuntimePermission: (AppPermissionId) -> Unit = {},
    onOpenWidgetPicker: () -> Unit = {},
    onUnpinTile: (String) -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        when (subcategory) {
            SettingsSubcategory.BACKGROUND_GLASS -> {
                MetroToggleRow(
                    title = "Show background picture on Start",
                    subtitle = "Use Android wallpaper or a custom photo on Start",
                    checked = settings.showBackgroundPicture,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(showBackgroundPicture = enabled) } }
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.personalization_background_source),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    val presetRows = listOf(
                        listOf(
                            WallpaperMode.SYSTEM_WALLPAPER to "Android Wallpaper",
                            WallpaperMode.BUILTIN_HERO to "Hero"
                        ),
                        listOf(
                            WallpaperMode.BUILTIN_AURORA to "Aurora",
                            WallpaperMode.BUILTIN_SUNSET to "Sunset",
                            WallpaperMode.NONE to "None"
                        )
                    )
                    presetRows.forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            rowItems.forEach { (mode, label) ->
                                val selected = settings.wallpaperMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .background(if (selected) accent else MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                                        .border(
                                            1.dp,
                                            if (selected) accent else MaterialTheme.colorScheme.outline,
                                            RectangleShape
                                        )
                                        .clickable {
                                            onUpdateSettings {
                                                it.copy(
                                                    wallpaperMode = mode,
                                                    showBackgroundPicture = mode != WallpaperMode.NONE
                                                )
                                            }
                                        }
                                        .padding(vertical = 12.dp, horizontal = 6.dp)
                                        .testTag("setting_wallpaper_${mode.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                    MetroFlatButton(
                        label = "Browse custom photo",
                        accent = accent,
                        onClick = onPickWallpaper,
                        testTag = "setting_pick_wallpaper"
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = stringResource(R.string.personalization_display_mode),
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = settings.backgroundDisplayMode.description,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    BackgroundDisplayMode.entries.forEach { mode ->
                        val selected = settings.backgroundDisplayMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .background(if (selected) accent else MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                                .border(
                                    1.dp,
                                    if (selected) accent else MaterialTheme.colorScheme.outline,
                                    RectangleShape
                                )
                                .clickable {
                                    onUpdateSettings { current ->
                                        val nextWallpaper = if (current.wallpaperMode == WallpaperMode.NONE) {
                                            WallpaperMode.SYSTEM_WALLPAPER
                                        } else {
                                            current.wallpaperMode
                                        }
                                        val nextOpacity = if (mode == BackgroundDisplayMode.TILES_ONLY && current.tileOpacity > 0.84f) {
                                            0.68f
                                        } else {
                                            current.tileOpacity
                                        }
                                        current.copy(
                                            backgroundDisplayMode = mode,
                                            wallpaperMode = nextWallpaper,
                                            showBackgroundPicture = true,
                                            transparentTiles = if (mode == BackgroundDisplayMode.TILES_ONLY) true else current.transparentTiles,
                                            tileOpacity = nextOpacity
                                        )
                                    }
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp)
                                .testTag("setting_bg_display_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    MetroToggleRow(
                        title = stringResource(R.string.glass_mode_title),
                        subtitle = stringResource(R.string.glass_mode_subtitle),
                    checked = settings.glassModeEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { current ->
                            val nextWallpaper = if (enabled && current.wallpaperMode == WallpaperMode.NONE) {
                                WallpaperMode.BUILTIN_HERO
                            } else {
                                current.wallpaperMode
                            }
                            current.copy(
                                glassModeEnabled = enabled,
                                showBackgroundPicture = if (enabled) true else current.showBackgroundPicture,
                                wallpaperMode = nextWallpaper,
                                transparentTiles = if (enabled) true else current.transparentTiles,
                                tileOpacity = if (enabled && current.tileOpacity > 0.85f) 0.70f else current.tileOpacity
                            )
                        }
                    },
                    testTag = "setting_glass_mode"
                )

                if (settings.glassModeEnabled) {
                    Column {
                        Text(
                            text = stringResource(R.string.glass_mode_intensity, (settings.glassIntensity * 100).toInt()),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                        Slider(
                            value = settings.glassIntensity,
                            onValueChange = { v -> onUpdateSettings { it.copy(glassIntensity = v) } },
                            valueRange = 0.2f..1.0f,
                            modifier = Modifier.testTag("setting_glass_intensity")
                        )
                    }
                }
                }

                MetroToggleRow(
                    title = "Parallax background scroll",
                    subtitle = "Background picture glides slower than tiles",
                    checked = settings.parallaxEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(parallaxEnabled = enabled) } }
                )
            }

            SettingsSubcategory.START_LAYOUT -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    MetroToggleRow(
                        title = "Show more tiles",
                        subtitle = if (settings.mediumColumns == 4) "4 medium columns (8 grid units)" else "3 medium columns (default, 6 grid units)",
                        checked = settings.mediumColumns == 4,
                        onCheckedChange = { more -> onUpdateSettings { it.copy(mediumColumns = if (more) 4 else 3) } },
                        testTag = "setting_show_more_tiles"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        MetroToggleRow(
                            title = "Transparent tiles",
                            subtitle = "Show more wallpaper through Start tiles",
                            checked = settings.transparentTiles,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(transparentTiles = enabled) } }
                        )

                        if (settings.transparentTiles) {
                            Column {
                                Text(
                                    text = "Tile transparency · ${(settings.tileOpacity * 100).toInt()}% opacity",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp
                                )
                                Slider(
                                    value = settings.tileOpacity,
                                    onValueChange = { v -> onUpdateSettings { it.copy(tileOpacity = v) } },
                                    valueRange = 0.2f..1.0f,
                                    modifier = Modifier.testTag("setting_tile_opacity")
                                )
                            }
                        }
                    }

                    MetroToggleRow(
                        title = "Hide labels on Small (1×1) tiles",
                        subtitle = "Cleaner icon-only appearance on small tiles",
                        checked = settings.hideLabelsOnSmallTiles,
                        onCheckedChange = { hide -> onUpdateSettings { it.copy(hideLabelsOnSmallTiles = hide) } },
                        testTag = "setting_hide_small_labels"
                    )
                }
            }

            SettingsSubcategory.ICON_PACKS -> {
                IconPacksAndMonochromeSection(
                    settings = settings,
                    accent = accent,
                    installedIconPacks = installedIconPacks,
                    iconCache = iconCache,
                    onRefreshIconPacks = onRefreshIconPacks,
                    onSelectIconPack = onSelectIconPack,
                    onUpdateSettings = onUpdateSettings
                )
            }

            SettingsSubcategory.ICON_SIZES -> {
                IconSizesSection(
                    settings = settings,
                    accent = accent,
                    onUpdateSettings = onUpdateSettings
                )
            }

            SettingsSubcategory.COLORS_THEME -> {
                ColorsThemeSettingsSection(
                    settings = settings,
                    accent = accent,
                    tiles = tiles,
                    onUpdateSettings = onUpdateSettings,
                    onCustomizeTile = onCustomizeTile,
                    onResetAllTileColors = onResetAllTileColors
                )
            }

            SettingsSubcategory.DISPLAY_BARS -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    MetroToggleRow(
                        title = "Windows-style status bar",
                        subtitle = "Replaces Android's status bar with a Windows 10 Mobile top bar (signal, Wi-Fi, battery & clock)",
                        checked = settings.showWindowsStatusBar,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showWindowsStatusBar = v) } }
                    )
                    MetroToggleRow(
                        title = "On-screen Windows navigation bar",
                        subtitle = "Show Back · Start · Search bar at bottom of screen (default off)",
                        checked = settings.showWindowsNavBar,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showWindowsNavBar = v) } }
                    )
                }
            }

            SettingsSubcategory.NOTIFICATIONS_ACTION_CENTER -> {
                val notifGranted = permissionsSnapshot.isGranted(AppPermissionId.NOTIFICATION_LISTENER)
                PermissionStatusBanner(
                    title = "Notification access",
                    granted = notifGranted,
                    grantedMessage = "Action Center notifications, corner badge counts, and live tile flips are active.",
                    missingMessage = "Grant Notification Access in Android settings to enable Action Center and badges."
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Action Center & Live Badges",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Pull down from the top edge of the Start screen to open the Windows 10 Mobile Action Center. Granting Notification Access enables grouped notifications, swipe-to-dismiss, Clear All, notification-driven Live Tile flips, and corner badge counts.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    MetroFlatButton(
                        label = if (notifGranted) "Manage Notification Access" else "Open Notification Access settings",
                        accent = accent,
                        onClick = { openSystemIntent(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    )
                }
            }

            SettingsSubcategory.BATTERY_PERFORMANCE -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    MetroToggleRow(
                        title = "Performance mode",
                        subtitle = "Disables transparency, parallax scrolling, 3D press tilt, and Live Tile flips for maximum speed on low-end devices",
                        checked = settings.performanceMode,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(performanceMode = v) } },
                        testTag = "setting_performance_mode"
                    )
                    MetroToggleRow(
                        title = "Animate during Battery Saver",
                        subtitle = "Keep Live Tile animations running even when Android Battery Saver is active",
                        checked = settings.overrideBatterySaverAnimations,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(overrideBatterySaverAnimations = v) } }
                    )
                }
            }

            SettingsSubcategory.ABOUT -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("MetroStart", color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text("Windows 10 Mobile · Creators Update Edition (15254)", color = accent, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Version: 1.0.0", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text("Engine: Pure Kotlin + Jetpack Compose + Room + DataStore + Hilt", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("PUBLIC LIVE TILE API", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Broadcast Action:\ncom.metrostart.action.UPDATE_LIVE_TILE\n\nContentProvider URI:\ncontent://${context.packageName}.livetile/tile",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }

                    MetroFlatButton(
                        label = stringResource(R.string.open_android_system_settings),
                        accent = accent,
                        onClick = { openSystemIntent(context, Intent(Settings.ACTION_SETTINGS)) },
                        testTag = "setting_open_android_system_settings"
                    )
                }
            }

            SettingsSubcategory.LIVE_TILE_BEHAVIOR -> {
                MetroToggleRow(
                    title = "Enable Live Tiles",
                    subtitle = "Staggered 3D flips, breathing live pulses, clock, calendar, weather, photos, and notification updates",
                    checked = settings.liveTilesEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(liveTilesEnabled = enabled) } }
                )


                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Live Tile animation effect",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = settings.liveTileEffectMode.description,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        LiveTileEffectMode.entries.chunked(2).forEach { rowModes ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                rowModes.forEach { mode ->
                                    val selected = settings.liveTileEffectMode == mode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .background(
                                                if (selected) accent else MaterialTheme.colorScheme.surfaceVariant,
                                                RectangleShape
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (selected) accent else MaterialTheme.colorScheme.outline,
                                                shape = RectangleShape
                                            )
                                            .clickable { onUpdateSettings { it.copy(liveTileEffectMode = mode) } }
                                            .padding(vertical = 12.dp, horizontal = 8.dp)
                                            .testTag("setting_live_effect_${mode.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode.label,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Animation speed",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        LiveTileSpeed.entries.forEach { spd ->
                            val selected = settings.liveTileSpeed == spd
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .background(if (selected) accent else MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                                    .clickable { onUpdateSettings { it.copy(liveTileSpeed = spd) } }
                                    .padding(vertical = 12.dp)
                                    .testTag("setting_live_speed_${spd.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = spd.label,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                val liveToggleableTiles = buildList {
                    tiles.forEach { item ->
                        if (item.isFolder) {
                            item.folderChildren.forEach { child ->
                                if (child.tileType != TileType.WIDGET) {
                                    add(child to item.label)
                                }
                            }
                        } else if (item.tileType != TileType.WIDGET) {
                            add(item to null)
                        }
                    }
                }

                if (liveToggleableTiles.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = stringResource(R.string.live_tile_per_tile_title),
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.live_tile_per_tile_desc),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                        liveToggleableTiles.forEach { (tile, folderName) ->
                            val swatchColor = Color(tile.customColorHex ?: settings.accentColorHex)
                            val statusText = if (tile.liveTileEnabled) {
                                stringResource(R.string.live_tile_status_on)
                            } else {
                                stringResource(R.string.live_tile_status_off)
                            }
                            val subtitleText = if (folderName != null) {
                                "${stringResource(R.string.live_tile_in_folder_label, folderName)} · $statusText"
                            } else {
                                statusText
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RectangleShape)
                                    .clickable { onToggleTileLive(tile.id, !tile.liveTileEnabled) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("setting_tile_live_row_${tile.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .background(swatchColor, RectangleShape)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = tile.label,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = subtitleText,
                                        color = if (tile.liveTileEnabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = tile.liveTileEnabled,
                                    onCheckedChange = { enabled -> onToggleTileLive(tile.id, enabled) },
                                    modifier = Modifier.testTag("setting_tile_live_toggle_${tile.id}")
                                )
                            }
                        }
                    }
                    }
                }
            }

            SettingsSubcategory.CLOCK_TILE -> {
                val nowMillis = remember { System.currentTimeMillis() }
                val previewPayload = remember(nowMillis) {
                    val fmt = java.text.SimpleDateFormat("HH:mm", Locale.getDefault())
                    val dateFmt = java.text.SimpleDateFormat("MMM d", Locale.getDefault())
                    com.example.domain.model.LiveTilePayload(
                        key = "builtin.clock",
                        title = fmt.format(java.util.Date(nowMillis)),
                        body = dateFmt.format(java.util.Date(nowMillis)),
                        subtitle = dateFmt.format(java.util.Date(nowMillis)),
                        source = com.example.domain.model.LiveTileSource.CLOCK,
                        timestampMillis = nowMillis
                    )
                }
                val mediumPreviewTile = remember {
                    TileItem(
                        id = "preview_clock_m",
                        packageName = "builtin.clock",
                        className = "",
                        label = "Clock",
                        size = com.example.domain.model.TileSize.MEDIUM,
                        row = 0,
                        col = 0,
                        tileType = TileType.CLOCK
                    )
                }
                val widePreviewTile = remember {
                    mediumPreviewTile.copy(
                        id = "preview_clock_w",
                        size = com.example.domain.model.TileSize.WIDE
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.clock_tile_preview_label),
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                            .padding(8.dp)
                            .testTag("clock_tile_preview_strip"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(accent, RectangleShape)
                        ) {
                            if (settings.clockTileStyle == com.example.domain.model.ClockTileStyle.ANALOG) {
                                com.example.ui.components.ClockAnalogBackFace(
                                    tile = mediumPreviewTile,
                                    payload = previewPayload,
                                    settings = settings
                                )
                            } else {
                                com.example.ui.components.ClockLiveTileContent(
                                    tile = mediumPreviewTile,
                                    payload = previewPayload,
                                    settings = settings
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.85f)
                                .fillMaxSize()
                                .background(accent, RectangleShape)
                        ) {
                            if (settings.clockTileStyle == com.example.domain.model.ClockTileStyle.ANALOG) {
                                com.example.ui.components.ClockAnalogBackFace(
                                    tile = widePreviewTile,
                                    payload = previewPayload,
                                    settings = settings
                                )
                            } else {
                                com.example.ui.components.ClockLiveTileContent(
                                    tile = widePreviewTile,
                                    payload = previewPayload,
                                    settings = settings
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = stringResource(R.string.clock_tile_style_title),
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.clock_tile_style_subtitle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        com.example.domain.model.ClockTileStyle.entries.forEach { style ->
                            val selected = settings.clockTileStyle == style
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .background(
                                        if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                        RectangleShape
                                    )
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) accent else MaterialTheme.colorScheme.outline,
                                        shape = RectangleShape
                                    )
                                    .clickable {
                                        onUpdateSettings { it.copy(clockTileStyle = style) }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("setting_clock_style_${style.name.lowercase()}"),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = style.displayName,
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                                Text(
                                    text = style.description,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }

            SettingsSubcategory.WEATHER_TILE -> {
                WeatherTileSettingsSection(
                    settings = settings,
                    context = context,
                    accent = accent,
                    weatherSnapshot = weatherSnapshot,
                    hasLocationPermission = hasLocationPermission,
                    isLocationServiceEnabled = isLocationServiceEnabled,
                    isRefreshingWeather = isRefreshingWeather,
                    citySearchResults = citySearchResults,
                    isSearchingCities = isSearchingCities,
                    onUpdateSettings = onUpdateSettings,
                    onUpdateWeatherCity = onUpdateWeatherCity,
                    onToggleUseDeviceLocation = { enabled ->
                        if (enabled && !hasLocationPermission) {
                            onRequestLocationPermission()
                        } else {
                            onToggleWeatherUseLocation(enabled)
                        }
                    },
                    onDetectLocationNow = {
                        if (!hasLocationPermission) {
                            onRequestLocationPermission()
                        } else {
                            onDetectWeatherLocation()
                        }
                    },
                    onRefreshWeatherNow = onRefreshWeatherNow,
                    onSearchCities = onSearchWeatherCities,
                    onClearCitySearch = onClearWeatherCitySearch
                )
            }

            SettingsSubcategory.PHOTOS_TILE -> {
                PhotosTileSettingsSection(
                    settings = settings,
                    context = context,
                    accent = accent,
                    isGooglePhotosInstalled = isGooglePhotosInstalled,
                    isImportingPhotos = isImportingPhotos,
                    onPickFromGooglePhotos = onPickFromGooglePhotos,
                    onPickLivePhotos = onPickLivePhotos,
                    onOpenGooglePhotosApp = onOpenGooglePhotosApp,
                    onUpdateSettings = onUpdateSettings,
                    onRemoveLivePhoto = onRemoveLivePhoto,
                    onClearLivePhotos = onClearLivePhotos
                )
            }

            SettingsSubcategory.PEOPLE_TILE -> {
                PermissionStatusBanner(
                    title = "Contacts access",
                    granted = hasContactsPermission,
                    grantedMessage = if (contactsCount > 0) {
                        stringResource(R.string.people_tile_granted_count, contactsCount)
                    } else {
                        stringResource(R.string.people_tile_granted_empty)
                    },
                    missingMessage = stringResource(R.string.people_tile_permission_hint)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.people_tile_title),
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.people_tile_description),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                    if (!hasContactsPermission) {
                        MetroFlatButton(
                            label = stringResource(R.string.people_tile_grant_button),
                            accent = accent,
                            onClick = onRequestContactsPermission,
                            testTag = "setting_grant_contacts_permission"
                        )
                    }
                    MetroFlatButton(
                        label = stringResource(R.string.people_tile_open_contacts_button),
                        accent = accent,
                        onClick = onOpenContactsApp,
                        testTag = "setting_open_contacts_app"
                    )
                }
            }

            SettingsSubcategory.APPS_LIST_OPTIONS -> {
                MetroToggleRow(
                    title = "Show 'Recently added' apps",
                    subtitle = "Highlight apps installed within the past 7 days at the top of the All apps list",
                    checked = settings.showRecentlyAdded,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showRecentlyAdded = v) } }
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (hiddenApps.isEmpty()) {
                                stringResource(R.string.hidden_apps_title)
                            } else {
                                "${stringResource(R.string.hidden_apps_title)} (${hiddenApps.size})"
                            },
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.hidden_apps_subtitle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }

                if (hiddenApps.isEmpty()) {
                    Text(
                        text = stringResource(R.string.hidden_apps_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        hiddenApps.forEach { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RectangleShape)
                                    .clickable { onUnhideApp(app) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("settings_hidden_app_${app.packageName}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = app.label,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = stringResource(R.string.unhide_app),
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.unhide_app),
                                    color = accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    MetroFlatButton(
                        label = stringResource(R.string.unhide_all_apps),
                        accent = accent,
                        onClick = onUnhideAllApps,
                        testTag = "setting_unhide_all_apps"
                    )
                }
                }
            }

            SettingsSubcategory.PIN_SHORTCUTS -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.widget_settings_section_title),
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.widget_settings_section_desc),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                    MetroFlatButton(
                        label = stringResource(R.string.widget_settings_add_button),
                        accent = accent,
                        onClick = onOpenWidgetPicker,
                        testTag = "setting_add_widget"
                    )
                }

                val pinnedWidgets = remember(tiles) {
                    tiles.filter { it.tileType == TileType.WIDGET }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.widget_settings_pinned_title, pinnedWidgets.size),
                        color = accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                if (pinnedWidgets.isEmpty()) {
                    Text(
                        text = stringResource(R.string.widget_settings_no_pinned),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        pinnedWidgets.forEach { widgetTile ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RectangleShape)
                                    .clickable { onCustomizeTile(widgetTile.id) }
                                    .padding(start = 12.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = widgetTile.label,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = widgetTile.size.displayName,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable { onUnpinTile(widgetTile.id) }
                                        .padding(horizontal = 12.dp)
                                        .testTag("settings_unpin_widget_${widgetTile.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Unpin",
                                        color = Color(0xFFE81123),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Website tiles",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Pin any website URL as a live Start screen tile that opens directly in your default browser.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                    MetroFlatButton(
                        label = "Pin website shortcut to Start",
                        accent = accent,
                        onClick = onOpenPinWebsiteModal,
                        testTag = "setting_pin_website"
                    )
                }
            }

            SettingsSubcategory.GESTURES_LOCK -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Swipe down from top",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = settings.swipeDownAction.description,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        SwipeDownAction.entries.forEach { action ->
                            val selected = settings.swipeDownAction == action
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .background(if (selected) accent else MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                                    .border(
                                        1.dp,
                                        if (selected) accent else MaterialTheme.colorScheme.outline,
                                        RectangleShape
                                    )
                                    .clickable { onUpdateSettings { it.copy(swipeDownAction = action) } }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("setting_swipe_down_${action.name.lowercase()}"),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = action.label,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                val accessibilityGranted = permissionsSnapshot.isGranted(AppPermissionId.ACCESSIBILITY)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PermissionStatusBanner(
                        title = "Accessibility service",
                        granted = accessibilityGranted,
                        grantedMessage = "Double-tap to lock screen is ready to use.",
                        missingMessage = "Enable MetroStart in Accessibility settings for double-tap lock."
                    )

                    MetroToggleRow(
                        title = "Double-tap empty Start space to lock",
                        subtitle = "Uses Android 9+ Accessibility GLOBAL_ACTION_LOCK_SCREEN so fingerprint & face unlock remain enabled",
                        checked = settings.doubleTapToLock,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(doubleTapToLock = v) } }
                    )
                    MetroFlatButton(
                        label = if (accessibilityGranted) "Manage Accessibility service" else "Open Accessibility settings",
                        accent = accent,
                        onClick = { openSystemIntent(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    )
                }
            }

            SettingsSubcategory.DEFAULT_HOME -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PermissionStatusBanner(
                        title = "Default Home Launcher",
                        granted = permissionsSnapshot.isDefaultHome,
                        grantedMessage = "MetroStart is currently set as your default Home app.",
                        missingMessage = "MetroStart is not set as your default Home app yet."
                    )
                    Text(
                        text = "Select MetroStart as your default Home app so the Home button and swipe-up gesture always return to your Start screen.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    MetroFlatButton(
                        label = if (permissionsSnapshot.isDefaultHome) "Change default Home app" else "Choose default Home app",
                        accent = accent,
                        onClick = { openSystemIntent(context, Intent(Settings.ACTION_HOME_SETTINGS)) }
                    )
                }
            }

            SettingsSubcategory.PERMISSIONS_HUB -> {
                PermissionsSettingsSection(
                    snapshot = permissionsSnapshot,
                    context = context,
                    accent = accent,
                    onRefresh = onRefreshPermissions,
                    onRequestRuntimePermission = onRequestRuntimePermission,
                    onOpenIntent = { intent -> openSystemIntent(context, intent) }
                )
            }

            SettingsSubcategory.BACKUP_RESTORE -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Backup & Restore Start layout",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Export your pinned tiles, folders, sizes, column count, and accent color as portable JSON.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.weight(1f)) {
                            MetroFlatButton(
                                label = "Export JSON",
                                accent = accent,
                                onClick = onExportBackup,
                                testTag = "setting_export_json"
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            MetroFlatButton(
                                label = "Import JSON",
                                accent = accent,
                                onClick = onOpenImportModal,
                                testTag = "setting_import_json"
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Reset Start screen",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val dangerRed = Color(0xFFD13438)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(dangerRed.copy(alpha = 0.14f), RectangleShape)
                            .border(1.dp, dangerRed, RectangleShape)
                            .clickable(onClick = onResetLayout)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("setting_reset_layout"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Reset Start layout to Windows 10 Mobile defaults",
                            color = dangerRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MetroToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String = ""
) {
    val isWin11 = com.example.ui.theme.LocalIsWindows11.current
    val switchShape = if (isWin11) androidx.compose.foundation.shape.RoundedCornerShape(50) else RectangleShape
    val accent = MaterialTheme.colorScheme.primary
    val thumbOffset by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (checked) 24.dp else 4.dp,
        animationSpec = androidx.compose.animation.core.spring(stiffness = 650f),
        label = "win10ToggleThumb"
    )
    val trackColor = if (checked) accent else Color.Transparent
    val borderColor = if (checked) accent else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
    val thumbColor = if (checked) contrastOnColor(accent) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Normal
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .heightIn(min = 32.dp)
                .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it }
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(22.dp)
                    .background(trackColor, switchShape)
                    .border(if (isWin11) 1.5.dp else 2.dp, borderColor, switchShape),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = thumbOffset)
                        .width(12.dp)
                        .height(12.dp)
                        .background(thumbColor, switchShape)
                )
            }
            Text(
                text = if (checked) "On" else "Off",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Normal
            )
        }
    }
}

@Composable
internal fun MetroFlatButton(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String = ""
) {
    val isWin11 = com.example.ui.theme.LocalIsWindows11.current
    val buttonShape = com.example.ui.components.MetroWin11Style.controlShape(isWin11)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, buttonShape)
            .border(if (isWin11) 1.dp else 1.5.dp, MaterialTheme.colorScheme.outline, buttonShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it },
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

private fun openSystemIntent(context: Context, intent: Intent) {
    runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun ColorsThemeSettingsSection(
    settings: LauncherSettings,
    accent: Color,
    tiles: List<TileItem>,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onCustomizeTile: (String) -> Unit,
    onResetAllTileColors: () -> Unit
) {
    val isWin11 = settings.windows11Mode
    val controlShape = com.example.ui.components.MetroWin11Style.controlShape(isWin11)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.win11_mode_section_title),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val styleOptions = listOf(
                    false to Triple(
                        stringResource(R.string.win11_mode_option_win10),
                        stringResource(R.string.win11_mode_desc_win10),
                        "setting_style_win10"
                    ),
                    true to Triple(
                        stringResource(R.string.win11_mode_option_win11),
                        stringResource(R.string.win11_mode_desc_win11),
                        "setting_style_win11"
                    )
                )
                styleOptions.forEach { (optionWin11, meta) ->
                    val (label, desc, tag) = meta
                    val selected = settings.windows11Mode == optionWin11
                    val optionShape = androidx.compose.foundation.shape.RoundedCornerShape(
                        if (optionWin11) 10.dp else 0.dp
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 64.dp)
                            .background(
                                if (selected) accent else MaterialTheme.colorScheme.surfaceContainer,
                                optionShape
                            )
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) accent else MaterialTheme.colorScheme.outline,
                                shape = optionShape
                            )
                            .clickable {
                                onUpdateSettings { it.copy(windows11Mode = optionWin11) }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag(tag),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) contrastOnColor(accent) else MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                        Text(
                            text = desc,
                            color = if (selected) {
                                contrastOnColor(accent).copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (settings.windows11Mode) {
            val acrylicPercent = (settings.win11AcrylicBlurIntensity * 100).toInt()
            val previewShape = com.example.ui.components.MetroWin11Style.cardShape(true)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(
                            brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.72f),
                                    Color(0xFF6B3FA0).copy(alpha = 0.65f),
                                    Color(0xFF00A8B5).copy(alpha = 0.72f)
                                )
                            ),
                            shape = previewShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .background(
                                brush = com.example.ui.components.MetroWin11Style.acrylicPanelBrush(
                                    baseColor = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
                                        Color(0xFFF3F5F8)
                                    } else {
                                        Color(0xFF141821)
                                    },
                                    intensity = settings.win11AcrylicBlurIntensity
                                ),
                                shape = com.example.ui.components.MetroWin11Style.controlShape(true)
                            )
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.16f + 0.18f * settings.win11AcrylicBlurIntensity),
                                com.example.ui.components.MetroWin11Style.controlShape(true)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.win11_acrylic_blur_preview_label),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.win11_acrylic_blur_label, acrylicPercent),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = stringResource(R.string.win11_acrylic_blur_subtitle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    Slider(
                        value = settings.win11AcrylicBlurIntensity,
                        onValueChange = { v ->
                            onUpdateSettings { it.copy(win11AcrylicBlurIntensity = v.coerceIn(0f, 1f)) }
                        },
                        valueRange = 0.0f..1.0f,
                        modifier = Modifier.testTag("setting_win11_acrylic_blur_slider")
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Choose your mode",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEach { mode ->
                    val selected = settings.themeMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .background(
                                if (selected) accent else MaterialTheme.colorScheme.surfaceVariant,
                                controlShape
                            )
                            .then(
                                if (isWin11 && !selected) {
                                    Modifier.border(1.dp, MaterialTheme.colorScheme.outline, controlShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onUpdateSettings { it.copy(themeMode = mode) } }
                            .padding(vertical = 12.dp)
                            .testTag("setting_theme_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.accent_color_section_title),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )

            val dynamicSupported = com.example.ui.theme.isDynamicAccentSupported()
            val materialYouSupported = com.example.ui.theme.isMaterialYouSupported()
            val useDarkForDynamic = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.AUTO -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            val previewDynamicHex = com.example.ui.theme.rememberAndroidDynamicAccentHex(
                useDark = useDarkForDynamic,
                fallbackHex = settings.accentColorHex
            )
            val dynamicHexFormatted = String.format(Locale.US, "#%06X", previewDynamicHex and 0x00FFFFFFL)
            val dynamicSubtitle = when {
                !dynamicSupported -> stringResource(R.string.accent_color_dynamic_unsupported)
                settings.useDynamicAccentColor && materialYouSupported ->
                    stringResource(R.string.accent_color_dynamic_active_material_you, dynamicHexFormatted)
                settings.useDynamicAccentColor ->
                    stringResource(R.string.accent_color_dynamic_active_wallpaper, dynamicHexFormatted)
                materialYouSupported -> stringResource(R.string.accent_color_dynamic_desc_material_you)
                else -> stringResource(R.string.accent_color_dynamic_desc_wallpaper)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .background(
                        if (settings.useDynamicAccentColor && dynamicSupported) {
                            accent.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        RectangleShape
                    )
                    .border(
                        1.dp,
                        if (settings.useDynamicAccentColor && dynamicSupported) {
                            accent
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        RectangleShape
                    )
                    .clickable(enabled = dynamicSupported) {
                        onUpdateSettings { it.copy(useDynamicAccentColor = !it.useDynamicAccentColor) }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("setting_dynamic_accent_color"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(Color(previewDynamicHex), RectangleShape)
                        .border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f), RectangleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.accent_color_dynamic_title),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = dynamicSubtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
                Switch(
                    checked = settings.useDynamicAccentColor && dynamicSupported,
                    enabled = dynamicSupported,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(useDynamicAccentColor = enabled) }
                    },
                    modifier = Modifier.testTag("setting_dynamic_accent_switch")
                )
            }

            AccentColorPalettePicker(
                selectedColorHex = if (settings.useDynamicAccentColor) null else settings.accentColorHex,
                onSelectColor = { hex ->
                    onUpdateSettings {
                        it.copy(
                            accentColorHex = hex,
                            useDynamicAccentColor = false
                        )
                    }
                },
                showLivePreview = false,
                showGroupFilters = true,
                showCustomColorPicker = true,
                compactColumns = 6,
                allowSystemAccentReset = false,
                systemAccentHex = settings.accentColorHex,
                systemLabelOverride = if (settings.useDynamicAccentColor) {
                    stringResource(R.string.accent_color_following_dynamic)
                } else {
                    null
                }
            )
        }

        val allTilesFlat = tiles + tiles.flatMap { it.folderChildren }
        val customColorCount = allTilesFlat.count { it.customColorHex != null }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = stringResource(R.string.accent_color_tile_colors_title),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.accent_color_tile_colors_desc),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            val resetLabel = if (customColorCount > 0) {
                "${stringResource(R.string.accent_color_reset_all_tiles)} ($customColorCount)"
            } else {
                stringResource(R.string.accent_color_reset_all_tiles)
            }
            MetroFlatButton(
                label = resetLabel,
                accent = accent,
                onClick = onResetAllTileColors,
                testTag = "setting_reset_all_tile_colors"
            )

            if (tiles.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tiles.forEach { tile ->
                        val swatchHex = tile.customColorHex ?: settings.accentColorHex
                        val swatchColor = Color(swatchHex)
                        val customHexText = tile.customColorHex?.let { hex ->
                            val named = WindowsAccentPalette.findByHex(hex)?.name
                            val formattedHex = String.format(Locale.US, "#%06X", hex and 0xFFFFFFL)
                            if (named != null) "Custom · $named ($formattedHex)" else "Custom · $formattedHex"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RectangleShape)
                                .clickable { onCustomizeTile(tile.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("setting_tile_color_${tile.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(swatchColor, RectangleShape)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tile.label,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = customHexText ?: stringResource(R.string.accent_color_using_accent),
                                    color = if (customHexText != null) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotosTileSettingsSection(
    settings: LauncherSettings,
    context: Context,
    accent: Color,
    isGooglePhotosInstalled: Boolean,
    isImportingPhotos: Boolean,
    onPickFromGooglePhotos: () -> Unit,
    onPickLivePhotos: () -> Unit,
    onOpenGooglePhotosApp: () -> Unit,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onRemoveLivePhoto: (String) -> Unit,
    onClearLivePhotos: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.photos_tile_title),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.photos_tile_description),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                    .border(
                        width = 1.dp,
                        color = if (isGooglePhotosInstalled) accent else MaterialTheme.colorScheme.outline,
                        shape = RectangleShape
                    )
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    tint = if (isGooglePhotosInstalled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(
                        if (isGooglePhotosInstalled) {
                            R.string.photos_tile_google_installed
                        } else {
                            R.string.photos_tile_google_not_installed
                        }
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.weight(1f)
                )
            }

            if (isImportingPhotos) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                        .border(1.dp, accent, RectangleShape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.photos_tile_importing),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp
                    )
                }
            }

            if (isGooglePhotosInstalled) {
                MetroFlatButton(
                    label = stringResource(R.string.photos_tile_add_google_button),
                    accent = accent,
                    onClick = onPickFromGooglePhotos,
                    testTag = "setting_pick_google_photos"
                )
            }
            MetroFlatButton(
                label = stringResource(R.string.photos_tile_add_picker_button),
                accent = accent,
                onClick = onPickLivePhotos,
                testTag = "setting_pick_live_photos"
            )
            if (isGooglePhotosInstalled) {
                MetroFlatButton(
                    label = stringResource(R.string.photos_tile_open_google_button),
                    accent = accent,
                    onClick = onOpenGooglePhotosApp,
                    testTag = "setting_open_google_photos_app"
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            MetroToggleRow(
                title = stringResource(R.string.photos_tile_shuffle_title),
                subtitle = stringResource(R.string.photos_tile_shuffle_subtitle),
                checked = settings.photoTileShuffle,
                onCheckedChange = { shuffle ->
                    onUpdateSettings { it.copy(photoTileShuffle = shuffle) }
                },
                testTag = "setting_photos_shuffle"
            )

            MetroToggleRow(
                title = stringResource(R.string.photos_tile_caption_title),
                subtitle = stringResource(R.string.photos_tile_caption_subtitle),
                checked = settings.photoTileShowCaption,
                onCheckedChange = { showCaption ->
                    onUpdateSettings { it.copy(photoTileShowCaption = showCaption) }
                },
                testTag = "setting_photos_caption"
            )
        }

        if (settings.photoTileUris.isEmpty()) {
            Text(
                text = stringResource(R.string.photos_tile_empty_state),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(
                        R.string.photos_tile_selected_count,
                        settings.photoTileUris.size,
                        PhotoTileRepository.MAX_STORED_PHOTOS
                    ),
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )

                val rows = remember(settings.photoTileUris) {
                    settings.photoTileUris.chunked(3)
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rows.forEachIndexed { rowIdx, rowUris ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowUris.forEachIndexed { colIdx, uri ->
                                val absoluteIndex = rowIdx * 3 + colIdx
                                val request = remember(context, uri) {
                                    ImageRequest.Builder(context)
                                        .data(uri)
                                        .crossfade(true)
                                        .error(R.drawable.img_wallpaper_hero)
                                        .fallback(R.drawable.img_wallpaper_hero)
                                        .build()
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                                        .clipToBounds()
                                ) {
                                    AsyncImage(
                                        model = request,
                                        contentDescription = stringResource(
                                            R.string.photos_tile_preview_cd,
                                            absoluteIndex + 1
                                        ),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(48.dp)
                                            .clickable { onRemoveLivePhoto(uri) }
                                            .testTag("remove_photo_$absoluteIndex"),
                                        contentAlignment = Alignment.TopEnd
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(4.dp)
                                                .size(24.dp)
                                                .background(Color.Black.copy(alpha = 0.72f), RectangleShape)
                                                .border(1.dp, Color.White.copy(alpha = 0.8f), RectangleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = stringResource(R.string.photos_tile_remove_photo_cd),
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            repeat(3 - rowUris.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                MetroFlatButton(
                    label = stringResource(R.string.photos_tile_clear_button),
                    accent = accent,
                    onClick = onClearLivePhotos,
                    testTag = "setting_clear_live_photos"
                )
            }
        }
    }
}

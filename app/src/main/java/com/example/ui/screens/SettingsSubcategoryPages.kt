package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTileEffectMode
import com.example.domain.model.LiveTileSpeed
import com.example.domain.model.ThemeMode
import com.example.domain.model.WallpaperMode
import com.example.ui.components.AccentColorPalettePicker

private data class WeatherCityPreset(val name: String, val lat: Double, val lon: Double)

private val weatherCityPresets = listOf(
    WeatherCityPreset("Seattle", 47.6062, -122.3321),
    WeatherCityPreset("New York", 40.7128, -74.0060),
    WeatherCityPreset("London", 51.5074, -0.1278),
    WeatherCityPreset("Berlin", 52.5200, 13.4050),
    WeatherCityPreset("Tehran", 35.6892, 51.3890),
    WeatherCityPreset("Tokyo", 35.6762, 139.6503)
)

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
    onResetLayout: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        when (subcategory) {
            SettingsSubcategory.START_LAYOUT -> {
                MetroToggleRow(
                    title = "Show more tiles",
                    subtitle = if (settings.mediumColumns == 4) "4 medium columns (8 grid units)" else "3 medium columns (default, 6 grid units)",
                    checked = settings.mediumColumns == 4,
                    onCheckedChange = { more -> onUpdateSettings { it.copy(mediumColumns = if (more) 4 else 3) } },
                    testTag = "setting_show_more_tiles"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                MetroToggleRow(
                    title = "Show background picture on Start",
                    subtitle = "Display wallpaper behind translucent Start tiles",
                    checked = settings.showBackgroundPicture,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(showBackgroundPicture = enabled) } }
                )

                Text(
                    text = "Background preset",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        WallpaperMode.BUILTIN_HERO to "Hero",
                        WallpaperMode.BUILTIN_AURORA to "Aurora",
                        WallpaperMode.BUILTIN_SUNSET to "Sunset",
                        WallpaperMode.NONE to "None"
                    ).forEach { (mode, label) ->
                        val selected = settings.wallpaperMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (selected) accent else MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                                .clickable {
                                    onUpdateSettings {
                                        it.copy(
                                            wallpaperMode = mode,
                                            showBackgroundPicture = mode != WallpaperMode.NONE
                                        )
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                MetroFlatButton(
                    label = "Browse custom photo",
                    accent = accent,
                    onClick = onPickWallpaper,
                    testTag = "setting_pick_wallpaper"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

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
                            valueRange = 0.2f..1.0f
                        )
                    }
                }

                MetroToggleRow(
                    title = "Parallax background scroll",
                    subtitle = "Background picture glides slower than tiles",
                    checked = settings.parallaxEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(parallaxEnabled = enabled) } }
                )

                MetroToggleRow(
                    title = "Monochrome Windows glyph icons",
                    subtitle = "Render white silhouettes on accent tiles (API 33+ adaptive monochrome supported)",
                    checked = settings.monochromeIcons,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(monochromeIcons = enabled) } }
                )
            }

            SettingsSubcategory.COLORS_THEME -> {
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
                                .background(if (selected) accent else MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Text(
                    text = "Choose your accent color",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )

                AccentColorPalettePicker(
                    selectedColorHex = settings.accentColorHex,
                    onSelectColor = { hex -> onUpdateSettings { it.copy(accentColorHex = hex) } },
                    showLivePreview = true,
                    showGroupFilters = true,
                    compactColumns = 6,
                    allowSystemAccentReset = false
                )
            }

            SettingsSubcategory.DISPLAY_BARS -> {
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
                MetroToggleRow(
                    title = "Hide labels on Small (1×1) tiles",
                    subtitle = "Cleaner icon-only appearance on small tiles",
                    checked = settings.hideLabelsOnSmallTiles,
                    onCheckedChange = { hide -> onUpdateSettings { it.copy(hideLabelsOnSmallTiles = hide) } }
                )
            }

            SettingsSubcategory.NOTIFICATIONS_ACTION_CENTER -> {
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
                    label = "Open Notification Access settings",
                    accent = accent,
                    onClick = { openSystemIntent(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                )
            }

            SettingsSubcategory.BATTERY_PERFORMANCE -> {
                MetroToggleRow(
                    title = "Performance mode",
                    subtitle = "Disables transparency, parallax scrolling, 3D press tilt, and Live Tile flips for maximum speed on low-end devices",
                    checked = settings.performanceMode,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(performanceMode = v) } },
                    testTag = "setting_performance_mode"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                MetroToggleRow(
                    title = "Animate during Battery Saver",
                    subtitle = "Keep Live Tile animations running even when Android Battery Saver is active",
                    checked = settings.overrideBatterySaverAnimations,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(overrideBatterySaverAnimations = v) } }
                )
            }

            SettingsSubcategory.ABOUT -> {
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
            }

            SettingsSubcategory.LIVE_TILE_BEHAVIOR -> {
                MetroToggleRow(
                    title = "Enable Live Tiles",
                    subtitle = "Staggered 3D flips, breathing live pulses, clock, calendar, weather, photos, and notification updates",
                    checked = settings.liveTilesEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(liveTilesEnabled = enabled) } }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    LiveTileEffectMode.entries.chunked(2).forEach { rowModes ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            rowModes.forEach { mode ->
                                val selected = settings.liveTileEffectMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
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
                                        .padding(vertical = 13.dp, horizontal = 8.dp)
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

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

            SettingsSubcategory.WEATHER_TILE -> {
                Text(
                    text = "Weather forecast city",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Powered by Open-Meteo (free, open, no API key). Updates periodically on network connection or when you tap the Weather tile.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    weatherCityPresets.forEach { preset ->
                        val active = settings.weatherCity == preset.name
                        Box(
                            modifier = Modifier
                                .background(if (active) accent else MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                                .clickable { onUpdateWeatherCity(preset.name, preset.lat, preset.lon) }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = preset.name,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            SettingsSubcategory.PHOTOS_TILE -> {
                Text(
                    text = "Photos Live Tile slideshow",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Currently selected: ${settings.photoTileUris.size} photo(s). Uses the zero-permission Android Photo Picker without broad storage permissions.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                MetroFlatButton(
                    label = "Pick photos for Live Tile",
                    accent = accent,
                    onClick = onPickLivePhotos,
                    testTag = "setting_pick_live_photos"
                )
                if (settings.photoTileUris.isNotEmpty()) {
                    MetroFlatButton(
                        label = "Clear selected photos (use built-in artwork)",
                        accent = accent,
                        onClick = { onUpdateSettings { it.copy(photoTileUris = emptyList()) } }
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
            }

            SettingsSubcategory.PIN_SHORTCUTS -> {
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
                MetroFlatButton(
                    label = "Pin website shortcut to Start",
                    accent = accent,
                    onClick = onOpenPinWebsiteModal,
                    testTag = "setting_pin_website"
                )
            }

            SettingsSubcategory.GESTURES_LOCK -> {
                MetroToggleRow(
                    title = "Double-tap empty Start space to lock",
                    subtitle = "Uses Android 9+ Accessibility GLOBAL_ACTION_LOCK_SCREEN so fingerprint & face unlock remain enabled",
                    checked = settings.doubleTapToLock,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(doubleTapToLock = v) } }
                )
                MetroFlatButton(
                    label = "Open Accessibility settings",
                    accent = accent,
                    onClick = { openSystemIntent(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                )
            }

            SettingsSubcategory.DEFAULT_HOME -> {
                Text(
                    text = "Default Home Launcher",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Select MetroStart as your default Home app so the Home button and swipe-up gesture always return to your Start screen.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                MetroFlatButton(
                    label = "Choose default Home app",
                    accent = accent,
                    onClick = { openSystemIntent(context, Intent(Settings.ACTION_HOME_SETTINGS)) }
                )
            }

            SettingsSubcategory.PERMISSIONS_HUB -> {
                Text(
                    text = "Every permission is strictly optional. MetroStart gracefully degrades any feature whose permission isn't granted.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                MetroFlatButton(
                    label = "Notification Access (Action Center, Badges & Live Tiles)",
                    accent = accent,
                    onClick = { openSystemIntent(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                )
                MetroFlatButton(
                    label = "Calendar Access (Next-Event Calendar Live Tile)",
                    accent = accent,
                    onClick = onRequestCalendarPermission
                )
                MetroFlatButton(
                    label = "Accessibility Service (Double-Tap to Lock Screen)",
                    accent = accent,
                    onClick = { openSystemIntent(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                )
                MetroFlatButton(
                    label = "Modify System Settings (Brightness & Rotation Lock)",
                    accent = accent,
                    onClick = {
                        openSystemIntent(
                            context,
                            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                        )
                    }
                )
            }

            SettingsSubcategory.BACKUP_RESTORE -> {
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Text(
                    text = "Reset Start screen",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF3A1215), RectangleShape)
                        .border(1.dp, Color(0xFFE81123), RectangleShape)
                        .clickable(onClick = onResetLayout)
                        .padding(vertical = 14.dp)
                        .testTag("setting_reset_layout"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset Start layout to Windows 10 Mobile defaults",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
internal fun MetroFlatButton(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String = ""
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
            .border(1.dp, accent.copy(alpha = 0.7f), RectangleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp)
            .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it }
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun openSystemIntent(context: Context, intent: Intent) {
    runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

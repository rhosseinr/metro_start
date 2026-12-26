package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.icon.IconRenderConfig
import com.example.data.icon.TileIconCache
import com.example.domain.engine.GroupedAppList
import com.example.domain.engine.JumpListKey
import com.example.domain.model.AppEntry
import com.example.domain.model.BackgroundDisplayMode
import com.example.domain.model.LauncherSettings
import com.example.domain.model.WallpaperMode
import com.example.ui.components.metroTopBarPadding
import com.example.ui.components.rememberWindowsStatusBarHeight
import kotlinx.coroutines.launch

private val AppListSquareSize = 42.dp

/**
 * Windows 10 Mobile All Apps screen:
 * - Clean header with Back arrow and "All apps" title
 * - Optional "Recently added" section at top
 * - Alphabetical list with crisp accent-bordered square letter headers matching app icon size (Latin, Persian/Arabic, Cyrillic)
 * - Full-screen Jump List grid on tapping any letter header
 * - Long-press app row context menu ("Pin to Start", "App info", "Uninstall")
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllAppsScreen(
    groupedApps: GroupedAppList,
    recentlyAddedApps: List<AppEntry>,
    pinnedAppKeys: Set<String> = emptySet(),
    hiddenApps: List<AppEntry> = emptyList(),
    settings: LauncherSettings,
    iconCache: TileIconCache,
    onAppClick: (AppEntry) -> Unit,
    onPinToStart: (AppEntry) -> Unit,
    onUnpinFromStart: (AppEntry) -> Unit = {},
    onHideApp: (AppEntry) -> Unit = {},
    onUnhideApp: (AppEntry) -> Unit = {},
    onUnhideAllApps: () -> Unit = {},
    onAppInfo: (AppEntry) -> Unit,
    onUninstall: (AppEntry) -> Unit,
    onBackToStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var showJumpList by remember { mutableStateOf(false) }
    var showHiddenAppsModal by remember { mutableStateOf(false) }
    var contextMenuApp by remember { mutableStateOf<AppEntry?>(null) }
    val accent = Color(settings.accentColorHex)
    val iconConfig = remember(
        settings.monochromeIcons,
        settings.iconPackPackage,
        settings.monochromeIconStyle,
        settings.monochromeContrast,
        settings.monochromeApplyToIconPack
    ) {
        IconRenderConfig.fromSettings(settings)
    }

    BackHandler(enabled = contextMenuApp != null || showHiddenAppsModal || showJumpList) {
        when {
            contextMenuApp != null -> contextMenuApp = null
            showHiddenAppsModal -> showHiddenAppsModal = false
            showJumpList -> showJumpList = false
        }
    }

    // Compute exact LazyColumn index of each letter section header for instant Jump List scroll
    val sectionIndexOffsets = remember(groupedApps, recentlyAddedApps, settings.showRecentlyAdded) {
        val map = mutableMapOf<Int, Int>()
        var cursor = 0
        if (settings.showRecentlyAdded && recentlyAddedApps.isNotEmpty()) {
            cursor += 1 + recentlyAddedApps.size
        }
        groupedApps.sections.forEachIndexed { secIdx, sec ->
            map[secIdx] = cursor
            cursor += 1 + sec.apps.size
        }
        map
    }

    val windowsStatusBarHeight = rememberWindowsStatusBarHeight()
    val hasActiveBackground = settings.showBackgroundPicture &&
        !settings.performanceMode &&
        settings.wallpaperMode != WallpaperMode.NONE
    val useSystemWallpaper = hasActiveBackground && settings.wallpaperMode == WallpaperMode.SYSTEM_WALLPAPER
    val isWin11Acrylic = com.example.ui.components.MetroWin11Style.isAcrylicActive(settings)
    val isBlurMode = hasActiveBackground && (settings.glassModeEnabled || isWin11Acrylic) && !settings.performanceMode
    val scrimColor = when {
        isWin11Acrylic && hasActiveBackground -> MaterialTheme.colorScheme.background.copy(
            alpha = com.example.ui.components.MetroWin11Style.acrylicBackgroundScrimAlpha(
                intensity = settings.win11AcrylicBlurIntensity,
                isAllApps = true
            )
        )
        isBlurMode -> MaterialTheme.colorScheme.background.copy(alpha = 0.40f)
        hasActiveBackground -> MaterialTheme.colorScheme.background.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.background
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (useSystemWallpaper) Color.Transparent else MaterialTheme.colorScheme.background)
            .testTag("all_apps_screen")
    ) {
        if (hasActiveBackground && (!useSystemWallpaper || isBlurMode)) {
            StartWallpaperLayer(
                settings = settings,
                parallaxOffsetY = 0f
            )
        }

        // Dim theme scrim so app list icons & labels remain crisp over the wallpaper
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .metroTopBarPadding(
                    useWindowsStatusBar = settings.showWindowsStatusBar,
                    windowsStatusBarHeight = windowsStatusBarHeight
                )
                .navigationBarsPadding()
                .padding(bottom = if (settings.showWindowsNavBar) 48.dp else 0.dp)
                .imePadding()
        ) {
            // Clean header row: back-to-Start arrow and "All apps" title
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackToStart,
                    modifier = Modifier.testTag("all_apps_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Start",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = stringResource(R.string.all_apps),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier.weight(1f)
                )
                if (hiddenApps.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) { showHiddenAppsModal = true }
                            .padding(horizontal = 10.dp)
                            .testTag("all_apps_hidden_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = stringResource(R.string.hidden_apps_title),
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = hiddenApps.size.toString(),
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Main alphabetical grouped app list
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("all_apps_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(key = "top_pad") { Spacer(Modifier.height(4.dp)) }

                // Optional "Recently added" section
                if (settings.showRecentlyAdded && recentlyAddedApps.isNotEmpty()) {
                    item(key = "header_recent") {
                        Text(
                            text = stringResource(R.string.recently_added),
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                        )
                    }
                    items(recentlyAddedApps, key = { "recent_${it.componentKey}" }) { app ->
                        AppListRow(
                            app = app,
                            accent = accent,
                            iconConfig = iconConfig,
                            iconCache = iconCache,
                            onClick = { onAppClick(app) },
                            onLongClick = { contextMenuApp = app }
                        )
                    }
                }

                // Alphabetical grouped sections
                groupedApps.sections.forEach { section ->
                    stickyHeader(key = "header_${section.header}") {
                        val jumpDesc = stringResource(R.string.jump_list_open)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (hasActiveBackground) Color.Transparent else MaterialTheme.colorScheme.background
                                )
                                .padding(vertical = 1.dp)
                        ) {
                            // Keep a 48.dp touch target while aligning the 42.dp square flush with app icons
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics { contentDescription = jumpDesc }
                                    .clickable(role = Role.Button) { showJumpList = true }
                                    .testTag("letter_header_${section.header}"),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                val win11HeaderShape = com.example.ui.components.MetroWin11Style.controlShape(
                                    com.example.ui.theme.LocalIsWindows11.current
                                )
                                Box(
                                    modifier = Modifier
                                        .size(AppListSquareSize)
                                        .background(
                                            if (hasActiveBackground) {
                                                MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                                            } else {
                                                Color.Transparent
                                            },
                                            win11HeaderShape
                                        )
                                        .border(1.5.dp, accent, win11HeaderShape),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = section.header,
                                        color = accent,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Normal,
                                        modifier = Modifier.padding(start = 9.dp)
                                    )
                                }
                            }
                        }
                    }

                    items(section.apps, key = { it.componentKey }) { app ->
                        AppListRow(
                            app = app,
                            accent = accent,
                            iconConfig = iconConfig,
                            iconCache = iconCache,
                            onClick = { onAppClick(app) },
                            onLongClick = { contextMenuApp = app }
                        )
                    }
                }

                item(key = "bottom_pad") { Spacer(Modifier.height(16.dp)) }
            }
        }

        // Windows 10 Mobile Jump List Overlay
        JumpListOverlay(
            visible = showJumpList,
            jumpKeys = groupedApps.jumpKeys,
            accent = accent,
            onSelectKey = { jumpKey ->
                showJumpList = false
                val targetListIdx = sectionIndexOffsets[jumpKey.sectionIndex]
                if (targetListIdx != null) {
                    coroutineScope.launch {
                        listState.animateScrollToItem(targetListIdx)
                    }
                }
            },
            onDismiss = { showJumpList = false }
        )

        // In-window Metro App Context Menu Overlay (avoids Android Pop-Up Window BLASTBufferQueue dtor race)
        val menuApp = contextMenuApp
        if (menuApp != null) {
            val isPinned = remember(menuApp, pinnedAppKeys) {
                menuApp.componentKey in pinnedAppKeys || "${menuApp.packageName}/*" in pinnedAppKeys
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { contextMenuApp = null }
                    .padding(24.dp)
                    .testTag("app_context_menu_overlay"),
                contentAlignment = Alignment.Center
            ) {
                val isWin11Menu = com.example.ui.theme.LocalIsWindows11.current
                val menuShape = com.example.ui.components.MetroWin11Style.panelShape(isWin11Menu)
                val menuRowShape = com.example.ui.components.MetroWin11Style.controlShape(isWin11Menu)
                Column(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, menuShape)
                        .border(
                            1.dp,
                            if (isWin11Menu) MaterialTheme.colorScheme.outline else accent,
                            menuShape
                        )
                        .clickable(enabled = false) {}
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = menuApp.label,
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainer, menuRowShape)
                            .clickable {
                                contextMenuApp = null
                                if (isPinned) onUnpinFromStart(menuApp) else onPinToStart(menuApp)
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag(if (isPinned) "context_unpin_from_start" else "context_pin_to_start"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Default.Close else Icons.Default.PushPin,
                            contentDescription = null,
                            tint = if (isPinned) accent else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(if (isPinned) R.string.unpin_from_start else R.string.pin_to_start),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainer, menuRowShape)
                            .clickable {
                                contextMenuApp = null
                                onHideApp(menuApp)
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("context_hide_app"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.hide_from_all_apps),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainer, menuRowShape)
                            .clickable {
                                contextMenuApp = null
                                onAppInfo(menuApp)
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("context_app_info"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(stringResource(R.string.app_info), color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainer, menuRowShape)
                            .clickable {
                                contextMenuApp = null
                                onUninstall(menuApp)
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("context_uninstall"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(stringResource(R.string.uninstall_app), color = Color(0xFFE81123), fontSize = 15.sp)
                    }
                }
            }
        }

        // In-window Hidden Apps Manager Overlay
        if (showHiddenAppsModal) {
            LaunchedEffect(hiddenApps.isEmpty()) {
                if (hiddenApps.isEmpty()) {
                    showHiddenAppsModal = false
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { showHiddenAppsModal = false }
                    .padding(24.dp)
                    .testTag("hidden_apps_overlay"),
                contentAlignment = Alignment.Center
            ) {
                val isWin11Hidden = com.example.ui.theme.LocalIsWindows11.current
                val hiddenModalShape = com.example.ui.components.MetroWin11Style.panelShape(isWin11Hidden)
                Column(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, hiddenModalShape)
                        .border(
                            1.dp,
                            if (isWin11Hidden) MaterialTheme.colorScheme.outline else accent,
                            hiddenModalShape
                        )
                        .clickable(enabled = false) {}
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.hidden_apps_title).uppercase(),
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { showHiddenAppsModal = false },
                            modifier = Modifier.testTag("hidden_apps_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.collapse),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (hiddenApps.isEmpty()) {
                        Text(
                            text = stringResource(R.string.hidden_apps_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 340.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            hiddenApps.forEach { hiddenApp ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .background(
                                            MaterialTheme.colorScheme.surfaceContainer,
                                            com.example.ui.components.MetroWin11Style.controlShape(com.example.ui.theme.LocalIsWindows11.current)
                                        )
                                        .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                                        .testTag("hidden_app_row_${hiddenApp.packageName}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = hiddenApp.label,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable { onUnhideApp(hiddenApp) }
                                            .padding(horizontal = 10.dp)
                                            .testTag("unhide_app_${hiddenApp.packageName}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Visibility,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.unhide_app),
                                            color = accent,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .background(accent, RectangleShape)
                                .clickable {
                                    onUnhideAllApps()
                                    showHiddenAppsModal = false
                                }
                                .padding(vertical = 12.dp)
                                .testTag("unhide_all_apps_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.unhide_all_apps),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppListRow(
    app: AppEntry,
    accent: Color,
    iconConfig: IconRenderConfig,
    iconCache: TileIconCache,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    var bitmap by remember(app.componentKey, iconConfig) {
        mutableStateOf(iconCache.getCachedSync(app.packageName, app.className, iconConfig))
    }
    LaunchedEffect(app.componentKey, iconConfig) {
        if (bitmap == null) {
            bitmap = iconCache.getOrLoadIcon(app.packageName, app.className, iconConfig, 96)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(vertical = 4.dp)
            .testTag("app_row_${app.packageName}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Square Windows accent tile icon (rounded in Windows 11 mode)
        Box(
            modifier = Modifier
                .size(AppListSquareSize)
                .background(
                    accent,
                    com.example.ui.components.MetroWin11Style.controlShape(com.example.ui.theme.LocalIsWindows11.current)
                ),
            contentAlignment = Alignment.Center
        ) {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = app.label,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = app.label,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        Text(
            text = app.label,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JumpListOverlay(
    visible: Boolean,
    jumpKeys: List<JumpListKey>,
    accent: Color,
    onSelectKey: (JumpListKey) -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 1.08f),
        exit = fadeOut() + scaleOut(targetScale = 1.08f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable(onClick = onDismiss)
                .padding(24.dp)
                .testTag("jump_list_overlay"),
            contentAlignment = Alignment.Center
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                jumpKeys.forEach { jk ->
                    val jumpShape = com.example.ui.components.MetroWin11Style.controlShape(
                        com.example.ui.theme.LocalIsWindows11.current
                    )
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(
                                color = if (jk.hasApps) accent else Color(0xFF1A1A1A),
                                shape = jumpShape
                            )
                            .clickable(enabled = jk.hasApps) { onSelectKey(jk) }
                            .testTag("jump_key_${jk.key}"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = jk.key,
                            color = if (jk.hasApps) Color.White else Color.White.copy(alpha = 0.25f),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Light,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

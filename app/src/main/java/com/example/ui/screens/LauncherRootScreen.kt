package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.icon.IconRenderConfig
import com.example.domain.model.SwipeDownAction
import com.example.domain.model.ThemeMode
import com.example.domain.model.WallpaperMode
import com.example.service.NotificationShadeController
import com.example.ui.components.ActionCenterSheet
import com.example.ui.components.MetroGlassStyle
import com.example.ui.components.MetroWin11Style
import com.example.ui.components.StartScreenQuickMenuDialog
import com.example.ui.components.TileCustomizationDialog
import com.example.ui.components.WidgetPickerOverlay
import com.example.ui.components.WindowsStatusBar
import com.example.ui.components.metroTopBarPadding
import com.example.ui.components.rememberWindowsStatusBarHeight
import com.example.ui.state.ActiveOverlay
import com.example.ui.state.LauncherViewModel
import com.example.ui.theme.MetroStartTheme
import com.example.ui.theme.rememberAndroidDynamicAccentHex
import com.example.widget.WidgetProviderItem
import kotlinx.coroutines.launch

/**
 * Root MetroStart composable coordinating:
 * - HorizontalPager (Start Screen <-> All Apps Screen)
 * - Pull-down Action Center overlay
 * - Optional Windows-style Status Bar (replacing Android's status bar) & Navigation Bar
 * - Settings, Onboarding, and Tile Customization overlays
 * - Unified BackHandler stack
 */
@Composable
fun LauncherRootScreen(
    viewModel: LauncherViewModel,
    homePressSignal: Int,
    onReplaceSystemStatusBarChanged: (Boolean) -> Unit = {},
    onUseSystemWallpaperChanged: (Boolean) -> Unit = {},
    onBackgroundBlurChanged: (Int) -> Unit = {},
    onRequestAddWidget: (WidgetProviderItem) -> Unit = {},
    onRequestReconfigureWidget: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()
    val windowsStatusBarHeight = rememberWindowsStatusBarHeight()
    var showStartQuickMenu by remember { mutableStateOf(false) }

    val useSystemWallpaper = uiState.settings.showBackgroundPicture &&
        !uiState.settings.performanceMode &&
        uiState.settings.wallpaperMode == WallpaperMode.SYSTEM_WALLPAPER

    // Synchronize Android system status bar visibility immediately when toggled
    LaunchedEffect(uiState.settings.showWindowsStatusBar) {
        onReplaceSystemStatusBarChanged(uiState.settings.showWindowsStatusBar)
    }

    // Synchronize Android live/static wallpaper window flag immediately when toggled
    LaunchedEffect(useSystemWallpaper) {
        onUseSystemWallpaperChanged(useSystemWallpaper)
    }

    // Synchronize Android 12+ system wallpaper blur behind window (supports both Glass Mode and Win 11 Acrylic)
    val targetSystemBlurPx = if (
        useSystemWallpaper &&
        MetroWin11Style.isBackdropBlurEnabled(uiState.settings)
    ) {
        val glassPx = if (uiState.settings.glassModeEnabled) {
            MetroGlassStyle.blurRadiusPx(uiState.settings.glassIntensity, density)
        } else {
            0
        }
        val acrylicPx = if (uiState.settings.windows11Mode) {
            MetroWin11Style.acrylicBlurRadiusPx(uiState.settings.win11AcrylicBlurIntensity, density)
        } else {
            0
        }
        maxOf(glassPx, acrylicPx)
    } else {
        0
    }
    LaunchedEffect(targetSystemBlurPx) {
        onBackgroundBlurChanged(targetSystemBlurPx)
    }

    val handleSwipeDownNotificationCenter: () -> Unit = {
        when (uiState.settings.swipeDownAction) {
            SwipeDownAction.SYSTEM_NOTIFICATIONS -> {
                if (!NotificationShadeController.expandSystemNotificationShade(context)) {
                    viewModel.openOverlay(ActiveOverlay.ACTION_CENTER)
                }
            }
            SwipeDownAction.ACTION_CENTER -> {
                viewModel.openOverlay(ActiveOverlay.ACTION_CENTER)
            }
        }
    }

    // Pressing hardware/gesture Home returns smoothly to Start screen (page 0)
    LaunchedEffect(homePressSignal) {
        if (homePressSignal > 0) {
            showStartQuickMenu = false
            viewModel.closeOverlay()
            viewModel.exitEditMode()
            viewModel.collapseFolder()
            if (pagerState.currentPage != 0) {
                pagerState.animateScrollToPage(0)
            }
        }
    }

    // Unified Back handling for edit mode, expanded folder, Action Center, and All Apps -> Start
    BackHandler(
        enabled = uiState.activeOverlay == ActiveOverlay.ACTION_CENTER ||
            uiState.isEditMode ||
            uiState.expandedFolderId != null ||
            pagerState.currentPage == 1
    ) {
        when {
            uiState.activeOverlay == ActiveOverlay.ACTION_CENTER -> viewModel.closeOverlay()
            uiState.isEditMode -> viewModel.exitEditMode()
            uiState.expandedFolderId != null -> viewModel.collapseFolder()
            pagerState.currentPage == 1 -> coroutineScope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    val useDarkTheme = when (uiState.settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.AUTO -> isSystemInDarkTheme()
    }
    val dynamicAccentHex = rememberAndroidDynamicAccentHex(
        useDark = useDarkTheme,
        fallbackHex = uiState.settings.accentColorHex
    )
    val effectiveAccentHex = if (uiState.settings.useDynamicAccentColor) {
        dynamicAccentHex
    } else {
        uiState.settings.accentColorHex
    }
    val effectiveSettings = remember(uiState.settings, effectiveAccentHex) {
        if (uiState.settings.accentColorHex == effectiveAccentHex) {
            uiState.settings
        } else {
            uiState.settings.copy(accentColorHex = effectiveAccentHex)
        }
    }

    MetroStartTheme(
        accentColorHex = effectiveAccentHex,
        themeMode = effectiveSettings.themeMode,
        windows11Mode = effectiveSettings.windows11Mode
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val actionCenterAcrylicBlurDp = if (
                uiState.activeOverlay == ActiveOverlay.ACTION_CENTER &&
                MetroWin11Style.isAcrylicActive(effectiveSettings) &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            ) {
                MetroWin11Style.acrylicBlurRadiusDp(effectiveSettings.win11AcrylicBlurIntensity)
            } else {
                0.dp
            }
            // Main 2-page HorizontalPager: Page 0 = Start Screen, Page 1 = All Apps
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !uiState.isEditMode && uiState.activeOverlay == ActiveOverlay.NONE,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (actionCenterAcrylicBlurDp > 0.dp) {
                            Modifier.blur(
                                radius = actionCenterAcrylicBlurDp,
                                edgeTreatment = BlurredEdgeTreatment.Rectangle
                            )
                        } else {
                            Modifier
                        }
                    )
            ) { page ->
                if (page == 0) {
                    StartScreen(
                        tiles = uiState.tiles,
                        settings = effectiveSettings,
                        livePayloads = uiState.livePayloads,
                        tilePhases = uiState.tilePhases,
                        isEditMode = uiState.isEditMode,
                        selectedTileId = uiState.selectedTileId,
                        expandedFolderId = uiState.expandedFolderId,
                        isLaunchingApp = uiState.isLaunchingApp,
                        iconCache = viewModel.iconCache,
                        widgetHost = viewModel.widgetHost,
                        onTileTap = viewModel::onTileTapped,
                        onEnterEditMode = viewModel::enterEditMode,
                        onExitEditMode = viewModel::exitEditMode,
                        onUnpinTile = viewModel::unpinTile,
                        onResizeTile = viewModel::resizeTile,
                        onMoveTile = viewModel::moveTile,
                        onDropIntoFolder = viewModel::dropTileIntoFolder,
                        onRemoveFromFolder = viewModel::removeTileFromFolder,
                        onReorderFolderChild = viewModel::reorderFolderChild,
                        onRenameFolder = viewModel::renameTileOrFolder,
                        onCollapseFolder = viewModel::collapseFolder,
                        onCustomizeTile = viewModel::openTileCustomization,
                        onOpenAllApps = { coroutineScope.launch { pagerState.animateScrollToPage(1) } },
                        onSwipeDownNotificationCenter = handleSwipeDownNotificationCenter,
                        onDoubleTapEmptySpace = viewModel::onDoubleTapEmptyStartSpace,
                        onLongPressEmptySpace = { showStartQuickMenu = true },
                        onOpenAddWidget = viewModel::openWidgetPicker,
                        onVisibleTilesChanged = viewModel::onVisibleTilesChanged,
                        contacts = uiState.contacts,
                        onToggleTileLive = viewModel::setTileLiveEnabled,
                        onUngroupFolder = viewModel::ungroupFolder,
                        weatherSnapshot = uiState.weatherSnapshot
                    )
                } else {
                    AllAppsScreen(
                        groupedApps = uiState.groupedApps,
                        recentlyAddedApps = uiState.recentlyAddedApps,
                        pinnedAppKeys = uiState.pinnedAppKeys,
                        hiddenApps = uiState.hiddenApps,
                        settings = effectiveSettings,
                        iconCache = viewModel.iconCache,
                        onAppClick = viewModel::onAppTapped,
                        onPinToStart = viewModel::pinAppToStart,
                        onUnpinFromStart = viewModel::unpinAppFromStart,
                        onHideApp = viewModel::hideAppFromAllApps,
                        onUnhideApp = viewModel::unhideAppInAllApps,
                        onUnhideAllApps = viewModel::unhideAllApps,
                        onAppInfo = { viewModel.openAppInfo(it.packageName) },
                        onUninstall = { viewModel.uninstallApp(it.packageName) },
                        onBackToStart = { coroutineScope.launch { pagerState.animateScrollToPage(0) } }
                    )
                }
            }

            // Top pull-down strip for Notification Center gesture (when using native Android status bar)
            if (!uiState.settings.showWindowsStatusBar && uiState.activeOverlay == ActiveOverlay.NONE && !uiState.isEditMode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(40.dp)
                        .align(Alignment.TopCenter)
                        .pointerInput(uiState.settings.swipeDownAction) {
                            var pulled = 0f
                            detectVerticalDragGestures(
                                onDragStart = { pulled = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    pulled += dragAmount
                                    if (pulled > 40f) {
                                        handleSwipeDownNotificationCenter()
                                        pulled = 0f
                                    }
                                }
                            )
                        }
                )
            }

            // Optional Windows-style On-Screen Navigation Bar (Back · Start · Search)
            if (uiState.settings.showWindowsNavBar && uiState.activeOverlay == ActiveOverlay.NONE) {
                val isWin11Nav = effectiveSettings.windows11Mode
                val navShape = com.example.ui.components.MetroWin11Style.panelShape(isWin11Nav)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .then(
                            if (isWin11Nav) {
                                Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            } else {
                                Modifier
                            }
                        )
                        .background(
                            if (isWin11Nav) Color(0xDC1F232C) else Color.Black.copy(alpha = 0.92f),
                            navShape
                        )
                        .then(
                            if (isWin11Nav) {
                                Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), navShape)
                            } else {
                                Modifier
                            }
                        )
                        .height(48.dp)
                        .testTag("windows_nav_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable {
                                when {
                                    uiState.isEditMode -> viewModel.exitEditMode()
                                    uiState.expandedFolderId != null -> viewModel.collapseFolder()
                                    pagerState.currentPage == 1 -> coroutineScope.launch { pagerState.animateScrollToPage(0) }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable {
                                viewModel.exitEditMode()
                                viewModel.collapseFolder()
                                coroutineScope.launch { pagerState.animateScrollToPage(0) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.GridView, contentDescription = "Start", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable {
                                coroutineScope.launch { pagerState.animateScrollToPage(1) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search apps", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Action Center Overlay
            ActionCenterSheet(
                visible = uiState.activeOverlay == ActiveOverlay.ACTION_CENTER,
                accentColorHex = effectiveAccentHex,
                useWindowsStatusBar = effectiveSettings.showWindowsStatusBar,
                notificationGroups = uiState.notificationGroups,
                unreadSummary = uiState.unreadSummary,
                isNotificationAccessEnabled = uiState.isNotificationAccessEnabled,
                quickActions = uiState.quickActions,
                onQuickActionClick = viewModel::onQuickActionClick,
                onReorderQuickAction = viewModel::reorderQuickAction,
                onDismissNotification = viewModel::dismissNotification,
                onClearCategory = viewModel::clearNotificationsForCategory,
                onClearAll = viewModel::clearAllNotifications,
                onOpenApp = viewModel::openNotificationApp,
                onOpenSettings = { viewModel.openOverlay(ActiveOverlay.SETTINGS) },
                onClose = viewModel::closeOverlay,
                glassModeEnabled = effectiveSettings.glassModeEnabled && !effectiveSettings.performanceMode,
                glassIntensity = effectiveSettings.glassIntensity,
                acrylicBlurIntensity = effectiveSettings.win11AcrylicBlurIntensity,
                performanceMode = effectiveSettings.performanceMode
            )

            // Settings Screen Overlay
            if (uiState.activeOverlay == ActiveOverlay.SETTINGS) {
                SettingsScreen(
                    settings = effectiveSettings,
                    backupJsonDialogContent = uiState.backupJsonDialogContent,
                    onUpdateSettings = viewModel::updateSettings,
                    onUpdateWeatherCity = viewModel::updateWeatherLocation,
                    onPinWebsite = { title, url -> viewModel.pinWebsiteToStart(title, url) },
                    onExportBackup = viewModel::exportLayoutBackup,
                    onImportBackup = viewModel::importLayoutBackup,
                    onDismissBackupDialog = viewModel::dismissBackupDialog,
                    onResetLayout = viewModel::resetStartLayout,
                    onClose = viewModel::closeOverlay,
                    tiles = uiState.tiles,
                    onCustomizeTile = viewModel::openTileCustomization,
                    onResetAllTileColors = viewModel::resetAllTileColors,
                    hasContactsPermission = uiState.hasContactsPermission,
                    contactsCount = uiState.contacts.size,
                    onContactsPermissionUpdated = viewModel::onContactsPermissionUpdated,
                    onOpenContactsApp = viewModel::openContactsApp,
                    onToggleTileLive = viewModel::setTileLiveEnabled,
                    initialSubcategory = uiState.initialSettingsSubcategory,
                    isGooglePhotosInstalled = uiState.isGooglePhotosInstalled,
                    isImportingPhotos = uiState.isImportingPhotos,
                    onImportLivePhotos = viewModel::importLivePhotos,
                    onOpenGooglePhotosApp = viewModel::openGooglePhotosApp,
                    onRemoveLivePhoto = viewModel::removeLivePhoto,
                    onClearLivePhotos = viewModel::clearLivePhotos,
                    weatherSnapshot = uiState.weatherSnapshot,
                    hasLocationPermission = uiState.hasLocationPermission,
                    isLocationServiceEnabled = uiState.isLocationServiceEnabled,
                    isRefreshingWeather = uiState.isRefreshingWeather,
                    citySearchResults = uiState.citySearchResults,
                    isSearchingCities = uiState.isSearchingCities,
                    onLocationPermissionUpdated = viewModel::onLocationPermissionUpdated,
                    onToggleWeatherUseLocation = viewModel::setWeatherUseDeviceLocation,
                    onDetectWeatherLocation = { viewModel.refreshWeatherNow(forceDeviceLocation = true) },
                    onRefreshWeatherNow = { viewModel.refreshWeatherNow(forceDeviceLocation = false) },
                    onSearchWeatherCities = viewModel::searchWeatherCities,
                    onClearWeatherCitySearch = viewModel::clearWeatherCitySearch,
                    installedIconPacks = uiState.installedIconPacks,
                    sampleApps = uiState.installedApps,
                    iconCache = viewModel.iconCache,
                    onRefreshIconPacks = { viewModel.refreshIconPacks(showFeedback = true) },
                    onSelectIconPack = viewModel::selectIconPack,
                    hiddenApps = uiState.hiddenApps,
                    onUnhideApp = viewModel::unhideAppInAllApps,
                    onUnhideAllApps = viewModel::unhideAllApps,
                    onOpenWidgetPicker = viewModel::openWidgetPicker,
                    onUnpinTile = viewModel::unpinTile
                )
            }

            // Android AppWidget Picker Overlay
            if (uiState.activeOverlay == ActiveOverlay.WIDGET_PICKER) {
                WidgetPickerOverlay(
                    widgetHost = viewModel.widgetHost,
                    accentColorHex = effectiveAccentHex,
                    useWindowsStatusBar = effectiveSettings.showWindowsStatusBar,
                    onSelectWidget = onRequestAddWidget,
                    onClose = viewModel::closeOverlay
                )
            }

            // Start Screen Empty-Space Quick Menu
            if (showStartQuickMenu) {
                StartScreenQuickMenuDialog(
                    accentColorHex = effectiveAccentHex,
                    onAddWidget = viewModel::openWidgetPicker,
                    onPinWebsite = viewModel::openPinShortcutsSettings,
                    onOpenSettings = { viewModel.openOverlay(ActiveOverlay.SETTINGS) },
                    onDismiss = { showStartQuickMenu = false }
                )
            }

            // First-run Onboarding Overlay
            if (uiState.activeOverlay == ActiveOverlay.ONBOARDING) {
                OnboardingScreen(
                    accentColorHex = effectiveAccentHex,
                    useWindowsStatusBar = effectiveSettings.showWindowsStatusBar,
                    onComplete = viewModel::completeOnboarding
                )
            }

            // Per-Tile Customization Dialog
            val customizing = uiState.customizingTile
            if (customizing != null) {
                TileCustomizationDialog(
                    tile = customizing,
                    unitColumns = effectiveSettings.unitColumns,
                    accentColorHex = effectiveAccentHex,
                    onSave = { label, color, live, previewStyle, previewUseChildColors ->
                        viewModel.saveTileCustomization(
                            id = customizing.id,
                            label = label,
                            customColorHex = color,
                            liveTileEnabled = live,
                            folderPreviewStyle = previewStyle,
                            folderPreviewUseChildColors = previewUseChildColors
                        )
                    },
                    onResize = { newSize -> viewModel.resizeTile(customizing.id, newSize) },
                    onUnpin = { viewModel.unpinTile(customizing.id) },
                    onAppInfo = { viewModel.openAppInfo(customizing.packageName) },
                    onUninstall = { viewModel.uninstallApp(customizing.packageName) },
                    onDismiss = viewModel::closeTileCustomization,
                    iconCache = viewModel.iconCache,
                    monochromeIcons = effectiveSettings.monochromeIcons,
                    iconRenderConfig = remember(effectiveSettings) {
                        IconRenderConfig.fromSettings(effectiveSettings)
                    },
                    hideLabelsOnSmallTiles = effectiveSettings.hideLabelsOnSmallTiles,
                    onManageGooglePhotos = viewModel::openPhotosTileSettings,
                    onManageWeather = viewModel::openWeatherTileSettings,
                    widgetProviderInfo = if (customizing.tileType == com.example.domain.model.TileType.WIDGET) {
                        viewModel.widgetHost.getProviderInfo(customizing.widgetId)
                    } else {
                        null
                    },
                    canReconfigureWidget = customizing.tileType == com.example.domain.model.TileType.WIDGET &&
                        viewModel.widgetHost.canReconfigure(customizing.widgetId),
                    onReconfigureWidget = {
                        if (customizing.widgetId >= 0) {
                            onRequestReconfigureWidget(customizing.widgetId)
                        }
                    },
                    onUngroup = when {
                        customizing.isFolder -> { { viewModel.ungroupFolder(customizing.id) } }
                        customizing.folderId != null -> {
                            val parentFolderId = customizing.folderId
                            { viewModel.removeTileFromFolder(parentFolderId, customizing.id) }
                        }
                        else -> null
                    }
                )
            }

            // Windows-style Status Bar occupying the exact top edge (replaces Android status bar)
            if (effectiveSettings.showWindowsStatusBar) {
                WindowsStatusBar(
                    accentColorHex = effectiveAccentHex,
                    barHeight = windowsStatusBarHeight,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .clickable {
                            if (uiState.activeOverlay == ActiveOverlay.NONE && !uiState.isEditMode) {
                                viewModel.openOverlay(ActiveOverlay.ACTION_CENTER)
                            } else if (uiState.activeOverlay == ActiveOverlay.ACTION_CENTER) {
                                viewModel.closeOverlay()
                            }
                        }
                        .pointerInput(uiState.activeOverlay, uiState.isEditMode, effectiveSettings.swipeDownAction) {
                            if (uiState.activeOverlay == ActiveOverlay.NONE && !uiState.isEditMode) {
                                var pulled = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { pulled = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        pulled += dragAmount
                                        if (pulled > 36f) {
                                            handleSwipeDownNotificationCenter()
                                            pulled = 0f
                                        }
                                    }
                                )
                            }
                        }
                )
            }

            // Flat Windows Toast Banner positioned cleanly below whichever status bar is active
            AnimatedVisibility(
                visible = uiState.statusBannerMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .metroTopBarPadding(
                        useWindowsStatusBar = effectiveSettings.showWindowsStatusBar,
                        windowsStatusBarHeight = windowsStatusBarHeight
                    )
                    .padding(top = 8.dp, start = 12.dp, end = 12.dp)
            ) {
                val toastShape = com.example.ui.components.MetroWin11Style.controlShape(effectiveSettings.windows11Mode)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(effectiveAccentHex), toastShape)
                        .clickable { viewModel.clearStatusBanner() }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = uiState.statusBannerMessage.orEmpty(),
                        color = Color.White,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

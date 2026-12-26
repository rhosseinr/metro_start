package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.icon.TileIconCache
import com.example.data.repository.PhotoTileRepository
import com.example.data.weather.CitySearchResult
import com.example.data.weather.WeatherSnapshot
import com.example.domain.model.AppEntry
import com.example.domain.model.IconPackInfo
import com.example.domain.model.LauncherSettings
import com.example.domain.model.TileItem
import com.example.domain.model.WallpaperMode
import com.example.ui.components.metroTopBarPadding
import com.example.ui.components.rememberWindowsStatusBarHeight

/**
 * Redesigned Windows 10 Mobile (Creators Update) hierarchical Settings Hub:
 * - Level 0 (Home): Search, live quick-status strip (Theme / Permissions / Home app), and grouped category cards
 * - Level 1 (Category): Grouped subcategory cards with live status badges across every category
 * - Level 2 (Subcategory): Focused detail pages with live granted/not-granted permission states
 */
@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    backupJsonDialogContent: String?,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onUpdateWeatherCity: (String, Double, Double) -> Unit,
    onPinWebsite: (title: String, url: String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: (String) -> Unit,
    onDismissBackupDialog: () -> Unit,
    onResetLayout: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    tiles: List<TileItem> = emptyList(),
    onCustomizeTile: (String) -> Unit = {},
    onResetAllTileColors: () -> Unit = {},
    hasContactsPermission: Boolean = false,
    contactsCount: Int = 0,
    onContactsPermissionUpdated: () -> Unit = {},
    onOpenContactsApp: () -> Unit = {},
    onToggleTileLive: (String, Boolean) -> Unit = { _, _ -> },
    initialSubcategory: SettingsSubcategory? = null,
    isGooglePhotosInstalled: Boolean = false,
    isImportingPhotos: Boolean = false,
    onImportLivePhotos: (List<Uri>) -> Unit = {},
    onOpenGooglePhotosApp: () -> Unit = {},
    onRemoveLivePhoto: (String) -> Unit = {},
    onClearLivePhotos: () -> Unit = {},
    weatherSnapshot: WeatherSnapshot? = null,
    hasLocationPermission: Boolean = false,
    isLocationServiceEnabled: Boolean = false,
    isRefreshingWeather: Boolean = false,
    citySearchResults: List<CitySearchResult> = emptyList(),
    isSearchingCities: Boolean = false,
    onLocationPermissionUpdated: (Boolean) -> Unit = {},
    onToggleWeatherUseLocation: (Boolean) -> Unit = {},
    onDetectWeatherLocation: () -> Unit = {},
    onRefreshWeatherNow: () -> Unit = {},
    onSearchWeatherCities: (String) -> Unit = {},
    onClearWeatherCitySearch: () -> Unit = {},
    installedIconPacks: List<IconPackInfo> = emptyList(),
    sampleApps: List<AppEntry> = emptyList(),
    iconCache: TileIconCache? = null,
    onRefreshIconPacks: () -> Unit = {},
    onSelectIconPack: (String?) -> Unit = {},
    hiddenApps: List<AppEntry> = emptyList(),
    onUnhideApp: (AppEntry) -> Unit = {},
    onUnhideAllApps: () -> Unit = {},
    onOpenWidgetPicker: () -> Unit = {},
    onUnpinTile: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current
    val accent = Color(settings.accentColorHex)
    val onAccent = contrastOnColor(accent)

    var permissionsSnapshot by remember { mutableStateOf(PermissionStatusHelper.checkAll(context)) }
    val refreshPermissions: () -> Unit = {
        permissionsSnapshot = PermissionStatusHelper.checkAll(context)
    }

    // Re-check every permission & Default Home state whenever returning from Android System Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
                onContactsPermissionUpdated()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasContactsPermission, hasLocationPermission) {
        refreshPermissions()
    }

    var destination by remember(initialSubcategory) {
        mutableStateOf<SettingsDestination>(
            if (initialSubcategory != null) {
                SettingsDestination.Subcategory(initialSubcategory, returnToHome = true)
            } else {
                SettingsDestination.Home
            }
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var showPinWebsiteDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    fun navigateUp() {
        when {
            showPinWebsiteDialog -> showPinWebsiteDialog = false
            showImportDialog -> showImportDialog = false
            backupJsonDialogContent != null -> onDismissBackupDialog()
            destination is SettingsDestination.Subcategory -> {
                val sub = destination as SettingsDestination.Subcategory
                destination = if (sub.returnToHome || sub.subcategory.category.subcategories().size == 1) {
                    SettingsDestination.Home
                } else {
                    SettingsDestination.Category(sub.subcategory.category)
                }
            }
            destination is SettingsDestination.Category -> {
                destination = SettingsDestination.Home
            }
            searchQuery.isNotEmpty() -> searchQuery = ""
            else -> onClose()
        }
    }

    BackHandler(onBack = ::navigateUp)

    // Zero-permission Android Photo Picker for Start Background Picture
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onUpdateSettings {
                it.copy(
                    showBackgroundPicture = true,
                    wallpaperMode = WallpaperMode.CUSTOM_URI,
                    customWallpaperUri = uri.toString()
                )
            }
        }
    }

    // Zero-permission Android Photo Picker (includes Google Photos cloud provider)
    val photosTilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(
            maxItems = PhotoTileRepository.MAX_STORED_PHOTOS
        )
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportLivePhotos(uris)
        }
    }

    // Direct Google Photos multi-select picker intent (falls back to Android Photo Picker if unavailable)
    val googlePhotosPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val picked = buildList {
                val clipData = data?.clipData
                if (clipData != null) {
                    for (i in 0 until clipData.itemCount) {
                        clipData.getItemAt(i)?.uri?.let { add(it) }
                    }
                } else {
                    data?.data?.let { add(it) }
                }
            }
            if (picked.isNotEmpty()) {
                onImportLivePhotos(picked)
            }
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refreshPermissions() }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onContactsPermissionUpdated()
        refreshPermissions()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onLocationPermissionUpdated(granted)
        refreshPermissions()
    }

    val notificationsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refreshPermissions() }

    val requestRuntimePermission: (AppPermissionId) -> Unit = { id ->
        when (id) {
            AppPermissionId.CALENDAR -> calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
            AppPermissionId.CONTACTS -> contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            AppPermissionId.LOCATION -> locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            AppPermissionId.NOTIFICATIONS_POST -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    refreshPermissions()
                }
            }
            else -> refreshPermissions()
        }
    }

    val windowsStatusBarHeight = rememberWindowsStatusBarHeight()

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .metroTopBarPadding(
                    useWindowsStatusBar = settings.showWindowsStatusBar,
                    windowsStatusBarHeight = windowsStatusBarHeight
                )
                .navigationBarsPadding()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .testTag("settings_screen")
        ) {
            // Windows 10 Mobile Settings Top Bar with hierarchical breadcrumb
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = ::navigateUp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    when (val dest = destination) {
                        SettingsDestination.Home -> {
                            Text(
                                text = "Settings",
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Light
                            )
                        }
                        is SettingsDestination.Category -> {
                            Text(
                                text = "SETTINGS",
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = dest.category.title,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Light
                            )
                        }
                        is SettingsDestination.Subcategory -> {
                            Text(
                                text = dest.subcategory.category.title.uppercase(),
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = dest.subcategory.title,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Light
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Shared unified live Start preview pinned whenever browsing Personalization
            val isPersonalizationView = when (val d = destination) {
                is SettingsDestination.Category -> d.category == SettingsCategory.PERSONALIZATION
                is SettingsDestination.Subcategory -> d.subcategory.category == SettingsCategory.PERSONALIZATION
                SettingsDestination.Home -> false
            }
            if (isPersonalizationView) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    PersonalizationLivePreview(
                        settings = settings,
                        accent = accent,
                        installedIconPacks = installedIconPacks,
                        sampleApps = sampleApps,
                        iconCache = iconCache
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }

            // Hierarchical Drill-Down Animated Content
            AnimatedContent(
                targetState = destination,
                transitionSpec = {
                    val forward = when {
                        initialState is SettingsDestination.Home && targetState !is SettingsDestination.Home -> true
                        initialState is SettingsDestination.Category && targetState is SettingsDestination.Subcategory -> true
                        else -> false
                    }
                    if (forward) {
                        (slideInHorizontally { it / 3 } + fadeIn()).togetherWith(slideOutHorizontally { -it / 5 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()).togetherWith(slideOutHorizontally { it / 5 } + fadeOut())
                    }
                },
                modifier = Modifier.weight(1f),
                label = "settingsHierarchy"
            ) { currentDest ->
                when (currentDest) {
                    SettingsDestination.Home -> {
                        SettingsHomeHub(
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            settings = settings,
                            permissionsSnapshot = permissionsSnapshot,
                            installedIconPacks = installedIconPacks,
                            hiddenAppsCount = hiddenApps.size,
                            contactsCount = contactsCount,
                            accent = accent,
                            onSelectCategory = { cat ->
                                val subs = cat.subcategories()
                                destination = if (subs.size == 1) {
                                    SettingsDestination.Subcategory(subs.first(), returnToHome = true)
                                } else {
                                    SettingsDestination.Category(cat)
                                }
                            },
                            onSelectSearchResult = { sub ->
                                searchQuery = ""
                                destination = SettingsDestination.Subcategory(sub, returnToHome = true)
                            }
                        )
                    }

                    is SettingsDestination.Category -> {
                        SettingsCategorySubList(
                            category = currentDest.category,
                            settings = settings,
                            permissionsSnapshot = permissionsSnapshot,
                            installedIconPacks = installedIconPacks,
                            hiddenApps = hiddenApps,
                            contactsCount = contactsCount,
                            accent = accent,
                            onSelectSubcategory = { sub ->
                                destination = SettingsDestination.Subcategory(sub, returnToHome = false)
                            }
                        )
                    }

                    is SettingsDestination.Subcategory -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 16.dp)
                        ) {
                            SettingsSubcategoryContent(
                                subcategory = currentDest.subcategory,
                                settings = settings,
                                context = context,
                                accent = accent,
                                onUpdateSettings = onUpdateSettings,
                                onUpdateWeatherCity = onUpdateWeatherCity,
                                onPickWallpaper = {
                                    wallpaperPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onPickLivePhotos = {
                                    photosTilePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onRequestCalendarPermission = {
                                    calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                                },
                                onOpenPinWebsiteModal = { showPinWebsiteDialog = true },
                                onExportBackup = onExportBackup,
                                onOpenImportModal = { showImportDialog = true },
                                onResetLayout = onResetLayout,
                                tiles = tiles,
                                onOpenColorsSubcategory = {
                                    destination = SettingsDestination.Subcategory(
                                        SettingsSubcategory.COLORS_THEME,
                                        returnToHome = false
                                    )
                                },
                                onCustomizeTile = onCustomizeTile,
                                onResetAllTileColors = onResetAllTileColors,
                                onRequestContactsPermission = {
                                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                },
                                hasContactsPermission = permissionsSnapshot.isGranted(AppPermissionId.CONTACTS) || hasContactsPermission,
                                contactsCount = contactsCount,
                                onOpenContactsApp = onOpenContactsApp,
                                onToggleTileLive = onToggleTileLive,
                                isGooglePhotosInstalled = isGooglePhotosInstalled,
                                isImportingPhotos = isImportingPhotos,
                                onPickFromGooglePhotos = {
                                    val launched = runCatching {
                                        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                                            type = "image/*"
                                            addCategory(Intent.CATEGORY_OPENABLE)
                                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                                            setPackage(PhotoTileRepository.GOOGLE_PHOTOS_PACKAGE)
                                        }
                                        googlePhotosPicker.launch(intent)
                                        true
                                    }.getOrDefault(false)
                                    if (!launched) {
                                        photosTilePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                },
                                onOpenGooglePhotosApp = onOpenGooglePhotosApp,
                                onRemoveLivePhoto = onRemoveLivePhoto,
                                onClearLivePhotos = onClearLivePhotos,
                                weatherSnapshot = weatherSnapshot,
                                hasLocationPermission = permissionsSnapshot.isGranted(AppPermissionId.LOCATION) || hasLocationPermission,
                                isLocationServiceEnabled = isLocationServiceEnabled,
                                isRefreshingWeather = isRefreshingWeather,
                                citySearchResults = citySearchResults,
                                isSearchingCities = isSearchingCities,
                                onRequestLocationPermission = {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                },
                                onToggleWeatherUseLocation = onToggleWeatherUseLocation,
                                onDetectWeatherLocation = onDetectWeatherLocation,
                                onRefreshWeatherNow = onRefreshWeatherNow,
                                onSearchWeatherCities = onSearchWeatherCities,
                                onClearWeatherCitySearch = onClearWeatherCitySearch,
                                installedIconPacks = installedIconPacks,
                                iconCache = iconCache,
                                onRefreshIconPacks = onRefreshIconPacks,
                                onSelectIconPack = onSelectIconPack,
                                hiddenApps = hiddenApps,
                                onUnhideApp = onUnhideApp,
                                onUnhideAllApps = onUnhideAllApps,
                                permissionsSnapshot = permissionsSnapshot,
                                onRefreshPermissions = refreshPermissions,
                                onRequestRuntimePermission = requestRuntimePermission,
                                onOpenWidgetPicker = onOpenWidgetPicker,
                                onUnpinTile = onUnpinTile
                            )
                            Spacer(Modifier.height(28.dp))
                        }
                    }
                }
            }
        }

        // Pin Website Shortcut In-Window Modal
        if (showPinWebsiteDialog) {
            var title by remember { mutableStateOf("") }
            var url by remember { mutableStateOf("https://") }
            SettingsModalContainer(accent = accent, onDismiss = { showPinWebsiteDialog = false }) {
                Text("PIN WEBSITE TO START", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tile title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Website URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { showPinWebsiteDialog = false }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .background(accent, RectangleShape)
                            .clickable {
                                if (url.isNotBlank()) {
                                    onPinWebsite(title, url)
                                    showPinWebsiteDialog = false
                                }
                            }
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Pin", color = onAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Export Backup JSON In-Window Modal
        if (backupJsonDialogContent != null) {
            SettingsModalContainer(accent = accent, onDismiss = onDismissBackupDialog) {
                Text("START LAYOUT BACKUP JSON", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(MaterialTheme.colorScheme.background, RectangleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = backupJsonDialogContent,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { clipboard.setText(AnnotatedString(backupJsonDialogContent)) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Copy", color = accent, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .background(accent, RectangleShape)
                            .clickable(onClick = onDismissBackupDialog)
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Close", color = onAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Import Backup JSON In-Window Modal
        if (showImportDialog) {
            var jsonInput by remember { mutableStateOf("") }
            SettingsModalContainer(accent = accent, onDismiss = { showImportDialog = false }) {
                Text("RESTORE START LAYOUT JSON", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("Paste exported JSON") },
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { showImportDialog = false }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .background(accent, RectangleShape)
                            .clickable {
                                onImportBackup(jsonInput)
                                showImportDialog = false
                            }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Restore", color = onAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsModalContainer(
    accent: Color,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                .border(1.dp, accent, RectangleShape)
                .clickable(enabled = false) {}
                .padding(16.dp)
        ) {
            content()
        }
    }
}

package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.data.repository.PhotoTileRepository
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.icon.TileIconCache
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
 * Authentic Windows 10 Mobile (Creators Update) hierarchical Settings Hub:
 * - Level 0 (Home): "Settings" title, "Find a setting" search bar, and categorized list with accent line icons + gray subcategory summaries
 * - Level 1 (Category): Drill-down list of subcategories inside the chosen category
 * - Level 2 (Subcategory): Focused Metro detail page with category breadcrumb and smooth slide transitions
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
    onUnhideAllApps: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val accent = Color(settings.accentColorHex)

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
    ) { /* LiveTileRepository queries CalendarContract automatically once granted */ }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onContactsPermissionUpdated() }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> onLocationPermissionUpdated(granted) }

    val windowsStatusBarHeight = rememberWindowsStatusBarHeight()

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .metroTopBarPadding(
                    useWindowsStatusBar = settings.showWindowsStatusBar,
                    windowsStatusBarHeight = windowsStatusBarHeight
                )
                .navigationBarsPadding()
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
                                fontSize = 24.sp,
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
                                fontSize = 22.sp,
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
                                fontSize = 22.sp,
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
                            installedIconPacks = installedIconPacks,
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
                                .padding(horizontal = 18.dp, vertical = 16.dp)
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
                                hasContactsPermission = hasContactsPermission,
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
                                hasLocationPermission = hasLocationPermission,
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
                                onUnhideAllApps = onUnhideAllApps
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { showPinWebsiteDialog = false }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                        .border(1.dp, accent, RectangleShape)
                        .clickable(enabled = false) {}
                        .padding(16.dp)
                ) {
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
                        Text(
                            text = "Cancel",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clickable { showPinWebsiteDialog = false }
                                .padding(12.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(accent, RectangleShape)
                                .clickable {
                                    if (url.isNotBlank()) {
                                        onPinWebsite(title, url)
                                        showPinWebsiteDialog = false
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        ) {
                            Text("Pin", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Export Backup JSON In-Window Modal
        if (backupJsonDialogContent != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(onClick = onDismissBackupDialog)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                        .border(1.dp, accent, RectangleShape)
                        .clickable(enabled = false) {}
                        .padding(16.dp)
                ) {
                    Text("START LAYOUT BACKUP JSON", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .background(MaterialTheme.colorScheme.background, RectangleShape)
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp)
                    ) {
                        Text(
                            text = backupJsonDialogContent,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            text = "Copy",
                            color = accent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { clipboard.setText(AnnotatedString(backupJsonDialogContent)) }
                                .padding(12.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(accent, RectangleShape)
                                .clickable(onClick = onDismissBackupDialog)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text("Close", color = Color.White)
                        }
                    }
                }
            }
        }

        // Import Backup JSON In-Window Modal
        if (showImportDialog) {
            var jsonInput by remember { mutableStateOf("") }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { showImportDialog = false }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                        .border(1.dp, accent, RectangleShape)
                        .clickable(enabled = false) {}
                        .padding(16.dp)
                ) {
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
                        Text(
                            text = "Cancel",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clickable { showImportDialog = false }
                                .padding(12.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(accent, RectangleShape)
                                .clickable {
                                    onImportBackup(jsonInput)
                                    showImportDialog = false
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text("Restore", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Windows 10 Mobile Settings Home screen:
 * Top "Find a setting" outlined box + categorized icon/title/subtitle list.
 */
@Composable
private fun SettingsHomeHub(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    accent: Color,
    onSelectCategory: (SettingsCategory) -> Unit,
    onSelectSearchResult: (SettingsSubcategory) -> Unit
) {
    val searchResults = remember(searchQuery) { SettingsSearchIndex.search(searchQuery) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Authentic Windows 10 Mobile "Find a setting" bordered input box
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RectangleShape)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Find a setting",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 15.sp
                    ),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_find_input")
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { onSearchQueryChange("") }
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Find a setting",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        if (searchQuery.isNotBlank()) {
            if (searchResults.isEmpty()) {
                Text(
                    text = "No matching settings for \"$searchQuery\"",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                searchResults.forEach { sub ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSearchResult(sub) }
                            .padding(vertical = 12.dp)
                            .testTag("settings_search_result_${sub.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = sub.icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sub.title,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "${sub.category.title} · ${sub.description}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            // Iconic Windows 10 Mobile Categories List
            SettingsCategory.entries.forEach { category ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCategory(category) }
                        .padding(vertical = 13.dp)
                        .testTag("settings_category_${category.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = category.title,
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category.title,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Normal
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = category.subtitle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (category == SettingsCategory.PERSONALIZATION) {
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .background(accent, RectangleShape)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

/**
 * Windows 10 Mobile Category Sub-list screen (e.g., Personalization -> Start, Colors).
 */
@Composable
private fun SettingsCategorySubList(
    category: SettingsCategory,
    settings: LauncherSettings,
    installedIconPacks: List<IconPackInfo>,
    accent: Color,
    onSelectSubcategory: (SettingsSubcategory) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (category == SettingsCategory.PERSONALIZATION) {
            val grouped = category.subcategories().groupBy { it.personalizationGroup }
            PersonalizationGroup.entries.forEachIndexed { groupIdx, group ->
                val items = grouped[group].orEmpty()
                if (items.isNotEmpty()) {
                    if (groupIdx > 0) {
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        text = group.title.uppercase(),
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    items.forEach { sub ->
                        SettingsSubcategoryRow(
                            sub = sub,
                            accent = accent,
                            statusBadge = personalizationStatusBadge(sub, settings, installedIconPacks),
                            showColorSwatch = sub == SettingsSubcategory.COLORS_THEME,
                            onClick = { onSelectSubcategory(sub) }
                        )
                    }
                }
            }
        } else {
            category.subcategories().forEach { sub ->
                SettingsSubcategoryRow(
                    sub = sub,
                    accent = accent,
                    statusBadge = null,
                    showColorSwatch = false,
                    onClick = { onSelectSubcategory(sub) }
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsSubcategoryRow(
    sub: SettingsSubcategory,
    accent: Color,
    statusBadge: String?,
    showColorSwatch: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp)
            .testTag("settings_subcategory_${sub.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = sub.icon,
            contentDescription = sub.title,
            tint = accent,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = sub.title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Normal
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = sub.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
            if (!statusBadge.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = statusBadge,
                    color = accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showColorSwatch) {
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(accent, RectangleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape)
            )
        }
    }
}

private fun personalizationStatusBadge(
    sub: SettingsSubcategory,
    settings: LauncherSettings,
    installedIconPacks: List<IconPackInfo>
): String = when (sub) {
    SettingsSubcategory.BACKGROUND_GLASS -> {
        val wp = when {
            !settings.showBackgroundPicture || settings.wallpaperMode == WallpaperMode.NONE -> "None"
            settings.wallpaperMode == WallpaperMode.SYSTEM_WALLPAPER -> "Android"
            settings.wallpaperMode == WallpaperMode.BUILTIN_HERO -> "Hero"
            settings.wallpaperMode == WallpaperMode.BUILTIN_AURORA -> "Aurora"
            settings.wallpaperMode == WallpaperMode.BUILTIN_SUNSET -> "Sunset"
            else -> "Custom"
        }
        if (settings.glassModeEnabled) "$wp · Blur ${(settings.glassIntensity * 100).toInt()}%" else wp
    }
    SettingsSubcategory.COLORS_THEME -> {
        val themeLabel = settings.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }
        val accentLabel = if (settings.useDynamicAccentColor) "Dynamic" else "Manual"
        "$themeLabel · $accentLabel"
    }
    SettingsSubcategory.START_LAYOUT -> {
        val cols = "${settings.mediumColumns} cols"
        val opacity = if (settings.transparentTiles) "${(settings.tileOpacity * 100).toInt()}% opacity" else "Solid"
        val labels = if (settings.hideLabelsOnSmallTiles) "No 1×1 labels" else "All labels"
        "$cols · $opacity · $labels"
    }
    SettingsSubcategory.ICON_PACKS -> {
        val packName = if (settings.iconPackPackage.isNullOrBlank()) {
            "System"
        } else {
            installedIconPacks.firstOrNull { it.packageName == settings.iconPackPackage }?.label
                ?: settings.iconPackPackage.substringAfterLast('.')
        }
        if (settings.monochromeIcons) "$packName · Mono (${settings.monochromeIconStyle.displayName})" else packName
    }
    SettingsSubcategory.ICON_SIZES -> {
        "S ${(settings.smallTileIconScale * 100).toInt()}% · M ${(settings.mediumTileIconScale * 100).toInt()}% · W ${(settings.wideTileIconScale * 100).toInt()}% · L ${(settings.largeTileIconScale * 100).toInt()}%"
    }
    else -> ""
}

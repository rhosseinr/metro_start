package com.example.ui.state

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.icon.TileIconCache
import com.example.data.preferences.LauncherSettingsStore
import com.example.data.repository.ContactsRepository
import com.example.data.repository.DefaultAppCategory
import com.example.data.repository.InstalledAppsRepository
import com.example.data.repository.LiveTileRepository
import com.example.data.repository.PhotoTileRepository
import com.example.data.repository.StartLayoutRepository
import com.example.data.repository.WeatherLocationNotice
import com.example.data.weather.CitySearchResult
import com.example.data.weather.WeatherSnapshot
import com.example.ui.screens.SettingsSubcategory
import com.example.domain.engine.AppListGroupingEngine
import com.example.domain.engine.FuzzyAppSearchEngine
import com.example.domain.engine.GroupedAppList
import com.example.domain.engine.LiveTileScheduler
import com.example.domain.model.AppEntry
import com.example.domain.model.ContactPreviewItem
import com.example.domain.model.FolderPreviewStyle
import com.example.domain.model.IconPackInfo
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.NotificationCategory
import com.example.domain.model.NotificationGroup
import com.example.domain.model.QuickActionState
import com.example.domain.model.QuickActionType
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType
import com.example.domain.model.UnreadSummary
import com.example.service.NotificationBridge
import com.example.service.QuickActionsController
import com.example.service.ScreenLockAccessibilityService
import com.example.widget.MetroWidgetHost
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ActiveOverlay {
    NONE,
    ACTION_CENTER,
    SETTINGS,
    ONBOARDING,
    JUMP_LIST,
    WIDGET_PICKER
}

@Immutable
data class LauncherUiState(
    val tiles: List<TileItem> = emptyList(),
    val installedApps: List<AppEntry> = emptyList(),
    val hiddenApps: List<AppEntry> = emptyList(),
    val recentlyAddedApps: List<AppEntry> = emptyList(),
    val groupedApps: GroupedAppList = GroupedAppList(emptyList(), emptyList()),
    val filteredApps: List<AppEntry> = emptyList(),
    val pinnedAppKeys: Set<String> = emptySet(),
    val searchQuery: String = "",
    val settings: LauncherSettings = LauncherSettings(),
    val livePayloads: Map<String, LiveTilePayload> = emptyMap(),
    val tilePhases: Map<String, Int> = emptyMap(),
    val isEditMode: Boolean = false,
    val selectedTileId: String? = null,
    val expandedFolderId: String? = null,
    val customizingTile: TileItem? = null,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val notificationGroups: List<NotificationGroup> = emptyList(),
    val unreadSummary: UnreadSummary = UnreadSummary(),
    val isNotificationAccessEnabled: Boolean = false,
    val quickActions: List<QuickActionState> = emptyList(),
    val isLaunchingApp: Boolean = false,
    val turnstileReturnToken: Int = 0,
    val statusBannerMessage: String? = null,
    val backupJsonDialogContent: String? = null,
    val contacts: List<ContactPreviewItem> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val isGooglePhotosInstalled: Boolean = false,
    val isImportingPhotos: Boolean = false,
    val initialSettingsSubcategory: SettingsSubcategory? = null,
    val weatherSnapshot: WeatherSnapshot? = null,
    val hasLocationPermission: Boolean = false,
    val isLocationServiceEnabled: Boolean = false,
    val isRefreshingWeather: Boolean = false,
    val citySearchResults: List<CitySearchResult> = emptyList(),
    val isSearchingCities: Boolean = false,
    val installedIconPacks: List<IconPackInfo> = emptyList()
)

private data class LocalInteractionState(
    val searchQuery: String = "",
    val isEditMode: Boolean = false,
    val selectedTileId: String? = null,
    val expandedFolderId: String? = null,
    val customizingTileId: String? = null,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val isLaunchingApp: Boolean = false,
    val turnstileReturnToken: Int = 0,
    val statusBannerMessage: String? = null,
    val backupJsonDialogContent: String? = null,
    val quickActionRefreshTick: Int = 0,
    val isImportingPhotos: Boolean = false,
    val isGooglePhotosInstalled: Boolean = false,
    val initialSettingsSubcategory: SettingsSubcategory? = null,
    val hasLocationPermission: Boolean = false,
    val isLocationServiceEnabled: Boolean = false,
    val isRefreshingWeather: Boolean = false,
    val citySearchResults: List<CitySearchResult> = emptyList(),
    val isSearchingCities: Boolean = false,
    val installedIconPacks: List<IconPackInfo> = emptyList()
)

@HiltViewModel
class LauncherViewModel @Inject constructor(
    private val application: Application,
    private val startLayoutRepository: StartLayoutRepository,
    private val installedAppsRepository: InstalledAppsRepository,
    private val contactsRepository: ContactsRepository,
    private val photoTileRepository: PhotoTileRepository,
    private val liveTileRepository: LiveTileRepository,
    private val settingsStore: LauncherSettingsStore,
    private val liveTileScheduler: LiveTileScheduler,
    private val quickActionsController: QuickActionsController,
    val iconCache: TileIconCache,
    val widgetHost: MetroWidgetHost
) : ViewModel() {

    private val localState = MutableStateFlow(LocalInteractionState())

    private val coreDataFlow = combine(
        startLayoutRepository.startItemsFlow,
        installedAppsRepository.apps,
        settingsStore.settingsFlow,
        liveTileRepository.livePayloadsFlow,
        liveTileScheduler.tilePhases
    ) { tiles, apps, settings, payloads, phases ->
        CoreBundle(tiles, apps, settings, payloads, phases)
    }

    private val notifFlow = combine(
        NotificationBridge.notificationGroups,
        NotificationBridge.unreadSummary,
        NotificationBridge.isConnected,
        combine(
            quickActionsController.torchEnabled,
            contactsRepository.contacts,
            contactsRepository.hasPermission
        ) { _, contacts, hasContactsPermission -> contacts to hasContactsPermission }
    ) { groups, unreadSummary, connected, (contacts, hasContactsPermission) ->
        NotifBundle(groups, unreadSummary, connected, contacts, hasContactsPermission)
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        coreDataFlow,
        notifFlow,
        liveTileRepository.weatherSnapshotFlow,
        localState
    ) { core, notif, weatherSnapshot, local ->
        val hiddenKeys = core.settings.hiddenAppKeys
        val visibleApps = if (hiddenKeys.isEmpty()) {
            core.apps
        } else {
            core.apps.filterNot { it.componentKey in hiddenKeys || it.packageName in hiddenKeys }
        }
        val hiddenApps = if (hiddenKeys.isEmpty()) {
            emptyList()
        } else {
            core.apps
                .filter { it.componentKey in hiddenKeys || it.packageName in hiddenKeys }
                .sortedBy { it.label.lowercase() }
        }
        val grouped = AppListGroupingEngine.groupApps(visibleApps)
        val filtered = if (local.searchQuery.isBlank()) {
            visibleApps
        } else {
            FuzzyAppSearchEngine.search(visibleApps, local.searchQuery)
        }
        val recentlyAdded = visibleApps
            .filter { it.isRecentlyAdded }
            .sortedByDescending { it.installTimeMillis }
            .take(5)

        val customizing = local.customizingTileId?.let { targetId ->
            core.tiles.firstOrNull { it.id == targetId }
                ?: core.tiles.flatMap { it.folderChildren }.firstOrNull { it.id == targetId }
        }

        val quickActions = quickActionsController.readStates(core.settings.quickActionOrder)

        val effectiveOverlay = if (!core.settings.onboardingCompleted && local.activeOverlay == ActiveOverlay.NONE) {
            ActiveOverlay.ONBOARDING
        } else {
            local.activeOverlay
        }

        val pinnedKeys = buildSet {
            core.tiles.forEach { tile ->
                val candidates = if (tile.isFolder) tile.folderChildren else listOf(tile)
                candidates.forEach { candidate ->
                    if (!candidate.isFolder &&
                        candidate.tileType != TileType.WEBSITE &&
                        candidate.tileType != TileType.WIDGET &&
                        candidate.packageName.isNotBlank() &&
                        !candidate.packageName.startsWith("builtin.")
                    ) {
                        if (candidate.className.isNotBlank()) {
                            add("${candidate.packageName}/${candidate.className}")
                        } else {
                            add("${candidate.packageName}/*")
                        }
                    }
                }
            }
        }

        LauncherUiState(
            tiles = core.tiles,
            installedApps = core.apps,
            hiddenApps = hiddenApps,
            recentlyAddedApps = recentlyAdded,
            groupedApps = grouped,
            filteredApps = filtered,
            pinnedAppKeys = pinnedKeys,
            searchQuery = local.searchQuery,
            settings = core.settings,
            livePayloads = core.payloads,
            tilePhases = core.phases,
            isEditMode = local.isEditMode,
            selectedTileId = local.selectedTileId,
            expandedFolderId = local.expandedFolderId,
            customizingTile = customizing,
            activeOverlay = effectiveOverlay,
            notificationGroups = notif.groups,
            unreadSummary = notif.unreadSummary,
            isNotificationAccessEnabled = notif.connected,
            quickActions = quickActions,
            isLaunchingApp = local.isLaunchingApp,
            turnstileReturnToken = local.turnstileReturnToken,
            statusBannerMessage = local.statusBannerMessage,
            backupJsonDialogContent = local.backupJsonDialogContent,
            contacts = notif.contacts,
            hasContactsPermission = notif.hasContactsPermission,
            isGooglePhotosInstalled = local.isGooglePhotosInstalled,
            isImportingPhotos = local.isImportingPhotos,
            initialSettingsSubcategory = local.initialSettingsSubcategory,
            weatherSnapshot = weatherSnapshot,
            hasLocationPermission = local.hasLocationPermission,
            isLocationServiceEnabled = local.isLocationServiceEnabled,
            isRefreshingWeather = local.isRefreshingWeather,
            citySearchResults = local.citySearchResults,
            isSearchingCities = local.isSearchingCities,
            installedIconPacks = local.installedIconPacks
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LauncherUiState()
    )

    init {
        liveTileScheduler.start(viewModelScope)

        // Wait for real installed app scan before seeding default Windows 10 Mobile layout
        viewModelScope.launch {
            installedAppsRepository.isInitialScanComplete.first { it }
            val apps = installedAppsRepository.apps.value
            startLayoutRepository.ensureDefaultLayoutSeeded(apps)
            refreshGooglePhotosStatusAndPrune()
            refreshIconPacks()
            liveTileRepository.refreshWeatherNow()
        }

        // Re-link any still-unbound default tiles whenever installed apps change
        viewModelScope.launch {
            installedAppsRepository.apps.collect { apps ->
                if (apps.isNotEmpty() && installedAppsRepository.isInitialScanComplete.value) {
                    startLayoutRepository.relinkUnboundDefaultTiles(apps)
                    localState.update {
                        it.copy(isGooglePhotosInstalled = photoTileRepository.isGooglePhotosInstalled())
                    }
                }
            }
        }

        // Sync scheduler configuration with persisted settings
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { settings ->
                liveTileScheduler.updateConfig(
                    liveTilesEnabled = settings.liveTilesEnabled,
                    speed = settings.liveTileSpeed,
                    performanceMode = settings.performanceMode,
                    overrideBatterySaver = settings.overrideBatterySaverAnimations
                )
            }
        }
    }

    fun onLauncherResumed(isPowerSave: Boolean) {
        liveTileScheduler.updateVisibility(true)
        liveTileScheduler.updateScreenState(true)
        liveTileScheduler.updatePowerSaveMode(isPowerSave)
        contactsRepository.refresh()
        refreshIconPacks()
        localState.update {
            it.copy(
                isLaunchingApp = false,
                turnstileReturnToken = it.turnstileReturnToken + 1,
                quickActionRefreshTick = it.quickActionRefreshTick + 1,
                isGooglePhotosInstalled = photoTileRepository.isGooglePhotosInstalled(),
                hasLocationPermission = liveTileRepository.hasLocationPermission(),
                isLocationServiceEnabled = liveTileRepository.isLocationServiceEnabled()
            )
        }
    }

    fun onContactsPermissionUpdated() {
        contactsRepository.refresh()
    }

    fun refreshIconPacks(showFeedback: Boolean = false) {
        viewModelScope.launch {
            val packs = iconCache.discoverIconPacks()
            localState.update { it.copy(installedIconPacks = packs) }
            val currentPack = settingsStore.settingsFlow.first().iconPackPackage
            if (!currentPack.isNullOrBlank() && !iconCache.isPackInstalled(currentPack)) {
                settingsStore.update { it.copy(iconPackPackage = null) }
                iconCache.clearAll()
            }
            if (showFeedback) {
                if (packs.isEmpty()) {
                    showBanner("No compatible icon packs found")
                } else {
                    showBanner("Found ${packs.size} icon pack(s)")
                }
            }
        }
    }

    fun selectIconPack(packageName: String?) {
        viewModelScope.launch {
            val normalized = packageName?.takeIf { it.isNotBlank() }
            settingsStore.update { it.copy(iconPackPackage = normalized) }
            if (normalized == null) {
                showBanner("Using system default icons")
            } else {
                val label = localState.value.installedIconPacks
                    .firstOrNull { it.packageName == normalized }?.label ?: normalized
                showBanner("Applied icon pack: $label")
            }
        }
    }

    fun openContactsApp() {
        if (!installedAppsRepository.launchCategoryFallback(DefaultAppCategory.CONTACTS)) {
            showBanner("Could not find a Contacts app")
        }
    }

    fun openGooglePhotosApp() {
        if (!installedAppsRepository.launchGooglePhotosOrGallery()) {
            showBanner("Could not find Google Photos")
        }
    }

    fun openPhotosTileSettings() {
        localState.update {
            it.copy(
                activeOverlay = ActiveOverlay.SETTINGS,
                initialSettingsSubcategory = SettingsSubcategory.PHOTOS_TILE,
                quickActionRefreshTick = it.quickActionRefreshTick + 1
            )
        }
    }

    fun openWeatherTileSettings() {
        localState.update {
            it.copy(
                activeOverlay = ActiveOverlay.SETTINGS,
                initialSettingsSubcategory = SettingsSubcategory.WEATHER_TILE,
                hasLocationPermission = liveTileRepository.hasLocationPermission(),
                isLocationServiceEnabled = liveTileRepository.isLocationServiceEnabled(),
                quickActionRefreshTick = it.quickActionRefreshTick + 1
            )
        }
    }

    fun openPinShortcutsSettings() {
        localState.update {
            it.copy(
                activeOverlay = ActiveOverlay.SETTINGS,
                initialSettingsSubcategory = SettingsSubcategory.PIN_SHORTCUTS,
                quickActionRefreshTick = it.quickActionRefreshTick + 1
            )
        }
    }

    fun openWidgetPicker() {
        localState.update {
            it.copy(
                isEditMode = false,
                selectedTileId = null,
                expandedFolderId = null,
                activeOverlay = ActiveOverlay.WIDGET_PICKER
            )
        }
    }

    fun showWidgetFeedback(message: String) {
        showBanner(message)
    }

    fun onLocationPermissionUpdated(granted: Boolean) {
        localState.update {
            it.copy(
                hasLocationPermission = granted || liveTileRepository.hasLocationPermission(),
                isLocationServiceEnabled = liveTileRepository.isLocationServiceEnabled()
            )
        }
        if (granted) {
            setWeatherUseDeviceLocation(true)
        } else {
            showBanner(application.getString(R.string.weather_banner_perm_denied))
        }
    }

    fun setWeatherUseDeviceLocation(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.update { it.copy(weatherUseDeviceLocation = enabled) }
            localState.update {
                it.copy(
                    hasLocationPermission = liveTileRepository.hasLocationPermission(),
                    isLocationServiceEnabled = liveTileRepository.isLocationServiceEnabled()
                )
            }
            if (enabled) {
                refreshWeatherNow(forceDeviceLocation = true)
            }
        }
    }

    fun refreshWeatherNow(forceDeviceLocation: Boolean = false) {
        if (localState.value.isRefreshingWeather) return
        viewModelScope.launch {
            localState.update {
                it.copy(
                    isRefreshingWeather = true,
                    hasLocationPermission = liveTileRepository.hasLocationPermission(),
                    isLocationServiceEnabled = liveTileRepository.isLocationServiceEnabled()
                )
            }
            showBanner(application.getString(R.string.weather_refreshing))
            val outcome = liveTileRepository.refreshWeatherNow(forceDeviceLocation = forceDeviceLocation)
            localState.update {
                it.copy(
                    isRefreshingWeather = false,
                    hasLocationPermission = liveTileRepository.hasLocationPermission(),
                    isLocationServiceEnabled = liveTileRepository.isLocationServiceEnabled()
                )
            }
            when {
                outcome.networkFailed -> showBanner(application.getString(R.string.weather_banner_offline))
                outcome.locationNotice == WeatherLocationNotice.LOCATION_UPDATED && outcome.snapshot != null ->
                    showBanner(application.getString(R.string.weather_banner_location_updated, outcome.snapshot.city))
                outcome.locationNotice == WeatherLocationNotice.PERMISSION_DENIED ->
                    showBanner(application.getString(R.string.weather_banner_perm_denied))
                outcome.locationNotice == WeatherLocationNotice.LOCATION_DISABLED ->
                    showBanner(application.getString(R.string.weather_banner_loc_disabled))
                outcome.locationNotice == WeatherLocationNotice.LOCATION_UNAVAILABLE ->
                    showBanner(application.getString(R.string.weather_banner_loc_unavailable))
                else -> showBanner(application.getString(R.string.weather_banner_updated))
            }
        }
    }

    fun searchWeatherCities(query: String) {
        if (query.trim().length < 2) {
            localState.update { it.copy(citySearchResults = emptyList(), isSearchingCities = false) }
            return
        }
        viewModelScope.launch {
            localState.update { it.copy(isSearchingCities = true) }
            val result = liveTileRepository.searchWeatherCities(query)
            localState.update {
                it.copy(
                    isSearchingCities = false,
                    citySearchResults = result.getOrDefault(emptyList())
                )
            }
        }
    }

    fun clearWeatherCitySearch() {
        localState.update { it.copy(citySearchResults = emptyList(), isSearchingCities = false) }
    }

    fun importLivePhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val current = settingsStore.settingsFlow.first().photoTileUris
            if (current.size >= PhotoTileRepository.MAX_STORED_PHOTOS) {
                showBanner(
                    application.getString(
                        R.string.photos_tile_limit_reached,
                        PhotoTileRepository.MAX_STORED_PHOTOS
                    )
                )
                return@launch
            }
            localState.update { it.copy(isImportingPhotos = true) }
            val result = photoTileRepository.importPickedPhotos(
                uris = uris,
                existingUris = current,
                maxTotalPhotos = PhotoTileRepository.MAX_STORED_PHOTOS
            )
            if (result.addedUris.isNotEmpty()) {
                settingsStore.update { settings ->
                    settings.copy(photoTileUris = settings.photoTileUris + result.addedUris)
                }
                showBanner(
                    application.getString(R.string.photos_tile_banner_added, result.addedUris.size)
                )
            } else if (result.skippedDuplicates > 0) {
                showBanner(application.getString(R.string.photos_tile_banner_duplicates))
            } else if (result.failedCount > 0) {
                showBanner(application.getString(R.string.photos_tile_banner_failed))
            }
            localState.update { it.copy(isImportingPhotos = false) }
        }
    }

    fun removeLivePhoto(uriString: String) {
        viewModelScope.launch {
            settingsStore.update { current ->
                current.copy(photoTileUris = current.photoTileUris.filterNot { it == uriString })
            }
            photoTileRepository.deleteLocalPhoto(uriString)
        }
    }

    fun clearLivePhotos() {
        viewModelScope.launch {
            settingsStore.update { it.copy(photoTileUris = emptyList()) }
            photoTileRepository.clearAllLocalPhotos()
            showBanner(application.getString(R.string.photos_tile_banner_cleared))
        }
    }

    private suspend fun refreshGooglePhotosStatusAndPrune() {
        val installed = photoTileRepository.isGooglePhotosInstalled()
        localState.update { it.copy(isGooglePhotosInstalled = installed) }
        val current = settingsStore.settingsFlow.first().photoTileUris
        if (current.isNotEmpty()) {
            val readable = photoTileRepository.filterReadableUris(current)
            if (readable.size != current.size) {
                settingsStore.update { it.copy(photoTileUris = readable) }
            }
        }
    }

    fun onLauncherPaused() {
        liveTileScheduler.updateVisibility(false)
    }

    fun onScreenStateChanged(screenOn: Boolean) {
        liveTileScheduler.updateScreenState(screenOn)
    }

    fun onPowerSaveChanged(powerSave: Boolean) {
        liveTileScheduler.updatePowerSaveMode(powerSave)
    }

    fun onVisibleTilesChanged(ids: Set<String>) {
        liveTileScheduler.setVisibleTiles(ids)
    }

    fun enterEditMode(tileId: String) {
        localState.update {
            it.copy(
                isEditMode = true,
                selectedTileId = tileId
            )
        }
    }

    fun exitEditMode() {
        localState.update {
            it.copy(
                isEditMode = false,
                selectedTileId = null
            )
        }
    }

    fun selectTileInEditMode(tileId: String?) {
        localState.update { it.copy(selectedTileId = tileId) }
    }

    fun toggleFolderExpanded(folderId: String) {
        localState.update {
            it.copy(expandedFolderId = if (it.expandedFolderId == folderId) null else folderId)
        }
    }

    fun collapseFolder() {
        localState.update { it.copy(expandedFolderId = null) }
    }

    fun openTileCustomization(tileId: String) {
        localState.update { it.copy(customizingTileId = tileId) }
    }

    fun closeTileCustomization() {
        localState.update { it.copy(customizingTileId = null) }
    }

    fun onTileTapped(tile: TileItem) {
        if (localState.value.isEditMode) {
            selectTileInEditMode(tile.id)
            return
        }
        if (tile.isFolder) {
            toggleFolderExpanded(tile.id)
            return
        }

        // Default Settings tile opens MetroStart's own Settings screen
        if (tile.id == "default_settings" || tile.packageName == "builtin.settings") {
            openOverlay(ActiveOverlay.SETTINGS)
            return
        }

        when (tile.tileType) {
            TileType.WIDGET -> {
                // Interactive widgets handle their own internal clicks; only missing widgets open customize.
                if (widgetHost.getProviderInfo(tile.widgetId) == null) {
                    openTileCustomization(tile.id)
                }
            }
            TileType.WEBSITE -> {
                tile.uri?.let { installedAppsRepository.openWebsite(it) }
            }
            TileType.WEATHER -> {
                refreshWeatherNow(forceDeviceLocation = false)
            }
            TileType.PHOTOS -> {
                if (photoTileRepository.isGooglePhotosInstalled()) {
                    if (!installedAppsRepository.launchGooglePhotosOrGallery()) {
                        openPhotosTileSettings()
                    }
                    return
                }
                if (tile.packageName.isNotBlank() && !tile.packageName.startsWith("builtin.")) {
                    launchWithTurnstile(tile.packageName, tile.className, fallbackCategory = DefaultAppCategory.GALLERY)
                } else if (!installedAppsRepository.launchCategoryFallback(DefaultAppCategory.GALLERY)) {
                    openPhotosTileSettings()
                }
            }
            else -> {
                val category = DefaultAppCategory.fromPackageOrType(tile.id, tile.packageName)
                if (tile.packageName.isBlank() || tile.packageName.startsWith("builtin.")) {
                    if (category != null && installedAppsRepository.launchCategoryFallback(category)) {
                        return
                    }
                    showBanner("Could not find an app for ${tile.label}")
                    return
                }
                launchWithTurnstile(tile.packageName, tile.className, fallbackCategory = category)
            }
        }
    }

    fun onAppTapped(app: AppEntry) {
        launchWithTurnstile(app.packageName, app.className)
    }

    private fun launchWithTurnstile(
        packageName: String,
        className: String,
        fallbackCategory: DefaultAppCategory? = null
    ) {
        val perfMode = uiState.value.settings.performanceMode
        if (perfMode) {
            val launched = installedAppsRepository.launchApp(packageName, className)
            if (!launched && fallbackCategory != null) {
                installedAppsRepository.launchCategoryFallback(fallbackCategory)
            }
            return
        }
        viewModelScope.launch {
            localState.update { it.copy(isLaunchingApp = true) }
            delay(175L)
            val launched = installedAppsRepository.launchApp(packageName, className)
                || (fallbackCategory != null && installedAppsRepository.launchCategoryFallback(fallbackCategory))
            if (!launched) {
                localState.update { it.copy(isLaunchingApp = false) }
                showBanner("Could not launch app")
            }
        }
    }

    fun pinAppToStart(app: AppEntry) {
        viewModelScope.launch {
            startLayoutRepository.pinApp(app)
            showBanner("Pinned ${app.label} to Start")
        }
    }

    fun unpinAppFromStart(app: AppEntry) {
        viewModelScope.launch {
            startLayoutRepository.unpinApp(app)
            val expanded = localState.value.expandedFolderId
            if (expanded != null && uiState.value.tiles.none { it.id == expanded }) {
                collapseFolder()
            }
            showBanner("Unpinned ${app.label} from Start")
        }
    }

    fun pinWebsiteToStart(title: String, url: String, colorHex: Long? = null) {
        viewModelScope.launch {
            startLayoutRepository.pinWebsite(title, url, colorHex)
            showBanner("Pinned website to Start")
        }
    }

    fun pinWidgetToStart(widgetId: Int, label: String, size: TileSize = TileSize.FULL_WIDE) {
        viewModelScope.launch {
            startLayoutRepository.pinWidget(widgetId, label, size = size)
            if (localState.value.activeOverlay == ActiveOverlay.WIDGET_PICKER) {
                closeOverlay()
            }
            showBanner(application.getString(R.string.widget_added_banner, label.ifBlank { "Widget" }))
        }
    }

    fun unpinTile(tileId: String) {
        viewModelScope.launch {
            val existing = uiState.value.tiles.find { it.id == tileId }
            if (existing?.tileType == TileType.WIDGET && existing.widgetId >= 0) {
                widgetHost.deleteWidgetId(existing.widgetId)
            }
            startLayoutRepository.unpinTile(tileId)
            if (localState.value.expandedFolderId == tileId) {
                collapseFolder()
            }
        }
    }

    fun resizeTile(tileId: String, newSize: TileSize) {
        viewModelScope.launch {
            startLayoutRepository.resizeTile(tileId, newSize)
        }
    }

    fun moveTile(draggedId: String, targetRow: Int, targetCol: Int) {
        viewModelScope.launch {
            startLayoutRepository.moveTile(draggedId, targetRow, targetCol)
        }
    }

    fun dropTileIntoFolder(draggedId: String, targetId: String) {
        viewModelScope.launch {
            startLayoutRepository.dropTileIntoFolder(draggedId, targetId)
            showBanner("Created folder")
        }
    }

    fun removeTileFromFolder(folderId: String, childTileId: String) {
        viewModelScope.launch {
            val priorFolder = uiState.value.tiles.firstOrNull { it.id == folderId }
            val childLabel = priorFolder
                ?.folderChildren
                ?.firstOrNull { it.id == childTileId }
                ?.label
            startLayoutRepository.removeTileFromFolder(folderId, childTileId)
            if (localState.value.expandedFolderId == folderId &&
                (priorFolder == null || priorFolder.folderChildren.size <= 2)
            ) {
                collapseFolder()
            }
            if (childLabel != null) {
                showBanner(application.getString(R.string.folder_app_ungrouped_banner, childLabel))
            }
        }
    }

    fun ungroupFolder(folderId: String) {
        viewModelScope.launch {
            val folderLabel = uiState.value.tiles
                .firstOrNull { it.id == folderId && it.isFolder }
                ?.label
                ?: application.getString(R.string.folder_default_name)
            startLayoutRepository.ungroupFolder(folderId)
            if (localState.value.expandedFolderId == folderId) {
                collapseFolder()
            }
            if (localState.value.selectedTileId == folderId) {
                selectTileInEditMode(null)
            }
            showBanner(application.getString(R.string.folder_ungrouped_banner, folderLabel))
        }
    }

    fun hideAppFromAllApps(app: AppEntry) {
        viewModelScope.launch {
            settingsStore.update { current ->
                current.copy(hiddenAppKeys = current.hiddenAppKeys + app.componentKey)
            }
            showBanner(application.getString(R.string.hidden_app_banner, app.label))
        }
    }

    fun unhideAppInAllApps(app: AppEntry) {
        viewModelScope.launch {
            settingsStore.update { current ->
                current.copy(
                    hiddenAppKeys = current.hiddenAppKeys - app.componentKey - app.packageName
                )
            }
            showBanner(application.getString(R.string.unhidden_app_banner, app.label))
        }
    }

    fun unhideAllApps() {
        viewModelScope.launch {
            settingsStore.update { current ->
                current.copy(hiddenAppKeys = emptySet())
            }
            showBanner(application.getString(R.string.unhidden_all_apps_banner))
        }
    }

    fun reorderFolderChild(folderId: String, childTileId: String, targetIndex: Int) {
        viewModelScope.launch {
            startLayoutRepository.reorderFolderChild(folderId, childTileId, targetIndex)
        }
    }

    fun renameTileOrFolder(id: String, newLabel: String) {
        viewModelScope.launch {
            startLayoutRepository.renameTileOrFolder(id, newLabel)
        }
    }

    fun saveTileCustomization(
        id: String,
        label: String,
        customColorHex: Long?,
        liveTileEnabled: Boolean,
        folderPreviewStyle: FolderPreviewStyle? = null,
        folderPreviewUseChildColors: Boolean? = null
    ) {
        viewModelScope.launch {
            startLayoutRepository.updateTileCustomization(
                id = id,
                customColorHex = customColorHex,
                liveTileEnabled = liveTileEnabled,
                label = label,
                folderPreviewStyle = folderPreviewStyle,
                folderPreviewUseChildColors = folderPreviewUseChildColors
            )
            closeTileCustomization()
        }
    }

    fun setTileLiveEnabled(tileId: String, enabled: Boolean) {
        viewModelScope.launch {
            startLayoutRepository.setTileLiveEnabled(tileId, enabled)
        }
    }

    fun resetAllTileColors() {
        viewModelScope.launch {
            startLayoutRepository.clearAllCustomTileColors()
            showBanner("All tiles now use the selected accent color")
        }
    }

    fun openAppInfo(packageName: String) {
        if (packageName.isNotBlank() && !packageName.startsWith("builtin.")) {
            installedAppsRepository.openAppInfo(packageName)
        }
    }

    fun uninstallApp(packageName: String) {
        if (packageName.isNotBlank() && !packageName.startsWith("builtin.")) {
            installedAppsRepository.requestUninstall(packageName)
        }
    }

    fun onSearchQueryChanged(query: String) {
        localState.update { it.copy(searchQuery = query) }
    }

    fun openOverlay(overlay: ActiveOverlay) {
        localState.update {
            it.copy(
                activeOverlay = overlay,
                initialSettingsSubcategory = null,
                quickActionRefreshTick = it.quickActionRefreshTick + 1
            )
        }
    }

    fun closeOverlay() {
        localState.update {
            it.copy(
                activeOverlay = ActiveOverlay.NONE,
                initialSettingsSubcategory = null
            )
        }
    }

    fun onQuickActionClick(type: QuickActionType) {
        val message = quickActionsController.executeAction(type) {
            openOverlay(ActiveOverlay.SETTINGS)
        }
        localState.update { it.copy(quickActionRefreshTick = it.quickActionRefreshTick + 1) }
        if (message != null) showBanner(message)
    }

    fun reorderQuickAction(type: QuickActionType, moveUp: Boolean) {
        viewModelScope.launch {
            settingsStore.update { current ->
                val list = current.quickActionOrder.toMutableList()
                val idx = list.indexOf(type)
                if (idx >= 0) {
                    val target = if (moveUp) (idx - 1).coerceAtLeast(0) else (idx + 1).coerceAtMost(list.lastIndex)
                    val item = list.removeAt(idx)
                    list.add(target, item)
                }
                current.copy(quickActionOrder = list)
            }
        }
    }

    fun dismissNotification(key: String) {
        NotificationBridge.dismissNotification(key)
    }

    fun clearNotificationsForCategory(category: NotificationCategory) {
        val keys = uiState.value.notificationGroups
            .flatMap { it.notifications }
            .filter { it.isClearable && it.category == category }
            .map { it.key }
        if (keys.isNotEmpty()) {
            NotificationBridge.dismissNotifications(keys)
        }
    }

    fun clearAllNotifications() {
        NotificationBridge.clearAllNotifications()
    }

    fun openNotificationApp(packageName: String) {
        if (packageName.isBlank() || packageName.startsWith("builtin.")) return
        closeOverlay()
        val launched = installedAppsRepository.launchApp(packageName, "")
        if (!launched) {
            showBanner("Could not open app")
        }
    }

    fun onDoubleTapEmptyStartSpace() {
        if (!uiState.value.settings.doubleTapToLock) return
        if (!ScreenLockAccessibilityService.lockScreen()) {
            showBanner("Enable MetroStart Accessibility service in Settings for double-tap lock")
        }
    }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch {
            settingsStore.update(transform)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsStore.update { it.copy(onboardingCompleted = true) }
            closeOverlay()
        }
    }

    fun updateWeatherLocation(city: String, lat: Double, lon: Double) {
        viewModelScope.launch {
            settingsStore.update {
                it.copy(
                    weatherCity = city,
                    weatherLat = lat,
                    weatherLon = lon,
                    weatherUseDeviceLocation = false
                )
            }
            liveTileRepository.refreshWeatherNow(forceDeviceLocation = false)
            showBanner("Weather set to $city")
        }
    }

    fun resetStartLayout() {
        viewModelScope.launch {
            uiState.value.tiles.forEach { tile ->
                if (tile.tileType == TileType.WIDGET && tile.widgetId >= 0) {
                    widgetHost.deleteWidgetId(tile.widgetId)
                }
            }
            startLayoutRepository.resetToDefaultLayout(uiState.value.installedApps)
            collapseFolder()
            exitEditMode()
            showBanner("Start layout reset to Windows 10 Mobile defaults")
        }
    }

    fun exportLayoutBackup() {
        viewModelScope.launch {
            val json = startLayoutRepository.exportLayoutJson()
            localState.update { it.copy(backupJsonDialogContent = json) }
        }
    }

    fun dismissBackupDialog() {
        localState.update { it.copy(backupJsonDialogContent = null) }
    }

    fun importLayoutBackup(rawJson: String) {
        viewModelScope.launch {
            val res = startLayoutRepository.importLayoutJson(rawJson)
            if (res.isSuccess) {
                showBanner("Start layout restored from JSON")
                dismissBackupDialog()
            } else {
                showBanner("Invalid backup JSON: ${res.exceptionOrNull()?.message ?: "parse error"}")
            }
        }
    }

    fun clearStatusBanner() {
        localState.update { it.copy(statusBannerMessage = null) }
    }

    private fun showBanner(message: String) {
        localState.update { it.copy(statusBannerMessage = message) }
        viewModelScope.launch {
            delay(3000L)
            localState.update { current ->
                if (current.statusBannerMessage == message) current.copy(statusBannerMessage = null) else current
            }
        }
    }

    private data class CoreBundle(
        val tiles: List<TileItem>,
        val apps: List<AppEntry>,
        val settings: LauncherSettings,
        val payloads: Map<String, LiveTilePayload>,
        val phases: Map<String, Int>
    )

    private data class NotifBundle(
        val groups: List<NotificationGroup>,
        val unreadSummary: UnreadSummary,
        val connected: Boolean,
        val contacts: List<ContactPreviewItem>,
        val hasContactsPermission: Boolean
    )
}

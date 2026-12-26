package com.example.data.repository

import com.example.data.local.FolderDao
import com.example.data.local.FolderEntity
import com.example.data.local.LayoutTransactionDao
import com.example.data.local.TileDao
import com.example.data.local.TileEntity
import com.example.data.preferences.LauncherSettingsStore
import com.example.domain.engine.TilePackingEngine
import com.example.domain.model.AppEntry
import com.example.domain.model.BackupFolder
import com.example.domain.model.BackupTile
import com.example.domain.model.FolderPreviewStyle
import com.example.domain.model.StartLayoutBackup
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages persisted Start screen tiles and folders backed by Room, automatically applying
 * [TilePackingEngine] reflow rules on every layout mutation.
 */
@Singleton
class StartLayoutRepository @Inject constructor(
    private val tileDao: TileDao,
    private val folderDao: FolderDao,
    private val layoutTxDao: LayoutTransactionDao,
    private val settingsStore: LauncherSettingsStore,
    private val installedAppsRepository: InstalledAppsRepository
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Reactive, tightly-packed top-level Start items (tiles + folders with nested children).
     */
    val startItemsFlow: Flow<List<TileItem>> = combine(
        tileDao.observeAllTiles(),
        folderDao.observeAllFolders(),
        settingsStore.settingsFlow
    ) { tileEntities, folderEntities, settings ->
        val tilesByFolder = tileEntities
            .filter { it.folderId != null }
            .groupBy { it.folderId }
            .mapValues { (_, list) -> list.sortedBy { it.sortOrder }.map { it.toDomain() } }

        val topLevelTiles = tileEntities
            .filter { it.folderId == null }
            .map { it.toDomain() }

        val folders = folderEntities.map { folder ->
            folder.toDomain(tilesByFolder[folder.id].orEmpty())
        }

        TilePackingEngine.pack(topLevelTiles + folders, settings.unitColumns)
    }

    /**
     * Seeds an authentic Windows 10 Mobile Start layout on first run if no tiles are persisted yet.
     */
    suspend fun ensureDefaultLayoutSeeded(installedApps: List<AppEntry>) {
        val existingTiles = tileDao.getAllTilesOnce()
        val existingFolders = folderDao.getAllFoldersOnce()
        if (existingTiles.isNotEmpty() || existingFolders.isNotEmpty()) {
            relinkUnboundDefaultTiles(installedApps)
            migrateLegacyTransparentWidgetsIfNeeded()
            return
        }

        val settings = settingsStore.settingsFlow.first()
        val defaultTiles = buildDefaultWindowsStartLayout(installedApps)
        val packed = TilePackingEngine.pack(defaultTiles, settings.unitColumns)
        persistPackedLayout(packed)
    }

    /**
     * Repairs previously seeded default tiles that are still bound to "builtin.*" placeholders
     * (e.g. from an early scan race) and upgrades the default People tile to [TileType.CONTACT].
     * Preserves user-chosen size, color, position, and folder placement.
     */
    suspend fun relinkUnboundDefaultTiles(installedApps: List<AppEntry>) {
        val allEntities = tileDao.getAllTilesOnce()
        if (allEntities.isEmpty()) return

        var changed = false
        val updatedEntities = allEntities.map { entity ->
            val category = DefaultAppCategory.fromDefaultTileId(entity.id)
                ?: return@map entity

            val shouldUpgradeContactsType = category == DefaultAppCategory.CONTACTS &&
                entity.tileType != TileType.CONTACT.name
            val needsPackageLink = entity.packageName.startsWith("builtin.") &&
                category != DefaultAppCategory.SETTINGS

            if (!shouldUpgradeContactsType && !needsPackageLink) {
                return@map entity
            }

            val resolved = if (needsPackageLink && installedApps.isNotEmpty()) {
                installedAppsRepository.resolveCategoryApp(category, installedApps)
            } else {
                null
            }

            if (resolved != null || shouldUpgradeContactsType) {
                changed = true
                entity.copy(
                    packageName = resolved?.packageName ?: entity.packageName,
                    className = resolved?.className ?: entity.className,
                    label = if (entity.packageName.startsWith("builtin.") && resolved != null) {
                        resolved.label
                    } else {
                        entity.label
                    },
                    tileType = if (shouldUpgradeContactsType) TileType.CONTACT.name else entity.tileType
                )
            } else {
                entity
            }
        }

        if (changed) {
            val folders = folderDao.getAllFoldersOnce()
            layoutTxDao.replaceEntireLayout(tileDao, folderDao, folders, updatedEntities)
        }
    }

    private suspend fun migrateLegacyTransparentWidgetsIfNeeded() {
        if (!settingsStore.shouldMigrateWidgetTileStyle()) return
        val currentTiles = tileDao.getAllTilesOnce()
        val hasLegacyTransparentWidget = currentTiles.any {
            it.tileType == TileType.WIDGET.name && it.customColorHex == 0x00000000L
        }
        if (hasLegacyTransparentWidget) {
            val updated = currentTiles.map { entity ->
                if (entity.tileType == TileType.WIDGET.name && entity.customColorHex == 0x00000000L) {
                    entity.copy(customColorHex = null)
                } else {
                    entity
                }
            }
            val folders = folderDao.getAllFoldersOnce()
            layoutTxDao.replaceEntireLayout(tileDao, folderDao, folders, updated)
        }
        settingsStore.markWidgetTileStyleMigrated()
    }

    suspend fun resetToDefaultLayout(installedApps: List<AppEntry>) {
        val settings = settingsStore.settingsFlow.first()
        val defaultTiles = buildDefaultWindowsStartLayout(installedApps)
        val packed = TilePackingEngine.pack(defaultTiles, settings.unitColumns)
        persistPackedLayout(packed)
    }

    suspend fun pinApp(app: AppEntry, size: TileSize = TileSize.MEDIUM) {
        val current = startItemsFlow.first()
        val settings = settingsStore.settingsFlow.first()
        val newTile = TileItem(
            id = "tile_${UUID.randomUUID()}",
            packageName = app.packageName,
            className = app.className,
            label = app.label,
            size = size,
            row = 0,
            col = 0,
            tileType = TileType.APP,
            liveTileEnabled = true,
            sortOrder = current.size
        )
        persistPackedLayout(TilePackingEngine.pack(current + newTile, settings.unitColumns))
    }

    suspend fun pinWebsite(title: String, url: String, customColorHex: Long? = null) {
        val current = startItemsFlow.first()
        val settings = settingsStore.settingsFlow.first()
        val newTile = TileItem(
            id = "web_${UUID.randomUUID()}",
            packageName = "com.metrostart.web",
            className = "",
            label = title.ifBlank { url },
            size = TileSize.MEDIUM,
            row = 0,
            col = 0,
            tileType = TileType.WEBSITE,
            customColorHex = customColorHex,
            liveTileEnabled = false,
            sortOrder = current.size,
            uri = url
        )
        persistPackedLayout(TilePackingEngine.pack(current + newTile, settings.unitColumns))
    }

    suspend fun pinWidget(
        appWidgetId: Int,
        label: String,
        size: TileSize = TileSize.FULL_WIDE,
        customColorHex: Long? = null
    ) {
        val current = startItemsFlow.first()
        val newTile = TileItem(
            id = "widget_$appWidgetId",
            packageName = "com.metrostart.widget",
            className = "",
            label = label.ifBlank { "Widget" },
            size = size,
            row = 0,
            col = 0,
            tileType = TileType.WIDGET,
            customColorHex = customColorHex,
            liveTileEnabled = false,
            sortOrder = current.size,
            widgetId = appWidgetId
        )
        val settings = settingsStore.settingsFlow.first()
        persistPackedLayout(TilePackingEngine.pack(current + newTile, settings.unitColumns))
    }

    suspend fun unpinTile(tileId: String) {
        val current = startItemsFlow.first()
        val settings = settingsStore.settingsFlow.first()
        val filtered = current.mapNotNull { item ->
            if (item.id == tileId) {
                null
            } else if (item.isFolder && item.folderChildren.any { it.id == tileId }) {
                val remaining = item.folderChildren.filterNot { it.id == tileId }
                when (remaining.size) {
                    0 -> null
                    1 -> remaining.first().copy(folderId = null, sortOrder = item.sortOrder)
                    else -> item.copy(folderChildren = remaining)
                }
            } else {
                item
            }
        }
        persistPackedLayout(TilePackingEngine.pack(filtered, settings.unitColumns))
    }

    suspend fun unpinApp(app: AppEntry) {
        val current = startItemsFlow.first()
        val settings = settingsStore.settingsFlow.first()
        fun matchesApp(tile: TileItem): Boolean {
            if (tile.isFolder || tile.tileType == TileType.WEBSITE || tile.tileType == TileType.WIDGET) {
                return false
            }
            return tile.packageName == app.packageName &&
                (tile.className.isBlank() || tile.className == app.className)
        }
        val filtered = current.mapNotNull { item ->
            if (matchesApp(item)) {
                null
            } else if (item.isFolder && item.folderChildren.any(::matchesApp)) {
                val remaining = item.folderChildren.filterNot(::matchesApp)
                when (remaining.size) {
                    0 -> null
                    1 -> remaining.first().copy(folderId = null, sortOrder = item.sortOrder)
                    else -> item.copy(folderChildren = remaining.mapIndexed { idx, c -> c.copy(sortOrder = idx) })
                }
            } else {
                item
            }
        }
        persistPackedLayout(TilePackingEngine.pack(filtered, settings.unitColumns))
    }

    suspend fun resizeTile(tileId: String, newSize: TileSize) {
        val current = startItemsFlow.first()
        val settings = settingsStore.settingsFlow.first()
        val resized = TilePackingEngine.resizeAndReflow(current, tileId, newSize, settings.unitColumns)
        persistPackedLayout(resized)
    }

    suspend fun moveTile(draggedId: String, targetRow: Int, targetCol: Int) {
        val current = startItemsFlow.first()
        val settings = settingsStore.settingsFlow.first()
        val moved = TilePackingEngine.moveAndReflow(current, draggedId, targetRow, targetCol, settings.unitColumns)
        persistPackedLayout(moved)
    }

    suspend fun dropTileIntoFolder(draggedId: String, targetId: String) {
        val current = startItemsFlow.first()
        val settings = settingsStore.settingsFlow.first()
        val grouped = TilePackingEngine.dropIntoFolder(current, draggedId, targetId, settings.unitColumns)
        persistPackedLayout(grouped)
    }

    suspend fun removeTileFromFolder(folderId: String, childTileId: String) {
        val current = startItemsFlow.first()
        val settings = settingsStore.settingsFlow.first()
        val updated = TilePackingEngine.removeChildFromFolder(current, folderId, childTileId, settings.unitColumns)
        persistPackedLayout(updated)
    }

    suspend fun ungroupFolder(folderId: String) {
        val current = startItemsFlow.first()
        val settings = settingsStore.settingsFlow.first()
        val updated = TilePackingEngine.ungroupFolder(current, folderId, settings.unitColumns)
        persistPackedLayout(updated)
    }

    suspend fun reorderFolderChild(folderId: String, childTileId: String, targetIndex: Int) {
        val current = startItemsFlow.first()
        val settings = settingsStore.settingsFlow.first()
        val updated = TilePackingEngine.reorderFolderChild(
            items = current,
            folderId = folderId,
            childTileId = childTileId,
            targetIndex = targetIndex,
            unitColumns = settings.unitColumns
        )
        persistPackedLayout(updated)
    }

    suspend fun renameTileOrFolder(id: String, newLabel: String) {
        val trimmed = newLabel.trim()
        if (trimmed.isEmpty()) return
        val current = startItemsFlow.first()
        val updated = current.map { item ->
            when {
                item.id == id -> item.copy(label = trimmed)
                item.isFolder && item.folderChildren.any { it.id == id } -> item.copy(
                    folderChildren = item.folderChildren.map { child ->
                        if (child.id == id) child.copy(label = trimmed) else child
                    }
                )
                else -> item
            }
        }
        persistPackedLayout(updated)
    }

    suspend fun updateTileCustomization(
        id: String,
        customColorHex: Long?,
        liveTileEnabled: Boolean,
        label: String,
        folderPreviewStyle: FolderPreviewStyle? = null,
        folderPreviewUseChildColors: Boolean? = null
    ) {
        val current = startItemsFlow.first()
        val updated = current.map { item ->
            when {
                item.id == id -> item.copy(
                    customColorHex = customColorHex,
                    liveTileEnabled = liveTileEnabled,
                    label = label.trim().ifEmpty { item.label },
                    folderPreviewStyle = if (item.isFolder && folderPreviewStyle != null) {
                        folderPreviewStyle
                    } else {
                        item.folderPreviewStyle
                    },
                    folderPreviewUseChildColors = if (item.isFolder && folderPreviewUseChildColors != null) {
                        folderPreviewUseChildColors
                    } else {
                        item.folderPreviewUseChildColors
                    }
                )
                item.isFolder && item.folderChildren.any { it.id == id } -> item.copy(
                    folderChildren = item.folderChildren.map { child ->
                        if (child.id == id) {
                            child.copy(
                                customColorHex = customColorHex,
                                liveTileEnabled = liveTileEnabled,
                                label = label.trim().ifEmpty { child.label }
                            )
                        } else {
                            child
                        }
                    }
                )
                else -> item
            }
        }
        persistPackedLayout(updated)
    }

    suspend fun setTileLiveEnabled(id: String, enabled: Boolean) {
        val current = startItemsFlow.first()
        val updated = current.map { item ->
            when {
                item.id == id && !item.isFolder -> item.copy(liveTileEnabled = enabled)
                item.isFolder && item.folderChildren.any { it.id == id } -> item.copy(
                    folderChildren = item.folderChildren.map { child ->
                        if (child.id == id) child.copy(liveTileEnabled = enabled) else child
                    }
                )
                else -> item
            }
        }
        persistPackedLayout(updated)
    }

    suspend fun clearAllCustomTileColors() {
        val current = startItemsFlow.first()
        val updated = current.map { item ->
            if (item.isFolder) {
                item.copy(
                    customColorHex = null,
                    folderChildren = item.folderChildren.map { it.copy(customColorHex = null) }
                )
            } else {
                item.copy(customColorHex = null)
            }
        }
        persistPackedLayout(updated)
    }

    suspend fun exportLayoutJson(): String {
        val settings = settingsStore.settingsFlow.first()
        val folders = folderDao.getAllFoldersOnce().map {
            BackupFolder(
                id = it.id,
                title = it.title,
                size = runCatching { TileSize.valueOf(it.size) }.getOrDefault(TileSize.MEDIUM),
                sortOrder = it.sortOrder,
                customColorHex = it.customColorHex,
                previewStyle = runCatching { FolderPreviewStyle.valueOf(it.previewStyle) }
                    .getOrDefault(FolderPreviewStyle.GRID_2X2),
                previewUseChildColors = it.previewUseChildColors
            )
        }
        val tiles = tileDao.getAllTilesOnce().map {
            BackupTile(
                id = it.id,
                packageName = it.packageName,
                className = it.className,
                label = it.label,
                size = runCatching { TileSize.valueOf(it.size) }.getOrDefault(TileSize.MEDIUM),
                tileType = runCatching { TileType.valueOf(it.tileType) }.getOrDefault(TileType.APP),
                folderId = it.folderId,
                customColorHex = it.customColorHex,
                iconOverride = it.iconOverride,
                liveTileEnabled = it.liveTileEnabled,
                sortOrder = it.sortOrder,
                shortcutId = it.shortcutId,
                uri = it.uri
            )
        }
        val backup = StartLayoutBackup(
            mediumColumns = settings.mediumColumns,
            accentColorHex = settings.accentColorHex,
            folders = folders,
            tiles = tiles
        )
        return json.encodeToString(backup)
    }

    suspend fun importLayoutJson(rawJson: String): Result<Unit> = runCatching {
        val backup = json.decodeFromString<StartLayoutBackup>(rawJson)
        settingsStore.update {
            it.copy(
                mediumColumns = backup.mediumColumns.coerceIn(3, 4),
                accentColorHex = backup.accentColorHex
            )
        }
        val foldersById = backup.folders.associateBy { it.id }
        val tilesByFolder = backup.tiles.filter { it.folderId != null }.groupBy { it.folderId }

        val topLevelTiles = backup.tiles.filter { it.folderId == null }.map {
            TileItem(
                id = it.id,
                packageName = it.packageName,
                className = it.className,
                label = it.label,
                size = it.size,
                row = 0,
                col = 0,
                tileType = it.tileType,
                folderId = null,
                customColorHex = it.customColorHex,
                iconOverride = it.iconOverride,
                liveTileEnabled = it.liveTileEnabled,
                sortOrder = it.sortOrder,
                shortcutId = it.shortcutId,
                uri = it.uri
            )
        }
        val folderItems = foldersById.values.map { f ->
            TileItem(
                id = f.id,
                packageName = "",
                className = "",
                label = f.title,
                size = f.size,
                row = 0,
                col = 0,
                tileType = TileType.FOLDER,
                customColorHex = f.customColorHex,
                sortOrder = f.sortOrder,
                folderPreviewStyle = f.previewStyle,
                folderPreviewUseChildColors = f.previewUseChildColors,
                folderChildren = tilesByFolder[f.id].orEmpty().map { c ->
                    TileItem(
                        id = c.id,
                        packageName = c.packageName,
                        className = c.className,
                        label = c.label,
                        size = c.size,
                        row = 0,
                        col = 0,
                        tileType = c.tileType,
                        folderId = f.id,
                        customColorHex = c.customColorHex,
                        iconOverride = c.iconOverride,
                        liveTileEnabled = c.liveTileEnabled,
                        sortOrder = c.sortOrder,
                        shortcutId = c.shortcutId,
                        uri = c.uri
                    )
                }
            )
        }
        val packed = TilePackingEngine.pack(topLevelTiles + folderItems, backup.mediumColumns.coerceIn(3, 4) * 2)
        persistPackedLayout(packed)
    }

    private suspend fun persistPackedLayout(items: List<TileItem>) {
        val folders = mutableListOf<FolderEntity>()
        val tiles = mutableListOf<TileEntity>()

        for (item in items) {
            if (item.isFolder) {
                folders.add(FolderEntity.fromDomain(item))
                item.folderChildren.forEachIndexed { idx, child ->
                    tiles.add(TileEntity.fromDomain(child.copy(folderId = item.id, sortOrder = idx)))
                }
            } else {
                tiles.add(TileEntity.fromDomain(item.copy(folderId = null)))
            }
        }
        layoutTxDao.replaceEntireLayout(tileDao, folderDao, folders, tiles)
    }

    /**
     * Constructs an iconic Windows 10 Mobile Start screen layout by resolving installed system
     * categories (Phone, Messaging, Calendar, Weather, Photos, Clock, Edge/Browser, Camera, etc.).
     */
    private fun buildDefaultWindowsStartLayout(installed: List<AppEntry>): List<TileItem> {
        val usedPackages = mutableSetOf<String>()
        var order = 0

        fun resolveTile(
            category: DefaultAppCategory,
            size: TileSize,
            type: TileType = TileType.APP,
            colorOverride: Long? = null
        ): TileItem {
            val match = installedAppsRepository.resolveCategoryApp(category, installed)
            if (match != null) usedPackages.add(match.packageName)
            return TileItem(
                id = "default_${category.name.lowercase()}",
                packageName = match?.packageName ?: "builtin.${category.name.lowercase()}",
                className = match?.className ?: "",
                label = match?.label ?: category.displayLabel,
                size = size,
                row = 0,
                col = 0,
                tileType = type,
                customColorHex = colorOverride,
                liveTileEnabled = true,
                sortOrder = order++
            )
        }

        val tiles = mutableListOf<TileItem>()

        // Row 0-1: Phone (2x2), Messages (2x2), People / Contacts (2x2 Live Tile)
        tiles += resolveTile(DefaultAppCategory.PHONE, TileSize.MEDIUM)
        tiles += resolveTile(DefaultAppCategory.MESSAGES, TileSize.MEDIUM)
        tiles += resolveTile(DefaultAppCategory.CONTACTS, TileSize.MEDIUM, TileType.CONTACT)

        // Row 2-3: Wide Calendar (4x2) + Medium Clock (2x2)
        tiles += resolveTile(DefaultAppCategory.CALENDAR, TileSize.WIDE, TileType.CALENDAR)
        tiles += resolveTile(DefaultAppCategory.CLOCK, TileSize.MEDIUM, TileType.CLOCK)

        // Row 4-5: Wide Weather (4x2) + 4 Small utility tiles (Camera, Browser, Mail, Maps)
        tiles += TileItem(
            id = "default_weather",
            packageName = "builtin.weather",
            className = "",
            label = "Weather",
            size = TileSize.WIDE,
            row = 0,
            col = 0,
            tileType = TileType.WEATHER,
            liveTileEnabled = true,
            sortOrder = order++
        )
        tiles += resolveTile(DefaultAppCategory.CAMERA, TileSize.SMALL)
        tiles += resolveTile(DefaultAppCategory.BROWSER, TileSize.SMALL)
        tiles += resolveTile(DefaultAppCategory.EMAIL, TileSize.SMALL)
        tiles += resolveTile(DefaultAppCategory.MAPS, TileSize.SMALL)

        // Row 6-7: Medium Music (2x2) + Wide Photos (4x2)
        tiles += resolveTile(DefaultAppCategory.MUSIC, TileSize.MEDIUM)
        tiles += resolveTile(DefaultAppCategory.GALLERY, TileSize.WIDE, TileType.PHOTOS)

        // Row 8-9: Play Store (2x2), Settings (2x2 -> opens MetroStart Settings)
        tiles += resolveTile(DefaultAppCategory.PLAY_STORE, TileSize.MEDIUM)
        tiles += TileItem(
            id = "default_settings",
            packageName = "builtin.settings",
            className = "",
            label = DefaultAppCategory.SETTINGS.displayLabel,
            size = TileSize.MEDIUM,
            row = 0,
            col = 0,
            tileType = TileType.APP,
            liveTileEnabled = true,
            sortOrder = order++
        )

        val extras = installed.filterNot { it.packageName in usedPackages }.take(2)
        for (extra in extras) {
            tiles += TileItem(
                id = "default_extra_${extra.packageName}",
                packageName = extra.packageName,
                className = extra.className,
                label = extra.label,
                size = TileSize.SMALL,
                row = 0,
                col = 0,
                tileType = TileType.APP,
                liveTileEnabled = true,
                sortOrder = order++
            )
        }

        return tiles
    }
}

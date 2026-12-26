package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AppEntry
import com.example.domain.model.IconPackInfo
import com.example.domain.model.LauncherSettings
import com.example.domain.model.WallpaperMode

/**
 * Authentic Windows 10 / Windows 10 Mobile Settings Home Hub:
 * - Pure black (dark) or pure white (light) seamless canvas — no boxed cards
 * - Classic thin-bordered "Find a setting" box with right-aligned search icon
 * - Understated inline status bar for quick access to Permissions, Home app & Theme
 * - Open, airy category list with delicate accent line icons directly on the canvas
 * - Switches automatically to a Windows 10 Desktop-style 2-column grid on wide screens
 */
@Composable
internal fun SettingsHomeHub(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    settings: LauncherSettings,
    permissionsSnapshot: AppPermissionsSnapshot,
    installedIconPacks: List<IconPackInfo>,
    hiddenAppsCount: Int,
    contactsCount: Int,
    accent: Color,
    onSelectCategory: (SettingsCategory) -> Unit,
    onSelectSearchResult: (SettingsSubcategory) -> Unit
) {
    val searchResults = remember(searchQuery) { SettingsSearchIndex.search(searchQuery) }
    val grantedColor = grantedStatusColor()
    val missingColor = missingStatusColor()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp)
    ) {
        val isWin11 = settings.windows11Mode
        val searchShape = com.example.ui.components.MetroWin11Style.controlShape(isWin11)
        // Search input (sharp rectangle in Win 10, rounded Fluent surface in Win 11)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(
                    if (isWin11) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.background,
                    searchShape
                )
                .border(
                    width = if (isWin11) 1.dp else 1.5.dp,
                    color = if (isWin11) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                    shape = searchShape
                )
                .padding(start = 12.dp, end = 2.dp),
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
                IconButton(
                    onClick = { onSearchQueryChange("") },
                    modifier = Modifier.testTag("settings_find_clear")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Find a setting",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(if (searchQuery.isNotBlank()) 12.dp else 6.dp))

        if (searchQuery.isNotBlank()) {
            if (searchResults.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "No results for \"$searchQuery\"",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal
                    )
                    Text(
                        text = "Check your spelling or try a different keyword like theme, blur, weather, or permissions.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (isWin11) 8.dp else 2.dp)
                ) {
                    searchResults.forEach { sub ->
                        val status = subcategoryStatusInfo(
                            sub = sub,
                            settings = settings,
                            permissionsSnapshot = permissionsSnapshot,
                            installedIconPacks = installedIconPacks,
                            hiddenAppsCount = hiddenAppsCount,
                            contactsCount = contactsCount
                        )
                        Windows10SubcategoryRow(
                            sub = sub,
                            accent = accent,
                            statusLabel = status.label,
                            statusGranted = status.grantedState,
                            categoryPrefix = sub.category.title,
                            showColorSwatch = sub == SettingsSubcategory.COLORS_THEME,
                            testTag = "settings_search_result_${sub.name.lowercase()}",
                            onClick = { onSelectSearchResult(sub) }
                        )
                    }
                }
            }
        } else {
            // Subtle Windows 10 inline status summary strip (flat hairline, open canvas)
            val allPermsGranted = permissionsSnapshot.totalCount > 0 && permissionsSnapshot.missingCount == 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InlineQuickLink(
                    text = "${permissionsSnapshot.grantedCount}/${permissionsSnapshot.totalCount} permissions",
                    color = if (allPermsGranted) grantedColor else missingColor,
                    granted = allPermsGranted,
                    testTag = "settings_quick_permissions",
                    onClick = { onSelectSearchResult(SettingsSubcategory.PERMISSIONS_HUB) }
                )
                InlineQuickLink(
                    text = if (permissionsSnapshot.isDefaultHome) "Default home" else "Home not set",
                    color = if (permissionsSnapshot.isDefaultHome) grantedColor else missingColor,
                    granted = permissionsSnapshot.isDefaultHome,
                    testTag = "settings_quick_home",
                    onClick = { onSelectSearchResult(SettingsSubcategory.DEFAULT_HOME) }
                )
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { onSelectSearchResult(SettingsSubcategory.COLORS_THEME) }
                        .testTag("settings_quick_theme"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .background(accent, com.example.ui.components.MetroWin11Style.miniCellShape(isWin11))
                    )
                    val modeTag = if (settings.windows11Mode) "Win 11" else "Win 10"
                    Text(
                        text = "$modeTag · ${settings.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Open Windows 10 / Windows 10 Mobile Category List (2-column grid on tablets)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useTwoColumns = maxWidth >= 560.dp
                val itemGap = if (isWin11) 8.dp else 2.dp
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    SettingsSectionGroup.entries.forEach { group ->
                        val categories = SettingsCategory.bySection(group)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(itemGap)
                        ) {
                            Text(
                                text = group.title,
                                color = accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = if (isWin11) 2.dp else 4.dp)
                            )

                            if (useTwoColumns) {
                                categories.chunked(2).forEach { rowCats ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(if (isWin11) 10.dp else 16.dp)
                                    ) {
                                        rowCats.forEach { category ->
                                            Windows10CategoryRow(
                                                category = category,
                                                settings = settings,
                                                permissionsSnapshot = permissionsSnapshot,
                                                hiddenAppsCount = hiddenAppsCount,
                                                accent = accent,
                                                onClick = { onSelectCategory(category) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (rowCats.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            } else {
                                categories.forEach { category ->
                                    Windows10CategoryRow(
                                        category = category,
                                        settings = settings,
                                        permissionsSnapshot = permissionsSnapshot,
                                        hiddenAppsCount = hiddenAppsCount,
                                        accent = accent,
                                        onClick = { onSelectCategory(category) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineQuickLink(
    text: String,
    color: Color,
    granted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = text,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Pure Windows 10 Mobile Settings category row:
 * Large thin accent line icon + clean Segoe-like title + muted gray subtitle + optional live status.
 * Zero borders, zero box background, zero chevron arrows.
 */
@Composable
private fun Windows10CategoryRow(
    category: SettingsCategory,
    settings: LauncherSettings,
    permissionsSnapshot: AppPermissionsSnapshot,
    hiddenAppsCount: Int,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val grantedColor = grantedStatusColor()
    val missingColor = missingStatusColor()
    val isPrivacy = category == SettingsCategory.PRIVACY
    val allPermsGranted = permissionsSnapshot.totalCount > 0 && permissionsSnapshot.missingCount == 0
    val statusText = remember(category, settings, permissionsSnapshot, hiddenAppsCount) {
        categoryStatusText(category, settings, permissionsSnapshot, hiddenAppsCount)
    }
    val statusColor = when {
        isPrivacy -> if (allPermsGranted) grantedColor else missingColor
        category == SettingsCategory.GESTURES && !permissionsSnapshot.isDefaultHome -> missingColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val isWin11 = settings.windows11Mode
    val cardShape = com.example.ui.components.MetroWin11Style.cardShape(isWin11)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(
                if (isWin11) {
                    Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainer, cardShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, cardShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = if (isWin11) 14.dp else 4.dp)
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
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = category.subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (statusText.isNotEmpty() && (isPrivacy || category == SettingsCategory.GESTURES || category == SettingsCategory.PERSONALIZATION)) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 11.5.sp,
                    fontWeight = if (isPrivacy) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (category == SettingsCategory.PERSONALIZATION) {
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(accent, com.example.ui.components.MetroWin11Style.miniCellShape(isWin11))
            )
        }
    }
}

/**
 * Open Windows 10 Mobile Category Sub-list screen (flat rows directly on canvas).
 */
@Composable
internal fun SettingsCategorySubList(
    category: SettingsCategory,
    settings: LauncherSettings,
    permissionsSnapshot: AppPermissionsSnapshot,
    installedIconPacks: List<IconPackInfo>,
    hiddenApps: List<AppEntry>,
    contactsCount: Int,
    accent: Color,
    onSelectSubcategory: (SettingsSubcategory) -> Unit
) {
    val isWin11 = settings.windows11Mode
    val itemGap = if (isWin11) 8.dp else 2.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (category == SettingsCategory.PERSONALIZATION) {
            val grouped = category.subcategories().groupBy { it.personalizationGroup }
            PersonalizationGroup.entries.forEach { group ->
                val items = grouped[group].orEmpty()
                if (items.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(itemGap)
                    ) {
                        Text(
                            text = group.title,
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = if (isWin11) 2.dp else 4.dp)
                        )
                        items.forEach { sub ->
                            val status = subcategoryStatusInfo(
                                sub, settings, permissionsSnapshot, installedIconPacks, hiddenApps.size, contactsCount
                            )
                            Windows10SubcategoryRow(
                                sub = sub,
                                accent = accent,
                                statusLabel = status.label,
                                statusGranted = status.grantedState,
                                categoryPrefix = null,
                                showColorSwatch = sub == SettingsSubcategory.COLORS_THEME,
                                testTag = "settings_subcategory_${sub.name.lowercase()}",
                                onClick = { onSelectSubcategory(sub) }
                            )
                        }
                    }
                }
            }
        } else {
            val grouped = category.subcategories().groupBy { it.subcategoryGroupTitle }
            grouped.entries.forEach { (groupTitle, items) ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(itemGap)
                ) {
                    if (!groupTitle.isNullOrBlank()) {
                        Text(
                            text = groupTitle,
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = if (isWin11) 2.dp else 4.dp)
                        )
                    }
                    items.forEach { sub ->
                        val status = subcategoryStatusInfo(
                            sub, settings, permissionsSnapshot, installedIconPacks, hiddenApps.size, contactsCount
                        )
                        Windows10SubcategoryRow(
                            sub = sub,
                            accent = accent,
                            statusLabel = status.label,
                            statusGranted = status.grantedState,
                            categoryPrefix = null,
                            showColorSwatch = false,
                            testTag = "settings_subcategory_${sub.name.lowercase()}",
                            onClick = { onSelectSubcategory(sub) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Windows10SubcategoryRow(
    sub: SettingsSubcategory,
    accent: Color,
    statusLabel: String,
    statusGranted: Boolean?,
    categoryPrefix: String?,
    showColorSwatch: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val isWin11 = com.example.ui.theme.LocalIsWindows11.current
    val cardShape = com.example.ui.components.MetroWin11Style.cardShape(isWin11)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .then(
                if (isWin11) {
                    Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainer, cardShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, cardShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = if (isWin11) 14.dp else 4.dp)
            .testTag(testTag),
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
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (categoryPrefix != null) "$categoryPrefix · ${sub.description}" else sub.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (statusLabel.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                if (statusGranted != null) {
                    InlinePermissionState(
                        granted = statusGranted,
                        label = statusLabel
                    )
                } else {
                    Text(
                        text = statusLabel,
                        color = accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (showColorSwatch) {
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(accent, com.example.ui.components.MetroWin11Style.miniCellShape(isWin11))
            )
        }
    }
}

private data class SubcategoryStatusInfo(
    val label: String,
    val grantedState: Boolean? = null
)

private fun categoryStatusText(
    category: SettingsCategory,
    settings: LauncherSettings,
    permissionsSnapshot: AppPermissionsSnapshot,
    hiddenAppsCount: Int
): String = when (category) {
    SettingsCategory.PERSONALIZATION -> {
        val styleTag = if (settings.windows11Mode) "Win 11" else "Win 10"
        val theme = settings.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }
        val blur = if (settings.glassModeEnabled) " · Blur" else ""
        "$styleTag · $theme · ${settings.mediumColumns} cols$blur"
    }
    SettingsCategory.LIVE_TILES -> {
        if (settings.liveTilesEnabled) "On · ${settings.liveTileEffectMode.label}" else "Off"
    }
    SettingsCategory.APPS -> {
        if (hiddenAppsCount > 0) "$hiddenAppsCount hidden" else "All apps visible"
    }
    SettingsCategory.GESTURES -> {
        if (permissionsSnapshot.isDefaultHome) "Default home app" else "Not set as default home"
    }
    SettingsCategory.PRIVACY -> {
        "${permissionsSnapshot.grantedCount} of ${permissionsSnapshot.totalCount} allowed"
    }
    SettingsCategory.SYSTEM -> {
        if (settings.performanceMode) "Performance mode on" else "Standard mode"
    }
    SettingsCategory.BACKUP -> "JSON export & restore"
}

private fun subcategoryStatusInfo(
    sub: SettingsSubcategory,
    settings: LauncherSettings,
    permissionsSnapshot: AppPermissionsSnapshot,
    installedIconPacks: List<IconPackInfo>,
    hiddenAppsCount: Int,
    contactsCount: Int
): SubcategoryStatusInfo = when (sub) {
    SettingsSubcategory.BACKGROUND_GLASS -> {
        val wp = when {
            !settings.showBackgroundPicture || settings.wallpaperMode == WallpaperMode.NONE -> "None"
            settings.wallpaperMode == WallpaperMode.SYSTEM_WALLPAPER -> "Android"
            settings.wallpaperMode == WallpaperMode.BUILTIN_HERO -> "Hero"
            settings.wallpaperMode == WallpaperMode.BUILTIN_AURORA -> "Aurora"
            settings.wallpaperMode == WallpaperMode.BUILTIN_SUNSET -> "Sunset"
            else -> "Custom"
        }
        SubcategoryStatusInfo(
            if (settings.glassModeEnabled) "$wp · Blur ${(settings.glassIntensity * 100).toInt()}%" else wp
        )
    }
    SettingsSubcategory.COLORS_THEME -> {
        val styleTag = if (settings.windows11Mode) {
            "Win 11 · Acrylic ${(settings.win11AcrylicBlurIntensity * 100).toInt()}%"
        } else {
            "Win 10"
        }
        val themeLabel = settings.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }
        val accentLabel = if (settings.useDynamicAccentColor) "Dynamic" else "Manual"
        SubcategoryStatusInfo("$styleTag · $themeLabel · $accentLabel")
    }
    SettingsSubcategory.START_LAYOUT -> {
        val cols = "${settings.mediumColumns} cols"
        val opacity = if (settings.transparentTiles) "${(settings.tileOpacity * 100).toInt()}% opacity" else "Solid"
        val labels = if (settings.hideLabelsOnSmallTiles) "No 1×1 labels" else "All labels"
        SubcategoryStatusInfo("$cols · $opacity · $labels")
    }
    SettingsSubcategory.ICON_PACKS -> {
        val packName = if (settings.iconPackPackage.isNullOrBlank()) {
            "System"
        } else {
            installedIconPacks.firstOrNull { it.packageName == settings.iconPackPackage }?.label
                ?: settings.iconPackPackage.substringAfterLast('.')
        }
        SubcategoryStatusInfo(
            if (settings.monochromeIcons) "$packName · Mono (${settings.monochromeIconStyle.displayName})" else packName
        )
    }
    SettingsSubcategory.ICON_SIZES -> SubcategoryStatusInfo(
        "S ${(settings.smallTileIconScale * 100).toInt()}% · M ${(settings.mediumTileIconScale * 100).toInt()}% · W ${(settings.wideTileIconScale * 100).toInt()}% · L ${(settings.largeTileIconScale * 100).toInt()}%"
    )
    SettingsSubcategory.LIVE_TILE_BEHAVIOR -> SubcategoryStatusInfo(
        if (settings.liveTilesEnabled) "${settings.liveTileEffectMode.label} · ${settings.liveTileSpeed.label}" else "Disabled"
    )
    SettingsSubcategory.CLOCK_TILE -> SubcategoryStatusInfo(settings.clockTileStyle.displayName)
    SettingsSubcategory.WEATHER_TILE -> {
        val unit = if (settings.weatherUseFahrenheit) "°F" else "°C"
        val locGranted = permissionsSnapshot.isGranted(AppPermissionId.LOCATION)
        SubcategoryStatusInfo(
            "${settings.weatherCity} ($unit) · ${if (locGranted) "Location allowed" else "Manual"}",
            grantedState = if (settings.weatherUseDeviceLocation) locGranted else null
        )
    }
    SettingsSubcategory.PHOTOS_TILE -> SubcategoryStatusInfo(
        if (settings.photoTileUris.isEmpty()) "Built-in artwork" else "${settings.photoTileUris.size} photo(s)"
    )
    SettingsSubcategory.PEOPLE_TILE -> {
        val granted = permissionsSnapshot.isGranted(AppPermissionId.CONTACTS)
        SubcategoryStatusInfo(
            if (granted) {
                if (contactsCount > 0) "Allowed · $contactsCount contacts" else "Allowed"
            } else {
                "Not allowed"
            },
            grantedState = granted
        )
    }
    SettingsSubcategory.APPS_LIST_OPTIONS -> SubcategoryStatusInfo(
        if (hiddenAppsCount > 0) "$hiddenAppsCount hidden" else "No hidden apps"
    )
    SettingsSubcategory.PIN_SHORTCUTS -> SubcategoryStatusInfo("Widgets & URL tiles")
    SettingsSubcategory.DEFAULT_HOME -> SubcategoryStatusInfo(
        if (permissionsSnapshot.isDefaultHome) "Default home app" else "Not set as default",
        grantedState = permissionsSnapshot.isDefaultHome
    )
    SettingsSubcategory.GESTURES_LOCK -> {
        val granted = permissionsSnapshot.isGranted(AppPermissionId.ACCESSIBILITY)
        SubcategoryStatusInfo(
            if (granted) "Accessibility allowed" else "Accessibility not allowed",
            grantedState = granted
        )
    }
    SettingsSubcategory.PERMISSIONS_HUB -> {
        val allOk = permissionsSnapshot.totalCount > 0 && permissionsSnapshot.missingCount == 0
        SubcategoryStatusInfo(
            "${permissionsSnapshot.grantedCount} of ${permissionsSnapshot.totalCount} allowed",
            grantedState = allOk
        )
    }
    SettingsSubcategory.DISPLAY_BARS -> SubcategoryStatusInfo(
        buildList {
            if (settings.showWindowsStatusBar) add("Windows bar")
            if (settings.showWindowsNavBar) add("Nav bar")
        }.ifEmpty { listOf("Android bars") }.joinToString(" · ")
    )
    SettingsSubcategory.NOTIFICATIONS_ACTION_CENTER -> {
        val granted = permissionsSnapshot.isGranted(AppPermissionId.NOTIFICATION_LISTENER)
        SubcategoryStatusInfo(
            if (granted) "Allowed" else "Not allowed",
            grantedState = granted
        )
    }
    SettingsSubcategory.BATTERY_PERFORMANCE -> SubcategoryStatusInfo(
        if (settings.performanceMode) "Performance mode on" else "Standard animations"
    )
    SettingsSubcategory.ABOUT -> SubcategoryStatusInfo("Version 1.0.0")
    SettingsSubcategory.BACKUP_RESTORE -> SubcategoryStatusInfo("Export / import JSON")
}

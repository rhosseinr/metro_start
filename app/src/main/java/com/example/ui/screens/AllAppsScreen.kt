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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.icon.TileIconCache
import com.example.domain.engine.GroupedAppList
import com.example.domain.engine.JumpListKey
import com.example.domain.model.AppEntry
import com.example.domain.model.LauncherSettings
import com.example.ui.components.metroTopBarPadding
import com.example.ui.components.rememberWindowsStatusBarHeight
import kotlinx.coroutines.launch

/**
 * Windows 10 Mobile All Apps screen:
 * - Optional "Recently added" section at top
 * - Alphabetical list with crisp accent-bordered square letter headers (Latin, Persian/Arabic, Cyrillic)
 * - Full-screen Jump List grid on tapping any letter header
 * - Long-press app row context menu ("Pin to Start", "App info", "Uninstall")
 * - Bottom Windows 10 Mobile Search bar with live fuzzy/prefix filtering
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllAppsScreen(
    groupedApps: GroupedAppList,
    filteredApps: List<AppEntry>,
    recentlyAddedApps: List<AppEntry>,
    searchQuery: String,
    settings: LauncherSettings,
    iconCache: TileIconCache,
    onSearchQueryChange: (String) -> Unit,
    onAppClick: (AppEntry) -> Unit,
    onPinToStart: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onUninstall: (AppEntry) -> Unit,
    onBackToStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var showJumpList by remember { mutableStateOf(false) }
    var contextMenuApp by remember { mutableStateOf<AppEntry?>(null) }
    val accent = Color(settings.accentColorHex)

    BackHandler(enabled = contextMenuApp != null || showJumpList || searchQuery.isNotEmpty()) {
        when {
            contextMenuApp != null -> contextMenuApp = null
            showJumpList -> showJumpList = false
            searchQuery.isNotEmpty() -> onSearchQueryChange("")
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
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
            .metroTopBarPadding(
                useWindowsStatusBar = settings.showWindowsStatusBar,
                windowsStatusBarHeight = windowsStatusBarHeight
            )
            .navigationBarsPadding()
            .padding(bottom = if (settings.showWindowsNavBar) 48.dp else 0.dp)
            .imePadding()
            .testTag("all_apps_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Subtle top row with back-to-Start arrow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackToStart,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("all_apps_back_button")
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
                    fontWeight = FontWeight.Light
                )
            }

            // Main app list (either ranked search results or alphabetical grouped list)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("all_apps_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (searchQuery.isNotBlank()) {
                    if (filteredApps.isEmpty()) {
                        item(key = "no_results") {
                            Text(
                                text = "No apps match \"$searchQuery\"",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }
                    } else {
                        items(filteredApps, key = { "search_${it.componentKey}" }) { app ->
                            AppListRow(
                                app = app,
                                accent = accent,
                                monochrome = settings.monochromeIcons,
                                iconCache = iconCache,
                                onClick = { onAppClick(app) },
                                onLongClick = { contextMenuApp = app }
                            )
                        }
                    }
                } else {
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
                                monochrome = settings.monochromeIcons,
                                iconCache = iconCache,
                                onClick = { onAppClick(app) },
                                onLongClick = { contextMenuApp = app }
                            )
                        }
                    }

                    // Alphabetical grouped sections
                    groupedApps.sections.forEach { section ->
                        stickyHeader(key = "header_${section.header}") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
                                    .padding(vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .border(1.5.dp, accent, RectangleShape)
                                        .clickable { showJumpList = true }
                                        .testTag("letter_header_${section.header}"),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = section.header,
                                        color = accent,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Normal,
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                            }
                        }

                        items(section.apps, key = { it.componentKey }) { app ->
                            AppListRow(
                                app = app,
                                accent = accent,
                                monochrome = settings.monochromeIcons,
                                iconCache = iconCache,
                                onClick = { onAppClick(app) },
                                onLongClick = { contextMenuApp = app }
                            )
                        }
                    }
                }

                item(key = "bottom_pad") { Spacer(Modifier.height(16.dp)) }
            }

            // Bottom Windows 10 Mobile Search Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outline)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_apps_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 15.sp
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp
                        ),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("all_apps_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { contextMenuApp = null }
                    .padding(24.dp)
                    .testTag("app_context_menu_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                        .border(1.dp, accent, RectangleShape)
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
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
                            .clickable {
                                contextMenuApp = null
                                onPinToStart(menuApp)
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("context_pin_to_start")
                    ) {
                        Text(stringResource(R.string.pin_to_start), color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
                            .clickable {
                                contextMenuApp = null
                                onAppInfo(menuApp)
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("context_app_info")
                    ) {
                        Text(stringResource(R.string.app_info), color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
                            .clickable {
                                contextMenuApp = null
                                onUninstall(menuApp)
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("context_uninstall")
                    ) {
                        Text(stringResource(R.string.uninstall_app), color = Color(0xFFE81123), fontSize = 15.sp)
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
    monochrome: Boolean,
    iconCache: TileIconCache,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    var bitmap by remember(app.componentKey, monochrome) {
        mutableStateOf(iconCache.getCachedSync(app.packageName, app.className, monochrome))
    }
    LaunchedEffect(app.componentKey, monochrome) {
        if (bitmap == null) {
            bitmap = iconCache.getOrLoadIcon(app.packageName, app.className, monochrome, 84)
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
        // Square Windows accent tile icon
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(accent, RectangleShape),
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
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(
                                color = if (jk.hasApps) accent else Color(0xFF1A1A1A),
                                shape = RectangleShape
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

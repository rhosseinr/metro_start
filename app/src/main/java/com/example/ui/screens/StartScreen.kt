package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.R
import com.example.data.icon.TileIconCache
import com.example.domain.engine.TilePackingEngine
import com.example.domain.model.BackgroundDisplayMode
import com.example.domain.model.ContactPreviewItem
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType
import com.example.domain.model.WallpaperMode
import com.example.ui.components.FolderInlineExpander
import com.example.ui.components.MetroTileView
import com.example.ui.components.metroTopBarPadding
import com.example.ui.components.rememberWindowsStatusBarHeight
import com.example.widget.MetroWidgetHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private class MaskTrackers {
    val maskX = mutableFloatStateOf(0f)
    val maskY = mutableFloatStateOf(0f)
    val gridX = mutableFloatStateOf(0f)
    val gridYNoScroll = mutableFloatStateOf(0f)
    val gridWidth = mutableFloatStateOf(0f)
}

private data class TileCutoutEntry(
    val id: String,
    val widthPx: Float,
    val heightPx: Float,
    val baseOffsetX: Int,
    val baseOffsetY: Int,
    val animatedOffset: State<IntOffset>
)

/**
 * Windows 10 Mobile Start Screen:
 * - Tiles begin right under the status bar (no "Start" title header)
 * - Exact tight grid geometry (4dp uniform gutter, 3 or 4 medium columns -> 6 or 8 unit columns)
 * - Parallax Start background picture
 * - Smooth spring-animated coordinate reflow
 * - Long-press Edit Mode with drag-and-drop reorder, edge auto-scroll, and drag-onto-tile folder creation
 * - Inline folder expansion tray that slides lower tiles down
 */
@Composable
fun StartScreen(
    tiles: List<TileItem>,
    settings: LauncherSettings,
    livePayloads: Map<String, LiveTilePayload>,
    tilePhases: Map<String, Int>,
    isEditMode: Boolean,
    selectedTileId: String?,
    expandedFolderId: String?,
    isLaunchingApp: Boolean,
    iconCache: TileIconCache,
    widgetHost: MetroWidgetHost,
    onTileTap: (TileItem) -> Unit,
    onEnterEditMode: (String) -> Unit,
    onExitEditMode: () -> Unit,
    onUnpinTile: (String) -> Unit,
    onResizeTile: (String, TileSize) -> Unit,
    onMoveTile: (String, Int, Int) -> Unit,
    onDropIntoFolder: (String, String) -> Unit,
    onRemoveFromFolder: (String, String) -> Unit,
    onReorderFolderChild: (String, String, Int) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onCollapseFolder: () -> Unit,
    onCustomizeTile: (String) -> Unit,
    onOpenAllApps: () -> Unit,
    onSwipeDownNotificationCenter: () -> Unit,
    onDoubleTapEmptySpace: () -> Unit,
    onVisibleTilesChanged: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
    contacts: List<ContactPreviewItem> = emptyList()
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val haptic = LocalHapticFeedback.current
    val themeBackgroundColor = MaterialTheme.colorScheme.background
    val accentColor = Color(settings.accentColorHex)

    var draggingTileId by remember { mutableStateOf<String?>(null) }
    var dragDeltaX by remember { mutableFloatStateOf(0f) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }
    var hoverFolderTargetId by remember { mutableStateOf<String?>(null) }
    var resizeTargetTile by remember { mutableStateOf<TileItem?>(null) }
    var pullDownPx by remember { mutableFloatStateOf(0f) }
    var pullTriggered by remember { mutableStateOf(false) }
    var measuredFolderTrayHeightPx by remember(expandedFolderId) { mutableIntStateOf(0) }

    val maskTrackers = remember { MaskTrackers() }
    val tileCutouts = remember { mutableStateMapOf<String, TileCutoutEntry>() }

    BackHandler(enabled = resizeTargetTile != null) {
        resizeTargetTile = null
    }

    val expandedFolder = remember(tiles, expandedFolderId) {
        tiles.firstOrNull { it.id == expandedFolderId && it.isFolder }
    }

    val hasActiveBackground = settings.showBackgroundPicture &&
        !settings.performanceMode &&
        settings.wallpaperMode != WallpaperMode.NONE
    val useSystemWallpaper = hasActiveBackground && settings.wallpaperMode == WallpaperMode.SYSTEM_WALLPAPER
    val isTilesOnlyMode = hasActiveBackground && settings.backgroundDisplayMode == BackgroundDisplayMode.TILES_ONLY
    val windowsStatusBarHeight = rememberWindowsStatusBarHeight()

    val pullTriggerPx = with(density) { 58.dp.toPx() }
    val swipeDownEnabled = !isEditMode && expandedFolderId == null && resizeTargetTile == null

    val pullDownNestedScroll = remember(swipeDownEnabled, pullTriggerPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!swipeDownEnabled) return Offset.Zero
                if (pullDownPx > 0f && available.y < 0f && source == NestedScrollSource.UserInput) {
                    val consumedY = available.y.coerceAtLeast(-pullDownPx)
                    pullDownPx = (pullDownPx + consumedY).coerceAtLeast(0f)
                    if (pullDownPx == 0f) pullTriggered = false
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (!swipeDownEnabled || source != NestedScrollSource.UserInput) return Offset.Zero
                if (scrollState.value == 0 && available.y > 0f && !pullTriggered) {
                    pullDownPx = (pullDownPx + available.y * 0.65f).coerceAtMost(pullTriggerPx * 1.4f)
                    if (pullDownPx >= pullTriggerPx) {
                        pullTriggered = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        pullDownPx = 0f
                        onSwipeDownNotificationCenter()
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!pullTriggered && pullDownPx >= pullTriggerPx * 0.62f && swipeDownEnabled) {
                    onSwipeDownNotificationCenter()
                }
                pullDownPx = 0f
                pullTriggered = false
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (useSystemWallpaper) Color.Transparent else themeBackgroundColor)
            .clipToBounds()
            .pointerInput(isEditMode, expandedFolderId) {
                detectTapGestures(
                    onTap = {
                        if (isEditMode) onExitEditMode()
                        if (expandedFolderId != null) onCollapseFolder()
                    },
                    onDoubleTap = {
                        if (!isEditMode && expandedFolderId == null) {
                            onDoubleTapEmptySpace()
                        }
                    }
                )
            }
            .testTag("start_screen_root")
    ) {
        // 1. Parallax Start Background Picture (system wallpaper renders behind transparent window directly)
        if (hasActiveBackground && !useSystemWallpaper) {
            val parallaxShiftPx = if (settings.parallaxEnabled) {
                -(scrollState.value * 0.28f).coerceAtMost(240f)
            } else {
                0f
            }
            StartWallpaperLayer(
                settings = settings,
                parallaxOffsetY = parallaxShiftPx
            )
        }

        // 1b. Full-screen readability scrim OR Windows Phone 8.1 Tiles-Only cutout mask
        if (hasActiveBackground) {
            if (isTilesOnlyMode) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            maskTrackers.maskX.floatValue = pos.x
                            maskTrackers.maskY.floatValue = pos.y
                        }
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .testTag("start_tiles_only_mask")
                ) {
                    drawRect(color = themeBackgroundColor)

                    val gridLeft = maskTrackers.gridX.floatValue - maskTrackers.maskX.floatValue
                    val gridTop = maskTrackers.gridYNoScroll.floatValue -
                        maskTrackers.maskY.floatValue -
                        scrollState.value
                    val gridWidth = maskTrackers.gridWidth.floatValue
                    val isRtl = layoutDirection == LayoutDirection.Rtl
                    val activeDragId = draggingTileId
                    val dX = dragDeltaX
                    val dY = dragDeltaY
                    val baseScale = if (isEditMode) 0.92f else 1f

                    tileCutouts.values.forEach { cutout ->
                        val isDragged = activeDragId == cutout.id
                        val rawOffset = if (isDragged) {
                            IntOffset(
                                x = cutout.baseOffsetX + dX.roundToInt(),
                                y = cutout.baseOffsetY + dY.roundToInt()
                            )
                        } else {
                            cutout.animatedOffset.value
                        }
                        val tileScale = if (isDragged) 0.97f else baseScale
                        val rawX = if (isRtl && gridWidth > 0f) {
                            gridWidth - rawOffset.x - cutout.widthPx
                        } else {
                            rawOffset.x.toFloat()
                        }
                        val scaledW = cutout.widthPx * tileScale
                        val scaledH = cutout.heightPx * tileScale
                        val left = gridLeft + rawX + (cutout.widthPx - scaledW) / 2f
                        val top = gridTop + rawOffset.y + (cutout.heightPx - scaledH) / 2f

                        drawRect(
                            color = Color.Transparent,
                            topLeft = Offset(left, top),
                            size = Size(scaledW, scaledH),
                            blendMode = BlendMode.Clear
                        )
                    }
                }
            } else {
                // Subtle readability scrim so white labels stay sharp on bright full-screen wallpapers
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.22f))
                )
            }
        }

        // 2. Main Scrollable Start Tile Grid + bottom icon-only All apps bar
        val useLightChrome = hasActiveBackground && !isTilesOnlyMode
        val headerFg = if (useLightChrome) Color.White else MaterialTheme.colorScheme.onBackground
        val isGlassMode = settings.glassModeEnabled && !settings.performanceMode

        Column(
            modifier = Modifier
                .fillMaxSize()
                .metroTopBarPadding(
                    useWindowsStatusBar = settings.showWindowsStatusBar,
                    windowsStatusBarHeight = windowsStatusBarHeight
                )
                .navigationBarsPadding()
                .padding(bottom = if (settings.showWindowsNavBar) 48.dp else 0.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(pullDownNestedScroll),
                contentAlignment = Alignment.TopCenter
            ) {
                val viewportHeightPx = with(density) { maxHeight.toPx() }
            val sideMarginDp = 10.dp
            val gutterDp = 4.dp
            val unitColumns = settings.unitColumns
            val maxGridWidthDp = maxWidth.coerceAtMost(600.dp)
            val usableWidthDp = (maxGridWidthDp - sideMarginDp * 2).coerceAtLeast(240.dp)
            val cellSizeDp = (usableWidthDp - gutterDp * (unitColumns - 1)) / unitColumns

            val cellPx = with(density) { cellSizeDp.toPx() }
            val gutterPx = with(density) { gutterDp.toPx() }
            val stridePx = cellPx + gutterPx

            val totalRows = TilePackingEngine.totalRows(tiles).coerceAtLeast(6)
            val folderExtraHeightDp = if (expandedFolder != null) {
                val childRows = ((expandedFolder.folderChildren.size + 2) / 3).coerceAtLeast(1)
                (128 + childRows * 108).dp
            } else {
                0.dp
            }
            val folderExtraHeightPx = when {
                expandedFolder == null -> 0f
                measuredFolderTrayHeightPx > 0 -> (measuredFolderTrayHeightPx + with(density) { 10.dp.toPx() })
                else -> with(density) { folderExtraHeightDp.toPx() }
            }
            val expandedFolderAfterRow = expandedFolder?.let { it.row + it.size.rowSpan } ?: Int.MAX_VALUE

            // Auto-scroll when dragging near top or bottom viewport edge
            LaunchedEffect(draggingTileId, dragDeltaY) {
                val activeId = draggingTileId ?: return@LaunchedEffect
                val activeTile = tiles.find { it.id == activeId } ?: return@LaunchedEffect
                while (draggingTileId == activeId) {
                    val tileTopInViewport = activeTile.row * stridePx + dragDeltaY - scrollState.value
                    when {
                        tileTopInViewport < 100f && scrollState.value > 0 -> {
                            scrollState.scrollTo((scrollState.value - 24).coerceAtLeast(0))
                        }
                        tileTopInViewport > viewportHeightPx - 200f && scrollState.value < scrollState.maxValue -> {
                            scrollState.scrollTo((scrollState.value + 24).coerceAtMost(scrollState.maxValue))
                        }
                    }
                    delay(16L)
                }
            }

            // Report only visible tile IDs to centralized LiveTileScheduler
            LaunchedEffect(tiles, scrollState.value, viewportHeightPx) {
                val topPx = scrollState.value.toFloat()
                val bottomPx = topPx + viewportHeightPx
                val visible = tiles.filter { tile ->
                    val yStart = tile.row * stridePx
                    val yEnd = yStart + tile.size.rowSpan * stridePx
                    yEnd >= topPx && yStart <= bottomPx
                }.map { it.id }.toSet()
                onVisibleTilesChanged(visible)
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = sideMarginDp)
            ) {
                Spacer(Modifier.height(6.dp))

                // Edit Mode subtle top action strip
                AnimatedVisibility(visible = isEditMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .background(Color.Black.copy(alpha = 0.78f), RectangleShape)
                            .border(1.dp, Color(settings.accentColorHex))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.edit_mode_hint),
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .background(Color(settings.accentColorHex))
                                .clickable(onClick = onExitEditMode)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("edit_mode_done_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = "Done editing", tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Done", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Tile grid canvas with precomputed exact coordinates
                val canvasHeightDp = with(density) {
                    (totalRows * stridePx + folderExtraHeightPx + 12f).toDp()
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(canvasHeightDp)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            maskTrackers.gridX.floatValue = pos.x
                            maskTrackers.gridYNoScroll.floatValue = pos.y + scrollState.value
                            maskTrackers.gridWidth.floatValue = coords.size.width.toFloat()
                        }
                        .testTag("start_tile_grid")
                ) {
                    tiles.forEach { tile ->
                        key(tile.id) {
                            val isDragging = draggingTileId == tile.id
                            val tileWidthDp = cellSizeDp * tile.size.colSpan + gutterDp * (tile.size.colSpan - 1)
                            val tileHeightDp = cellSizeDp * tile.size.rowSpan + gutterDp * (tile.size.rowSpan - 1)
                            val tileWidthPx = cellPx * tile.size.colSpan + gutterPx * (tile.size.colSpan - 1)
                            val tileHeightPx = cellPx * tile.size.rowSpan + gutterPx * (tile.size.rowSpan - 1)

                            val shiftDownForFolderPx = if (expandedFolder != null && tile.row >= expandedFolderAfterRow) {
                                folderExtraHeightPx.roundToInt()
                            } else {
                                0
                            }

                            val baseOffsetX = (tile.col * stridePx).roundToInt()
                            val baseOffsetY = (tile.row * stridePx).roundToInt() + shiftDownForFolderPx

                            val animatedOffsetState = animateIntOffsetAsState(
                                targetValue = IntOffset(baseOffsetX, baseOffsetY),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "tilePos_${tile.id}"
                            )
                            val animatedOffset = animatedOffsetState.value

                            SideEffect {
                                tileCutouts[tile.id] = TileCutoutEntry(
                                    id = tile.id,
                                    widthPx = tileWidthPx,
                                    heightPx = tileHeightPx,
                                    baseOffsetX = baseOffsetX,
                                    baseOffsetY = baseOffsetY,
                                    animatedOffset = animatedOffsetState
                                )
                            }
                            DisposableEffect(tile.id) {
                                onDispose {
                                    tileCutouts.remove(tile.id)
                                }
                            }

                            val finalOffset = if (isDragging) {
                                IntOffset(
                                    x = baseOffsetX + dragDeltaX.roundToInt(),
                                    y = baseOffsetY + dragDeltaY.roundToInt()
                                )
                            } else {
                                animatedOffset
                            }

                            val payload = resolvePayloadForTile(tile, livePayloads)

                            MetroTileView(
                                tile = tile,
                                settings = settings,
                                livePayload = payload,
                                tilePhase = tilePhases[tile.id] ?: 0,
                                isEditMode = isEditMode,
                                isSelectedInEdit = selectedTileId == tile.id || isDragging,
                                isDropFolderTarget = hoverFolderTargetId == tile.id,
                                isLaunching = isLaunchingApp,
                                turnstileDelayMs = (tile.row * 16 + tile.col * 10),
                                iconCache = iconCache,
                                widgetHost = widgetHost,
                                onTap = { onTileTap(tile) },
                                onUnpin = { onUnpinTile(tile.id) },
                                onRequestResize = { resizeTargetTile = tile },
                                onCustomize = { onCustomizeTile(tile.id) },
                                contacts = contacts,
                                modifier = Modifier
                                    .offset { finalOffset }
                                    .size(width = tileWidthDp, height = tileHeightDp)
                                    .zIndex(if (isDragging) 10f else 1f)
                                    .pointerInput(tile.id, tiles, stridePx, unitColumns) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onEnterEditMode(tile.id)
                                                draggingTileId = tile.id
                                                dragDeltaX = 0f
                                                dragDeltaY = 0f
                                                hoverFolderTargetId = null
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragDeltaX += dragAmount.x
                                                dragDeltaY += dragAmount.y

                                                // Detect hover over another tile center for folder creation
                                                val centerX = baseOffsetX + dragDeltaX + (tile.size.colSpan * stridePx) / 2f
                                                val centerY = baseOffsetY + dragDeltaY + (tile.size.rowSpan * stridePx) / 2f

                                                val candidate = if (!tile.isFolder) {
                                                    tiles.firstOrNull { other ->
                                                        if (other.id == tile.id) return@firstOrNull false
                                                        val ox = other.col * stridePx + (other.size.colSpan * stridePx) / 2f
                                                        val oy = other.row * stridePx + (other.size.rowSpan * stridePx) / 2f
                                                        abs(centerX - ox) < cellPx * 0.55f && abs(centerY - oy) < cellPx * 0.55f
                                                    }
                                                } else {
                                                    null
                                                }
                                                hoverFolderTargetId = candidate?.id
                                            },
                                            onDragEnd = {
                                                val folderTarget = hoverFolderTargetId
                                                if (folderTarget != null && !tile.isFolder) {
                                                    onDropIntoFolder(tile.id, folderTarget)
                                                } else {
                                                    val targetCol = ((baseOffsetX + dragDeltaX) / stridePx).roundToInt()
                                                        .coerceIn(0, unitColumns - 1)
                                                    val targetRow = ((baseOffsetY + dragDeltaY) / stridePx).roundToInt()
                                                        .coerceAtLeast(0)
                                                    if (targetCol != tile.col || targetRow != tile.row) {
                                                        onMoveTile(tile.id, targetRow, targetCol)
                                                    }
                                                }
                                                draggingTileId = null
                                                dragDeltaX = 0f
                                                dragDeltaY = 0f
                                                hoverFolderTargetId = null
                                            },
                                            onDragCancel = {
                                                draggingTileId = null
                                                dragDeltaX = 0f
                                                dragDeltaY = 0f
                                                hoverFolderTargetId = null
                                            }
                                        )
                                    }
                            )
                        }
                    }

                    // Inline Folder Expander positioned right beneath the expanded folder's row
                    if (expandedFolder != null) {
                        val trayOffsetY = (expandedFolderAfterRow * stridePx + 4f).roundToInt()
                        FolderInlineExpander(
                            folder = expandedFolder,
                            settings = settings,
                            livePayloads = livePayloads,
                            tilePhases = tilePhases,
                            isEditMode = isEditMode,
                            iconCache = iconCache,
                            widgetHost = widgetHost,
                            onRenameFolder = onRenameFolder,
                            onReorderChild = onReorderFolderChild,
                            onChildTap = onTileTap,
                            onExtractChild = onRemoveFromFolder,
                            onUnpinChild = onUnpinTile,
                            onCustomizeChild = onCustomizeTile,
                            onCustomizeFolder = onCustomizeTile,
                            onCollapse = onCollapseFolder,
                            onHeightChanged = { measuredHeight ->
                                measuredFolderTrayHeightPx = measuredHeight
                            },
                            contacts = contacts,
                            modifier = Modifier
                                .offset { IntOffset(0, trayOffsetY) }
                                .fillMaxWidth()
                                .zIndex(5f)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
            }

            // Bottom icon-only "All apps" trigger beneath the Start tile grid
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onOpenAllApps)
                        .testTag("start_all_apps_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .then(
                                if (isGlassMode) {
                                    Modifier
                                        .background(headerFg.copy(alpha = 0.14f), RectangleShape)
                                        .border(1.dp, headerFg.copy(alpha = 0.55f), RectangleShape)
                                } else {
                                    Modifier
                                        .border(1.5.dp, headerFg.copy(alpha = 0.9f), RectangleShape)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.all_apps),
                            tint = headerFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Tactile pull-down indicator bar when dragging downward to open notification center
        val pullProgress = (pullDownPx / pullTriggerPx).coerceIn(0f, 1f)
        if (pullProgress > 0.06f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .metroTopBarPadding(
                        useWindowsStatusBar = settings.showWindowsStatusBar,
                        windowsStatusBarHeight = windowsStatusBarHeight
                    )
                    .padding(top = (pullProgress * 22f).dp)
                    .background(accentColor.copy(alpha = 0.85f * pullProgress + 0.15f), RectangleShape)
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .zIndex(15f)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // In-window Metro Resize Picker Overlay (avoids Android Pop-Up Window BLASTBufferQueue dtor race)
        val resizeTile = resizeTargetTile
        if (resizeTile != null) {
            val allowedSizes = if (resizeTile.isFolder) {
                TileSize.allowedForFolder()
            } else {
                TileSize.allowedForTile(settings.unitColumns)
            }
            val accent = Color(settings.accentColorHex)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable { resizeTargetTile = null }
                    .padding(24.dp)
                    .zIndex(20f)
                    .testTag("tile_resize_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                        .border(1.dp, accent, RectangleShape)
                        .clickable(enabled = false) {}
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "RESIZE · ${resizeTile.label.uppercase()}",
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    allowedSizes.forEach { sizeOption ->
                        val active = sizeOption == resizeTile.size
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) accent else MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
                                .clickable {
                                    resizeTargetTile = null
                                    onResizeTile(resizeTile.id, sizeOption)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("resize_option_${sizeOption.name.lowercase()}")
                        ) {
                            Text(
                                text = if (active) "✓ ${sizeOption.displayName} (${sizeOption.colSpan}×${sizeOption.rowSpan})" else "${sizeOption.displayName} (${sizeOption.colSpan}×${sizeOption.rowSpan})",
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StartWallpaperLayer(
    settings: LauncherSettings,
    parallaxOffsetY: Float
) {
    val modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = 1.12f
            scaleY = 1.12f
            translationY = parallaxOffsetY
        }

    when (settings.wallpaperMode) {
        WallpaperMode.BUILTIN_HERO -> Image(
            painter = painterResource(id = R.drawable.img_wallpaper_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        WallpaperMode.BUILTIN_AURORA -> Image(
            painter = painterResource(id = R.drawable.img_wallpaper_aurora),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        WallpaperMode.BUILTIN_SUNSET -> Image(
            painter = painterResource(id = R.drawable.img_wallpaper_sunset),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        WallpaperMode.CUSTOM_URI -> {
            if (!settings.customWallpaperUri.isNullOrBlank()) {
                AsyncImage(
                    model = settings.customWallpaperUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_wallpaper_hero),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                )
            }
        }
        WallpaperMode.SYSTEM_WALLPAPER, WallpaperMode.NONE -> Unit
    }
}

private fun resolvePayloadForTile(
    tile: TileItem,
    payloads: Map<String, LiveTilePayload>
): LiveTilePayload? {
    return when (tile.tileType) {
        TileType.CLOCK -> payloads["builtin.clock"]
        TileType.CALENDAR -> payloads["builtin.calendar"]
        TileType.WEATHER -> payloads["builtin.weather"]
        TileType.PHOTOS -> payloads["builtin.photos"]
        else -> payloads[tile.packageName]
            ?: if (tile.label.contains("Music", ignoreCase = true)) payloads["builtin.music"] else null
    }
}

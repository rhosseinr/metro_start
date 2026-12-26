package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Widgets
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.R
import com.example.data.icon.TileIconCache
import com.example.data.weather.WeatherSnapshot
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
import com.example.ui.components.MetroGlassStyle
import com.example.ui.components.MetroTileView
import com.example.ui.components.MetroWin11Style
import com.example.ui.components.SELECTED_TILE_OVERLAY_PAD_DP
import com.example.ui.components.SelectedTileEditOverlay
import com.example.ui.components.metroTopBarPadding
import com.example.ui.components.rememberBlurredDrawableBitmap
import com.example.ui.components.rememberBlurredSystemWallpaperBitmap
import com.example.ui.components.rememberBlurredUriBitmap
import com.example.ui.components.rememberIsCrossWindowBlurEnabled
import com.example.ui.components.rememberWindowsStatusBarHeight
import com.example.ui.components.resolvePeopleVisibleSlotCount
import com.example.widget.MetroWidgetHost
import kotlinx.coroutines.delay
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
    val tileSize: TileSize,
    val animatedWidthPx: State<Float>,
    val animatedHeightPx: State<Float>,
    val animatedScale: State<Float>,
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
    contacts: List<ContactPreviewItem> = emptyList(),
    onToggleTileLive: (String, Boolean) -> Unit = { _, _ -> },
    onUngroupFolder: (String) -> Unit = {},
    weatherSnapshot: WeatherSnapshot? = null,
    onLongPressEmptySpace: () -> Unit = {},
    onOpenAddWidget: () -> Unit = {}
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val haptic = LocalHapticFeedback.current
    val themeBackgroundColor = MaterialTheme.colorScheme.background
    val accentColor = Color(settings.accentColorHex)

    var draggingTileId by remember { mutableStateOf<String?>(null) }
    var dragRawDeltaX by remember { mutableFloatStateOf(0f) }
    var dragRawDeltaY by remember { mutableFloatStateOf(0f) }
    var dragStartScrollY by remember { mutableIntStateOf(0) }
    var dragStartOriginX by remember { mutableIntStateOf(0) }
    var dragStartOriginY by remember { mutableIntStateOf(0) }
    var dragStartRow by remember { mutableIntStateOf(0) }
    var dragStartCol by remember { mutableIntStateOf(0) }
    var dragTileRowSpan by remember { mutableIntStateOf(2) }
    var previewTargetRow by remember { mutableIntStateOf(0) }
    var previewTargetCol by remember { mutableIntStateOf(0) }
    var hoverFolderCandidateId by remember { mutableStateOf<String?>(null) }
    var hoverFolderTargetId by remember { mutableStateOf<String?>(null) }
    var pullDownPx by remember { mutableFloatStateOf(0f) }
    var pullTriggered by remember { mutableStateOf(false) }
    var measuredFolderTrayHeightPx by remember(expandedFolderId) { mutableIntStateOf(0) }

    val effectiveDragDeltaY = dragRawDeltaY + (scrollState.value - dragStartScrollY)

    // Delay folder-merge confirmation slightly so passing across a tile while reordering never creates an accidental folder
    LaunchedEffect(draggingTileId, hoverFolderCandidateId) {
        val candidate = hoverFolderCandidateId
        if (draggingTileId == null || candidate == null) {
            hoverFolderTargetId = null
            return@LaunchedEffect
        }
        delay(220L)
        if (draggingTileId != null && hoverFolderCandidateId == candidate) {
            hoverFolderTargetId = candidate
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val maskTrackers = remember { MaskTrackers() }
    val tileCutouts = remember { mutableStateMapOf<String, TileCutoutEntry>() }

    val selectedTile = remember(tiles, selectedTileId) {
        tiles.firstOrNull { it.id == selectedTileId }
    }

    val expandedFolder = remember(tiles, expandedFolderId) {
        tiles.firstOrNull { it.id == expandedFolderId && it.isFolder }
    }

    val hasActiveBackground = settings.showBackgroundPicture &&
        !settings.performanceMode &&
        settings.wallpaperMode != WallpaperMode.NONE
    val isBlurMode = hasActiveBackground && settings.glassModeEnabled && !settings.performanceMode
    val useSystemWallpaper = hasActiveBackground && settings.wallpaperMode == WallpaperMode.SYSTEM_WALLPAPER
    val isTilesOnlyMode = hasActiveBackground && settings.backgroundDisplayMode == BackgroundDisplayMode.TILES_ONLY
    val windowsStatusBarHeight = rememberWindowsStatusBarHeight()
    val supportsNativeCrossWindowBlur = rememberIsCrossWindowBlurEnabled()

    val pullTriggerPx = with(density) { 58.dp.toPx() }
    val swipeDownEnabled = !isEditMode && expandedFolderId == null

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
                    },
                    onLongPress = {
                        if (!isEditMode && expandedFolderId == null) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressEmptySpace()
                        }
                    }
                )
            }
            .testTag("start_screen_root")
    ) {
        // 1. Parallax Start Background Picture (also renders blurred bitmap fallback for SYSTEM_WALLPAPER in Glass Mode)
        if (hasActiveBackground && (!useSystemWallpaper || isBlurMode)) {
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
                    val dX = dragRawDeltaX
                    val dY = effectiveDragDeltaY

                    tileCutouts.values.forEach { cutout ->
                        val isDragged = activeDragId == cutout.id
                        val rawOffset = if (isDragged) {
                            IntOffset(
                                x = dragStartOriginX + dX.roundToInt(),
                                y = dragStartOriginY + dY.roundToInt()
                            )
                        } else {
                            cutout.animatedOffset.value
                        }
                        val cutoutW = cutout.animatedWidthPx.value
                        val cutoutH = cutout.animatedHeightPx.value
                        val tileScale = if (isDragged) 1.06f else cutout.animatedScale.value
                        val rawX = if (isRtl && gridWidth > 0f) {
                            gridWidth - rawOffset.x - cutoutW
                        } else {
                            rawOffset.x.toFloat()
                        }
                        val scaledW = cutoutW * tileScale
                        val scaledH = cutoutH * tileScale
                        val left = gridLeft + rawX + (cutoutW - scaledW) / 2f
                        val top = gridTop + rawOffset.y + (cutoutH - scaledH) / 2f

                        val cutoutRadiusPx = MetroWin11Style.tileCornerRadius(
                            cutout.tileSize,
                            settings.windows11Mode
                        ).toPx() * tileScale
                        if (cutoutRadiusPx > 0f) {
                            drawRoundRect(
                                color = Color.Transparent,
                                topLeft = Offset(left, top),
                                size = Size(scaledW, scaledH),
                                cornerRadius = CornerRadius(cutoutRadiusPx, cutoutRadiusPx),
                                blendMode = BlendMode.Clear
                            )
                        } else {
                            drawRect(
                                color = Color.Transparent,
                                topLeft = Offset(left, top),
                                size = Size(scaledW, scaledH),
                                blendMode = BlendMode.Clear
                            )
                        }
                    }
                }
            } else {
                // Subtle readability scrim; when Background Blur mode is on, adapts cleanly for real blur vs fallback frosted veil
                val scrimAlpha = if (isBlurMode) {
                    MetroGlassStyle.blurBackdropScrimAlpha(
                        intensity = settings.glassIntensity,
                        supportsNativeBlur = !useSystemWallpaper || supportsNativeCrossWindowBlur
                    )
                } else {
                    0.22f
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = scrimAlpha))
                )
            }
        }

        // 2. Main Scrollable Start Tile Grid + bottom icon-only All apps bar
        val useLightChrome = hasActiveBackground && !isTilesOnlyMode
        val headerFg = if (useLightChrome) Color.White else MaterialTheme.colorScheme.onBackground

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
            val sideMarginDp = if (settings.windows11Mode) 12.dp else 10.dp
            val gutterDp = if (settings.windows11Mode) 6.dp else 4.dp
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

            // Live preview reflow while reordering (holds original order steady when locked onto a folder-merge target)
            val displayTiles = remember(
                tiles,
                draggingTileId,
                previewTargetRow,
                previewTargetCol,
                hoverFolderTargetId,
                unitColumns
            ) {
                val activeId = draggingTileId
                if (activeId == null || hoverFolderTargetId != null) {
                    tiles
                } else {
                    TilePackingEngine.moveAndReflow(
                        items = tiles,
                        draggedId = activeId,
                        targetRow = previewTargetRow,
                        targetCol = previewTargetCol,
                        unitColumns = unitColumns
                    )
                }
            }
            val displayTileById = remember(displayTiles) { displayTiles.associateBy { it.id } }
            val draggedPreviewTile = remember(displayTileById, draggingTileId) {
                draggingTileId?.let { displayTileById[it] }
            }

            // Finger-locked auto-scroll when dragging near top or bottom viewport edge
            val latestDragRawDeltaY by rememberUpdatedState(dragRawDeltaY)
            val latestDragStartOriginY by rememberUpdatedState(dragStartOriginY)
            val latestDragStartScrollY by rememberUpdatedState(dragStartScrollY)
            val latestDragTileRowSpan by rememberUpdatedState(dragTileRowSpan)
            val latestStridePx by rememberUpdatedState(stridePx)
            val latestViewportHeightPx by rememberUpdatedState(viewportHeightPx)
            val latestCellPx by rememberUpdatedState(cellPx)
            val latestUnitColumns by rememberUpdatedState(unitColumns)
            val latestTiles by rememberUpdatedState(tiles)
            val latestPreviewTargetRow by rememberUpdatedState(previewTargetRow)
            val latestPreviewTargetCol by rememberUpdatedState(previewTargetCol)
            val latestIsEditMode by rememberUpdatedState(isEditMode)
            val latestSelectedTileId by rememberUpdatedState(selectedTileId)
            val latestOnEnterEditMode by rememberUpdatedState(onEnterEditMode)
            val latestOnMoveTile by rememberUpdatedState(onMoveTile)
            val latestOnDropIntoFolder by rememberUpdatedState(onDropIntoFolder)
            val latestHoverFolderTargetId by rememberUpdatedState(hoverFolderTargetId)

            val autoScrollEdgePx = with(density) { 88.dp.toPx() }
            LaunchedEffect(draggingTileId) {
                val activeId = draggingTileId ?: return@LaunchedEffect
                while (draggingTileId == activeId) {
                    val liveDeltaY = latestDragRawDeltaY + (scrollState.value - latestDragStartScrollY)
                    val tileHeightPx = latestDragTileRowSpan * latestStridePx
                    val tileTopInViewport = latestDragStartOriginY + liveDeltaY - scrollState.value
                    val tileBottomInViewport = tileTopInViewport + tileHeightPx
                    when {
                        tileTopInViewport < autoScrollEdgePx && scrollState.value > 0 -> {
                            val intensity = ((autoScrollEdgePx - tileTopInViewport) / autoScrollEdgePx).coerceIn(0.25f, 1f)
                            val step = (26f * intensity).roundToInt().coerceAtLeast(4)
                            scrollState.scrollTo((scrollState.value - step).coerceAtLeast(0))
                        }
                        tileBottomInViewport > latestViewportHeightPx - autoScrollEdgePx && scrollState.value < scrollState.maxValue -> {
                            val intensity = ((tileBottomInViewport - (latestViewportHeightPx - autoScrollEdgePx)) / autoScrollEdgePx).coerceIn(0.25f, 1f)
                            val step = (26f * intensity).roundToInt().coerceAtLeast(4)
                            scrollState.scrollTo((scrollState.value + step).coerceAtMost(scrollState.maxValue))
                        }
                    }
                    delay(16L)
                }
            }

            // Report only visible tiles that genuinely cycle on a calm timer (Photos carousel & People mosaic with overflow contacts).
            // All other tiles animate strictly when their real payload actually updates.
            LaunchedEffect(tiles, contacts.size, settings.photoTileUris.size, scrollState.value, viewportHeightPx) {
                val topPx = scrollState.value.toFloat()
                val bottomPx = topPx + viewportHeightPx
                val visible = tiles.filter { tile ->
                    if (!tile.liveTileEnabled || tile.isFolder || tile.tileType == TileType.WIDGET) {
                        return@filter false
                    }
                    val canCycle = when (tile.tileType) {
                        TileType.PHOTOS -> settings.photoTileUris.size != 1
                        TileType.CONTACT -> {
                            val slots = resolvePeopleVisibleSlotCount(tile.size, contacts.size)
                            contacts.size > slots
                        }
                        else -> false
                    }
                    if (!canCycle) return@filter false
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

                val displayedRows = TilePackingEngine.totalRows(displayTiles).coerceAtLeast(totalRows)
                // Tile grid canvas with precomputed exact coordinates
                val canvasHeightDp = with(density) {
                    (displayedRows * stridePx + folderExtraHeightPx + 24f).toDp()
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
                    val overlayPadPx = with(density) { SELECTED_TILE_OVERLAY_PAD_DP.roundToPx() }
                    val tileSpringFloat = remember {
                        spring<Float>(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    }

                    // Crisp target drop slot outline showing exactly where the dragged tile will land
                    if (draggingTileId != null && draggedPreviewTile != null && hoverFolderTargetId == null) {
                        val slotW = with(density) {
                            (cellPx * draggedPreviewTile.size.colSpan + gutterPx * (draggedPreviewTile.size.colSpan - 1)).toDp()
                        }
                        val slotH = with(density) {
                            (cellPx * draggedPreviewTile.size.rowSpan + gutterPx * (draggedPreviewTile.size.rowSpan - 1)).toDp()
                        }
                        val slotShiftY = if (expandedFolder != null && draggedPreviewTile.row >= expandedFolderAfterRow) {
                            folderExtraHeightPx.roundToInt()
                        } else {
                            0
                        }
                        val slotTargetOffset = IntOffset(
                            x = (draggedPreviewTile.col * stridePx).roundToInt(),
                            y = (draggedPreviewTile.row * stridePx).roundToInt() + slotShiftY
                        )
                        val animatedSlotOffset by animateIntOffsetAsState(
                            targetValue = slotTargetOffset,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "dropSlotOffset"
                        )
                        val slotShape = MetroWin11Style.tileShape(draggedPreviewTile.size, settings.windows11Mode)
                        Box(
                            modifier = Modifier
                                .offset { animatedSlotOffset }
                                .size(width = slotW, height = slotH)
                                .background(accentColor.copy(alpha = 0.22f), slotShape)
                                .border(2.dp, accentColor, slotShape)
                                .zIndex(0f)
                                .testTag("drag_drop_slot_indicator")
                        )
                    }

                    tiles.forEach { tile ->
                        key(tile.id) {
                            val isDragging = draggingTileId == tile.id
                            val isSelected = selectedTileId == tile.id
                            val isDropTarget = hoverFolderTargetId == tile.id
                            val layoutTile = displayTileById[tile.id] ?: tile

                            val targetTileWidthPx = cellPx * layoutTile.size.colSpan + gutterPx * (layoutTile.size.colSpan - 1)
                            val targetTileHeightPx = cellPx * layoutTile.size.rowSpan + gutterPx * (layoutTile.size.rowSpan - 1)

                            val animatedWidthPxState = animateFloatAsState(
                                targetValue = targetTileWidthPx,
                                animationSpec = tileSpringFloat,
                                label = "tileW_${tile.id}"
                            )
                            val animatedHeightPxState = animateFloatAsState(
                                targetValue = targetTileHeightPx,
                                animationSpec = tileSpringFloat,
                                label = "tileH_${tile.id}"
                            )
                            val animatedCutoutScaleState = animateFloatAsState(
                                targetValue = when {
                                    isDropTarget -> 1.05f
                                    isDragging -> 1.06f
                                    isEditMode && isSelected -> 1.0f
                                    isEditMode -> 0.90f
                                    else -> 1f
                                },
                                animationSpec = tileSpringFloat,
                                label = "tileCutoutScale_${tile.id}"
                            )

                            val animatedWidthDp = with(density) { animatedWidthPxState.value.toDp() }
                            val animatedHeightDp = with(density) { animatedHeightPxState.value.toDp() }

                            val shiftDownForFolderPx = if (expandedFolder != null && layoutTile.row >= expandedFolderAfterRow) {
                                folderExtraHeightPx.roundToInt()
                            } else {
                                0
                            }

                            val baseOffsetX = (layoutTile.col * stridePx).roundToInt()
                            val baseOffsetY = (layoutTile.row * stridePx).roundToInt() + shiftDownForFolderPx

                            val animatedOffsetState = animateIntOffsetAsState(
                                targetValue = IntOffset(baseOffsetX, baseOffsetY),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "tilePos_${tile.id}"
                            )
                            val animatedOffset = animatedOffsetState.value

                            val isTransparentWidget = tile.tileType == TileType.WIDGET && tile.customColorHex == 0x00000000L
                            SideEffect {
                                if (!isTransparentWidget) {
                                    tileCutouts[tile.id] = TileCutoutEntry(
                                        id = tile.id,
                                        tileSize = tile.size,
                                        animatedWidthPx = animatedWidthPxState,
                                        animatedHeightPx = animatedHeightPxState,
                                        animatedScale = animatedCutoutScaleState,
                                        baseOffsetX = baseOffsetX,
                                        baseOffsetY = baseOffsetY,
                                        animatedOffset = animatedOffsetState
                                    )
                                } else {
                                    tileCutouts.remove(tile.id)
                                }
                            }
                            DisposableEffect(tile.id) {
                                onDispose {
                                    tileCutouts.remove(tile.id)
                                }
                            }

                            val finalOffset = if (isDragging) {
                                IntOffset(
                                    x = dragStartOriginX + dragRawDeltaX.roundToInt(),
                                    y = dragStartOriginY + effectiveDragDeltaY.roundToInt()
                                )
                            } else {
                                animatedOffset
                            }

                            val payload = resolvePayloadForTile(tile, livePayloads)
                            val folderUnreadCount = remember(tile, livePayloads) {
                                if (tile.isFolder) {
                                    com.example.domain.engine.UnreadNotificationClassifier.computeFolderUnreadCount(tile, livePayloads)
                                } else {
                                    0
                                }
                            }
                            val folderBadgeSource = remember(tile, livePayloads) {
                                if (tile.isFolder) {
                                    com.example.domain.engine.UnreadNotificationClassifier.resolveFolderPrimarySource(tile, livePayloads)
                                } else {
                                    null
                                }
                            }

                            val cycleTileSize: () -> Unit = {
                                val nextSize = when {
                                    tile.isFolder -> tile.size.nextForFolder()
                                    tile.tileType == TileType.WIDGET -> tile.size.nextForWidget()
                                    else -> tile.size.nextForTile(unitColumns)
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onResizeTile(tile.id, nextSize)
                            }

                            MetroTileView(
                                tile = tile,
                                settings = settings,
                                livePayload = payload,
                                tilePhase = tilePhases[tile.id] ?: 0,
                                isEditMode = isEditMode,
                                isSelectedInEdit = isSelected || isDragging,
                                isDraggingInEdit = isDragging,
                                isDropFolderTarget = isDropTarget,
                                isLaunching = isLaunchingApp,
                                turnstileDelayMs = (tile.row * 16 + tile.col * 10),
                                iconCache = iconCache,
                                widgetHost = widgetHost,
                                onTap = { onTileTap(tile) },
                                onUnpin = { onUnpinTile(tile.id) },
                                onRequestResize = cycleTileSize,
                                onCustomize = { onCustomizeTile(tile.id) },
                                contacts = contacts,
                                weatherSnapshot = weatherSnapshot,
                                folderUnreadCount = folderUnreadCount,
                                folderBadgeSource = folderBadgeSource,
                                modifier = Modifier
                                    .offset { finalOffset }
                                    .size(width = animatedWidthDp, height = animatedHeightDp)
                                    .zIndex(
                                        when {
                                            isDragging -> 30f
                                            isEditMode && isSelected -> 20f
                                            isDropTarget -> 15f
                                            else -> 1f
                                        }
                                    )
                                    .pointerInput(tile.id) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val immediate = latestIsEditMode && latestSelectedTileId == tile.id
                                            val initialDragChange = if (immediate) {
                                                awaitTouchSlopOrCancellation(down.id) { change, _ ->
                                                    change.consume()
                                                }
                                            } else {
                                                awaitLongPressOrCancellation(down.id)
                                            } ?: return@awaitEachGesture

                                            val currentTile = latestTiles.firstOrNull { it.id == tile.id }
                                                ?: return@awaitEachGesture
                                            val startStride = latestStridePx
                                            val startOriginX = (currentTile.col * startStride).roundToInt()
                                            val startOriginY = (currentTile.row * startStride).roundToInt()
                                            val startScroll = scrollState.value

                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            latestOnEnterEditMode(currentTile.id)

                                            draggingTileId = currentTile.id
                                            dragStartScrollY = startScroll
                                            dragStartOriginX = startOriginX
                                            dragStartOriginY = startOriginY
                                            dragStartRow = currentTile.row
                                            dragStartCol = currentTile.col
                                            dragTileRowSpan = currentTile.size.rowSpan
                                            dragRawDeltaX = 0f
                                            dragRawDeltaY = 0f
                                            previewTargetRow = currentTile.row
                                            previewTargetCol = currentTile.col
                                            hoverFolderCandidateId = null
                                            hoverFolderTargetId = null

                                            val isRtlGrid = layoutDirection == LayoutDirection.Rtl
                                            val maxColSpan = currentTile.size.colSpan.coerceAtMost(latestUnitColumns)
                                            val maxValidCol = (latestUnitColumns - maxColSpan).coerceAtLeast(0)

                                            fun updateDragPosition(deltaX: Float, deltaY: Float) {
                                                val s = latestStridePx
                                                val c = latestCellPx
                                                val uCols = latestUnitColumns
                                                dragRawDeltaX += if (isRtlGrid) -deltaX else deltaX
                                                dragRawDeltaY += deltaY

                                                val effDeltaY = dragRawDeltaY + (scrollState.value - startScroll)
                                                val draggedW = currentTile.size.colSpan * s
                                                val draggedH = currentTile.size.rowSpan * s
                                                val centerX = startOriginX + dragRawDeltaX + draggedW / 2f
                                                val centerY = startOriginY + effDeltaY + draggedH / 2f

                                                // Folder merge only triggers when held squarely inside another tile's inner core
                                                val candidate = if (!currentTile.isFolder && currentTile.tileType != TileType.WIDGET) {
                                                    latestTiles.firstOrNull { other ->
                                                        if (other.id == currentTile.id || other.tileType == TileType.WIDGET) {
                                                            return@firstOrNull false
                                                        }
                                                        val ow = other.size.colSpan * s
                                                        val oh = other.size.rowSpan * s
                                                        val ox = other.col * s + ow / 2f
                                                        val oy = other.row * s + oh / 2f
                                                        abs(centerX - ox) < (ow * 0.28f).coerceAtLeast(c * 0.24f) &&
                                                            abs(centerY - oy) < (oh * 0.28f).coerceAtLeast(c * 0.24f)
                                                    }
                                                } else {
                                                    null
                                                }
                                                hoverFolderCandidateId = candidate?.id

                                                val nextCol = ((startOriginX + dragRawDeltaX) / s).roundToInt()
                                                    .coerceIn(0, maxValidCol.coerceAtMost((uCols - 1).coerceAtLeast(0)))
                                                val nextRow = ((startOriginY + effDeltaY) / s).roundToInt()
                                                    .coerceAtLeast(0)

                                                if (nextCol != previewTargetCol || nextRow != previewTargetRow) {
                                                    previewTargetCol = nextCol
                                                    previewTargetRow = nextRow
                                                    if (candidate == null) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                            }

                                            // Apply initial pointer movement when starting immediate drag past slop
                                            if (immediate) {
                                                val initialDelta = initialDragChange.positionChange()
                                                updateDragPosition(initialDelta.x, initialDelta.y)
                                            }

                                            val completed = drag(initialDragChange.id) { change ->
                                                val delta = change.positionChange()
                                                change.consume()
                                                updateDragPosition(delta.x, delta.y)
                                            }

                                            if (completed) {
                                                val folderTarget = latestHoverFolderTargetId
                                                if (folderTarget != null && !currentTile.isFolder) {
                                                    latestOnDropIntoFolder(currentTile.id, folderTarget)
                                                } else {
                                                    val finalRow = latestPreviewTargetRow
                                                    val finalCol = latestPreviewTargetCol
                                                    if (finalCol != dragStartCol || finalRow != dragStartRow) {
                                                        latestOnMoveTile(currentTile.id, finalRow, finalCol)
                                                    }
                                                }
                                            }

                                            draggingTileId = null
                                            dragRawDeltaX = 0f
                                            dragRawDeltaY = 0f
                                            hoverFolderCandidateId = null
                                            hoverFolderTargetId = null
                                        }
                                    }
                            )

                            // Clear visual folder-merge badge when hovering steadily over another tile's center
                            if (isDropTarget) {
                                Box(
                                    modifier = Modifier
                                        .offset { finalOffset }
                                        .size(width = animatedWidthDp, height = animatedHeightDp)
                                        .background(accentColor.copy(alpha = 0.55f), RectangleShape)
                                        .border(2.5.dp, Color.White, RectangleShape)
                                        .zIndex(25f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(accentColor, RectangleShape)
                                            .border(1.5.dp, Color.White, RectangleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CreateNewFolder,
                                            contentDescription = stringResource(R.string.drop_to_group_cd),
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            // Windows 10 Mobile floating corner controls positioned as an unclipped padded
                            // sibling above all tiles so the full 48.dp touch targets always hit reliably.
                            if (isEditMode && isSelected && !isDragging) {
                                SelectedTileEditOverlay(
                                    tile = tile,
                                    unitColumns = unitColumns,
                                    accentColor = accentColor,
                                    onUnpin = { onUnpinTile(tile.id) },
                                    onRequestResize = cycleTileSize,
                                    onCustomize = { onCustomizeTile(tile.id) },
                                    onToggleLiveTile = { enabled ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleTileLive(tile.id, enabled)
                                    },
                                    onUngroupFolder = if (tile.isFolder) {
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onUngroupFolder(tile.id)
                                        }
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                x = finalOffset.x - overlayPadPx,
                                                y = finalOffset.y - overlayPadPx
                                            )
                                        }
                                        .size(
                                            width = animatedWidthDp + SELECTED_TILE_OVERLAY_PAD_DP * 2,
                                            height = animatedHeightDp + SELECTED_TILE_OVERLAY_PAD_DP * 2
                                        )
                                        .zIndex(40f)
                                )
                            }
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
                            onUngroupFolder = onUngroupFolder,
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

            // Authentic Windows 10 Mobile bottom bar slot: swaps smoothly between "All apps ->"
            // and the Edit Mode Done/hint bar with zero vertical jump of the tile grid.
            val isRtl = layoutDirection == LayoutDirection.Rtl
            val isWin11Bar = settings.windows11Mode
            val barShape = MetroWin11Style.panelShape(isWin11Bar)
            val barControlShape = MetroWin11Style.controlShape(isWin11Bar)
            if (isEditMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .then(if (isWin11Bar) Modifier.padding(horizontal = 10.dp, vertical = 4.dp) else Modifier)
                        .heightIn(min = 48.dp)
                        .background(
                            color = if (isWin11Bar) Color(0xD81F232C) else Color.Black.copy(alpha = 0.72f),
                            shape = barShape
                        )
                        .then(
                            if (isWin11Bar) Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), barShape) else Modifier
                        )
                        .padding(start = 12.dp, end = 6.dp)
                        .testTag("edit_mode_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.edit_mode_bar_hint),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .padding(vertical = if (isWin11Bar) 5.dp else 0.dp)
                            .background(Color.White.copy(alpha = 0.14f), barControlShape)
                            .border(1.dp, Color.White.copy(alpha = if (isWin11Bar) 0.28f else 0.45f), barControlShape)
                            .clip(barControlShape)
                            .clickable(role = Role.Button, onClick = onOpenAddWidget)
                            .padding(horizontal = 10.dp)
                            .testTag("edit_mode_add_widget_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Widgets,
                            contentDescription = stringResource(R.string.add_widget),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.widget_picker_title),
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .padding(vertical = if (isWin11Bar) 5.dp else 0.dp)
                            .background(accentColor, barControlShape)
                            .clip(barControlShape)
                            .clickable(role = Role.Button, onClick = onExitEditMode)
                            .padding(horizontal = 14.dp)
                            .testTag("edit_mode_done_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.edit_mode_done),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button, onClick = onOpenAllApps)
                            .padding(horizontal = 6.dp)
                            .testTag("start_all_apps_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.all_apps),
                            color = headerFg.copy(alpha = 0.92f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Light
                        )
                        // Hairline Windows 10 Mobile right chevron/arrow (mirrors cleanly in RTL)
                        Canvas(
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { scaleX = if (isRtl) -1f else 1f }
                        ) {
                            val strokeW = 1.4.dp.toPx()
                            val cy = size.height / 2f
                            drawLine(
                                color = headerFg.copy(alpha = 0.92f),
                                start = Offset(1.dp.toPx(), cy),
                                end = Offset(size.width - 1.5.dp.toPx(), cy),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                            val headPath = Path().apply {
                                moveTo(size.width - 6.dp.toPx(), cy - 4.8.dp.toPx())
                                lineTo(size.width - 1.2.dp.toPx(), cy)
                                lineTo(size.width - 6.dp.toPx(), cy + 4.8.dp.toPx())
                            }
                            drawPath(
                                path = headPath,
                                color = headerFg.copy(alpha = 0.92f),
                                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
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
                    .background(
                        accentColor.copy(alpha = 0.85f * pullProgress + 0.15f),
                        MetroWin11Style.controlShape(settings.windows11Mode)
                    )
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
    }
}

@Composable
internal fun StartWallpaperLayer(
    settings: LauncherSettings,
    parallaxOffsetY: Float
) {
    val isBlurEnabled = MetroWin11Style.isBackdropBlurEnabled(settings)
    val effectiveBlurIntensity = MetroWin11Style.effectiveBackdropBlurIntensity(settings)
    val blurRadiusDp = if (isBlurEnabled) {
        if (settings.windows11Mode && !settings.glassModeEnabled) {
            MetroWin11Style.acrylicBlurRadiusDp(effectiveBlurIntensity)
        } else {
            maxOf(
                if (settings.glassModeEnabled) MetroGlassStyle.blurRadiusDp(settings.glassIntensity) else 0.dp,
                if (settings.windows11Mode) MetroWin11Style.acrylicBlurRadiusDp(settings.win11AcrylicBlurIntensity) else 0.dp
            )
        }
    } else {
        0.dp
    }
    val scale = if (isBlurEnabled) 1.18f else 1.12f

    val transformModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = parallaxOffsetY
        }

    val renderBlurModifier = transformModifier.then(
        if (isBlurEnabled && blurRadiusDp > 0.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.blur(
                radius = blurRadiusDp,
                edgeTreatment = BlurredEdgeTreatment.Rectangle
            )
        } else {
            Modifier
        }
    )

    when (settings.wallpaperMode) {
        WallpaperMode.BUILTIN_HERO -> {
            val blurred = rememberBlurredDrawableBitmap(
                resId = R.drawable.img_wallpaper_hero,
                intensity = effectiveBlurIntensity,
                enabled = isBlurEnabled
            )
            if (blurred != null) {
                Image(
                    bitmap = blurred,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = transformModifier
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_wallpaper_hero),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = renderBlurModifier
                )
            }
        }
        WallpaperMode.BUILTIN_AURORA -> {
            val blurred = rememberBlurredDrawableBitmap(
                resId = R.drawable.img_wallpaper_aurora,
                intensity = effectiveBlurIntensity,
                enabled = isBlurEnabled
            )
            if (blurred != null) {
                Image(
                    bitmap = blurred,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = transformModifier
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_wallpaper_aurora),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = renderBlurModifier
                )
            }
        }
        WallpaperMode.BUILTIN_SUNSET -> {
            val blurred = rememberBlurredDrawableBitmap(
                resId = R.drawable.img_wallpaper_sunset,
                intensity = effectiveBlurIntensity,
                enabled = isBlurEnabled
            )
            if (blurred != null) {
                Image(
                    bitmap = blurred,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = transformModifier
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_wallpaper_sunset),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = renderBlurModifier
                )
            }
        }
        WallpaperMode.CUSTOM_URI -> {
            if (!settings.customWallpaperUri.isNullOrBlank()) {
                val blurred = rememberBlurredUriBitmap(
                    uriString = settings.customWallpaperUri,
                    intensity = effectiveBlurIntensity,
                    enabled = isBlurEnabled
                )
                if (blurred != null) {
                    Image(
                        bitmap = blurred,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = transformModifier
                    )
                } else {
                    AsyncImage(
                        model = settings.customWallpaperUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = renderBlurModifier
                    )
                }
            } else {
                val blurred = rememberBlurredDrawableBitmap(
                    resId = R.drawable.img_wallpaper_hero,
                    intensity = effectiveBlurIntensity,
                    enabled = isBlurEnabled
                )
                if (blurred != null) {
                    Image(
                        bitmap = blurred,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = transformModifier
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_wallpaper_hero),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = renderBlurModifier
                    )
                }
            }
        }
        WallpaperMode.SYSTEM_WALLPAPER -> {
            if (isBlurEnabled) {
                val blurredSys = rememberBlurredSystemWallpaperBitmap(
                    intensity = effectiveBlurIntensity,
                    enabled = true
                )
                if (blurredSys != null) {
                    Image(
                        bitmap = blurredSys,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = transformModifier
                    )
                } else {
                    // Fallback frosted veil over the transparent window when Android 13+ blocks direct wallpaper pixel reads
                    val k = settings.glassIntensity.coerceIn(0.2f, 1.0f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.06f + 0.08f * k))
                    )
                }
            }
        }
        WallpaperMode.NONE -> Unit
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

package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.icon.TileIconCache
import com.example.domain.model.ContactPreviewItem
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.TileItem
import com.example.widget.MetroWidgetHost
import kotlin.math.roundToInt

/**
 * Windows 10 Mobile inline folder expansion tray.
 * Supports:
 * - Safe inline renaming (commits on Done, Check button, blur, or collapse)
 * - Direct drag-and-drop reordering across the 3-column grid
 * - Accessible Reorder mode with Left/Right move controls, preview position badges, and Extract/Customize actions
 * - Direct shortcut to customize the folder's tile grid preview and color
 */
@Composable
fun FolderInlineExpander(
    folder: TileItem?,
    settings: LauncherSettings,
    livePayloads: Map<String, LiveTilePayload>,
    tilePhases: Map<String, Int>,
    isEditMode: Boolean,
    iconCache: TileIconCache,
    widgetHost: MetroWidgetHost,
    onRenameFolder: (String, String) -> Unit,
    onReorderChild: (folderId: String, childId: String, targetIndex: Int) -> Unit,
    onChildTap: (TileItem) -> Unit,
    onExtractChild: (folderId: String, childId: String) -> Unit,
    onUnpinChild: (String) -> Unit,
    onCustomizeChild: (String) -> Unit,
    onCustomizeFolder: (String) -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    onUngroupFolder: (String) -> Unit = {},
    onHeightChanged: (Int) -> Unit = {},
    contacts: List<ContactPreviewItem> = emptyList()
) {
    AnimatedVisibility(
        visible = folder != null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        if (folder != null) {
            val density = LocalDensity.current
            val haptic = LocalHapticFeedback.current
            val focusManager = LocalFocusManager.current
            val titleFocusRequester = remember(folder.id) { FocusRequester() }
            val accent = Color(settings.accentColorHex)
            val onAccent = if (accent.luminance() > 0.55f) Color(0xFF111111) else Color.White

            var editableTitle by remember(folder.id) { mutableStateOf(folder.label) }
            var isTitleFocused by remember(folder.id) { mutableStateOf(false) }
            var isReorderMode by remember(folder.id) { mutableStateOf(isEditMode) }
            var selectedChildId by remember(folder.id) { mutableStateOf<String?>(null) }

            var draggingChildId by remember(folder.id) { mutableStateOf<String?>(null) }
            var dragDeltaX by remember(folder.id) { mutableFloatStateOf(0f) }
            var dragDeltaY by remember(folder.id) { mutableFloatStateOf(0f) }
            var hoverTargetIndex by remember(folder.id) { mutableStateOf<Int?>(null) }

            // Sync external label edits (e.g. from Customize Folder dialog) without interrupting active typing
            LaunchedEffect(folder.label) {
                if (!isTitleFocused && editableTitle != folder.label) {
                    editableTitle = folder.label
                }
            }

            // Keep selection valid when children change (e.g. extracted or unpinned)
            val children = folder.folderChildren
            LaunchedEffect(children, isReorderMode) {
                if (selectedChildId != null && children.none { it.id == selectedChildId }) {
                    selectedChildId = children.firstOrNull()?.id
                } else if (isReorderMode && selectedChildId == null) {
                    selectedChildId = children.firstOrNull()?.id
                }
            }

            val trimmedTitle = editableTitle.trim()
            val isTitleDirty = trimmedTitle.isNotEmpty() && trimmedTitle != folder.label

            fun commitRename() {
                val candidate = editableTitle.trim()
                if (candidate.isNotEmpty() && candidate != folder.label) {
                    onRenameFolder(folder.id, candidate)
                } else if (candidate.isEmpty()) {
                    editableTitle = folder.label
                }
            }

            val previewCount = folder.folderPreviewStyle.maxPreviewItems.coerceAtMost(children.size)

            val isGlassMode = settings.glassModeEnabled && !settings.performanceMode
            val isWin11 = settings.windows11Mode
            val trayShape = MetroWin11Style.panelShape(isWin11)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size -> onHeightChanged(size.height) }
                    .then(
                        if (isGlassMode) {
                            Modifier
                                .background(
                                    MetroGlassStyle.glassSheetBackground(
                                        baseColor = MaterialTheme.colorScheme.surfaceVariant,
                                        intensity = settings.glassIntensity
                                    ),
                                    trayShape
                                )
                                .metroGlassBorder(
                                    intensity = settings.glassIntensity,
                                    width = 1.dp,
                                    shape = trayShape
                                )
                        } else {
                            Modifier
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f), trayShape)
                                .border(
                                    width = 1.dp,
                                    color = if (isWin11) Color.White.copy(alpha = 0.16f) else accent.copy(alpha = 0.78f),
                                    shape = trayShape
                                )
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("folder_inline_expander_${folder.id}")
            ) {
                // Header row: editable folder title + Save/Rename + Customize + Collapse
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BasicTextField(
                                value = editableTitle,
                                onValueChange = { next -> editableTitle = next },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        commitRename()
                                        focusManager.clearFocus()
                                    }
                                ),
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Light
                                ),
                                cursorBrush = SolidColor(accent),
                                decorationBox = { inner ->
                                    Box(modifier = Modifier.padding(vertical = 6.dp)) {
                                        if (editableTitle.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.folder_name_hint),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 18.sp
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(titleFocusRequester)
                                    .onFocusChanged { focusState ->
                                        val wasFocused = isTitleFocused
                                        isTitleFocused = focusState.isFocused
                                        if (wasFocused && !focusState.isFocused) {
                                            commitRename()
                                        }
                                    }
                                    .testTag("folder_title_input")
                            )

                            if (isTitleDirty) {
                                IconButton(
                                    onClick = {
                                        commitRename()
                                        focusManager.clearFocus()
                                    },
                                    modifier = Modifier.testTag("folder_rename_save_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = stringResource(R.string.folder_rename_save),
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = { titleFocusRequester.requestFocus() },
                                    modifier = Modifier.testTag("folder_rename_focus_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = stringResource(R.string.rename_tile),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isTitleFocused) 1.5.dp else 1.dp)
                                .background(
                                    if (isTitleFocused) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                )
                        )
                    }

                    IconButton(
                        onClick = {
                            commitRename()
                            focusManager.clearFocus()
                            onUngroupFolder(folder.id)
                        },
                        modifier = Modifier.testTag("folder_ungroup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOff,
                            contentDescription = stringResource(R.string.folder_ungroup_action),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            commitRename()
                            focusManager.clearFocus()
                            onCustomizeFolder(folder.id)
                        },
                        modifier = Modifier.testTag("folder_customize_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = stringResource(R.string.folder_customize_action),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            commitRename()
                            focusManager.clearFocus()
                            onCollapse()
                        },
                        modifier = Modifier.testTag("folder_collapse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.folder_collapse_action),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Compact preview metadata & Reorder toggle bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isReorderMode) {
                            stringResource(R.string.folder_reorder_active_hint, previewCount)
                        } else {
                            stringResource(R.string.folder_reorder_hint, previewCount)
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )

                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable {
                                isReorderMode = !isReorderMode
                                if (!isReorderMode) {
                                    selectedChildId = null
                                } else if (selectedChildId == null) {
                                    selectedChildId = children.firstOrNull()?.id
                                }
                            }
                            .padding(horizontal = 4.dp)
                            .testTag("folder_reorder_toggle"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .background(
                                    if (isReorderMode) accent else MaterialTheme.colorScheme.surfaceContainer,
                                    RectangleShape
                                )
                                .border(
                                    1.dp,
                                    if (isReorderMode) accent else MaterialTheme.colorScheme.outline,
                                    RectangleShape
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isReorderMode) Icons.Default.Check else Icons.Default.SwapHoriz,
                                contentDescription = null,
                                tint = if (isReorderMode) onAccent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(
                                    if (isReorderMode) R.string.folder_reorder_done else R.string.folder_reorder_toggle
                                ),
                                color = if (isReorderMode) onAccent else MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Interactive 3-column reorderable grid of child tiles
                val cols = 3
                val gutterDp = 4.dp
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cellDp = (maxWidth - gutterDp * (cols - 1)) / cols
                    val cellPx = with(density) { cellDp.toPx() }
                    val gutterPx = with(density) { gutterDp.toPx() }
                    val stridePx = cellPx + gutterPx
                    val rowCount = ((children.size + cols - 1) / cols).coerceAtLeast(1)
                    val gridHeightDp = cellDp * rowCount + gutterDp * (rowCount - 1)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gridHeightDp)
                            .testTag("folder_children_grid")
                    ) {
                        children.forEachIndexed { index, child ->
                            key(child.id) {
                                val row = index / cols
                                val col = index % cols
                                val baseX = (col * stridePx).roundToInt()
                                val baseY = (row * stridePx).roundToInt()
                                val isDragging = draggingChildId == child.id
                                val isSelected = isReorderMode && selectedChildId == child.id
                                val isDropSlot = draggingChildId != null && !isDragging && hoverTargetIndex == index
                                val shownInPreview = index < folder.folderPreviewStyle.maxPreviewItems

                                val animatedPos by animateIntOffsetAsState(
                                    targetValue = IntOffset(baseX, baseY),
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "folderChildPos_${child.id}"
                                )
                                val offset = if (isDragging) {
                                    IntOffset(
                                        x = baseX + dragDeltaX.roundToInt(),
                                        y = baseY + dragDeltaY.roundToInt()
                                    )
                                } else {
                                    animatedPos
                                }

                                Box(
                                    modifier = Modifier
                                        .offset { offset }
                                        .size(cellDp)
                                        .zIndex(if (isDragging) 10f else if (isSelected) 3f else 1f)
                                        .graphicsLayer {
                                            val s = when {
                                                isDragging -> 1.06f
                                                isDropSlot -> 0.94f
                                                else -> 1f
                                            }
                                            scaleX = s
                                            scaleY = s
                                            alpha = if (isDragging) 0.94f else 1f
                                        }
                                        .then(
                                            when {
                                                isDropSlot -> Modifier.border(2.dp, Color.White, RectangleShape)
                                                isSelected -> Modifier.border(2.dp, accent, RectangleShape)
                                                else -> Modifier
                                            }
                                        )
                                        .pointerInput(child.id, children.size, index, stridePx) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    isReorderMode = true
                                                    selectedChildId = child.id
                                                    draggingChildId = child.id
                                                    dragDeltaX = 0f
                                                    dragDeltaY = 0f
                                                    hoverTargetIndex = index
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragDeltaX += dragAmount.x
                                                    dragDeltaY += dragAmount.y
                                                    val centerX = baseX + dragDeltaX + cellPx / 2f
                                                    val centerY = baseY + dragDeltaY + cellPx / 2f
                                                    val targetCol = (centerX / stridePx).toInt().coerceIn(0, cols - 1)
                                                    val targetRow = (centerY / stridePx).toInt().coerceIn(0, rowCount - 1)
                                                    val targetIdx = (targetRow * cols + targetCol)
                                                        .coerceIn(0, (children.size - 1).coerceAtLeast(0))
                                                    if (hoverTargetIndex != targetIdx) {
                                                        hoverTargetIndex = targetIdx
                                                    }
                                                },
                                                onDragEnd = {
                                                    val targetIdx = hoverTargetIndex
                                                    if (targetIdx != null && targetIdx != index) {
                                                        onReorderChild(folder.id, child.id, targetIdx)
                                                    }
                                                    draggingChildId = null
                                                    dragDeltaX = 0f
                                                    dragDeltaY = 0f
                                                    hoverTargetIndex = null
                                                },
                                                onDragCancel = {
                                                    draggingChildId = null
                                                    dragDeltaX = 0f
                                                    dragDeltaY = 0f
                                                    hoverTargetIndex = null
                                                }
                                            )
                                        }
                                ) {
                                    MetroTileView(
                                        tile = child,
                                        settings = settings,
                                        livePayload = livePayloads[child.packageName],
                                        tilePhase = if (child.liveTileEnabled) tilePhases[child.id] ?: 0 else 0,
                                        isEditMode = false,
                                        isSelectedInEdit = isSelected,
                                        isDropFolderTarget = false,
                                        isLaunching = false,
                                        turnstileDelayMs = 0,
                                        iconCache = iconCache,
                                        widgetHost = widgetHost,
                                        onTap = {
                                            if (isReorderMode) {
                                                selectedChildId = child.id
                                            } else {
                                                commitRename()
                                                onChildTap(child)
                                            }
                                        },
                                        onUnpin = { onUnpinChild(child.id) },
                                        onRequestResize = {},
                                        onCustomize = { onCustomizeChild(child.id) },
                                        modifier = Modifier.size(cellDp),
                                        contacts = contacts
                                    )

                                    // Position badge in reorder mode (highlights slots included in preview)
                                    if (isReorderMode) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(4.dp)
                                                .background(
                                                    if (shownInPreview) accent else Color.Black.copy(alpha = 0.78f),
                                                    RectangleShape
                                                )
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = (index + 1).toString(),
                                                color = if (shownInPreview) onAccent else Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Selected child action bar in reorder mode (accessible 48.dp touch targets)
                val selectedIdx = children.indexOfFirst { it.id == selectedChildId }
                val selectedChild = children.getOrNull(selectedIdx)
                AnimatedVisibility(visible = isReorderMode && selectedChild != null) {
                    if (selectedChild != null) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                            Spacer(Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedChild.label,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val inPreview = selectedIdx < folder.folderPreviewStyle.maxPreviewItems
                                    Text(
                                        text = if (inPreview) {
                                            "#${selectedIdx + 1} · ${stringResource(R.string.folder_preview_position_hint)}"
                                        } else {
                                            "#${selectedIdx + 1} of ${children.size}"
                                        },
                                        color = if (inPreview) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        enabled = selectedIdx > 0,
                                        onClick = {
                                            onReorderChild(folder.id, selectedChild.id, selectedIdx - 1)
                                        },
                                        modifier = Modifier.testTag("folder_move_child_left")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = stringResource(R.string.folder_move_earlier),
                                            tint = if (selectedIdx > 0) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        enabled = selectedIdx < children.lastIndex,
                                        onClick = {
                                            onReorderChild(folder.id, selectedChild.id, selectedIdx + 1)
                                        },
                                        modifier = Modifier.testTag("folder_move_child_right")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = stringResource(R.string.folder_move_later),
                                            tint = if (selectedIdx < children.lastIndex) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onExtractChild(folder.id, selectedChild.id) },
                                        modifier = Modifier.testTag("extract_folder_child_${selectedChild.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Output,
                                            contentDescription = "Move ${selectedChild.label} out of folder",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onCustomizeChild(selectedChild.id) },
                                        modifier = Modifier.testTag("folder_customize_child_${selectedChild.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Tune,
                                            contentDescription = "Customize ${selectedChild.label}",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onUnpinChild(selectedChild.id) },
                                        modifier = Modifier.testTag("folder_unpin_child_${selectedChild.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Unpin ${selectedChild.label}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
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
}

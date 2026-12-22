package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Output
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.icon.TileIconCache
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.TileItem
import com.example.widget.MetroWidgetHost

/**
 * Windows 10 Mobile inline folder expansion tray.
 * Slides open directly beneath the folder's row with an editable title and tile grid.
 * Dragging/moving the last tile out automatically dissolves the folder via [TilePackingEngine].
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
    onChildTap: (TileItem) -> Unit,
    onExtractChild: (folderId: String, childId: String) -> Unit,
    onUnpinChild: (String) -> Unit,
    onCustomizeChild: (String) -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = folder != null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        if (folder != null) {
            var editableTitle by remember(folder.id, folder.label) { mutableStateOf(folder.label) }
            val accent = Color(settings.accentColorHex)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f), RectangleShape)
                    .border(1.dp, accent.copy(alpha = 0.7f), RectangleShape)
                    .padding(12.dp)
                    .testTag("folder_inline_expander_${folder.id}")
            ) {
                // Top accent bar + editable folder title + close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = editableTitle,
                        onValueChange = { next ->
                            editableTitle = next
                            onRenameFolder(folder.id, next)
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Light
                        ),
                        cursorBrush = SolidColor(accent),
                        decorationBox = { inner ->
                            Box {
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
                            .testTag("folder_title_input")
                    )

                    IconButton(
                        onClick = onCollapse,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Collapse folder",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Contained tiles laid out in 3-per-row Windows 10 Mobile folder grid
                val chunked = folder.folderChildren.chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    chunked.forEach { rowChildren ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowChildren.forEach { child ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                ) {
                                    MetroTileView(
                                        tile = child,
                                        settings = settings,
                                        livePayload = livePayloads[child.packageName],
                                        tilePhase = tilePhases[child.id] ?: 0,
                                        isEditMode = isEditMode,
                                        isSelectedInEdit = false,
                                        isDropFolderTarget = false,
                                        isLaunching = false,
                                        turnstileDelayMs = 0,
                                        iconCache = iconCache,
                                        widgetHost = widgetHost,
                                        onTap = { onChildTap(child) },
                                        onUnpin = { onUnpinChild(child.id) },
                                        onRequestResize = {},
                                        onCustomize = { onCustomizeChild(child.id) },
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    // Extract tile back to Start button
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(26.dp)
                                            .background(Color.Black.copy(alpha = 0.78f))
                                            .clickable { onExtractChild(folder.id, child.id) }
                                            .testTag("extract_folder_child_${child.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Output,
                                            contentDescription = "Move ${child.label} out of folder",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowChildren.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

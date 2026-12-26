package com.example.ui.components

import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.example.R
import com.example.data.icon.IconRenderConfig
import com.example.data.icon.TileIconCache
import com.example.domain.model.FolderPreviewStyle
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType

/**
 * Per-tile and per-folder Windows 10 Mobile customization dialog:
 * rename, resize, folder tile grid preview customization + live preview,
 * custom color override, live tile toggle, unpin, app info, uninstall.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TileCustomizationDialog(
    tile: TileItem,
    unitColumns: Int,
    accentColorHex: Long,
    onSave: (
        label: String,
        customColorHex: Long?,
        liveTileEnabled: Boolean,
        folderPreviewStyle: FolderPreviewStyle?,
        folderPreviewUseChildColors: Boolean?
    ) -> Unit,
    onResize: (TileSize) -> Unit,
    onUnpin: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit,
    iconCache: TileIconCache? = null,
    monochromeIcons: Boolean = true,
    iconRenderConfig: IconRenderConfig? = null,
    hideLabelsOnSmallTiles: Boolean = false,
    onManageGooglePhotos: (() -> Unit)? = null,
    onManageWeather: (() -> Unit)? = null,
    onUngroup: (() -> Unit)? = null,
    widgetProviderInfo: AppWidgetProviderInfo? = null,
    canReconfigureWidget: Boolean = false,
    onReconfigureWidget: (() -> Unit)? = null
) {
    var label by remember(tile.id) { mutableStateOf(tile.label) }
    var selectedColor by remember(tile.id) { mutableStateOf(tile.customColorHex) }
    var liveEnabled by remember(tile.id) { mutableStateOf(tile.liveTileEnabled) }
    var previewStyle by remember(tile.id) { mutableStateOf(tile.folderPreviewStyle) }
    var useChildColors by remember(tile.id) { mutableStateOf(tile.folderPreviewUseChildColors) }
    var isWidgetColorExpanded by remember(tile.id) { mutableStateOf(false) }

    val accent = Color(accentColorHex)
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF111111) else Color.White
    val previewBg = Color(selectedColor ?: accentColorHex)

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .imePadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                .border(1.dp, accent, RectangleShape)
                .clickable(enabled = false) {}
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
                .testTag("tile_customization_dialog")
        ) {
            Text(
                text = when {
                    tile.isFolder -> stringResource(R.string.customize_folder_title)
                    tile.tileType == TileType.WIDGET -> "CUSTOMIZE WIDGET"
                    else -> "CUSTOMIZE TILE"
                },
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = {
                    Text(
                        if (tile.isFolder) {
                            stringResource(R.string.folder_name_field_label)
                        } else {
                            "Tile name"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tile_rename_input")
            )

            Spacer(Modifier.height(14.dp))

            // Tile Size selector
            Text(
                text = if (tile.tileType == TileType.WIDGET) "Widget size" else "Tile size",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            val allowedSizes = when {
                tile.isFolder -> TileSize.allowedForFolder()
                tile.tileType == TileType.WIDGET -> TileSize.allowedForWidget()
                else -> TileSize.allowedForTile(unitColumns)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val chipShape = MetroWin11Style.controlShape(com.example.ui.theme.LocalIsWindows11.current)
                allowedSizes.forEach { sz ->
                    val active = sz == tile.size
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .background(if (active) accent else MaterialTheme.colorScheme.surfaceContainer, chipShape)
                            .clickable { onResize(sz) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("customize_size_${sz.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sz.displayName,
                            color = if (active) onAccent else MaterialTheme.colorScheme.onSurface,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }

            if (tile.isFolder) {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.folder_preview_section_title),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))

                // Live Start tile preview card
                val cardShape = MetroWin11Style.cardShape(com.example.ui.theme.LocalIsWindows11.current)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer, cardShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, cardShape)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val previewBoxSize = if (tile.size == TileSize.SMALL) 64.dp else 104.dp
                    Box(
                        modifier = Modifier
                            .size(previewBoxSize)
                            .background(previewBg, RectangleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.2f), RectangleShape)
                            .testTag("folder_live_preview_tile")
                    ) {
                        FolderTilePreviewContent(
                            tile = tile,
                            monochromeIcons = monochromeIcons,
                            hideLabelsOnSmallTiles = hideLabelsOnSmallTiles,
                            accentColorHex = accentColorHex,
                            iconCache = iconCache,
                            iconRenderConfig = iconRenderConfig,
                            previewStyleOverride = previewStyle,
                            useChildColorsOverride = useChildColors,
                            labelOverride = label.ifBlank { tile.label }
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = stringResource(R.string.folder_preview_live_label),
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.7.sp
                        )
                        Text(
                            text = previewStyle.displayName,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = previewStyle.description,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Preview Style chips
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FolderPreviewStyle.entries.forEach { style ->
                        val active = style == previewStyle
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .background(
                                    if (active) accent else MaterialTheme.colorScheme.surfaceContainer,
                                    RectangleShape
                                )
                                .border(
                                    1.dp,
                                    if (active) accent else MaterialTheme.colorScheme.outline,
                                    RectangleShape
                                )
                                .clickable { previewStyle = style }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("folder_preview_style_${style.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = style.displayName,
                                color = if (active) onAccent else MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Show child tile colors inside preview toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { useChildColors = !useChildColors }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.folder_preview_child_colors_title),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp
                        )
                        Text(
                            text = stringResource(R.string.folder_preview_child_colors_desc),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Switch(
                        checked = useChildColors,
                        onCheckedChange = { useChildColors = it },
                        modifier = Modifier.testTag("folder_preview_child_colors_toggle")
                    )
                }
            } else if (tile.tileType == TileType.WIDGET) {
                Spacer(Modifier.height(14.dp))
                val isTransparentBg = selectedColor == 0x00000000L
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { selectedColor = if (isTransparentBg) null else 0x00000000L },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.widget_transparent_bg_title),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp
                        )
                        Text(
                            text = stringResource(R.string.widget_transparent_bg_desc),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = isTransparentBg,
                        onCheckedChange = { transparent ->
                            selectedColor = if (transparent) 0x00000000L else null
                        },
                        modifier = Modifier.testTag("widget_transparent_bg_toggle")
                    )
                }
                if (canReconfigureWidget && widgetProviderInfo != null && onReconfigureWidget != null) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(accent, RectangleShape)
                            .clickable {
                                onDismiss()
                                onReconfigureWidget()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("tile_customize_reconfigure_widget"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.widget_reconfigure_button),
                            color = onAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { liveEnabled = !liveEnabled },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Live tile", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
                        Text(
                            text = if (liveEnabled) "Shows live flips & updates" else "Static icon only",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = liveEnabled,
                        onCheckedChange = { liveEnabled = it },
                        modifier = Modifier.testTag("tile_live_toggle")
                    )
                }
                if (tile.tileType == TileType.PHOTOS && onManageGooglePhotos != null) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(accent, RectangleShape)
                            .clickable {
                                onDismiss()
                                onManageGooglePhotos()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("tile_customize_manage_google_photos"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.photos_tile_manage_button),
                            color = onAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (tile.tileType == TileType.WEATHER && onManageWeather != null) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(accent, RectangleShape)
                            .clickable {
                                onDismiss()
                                onManageWeather()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("tile_customize_manage_weather"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.weather_manage_button),
                            color = onAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Per-tile / per-folder color override using the unified Windows 10 Mobile 48-color palette
            if (tile.tileType == TileType.WIDGET) {
                val chevronRotation by animateFloatAsState(
                    targetValue = if (isWidgetColorExpanded) 180f else 0f,
                    label = "widget_backdrop_chevron"
                )
                val currentColor = selectedColor
                val isTransparentSelected = currentColor == 0x00000000L
                val colorSummary = when {
                    isTransparentSelected -> stringResource(R.string.widget_backdrop_color_transparent)
                    currentColor == null -> stringResource(R.string.widget_backdrop_color_system)
                    else -> String.format(Locale.US, "#%06X", currentColor and 0x00FFFFFFL)
                }
                val outlineColor = MaterialTheme.colorScheme.outline
                val errorColor = MaterialTheme.colorScheme.error

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
                        .border(
                            width = 1.dp,
                            color = if (isWidgetColorExpanded) accent else outlineColor,
                            shape = RectangleShape
                        )
                        .clickable(role = Role.Button) {
                            isWidgetColorExpanded = !isWidgetColorExpanded
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("widget_backdrop_color_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(
                                color = if (isTransparentSelected) {
                                    Color.Transparent
                                } else {
                                    Color(currentColor ?: accentColorHex)
                                },
                                shape = RectangleShape
                            )
                            .border(1.dp, outlineColor, RectangleShape)
                            .drawBehind {
                                if (isTransparentSelected) {
                                    drawLine(
                                        color = errorColor,
                                        start = Offset(0f, size.height),
                                        end = Offset(size.width, 0f),
                                        strokeWidth = 1.5.dp.toPx()
                                    )
                                }
                            }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.widget_backdrop_color_title),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = colorSummary,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(
                            if (isWidgetColorExpanded) R.string.collapse else R.string.expand
                        ),
                        tint = if (isWidgetColorExpanded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation)
                    )
                }

                AnimatedVisibility(
                    visible = isWidgetColorExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("widget_backdrop_color_content")
                    ) {
                        AccentColorPalettePicker(
                            selectedColorHex = if (isTransparentSelected) null else selectedColor,
                            onSelectColor = { selectedColor = it },
                            showLivePreview = false,
                            showGroupFilters = true,
                            showCustomColorPicker = true,
                            compactColumns = 6,
                            allowSystemAccentReset = true,
                            systemAccentHex = accentColorHex,
                            onResetToSystemAccent = { selectedColor = null }
                        )
                    }
                }
            } else {
                Text(
                    text = if (tile.isFolder) "Folder color" else "Tile color",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                AccentColorPalettePicker(
                    selectedColorHex = if (selectedColor == 0x00000000L) null else selectedColor,
                    onSelectColor = { selectedColor = it },
                    showLivePreview = false,
                    showGroupFilters = true,
                    showCustomColorPicker = true,
                    compactColumns = 6,
                    allowSystemAccentReset = true,
                    systemAccentHex = accentColorHex,
                    onResetToSystemAccent = { selectedColor = null }
                )
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(10.dp))

            // Quick utility actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onUngroup != null && (tile.isFolder || tile.folderId != null)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
                            .clickable { onUngroup(); onDismiss() }
                            .padding(vertical = 10.dp, horizontal = 6.dp)
                            .testTag(if (tile.isFolder) "customize_ungroup_folder" else "customize_ungroup_app"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(
                                if (tile.isFolder) R.string.folder_ungroup_short else R.string.folder_ungroup_app_action
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (tile.packageName.isNotBlank() && !tile.packageName.startsWith("builtin.")) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
                            .clickable { onAppInfo(); onDismiss() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("App info", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
                            .clickable { onUninstall(); onDismiss() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Uninstall", color = Color(0xFFE81123), fontSize = 12.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, RectangleShape)
                        .clickable { onUnpin(); onDismiss() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Unpin", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .background(accent, RectangleShape)
                        .clickable {
                            onSave(
                                label,
                                selectedColor,
                                liveEnabled,
                                if (tile.isFolder) previewStyle else null,
                                if (tile.isFolder) useChildColors else null
                            )
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .testTag("tile_customize_save"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Save", color = onAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

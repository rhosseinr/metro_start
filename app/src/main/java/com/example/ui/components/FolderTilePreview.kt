package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.icon.IconRenderConfig
import com.example.data.icon.TileIconCache
import com.example.domain.model.FolderPreviewStyle
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.ui.theme.LocalIsWindows11

/**
 * Renders the customizable Windows 10 Mobile folder tile preview surface.
 * Reused inside both [MetroTileView] on Start and the live preview inside [TileCustomizationDialog].
 */
@Composable
fun FolderTilePreviewContent(
    tile: TileItem,
    monochromeIcons: Boolean,
    hideLabelsOnSmallTiles: Boolean,
    accentColorHex: Long,
    iconCache: TileIconCache?,
    modifier: Modifier = Modifier,
    previewStyleOverride: FolderPreviewStyle? = null,
    useChildColorsOverride: Boolean? = null,
    labelOverride: String? = null,
    iconRenderConfig: IconRenderConfig? = null,
    iconSizeScale: Float = 1.0f,
    reserveForBadge: Boolean = false
) {
    val effectiveIconConfig = iconRenderConfig ?: remember(monochromeIcons) {
        IconRenderConfig(monochrome = monochromeIcons)
    }
    val safeIconScale = (iconSizeScale * 0.5f + 0.5f).coerceIn(0.75f, 1.25f)
    val style = previewStyleOverride ?: tile.folderPreviewStyle
    val useChildColors = useChildColorsOverride ?: tile.folderPreviewUseChildColors
    val displayLabel = labelOverride ?: tile.label
    val isSmall = tile.size == TileSize.SMALL

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isVeryCompact = maxWidth < 52.dp || maxHeight < 52.dp
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp
        val showLabel = !isSmall || (!hideLabelsOnSmallTiles && !isVeryCompact)
        val bottomReserve = when {
            isSmall -> 0.dp
            isCompact -> 13.dp
            else -> 16.dp
        }
        val outerPad = when {
            isSmall && isVeryCompact -> 2.5.dp
            isSmall -> 4.dp
            isCompact -> 4.5.dp
            else -> 7.dp
        }
        val innerBottomPad = if (showLabel && !isSmall) {
            if (isCompact) 13.dp else 17.dp
        } else {
            outerPad
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = outerPad,
                    end = outerPad,
                    top = outerPad,
                    bottom = innerBottomPad
                )
        ) {
            val contentModifier = Modifier.fillMaxSize()

            when (style) {
                FolderPreviewStyle.GRID_2X2 -> FolderPreviewGrid(
                    children = tile.folderChildren,
                    rows = 2,
                    cols = 2,
                    spacing = when {
                        isSmall && isVeryCompact -> 1.5.dp
                        isSmall -> 2.dp
                        isCompact -> 2.dp
                        else -> 3.dp
                    },
                    iconSize = when {
                        isSmall && isVeryCompact -> 11.dp
                        isSmall -> 14.dp
                        isCompact -> 18.dp
                        else -> 24.dp
                    } * safeIconScale,
                    useChildColors = useChildColors,
                    accentColorHex = accentColorHex,
                    monochromeIcons = monochromeIcons,
                    iconCache = iconCache,
                    iconRenderConfig = effectiveIconConfig,
                    modifier = contentModifier
                )

                FolderPreviewStyle.GRID_3X3 -> FolderPreviewGrid(
                    children = tile.folderChildren,
                    rows = 3,
                    cols = 3,
                    spacing = if (isSmall || isCompact) 1.5.dp else 2.dp,
                    iconSize = when {
                        isSmall && isVeryCompact -> 8.dp
                        isSmall -> 10.dp
                        isCompact -> 12.dp
                        else -> 16.dp
                    } * safeIconScale,
                    useChildColors = useChildColors,
                    accentColorHex = accentColorHex,
                    monochromeIcons = monochromeIcons,
                    iconCache = iconCache,
                    iconRenderConfig = effectiveIconConfig,
                    modifier = contentModifier
                )

                FolderPreviewStyle.HERO_SPLIT -> FolderPreviewHeroSplit(
                    children = tile.folderChildren,
                    spacing = if (isSmall || isCompact) 1.5.dp else 3.dp,
                    isSmall = isSmall,
                    isCompact = isCompact,
                    isVeryCompact = isVeryCompact,
                    iconSizeScale = safeIconScale,
                    useChildColors = useChildColors,
                    accentColorHex = accentColorHex,
                    monochromeIcons = monochromeIcons,
                    iconCache = iconCache,
                    iconRenderConfig = effectiveIconConfig,
                    modifier = contentModifier
                )

                FolderPreviewStyle.LIST_STACK -> FolderPreviewListStack(
                    children = tile.folderChildren,
                    spacing = if (isSmall || isCompact) 1.5.dp else 2.5.dp,
                    isSmall = isSmall,
                    isCompact = isCompact,
                    iconSizeScale = safeIconScale,
                    useChildColors = useChildColors,
                    accentColorHex = accentColorHex,
                    monochromeIcons = monochromeIcons,
                    iconCache = iconCache,
                    iconRenderConfig = effectiveIconConfig,
                    modifier = contentModifier
                )

                FolderPreviewStyle.SINGLE_ICON -> FolderPreviewSingleIcon(
                    children = tile.folderChildren,
                    isSmall = isSmall,
                    isCompact = isCompact,
                    isVeryCompact = isVeryCompact,
                    iconSizeScale = safeIconScale,
                    useChildColors = useChildColors,
                    accentColorHex = accentColorHex,
                    monochromeIcons = monochromeIcons,
                    iconCache = iconCache,
                    iconRenderConfig = effectiveIconConfig,
                    modifier = contentModifier
                )
            }
        }

        if (showLabel) {
            UnifiedTileBottomLabel(
                text = displayLabel,
                tileSize = tile.size,
                isCompact = isCompact,
                reserveForBadge = reserveForBadge
            )
        }
    }
}

@Composable
private fun FolderPreviewGrid(
    children: List<TileItem>,
    rows: Int,
    cols: Int,
    spacing: Dp,
    iconSize: Dp,
    useChildColors: Boolean,
    accentColorHex: Long,
    monochromeIcons: Boolean,
    iconCache: TileIconCache?,
    iconRenderConfig: IconRenderConfig,
    modifier: Modifier = Modifier
) {
    val cellShape = MetroWin11Style.miniCellShape(LocalIsWindows11.current)
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        for (r in 0 until rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                for (c in 0 until cols) {
                    val idx = r * cols + c
                    val child = children.getOrNull(idx)
                    val cellBg = resolveFolderPreviewCellColor(child, useChildColors, accentColorHex)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(cellBg, cellShape)
                            .then(
                                if (child != null && useChildColors && child.customColorHex != null) {
                                    Modifier.border(0.5.dp, Color.White.copy(alpha = 0.25f), cellShape)
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (child != null) {
                            FolderMiniIcon(
                                child = child,
                                config = iconRenderConfig,
                                iconCache = iconCache,
                                size = iconSize,
                                tint = contentTintForCell(child, useChildColors)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderPreviewHeroSplit(
    children: List<TileItem>,
    spacing: Dp,
    isSmall: Boolean,
    isCompact: Boolean,
    isVeryCompact: Boolean,
    iconSizeScale: Float,
    useChildColors: Boolean,
    accentColorHex: Long,
    monochromeIcons: Boolean,
    iconCache: TileIconCache?,
    iconRenderConfig: IconRenderConfig,
    modifier: Modifier = Modifier
) {
    val lead = children.getOrNull(0)
    val second = children.getOrNull(1)
    val third = children.getOrNull(2)
    val cellShape = MetroWin11Style.miniCellShape(LocalIsWindows11.current)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing)
    ) {
        Box(
            modifier = Modifier
                .weight(1.35f)
                .fillMaxHeight()
                .background(resolveFolderPreviewCellColor(lead, useChildColors, accentColorHex), cellShape),
            contentAlignment = Alignment.Center
        ) {
            if (lead != null) {
                FolderMiniIcon(
                    child = lead,
                    config = iconRenderConfig,
                    iconCache = iconCache,
                    size = when {
                        isSmall && isVeryCompact -> 16.dp
                        isSmall -> 20.dp
                        isCompact -> 26.dp
                        else -> 36.dp
                    } * iconSizeScale,
                    tint = contentTintForCell(lead, useChildColors)
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            listOf(second, third).forEach { child ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(resolveFolderPreviewCellColor(child, useChildColors, accentColorHex), cellShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (child != null) {
                        FolderMiniIcon(
                            child = child,
                            config = iconRenderConfig,
                            iconCache = iconCache,
                            size = when {
                                isSmall && isVeryCompact -> 10.dp
                                isSmall -> 12.dp
                                isCompact -> 16.dp
                                else -> 22.dp
                            } * iconSizeScale,
                            tint = contentTintForCell(child, useChildColors)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderPreviewListStack(
    children: List<TileItem>,
    spacing: Dp,
    isSmall: Boolean,
    isCompact: Boolean,
    iconSizeScale: Float,
    useChildColors: Boolean,
    accentColorHex: Long,
    monochromeIcons: Boolean,
    iconCache: TileIconCache?,
    iconRenderConfig: IconRenderConfig,
    modifier: Modifier = Modifier
) {
    val cellShape = MetroWin11Style.miniCellShape(LocalIsWindows11.current)
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        for (i in 0..2) {
            val child = children.getOrNull(i)
            val tint = contentTintForCell(child, useChildColors)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(resolveFolderPreviewCellColor(child, useChildColors, accentColorHex), cellShape)
                    .padding(horizontal = if (isSmall || isCompact) 2.5.dp else 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isSmall) Arrangement.Center else Arrangement.Start
            ) {
                if (child != null) {
                    FolderMiniIcon(
                        child = child,
                        config = iconRenderConfig,
                        iconCache = iconCache,
                        size = when {
                            isSmall -> 10.dp
                            isCompact -> 13.dp
                            else -> 17.dp
                        } * iconSizeScale,
                        tint = tint
                    )
                    if (!isSmall) {
                        Spacer(Modifier.width(if (isCompact) 3.dp else 5.dp))
                        Text(
                            text = child.label,
                            color = tint,
                            fontSize = if (isCompact) 7.5.sp else 9.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderPreviewSingleIcon(
    children: List<TileItem>,
    isSmall: Boolean,
    isCompact: Boolean,
    isVeryCompact: Boolean,
    iconSizeScale: Float,
    useChildColors: Boolean,
    accentColorHex: Long,
    monochromeIcons: Boolean,
    iconCache: TileIconCache?,
    iconRenderConfig: IconRenderConfig,
    modifier: Modifier = Modifier
) {
    val lead = children.firstOrNull()
    val tint = contentTintForCell(lead, useChildColors)
    val cellShape = MetroWin11Style.miniCellShape(LocalIsWindows11.current)
    Box(
        modifier = modifier
            .background(
                if (lead != null && useChildColors && lead.customColorHex != null) {
                    Color(lead.customColorHex).copy(alpha = 0.88f)
                } else {
                    Color.White.copy(alpha = 0.14f)
                },
                cellShape
            )
    ) {
        if (lead != null) {
            FolderMiniIcon(
                child = lead,
                config = iconRenderConfig,
                iconCache = iconCache,
                size = when {
                    isSmall && isVeryCompact -> 22.dp
                    isSmall -> 28.dp
                    isCompact -> 36.dp
                    else -> 48.dp
                } * iconSizeScale,
                tint = tint,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        if (children.isNotEmpty() && !isSmall) {
            Text(
                text = children.size.toString(),
                color = tint.copy(alpha = 0.92f),
                fontSize = if (isCompact) 9.sp else 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = if (isCompact) 3.dp else 5.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun FolderMiniIcon(
    child: TileItem,
    config: IconRenderConfig,
    iconCache: TileIconCache?,
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier
) {
    var bmp by remember(child.packageName, child.className, config, iconCache) {
        mutableStateOf(
            if (iconCache != null && child.packageName.isNotBlank() && !child.packageName.startsWith("builtin.")) {
                iconCache.getCachedSync(child.packageName, child.className, config)
            } else {
                null
            }
        )
    }
    LaunchedEffect(child.packageName, child.className, config, iconCache) {
        if (iconCache != null && child.packageName.isNotBlank() && !child.packageName.startsWith("builtin.")) {
            bmp = iconCache.getOrLoadIcon(child.packageName, child.className, config, 96)
        }
    }
    val loaded = bmp
    if (loaded != null) {
        Image(
            bitmap = loaded.asImageBitmap(),
            contentDescription = child.label,
            modifier = modifier.size(size)
        )
    } else {
        Icon(
            imageVector = fallbackMetroIcon(child),
            contentDescription = child.label,
            tint = tint,
            modifier = modifier.size(size * 0.92f)
        )
    }
}


private fun resolveFolderPreviewCellColor(
    child: TileItem?,
    useChildColors: Boolean,
    accentColorHex: Long
): Color {
    if (child == null) return Color.White.copy(alpha = 0.05f)
    if (!useChildColors) return Color.White.copy(alpha = 0.16f)
    val customHex = child.customColorHex
    return if (customHex != null) {
        Color(customHex).copy(alpha = 0.92f)
    } else {
        Color(accentColorHex).copy(alpha = 0.45f)
    }
}

private fun contentTintForCell(child: TileItem?, useChildColors: Boolean): Color {
    if (child == null || !useChildColors) return Color.White
    val hex = child.customColorHex ?: return Color.White
    return if (Color(hex).luminance() > 0.55f) Color(0xFF111111) else Color.White
}

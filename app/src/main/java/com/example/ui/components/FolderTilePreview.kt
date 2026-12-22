package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import com.example.data.icon.TileIconCache
import com.example.domain.model.FolderPreviewStyle
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize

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
    labelOverride: String? = null
) {
    val style = previewStyleOverride ?: tile.folderPreviewStyle
    val useChildColors = useChildColorsOverride ?: tile.folderPreviewUseChildColors
    val displayLabel = labelOverride ?: tile.label
    val isSmall = tile.size == TileSize.SMALL
    val showLabel = !isSmall || !hideLabelsOnSmallTiles
    val bottomReserve = if (isSmall) 0.dp else 16.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(if (isSmall) 4.dp else 7.dp)
    ) {
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomReserve)

        when (style) {
            FolderPreviewStyle.GRID_2X2 -> FolderPreviewGrid(
                children = tile.folderChildren,
                rows = 2,
                cols = 2,
                spacing = if (isSmall) 2.dp else 3.dp,
                iconSize = if (isSmall) 11.dp else 18.dp,
                useChildColors = useChildColors,
                accentColorHex = accentColorHex,
                monochromeIcons = monochromeIcons,
                iconCache = iconCache,
                modifier = contentModifier
            )

            FolderPreviewStyle.GRID_3X3 -> FolderPreviewGrid(
                children = tile.folderChildren,
                rows = 3,
                cols = 3,
                spacing = if (isSmall) 1.5.dp else 2.dp,
                iconSize = if (isSmall) 8.dp else 12.dp,
                useChildColors = useChildColors,
                accentColorHex = accentColorHex,
                monochromeIcons = monochromeIcons,
                iconCache = iconCache,
                modifier = contentModifier
            )

            FolderPreviewStyle.HERO_SPLIT -> FolderPreviewHeroSplit(
                children = tile.folderChildren,
                spacing = if (isSmall) 2.dp else 3.dp,
                isSmall = isSmall,
                useChildColors = useChildColors,
                accentColorHex = accentColorHex,
                monochromeIcons = monochromeIcons,
                iconCache = iconCache,
                modifier = contentModifier
            )

            FolderPreviewStyle.LIST_STACK -> FolderPreviewListStack(
                children = tile.folderChildren,
                spacing = if (isSmall) 1.5.dp else 2.5.dp,
                isSmall = isSmall,
                useChildColors = useChildColors,
                accentColorHex = accentColorHex,
                monochromeIcons = monochromeIcons,
                iconCache = iconCache,
                modifier = contentModifier
            )

            FolderPreviewStyle.SINGLE_ICON -> FolderPreviewSingleIcon(
                children = tile.folderChildren,
                isSmall = isSmall,
                useChildColors = useChildColors,
                accentColorHex = accentColorHex,
                monochromeIcons = monochromeIcons,
                iconCache = iconCache,
                modifier = contentModifier
            )
        }

        if (showLabel) {
            FolderPreviewBottomLabel(text = displayLabel, isSmall = isSmall)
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
    modifier: Modifier = Modifier
) {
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
                            .background(cellBg, RectangleShape)
                            .then(
                                if (child != null && useChildColors && child.customColorHex != null) {
                                    Modifier.border(0.5.dp, Color.White.copy(alpha = 0.25f), RectangleShape)
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (child != null) {
                            FolderMiniIcon(
                                child = child,
                                monochrome = monochromeIcons,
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
    useChildColors: Boolean,
    accentColorHex: Long,
    monochromeIcons: Boolean,
    iconCache: TileIconCache?,
    modifier: Modifier = Modifier
) {
    val lead = children.getOrNull(0)
    val second = children.getOrNull(1)
    val third = children.getOrNull(2)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing)
    ) {
        Box(
            modifier = Modifier
                .weight(1.35f)
                .fillMaxHeight()
                .background(resolveFolderPreviewCellColor(lead, useChildColors, accentColorHex), RectangleShape),
            contentAlignment = Alignment.Center
        ) {
            if (lead != null) {
                FolderMiniIcon(
                    child = lead,
                    monochrome = monochromeIcons,
                    iconCache = iconCache,
                    size = if (isSmall) 16.dp else 28.dp,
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
                        .background(resolveFolderPreviewCellColor(child, useChildColors, accentColorHex), RectangleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (child != null) {
                        FolderMiniIcon(
                            child = child,
                            monochrome = monochromeIcons,
                            iconCache = iconCache,
                            size = if (isSmall) 10.dp else 16.dp,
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
    useChildColors: Boolean,
    accentColorHex: Long,
    monochromeIcons: Boolean,
    iconCache: TileIconCache?,
    modifier: Modifier = Modifier
) {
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
                    .background(resolveFolderPreviewCellColor(child, useChildColors, accentColorHex), RectangleShape)
                    .padding(horizontal = if (isSmall) 2.dp else 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isSmall) Arrangement.Center else Arrangement.Start
            ) {
                if (child != null) {
                    FolderMiniIcon(
                        child = child,
                        monochrome = monochromeIcons,
                        iconCache = iconCache,
                        size = if (isSmall) 9.dp else 13.dp,
                        tint = tint
                    )
                    if (!isSmall) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = child.label,
                            color = tint,
                            fontSize = 9.sp,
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
    useChildColors: Boolean,
    accentColorHex: Long,
    monochromeIcons: Boolean,
    iconCache: TileIconCache?,
    modifier: Modifier = Modifier
) {
    val lead = children.firstOrNull()
    val tint = contentTintForCell(lead, useChildColors)
    Box(
        modifier = modifier
            .background(
                if (lead != null && useChildColors && lead.customColorHex != null) {
                    Color(lead.customColorHex).copy(alpha = 0.88f)
                } else {
                    Color.White.copy(alpha = 0.14f)
                },
                RectangleShape
            )
    ) {
        if (lead != null) {
            FolderMiniIcon(
                child = lead,
                monochrome = monochromeIcons,
                iconCache = iconCache,
                size = if (isSmall) 20.dp else 34.dp,
                tint = tint,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        if (children.isNotEmpty() && !isSmall) {
            Text(
                text = children.size.toString(),
                color = tint.copy(alpha = 0.92f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 5.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun FolderMiniIcon(
    child: TileItem,
    monochrome: Boolean,
    iconCache: TileIconCache?,
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier
) {
    var bmp by remember(child.packageName, child.className, monochrome, iconCache) {
        mutableStateOf(
            if (iconCache != null && child.packageName.isNotBlank() && !child.packageName.startsWith("builtin.")) {
                iconCache.getCachedSync(child.packageName, child.className, monochrome)
            } else {
                null
            }
        )
    }
    LaunchedEffect(child.packageName, child.className, monochrome, iconCache) {
        if (iconCache != null && child.packageName.isNotBlank() && !child.packageName.startsWith("builtin.")) {
            bmp = iconCache.getOrLoadIcon(child.packageName, child.className, monochrome, 64)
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

@Composable
private fun BoxScope.FolderPreviewBottomLabel(text: String, isSmall: Boolean) {
    Text(
        text = text,
        color = Color.White,
        fontSize = if (isSmall) 10.sp else 12.sp,
        fontWeight = FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 1.dp, end = 6.dp, bottom = 0.dp)
    )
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

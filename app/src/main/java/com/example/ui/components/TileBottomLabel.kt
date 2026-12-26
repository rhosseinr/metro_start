package com.example.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.TileSize

/**
 * Single source of truth for bottom-start tile label geometry and typography so every tile
 * (app, folder, photos, people, calendar, clock, live back face) sits on the exact same baseline.
 */
object TileLabelMetrics {
    fun startInset(isSmall: Boolean, isCompact: Boolean): Dp =
        if (isSmall || isCompact) 6.dp else 8.dp

    fun bottomInset(isSmall: Boolean, isCompact: Boolean): Dp =
        if (isSmall || isCompact) 4.dp else 6.dp

    fun endInset(isSmall: Boolean, isCompact: Boolean, reserveForBadge: Boolean = true): Dp =
        if (!reserveForBadge) {
            if (isSmall || isCompact) 6.dp else 8.dp
        } else {
            if (isSmall || isCompact) 14.dp else 22.dp
        }

    fun textStyle(
        isSmall: Boolean,
        isCompact: Boolean,
        color: Color = Color.White,
        withShadow: Boolean = false
    ): TextStyle {
        val fontSize = when {
            isSmall -> 9.5.sp
            isCompact -> 10.sp
            else -> 11.5.sp
        }
        val lineHeight = when {
            isSmall -> 11.sp
            isCompact -> 12.sp
            else -> 14.sp
        }
        return TextStyle(
            color = color,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Start,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Bottom,
                trim = LineHeightStyle.Trim.LastLineBottom
            ),
            shadow = if (withShadow) {
                Shadow(
                    color = Color.Black.copy(alpha = 0.72f),
                    offset = Offset(0f, 1f),
                    blurRadius = 3f
                )
            } else {
                null
            }
        )
    }
}

/**
 * Shared corner label intended to be placed directly inside the tile's outer unpadded Box/BoxWithConstraints.
 */
@Composable
fun BoxScope.UnifiedTileBottomLabel(
    text: String,
    tileSize: TileSize,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    withShadow: Boolean = false,
    reserveForBadge: Boolean = true,
    maxLines: Int = 1
) {
    val isSmall = tileSize == TileSize.SMALL
    Text(
        text = text,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TileLabelMetrics.textStyle(
            isSmall = isSmall,
            isCompact = isCompact,
            color = color,
            withShadow = withShadow
        ),
        modifier = modifier
            .align(Alignment.BottomStart)
            .padding(
                start = TileLabelMetrics.startInset(isSmall = isSmall, isCompact = isCompact),
                end = TileLabelMetrics.endInset(
                    isSmall = isSmall,
                    isCompact = isCompact,
                    reserveForBadge = reserveForBadge
                ),
                bottom = TileLabelMetrics.bottomInset(isSmall = isSmall, isCompact = isCompact)
            )
    )
}

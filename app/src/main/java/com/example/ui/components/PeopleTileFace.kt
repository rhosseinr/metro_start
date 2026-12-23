package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.ContactPreviewItem
import com.example.domain.model.LauncherSettings
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import kotlin.math.abs

private val PeopleSlideEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

private val PeopleInitialColors = listOf(
    Color(0xFF00ABA9), // Teal
    Color(0xFFD80073), // Magenta
    Color(0xFFF09609), // Amber
    Color(0xFF339933), // Metro Green
    Color(0xFF8CBF26), // Lime
    Color(0xFF1BA1E2), // Cyan
    Color(0xFFA200FF), // Violet
    Color(0xFFE51400), // Crimson
    Color(0xFF008A00)  // Emerald
)

/**
 * Authentic Windows 10 Mobile People Live Tile:
 * - Lush edge-to-edge mosaic of borderless circular contact portraits (zero thick white rings)
 * - Exact proportional grid filling the tile cleanly (2x2 Small, 3x3 Medium, 6x3 Wide, 5x5 Large)
 * - Only cycles 1 circle slot at a time with a smooth vertical shutter slide when contacts exceed visible slots
 */
@Composable
fun PeopleLiveTileFrontFace(
    tile: TileItem,
    contacts: List<ContactPreviewItem>,
    settings: LauncherSettings,
    tilePhase: Int
) {
    val cols: Int
    val rows: Int
    when (tile.size) {
        TileSize.SMALL -> {
            cols = 2
            rows = 2
        }
        TileSize.MEDIUM -> {
            cols = 3
            rows = 3
        }
        TileSize.WIDE -> {
            cols = 6
            rows = 3
        }
        TileSize.LARGE -> {
            cols = 5
            rows = 5
        }
    }
    val slots = cols * rows
    val showLabel = tile.size != TileSize.SMALL || !settings.hideLabelsOnSmallTiles
    val outerPad = if (tile.size == TileSize.SMALL) 3.dp else 4.dp
    val gap = if (tile.size == TileSize.SMALL) 2.5.dp else 3.5.dp
    val shouldCycle = tile.liveTileEnabled && contacts.size > slots

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPad),
            contentAlignment = Alignment.Center
        ) {
            val circleW = (maxWidth - gap * (cols - 1)) / cols
            val circleH = (maxHeight - gap * (rows - 1)) / rows
            val diameter = minOf(circleW, circleH).coerceAtLeast(8.dp)

            Column(
                verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (r in 0 until rows) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (c in 0 until cols) {
                            val slotIdx = r * cols + c
                            // Rotate exactly one circle per calm tick using a step coprime to 4, 9, 18, and 25
                            val effectiveShift = if (shouldCycle) {
                                val fullRounds = tilePhase / slots
                                val rem = tilePhase % slots
                                val slotOrder = (slotIdx * 7) % slots
                                val slotCycles = fullRounds + if (slotOrder < rem) 1 else 0
                                slotCycles * slots
                            } else {
                                0
                            }
                            val contactIdx = (slotIdx + effectiveShift) % contacts.size
                            val contact = contacts[contactIdx]

                            Box(
                                modifier = Modifier
                                    .size(diameter)
                                    .clip(CircleShape)
                            ) {
                                AnimatedContent(
                                    targetState = contact,
                                    transitionSpec = {
                                        (slideInVertically(tween(420, easing = PeopleSlideEasing)) { it } + fadeIn(tween(260)))
                                            .togetherWith(slideOutVertically(tween(420, easing = PeopleSlideEasing)) { -it } + fadeOut(tween(220)))
                                    },
                                    label = "peopleCircle_${r}_$c"
                                ) { targetContact ->
                                    ContactCircleAvatar(
                                        contact = targetContact,
                                        isSmallCircle = diameter < 26.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showLabel && tile.size != TileSize.SMALL) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f))
                        )
                    )
            )
            Text(
                text = tile.label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 7.dp, end = 24.dp, bottom = 5.dp)
            )
        }
    }
}

@Composable
private fun ContactCircleAvatar(
    contact: ContactPreviewItem,
    isSmallCircle: Boolean,
    modifier: Modifier = Modifier
) {
    val initial = contact.displayName
        .trim()
        .firstOrNull()
        ?.uppercaseChar()
        ?.toString()
        ?: "?"
    val tintColor = PeopleInitialColors[abs(contact.displayName.hashCode()) % PeopleInitialColors.size]

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(tintColor.copy(alpha = 0.88f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!contact.photoThumbUri.isNullOrBlank()) {
            AsyncImage(
                model = contact.photoThumbUri,
                contentDescription = contact.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initial,
                color = Color.White,
                fontSize = if (isSmallCircle) 9.sp else 12.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

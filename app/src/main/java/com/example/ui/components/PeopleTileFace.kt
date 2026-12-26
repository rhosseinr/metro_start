package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.ContactPreviewItem
import com.example.domain.model.LauncherSettings
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import kotlin.math.abs

private val PeopleBubbleEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

/**
 * Refined flat matte palette inspired by Windows 10 Mobile's People Hub avatars.
 * Used only when a contact has no photo — flat single-tone fills with zero glossy gradients.
 */
private val PeopleFlatMonogramColors = listOf(
    Color(0xFF00ABA9), // Teal
    Color(0xFF1BA1E2), // Cyan
    Color(0xFF60A917), // Green
    Color(0xFF008A00), // Emerald
    Color(0xFFD80073), // Magenta
    Color(0xFF6A00FF), // Indigo
    Color(0xFFAA00FF), // Violet
    Color(0xFFFA6800), // Orange
    Color(0xFFE51400), // Crimson
    Color(0xFF647687), // Steel
    Color(0xFF0050EF), // Cobalt
    Color(0xFF76608A)  // Mauve
)

private data class PeopleBubbleSlot(
    val col: Int,
    val row: Int,
    val span: Int = 1
)

private data class PeopleBubbleLayout(
    val cols: Int,
    val rows: Int,
    val slots: List<PeopleBubbleSlot>
)

/**
 * Authentic Windows 10 Mobile People bubble layouts per tile size and available contact count.
 * Zero outer halo rings, zero divider bars, and zero ugly duplicate faces when count is small.
 */
private fun resolvePeopleBubbleLayout(size: TileSize, contactCount: Int): PeopleBubbleLayout = when (size) {
    TileSize.SMALL -> if (contactCount <= 1) {
        PeopleBubbleLayout(1, 1, listOf(PeopleBubbleSlot(0, 0, span = 1)))
    } else {
        PeopleBubbleLayout(
            cols = 2,
            rows = 2,
            slots = listOf(
                PeopleBubbleSlot(0, 0), PeopleBubbleSlot(1, 0),
                PeopleBubbleSlot(0, 1), PeopleBubbleSlot(1, 1)
            )
        )
    }

    TileSize.MEDIUM -> when {
        contactCount <= 1 -> PeopleBubbleLayout(1, 1, listOf(PeopleBubbleSlot(0, 0)))
        contactCount <= 5 -> PeopleBubbleLayout(
            cols = 2,
            rows = 2,
            slots = listOf(
                PeopleBubbleSlot(0, 0), PeopleBubbleSlot(1, 0),
                PeopleBubbleSlot(0, 1), PeopleBubbleSlot(1, 1)
            )
        )
        contactCount <= 8 -> PeopleBubbleLayout(
            // Classic 3×3 asymmetric cluster: 1 hero (2×2) + 5 small circles = 6 slots
            cols = 3,
            rows = 3,
            slots = listOf(
                PeopleBubbleSlot(0, 0, span = 2),
                PeopleBubbleSlot(2, 0), PeopleBubbleSlot(2, 1),
                PeopleBubbleSlot(0, 2), PeopleBubbleSlot(1, 2), PeopleBubbleSlot(2, 2)
            )
        )
        else -> PeopleBubbleLayout(
            // Classic Windows 10 Mobile Medium 3×3 uniform circular matrix
            cols = 3,
            rows = 3,
            slots = buildList {
                for (r in 0 until 3) {
                    for (c in 0 until 3) {
                        add(PeopleBubbleSlot(c, r))
                    }
                }
            }
        )
    }

    TileSize.WIDE, TileSize.FULL_WIDE -> when {
        contactCount <= 1 -> PeopleBubbleLayout(1, 1, listOf(PeopleBubbleSlot(0, 0)))
        contactCount == 2 -> PeopleBubbleLayout(2, 1, listOf(PeopleBubbleSlot(0, 0), PeopleBubbleSlot(1, 0)))
        contactCount == 3 -> PeopleBubbleLayout(
            3, 1, listOf(PeopleBubbleSlot(0, 0), PeopleBubbleSlot(1, 0), PeopleBubbleSlot(2, 0))
        )
        contactCount == 4 -> PeopleBubbleLayout(
            4, 1, listOf(
                PeopleBubbleSlot(0, 0), PeopleBubbleSlot(1, 0),
                PeopleBubbleSlot(2, 0), PeopleBubbleSlot(3, 0)
            )
        )
        contactCount <= 6 -> PeopleBubbleLayout(
            // 4×2 lattice: 1 hero (2×2) + 4 small = 5 slots
            cols = 4,
            rows = 2,
            slots = listOf(
                PeopleBubbleSlot(0, 0, span = 2),
                PeopleBubbleSlot(2, 0), PeopleBubbleSlot(3, 0),
                PeopleBubbleSlot(2, 1), PeopleBubbleSlot(3, 1)
            )
        )
        contactCount <= 11 -> PeopleBubbleLayout(
            // 5×2 lattice: 1 hero (2×2) + 6 small = 7 slots
            cols = 5,
            rows = 2,
            slots = listOf(
                PeopleBubbleSlot(0, 0, span = 2),
                PeopleBubbleSlot(2, 0), PeopleBubbleSlot(3, 0), PeopleBubbleSlot(4, 0),
                PeopleBubbleSlot(2, 1), PeopleBubbleSlot(3, 1), PeopleBubbleSlot(4, 1)
            )
        )
        else -> PeopleBubbleLayout(
            // Iconic Windows 10 Mobile Wide 6×3 diagonal dual-hero bubble mosaic (12 slots)
            cols = 6,
            rows = 3,
            slots = listOf(
                PeopleBubbleSlot(0, 0, span = 2),
                PeopleBubbleSlot(2, 0), PeopleBubbleSlot(3, 0), PeopleBubbleSlot(4, 0), PeopleBubbleSlot(5, 0),
                PeopleBubbleSlot(2, 1), PeopleBubbleSlot(3, 1, span = 2), PeopleBubbleSlot(5, 1),
                PeopleBubbleSlot(0, 2), PeopleBubbleSlot(1, 2), PeopleBubbleSlot(2, 2), PeopleBubbleSlot(5, 2)
            )
        )
    }

    TileSize.LARGE, TileSize.FULL_LARGE -> when {
        contactCount <= 1 -> PeopleBubbleLayout(1, 1, listOf(PeopleBubbleSlot(0, 0)))
        contactCount <= 4 -> PeopleBubbleLayout(
            cols = 2,
            rows = 2,
            slots = listOf(
                PeopleBubbleSlot(0, 0), PeopleBubbleSlot(1, 0),
                PeopleBubbleSlot(0, 1), PeopleBubbleSlot(1, 1)
            )
        )
        contactCount <= 8 -> PeopleBubbleLayout(
            // 3×3 lattice: 1 hero (2×2) + 5 small = 6 slots
            cols = 3,
            rows = 3,
            slots = listOf(
                PeopleBubbleSlot(0, 0, span = 2),
                PeopleBubbleSlot(2, 0), PeopleBubbleSlot(2, 1),
                PeopleBubbleSlot(0, 2), PeopleBubbleSlot(1, 2), PeopleBubbleSlot(2, 2)
            )
        )
        contactCount == 9 -> PeopleBubbleLayout(
            cols = 3,
            rows = 3,
            slots = buildList {
                for (r in 0 until 3) {
                    for (c in 0 until 3) {
                        add(PeopleBubbleSlot(c, r))
                    }
                }
            }
        )
        else -> PeopleBubbleLayout(
            // Iconic Windows 10 Mobile Large 4×4 diagonal dual-hero bubble mosaic (10 slots)
            cols = 4,
            rows = 4,
            slots = listOf(
                PeopleBubbleSlot(0, 0, span = 2),
                PeopleBubbleSlot(2, 0), PeopleBubbleSlot(3, 0),
                PeopleBubbleSlot(2, 1), PeopleBubbleSlot(3, 1),
                PeopleBubbleSlot(0, 2), PeopleBubbleSlot(1, 2),
                PeopleBubbleSlot(2, 2, span = 2),
                PeopleBubbleSlot(0, 3), PeopleBubbleSlot(1, 3)
            )
        )
    }
}

/**
 * Single source of truth used by [com.example.ui.screens.StartScreen] to determine whether
 * the People Live Tile has more contacts than visible circular slots and should cycle.
 */
fun resolvePeopleVisibleSlotCount(size: TileSize, contactCount: Int): Int {
    return resolvePeopleBubbleLayout(size, contactCount).slots.size
}

/**
 * Authentic Windows 10 Mobile People / Contacts Live Tile:
 * - Pure flat circular avatars floating directly on the tile's accent/glass surface
 * - Zero heavy halo border rings, zero horizontal divider lines, zero opaque black bars
 * - Iconic staggered bubble mosaics on Wide (6×3 dual-hero) and Large (4×4 dual-hero)
 * - Classic 3×3 bubble grid on Medium and 2×2 on Small
 * - Independent calm bubble transitions (alternating subtle slide roll & scale-fade pop)
 * - Tuned spacing and typography for both 3-column standard and 4-column "Show more tiles" mode
 */
@Composable
fun PeopleLiveTileFrontFace(
    tile: TileItem,
    contacts: List<ContactPreviewItem>,
    settings: LauncherSettings,
    tilePhase: Int
) {
    if (contacts.isEmpty()) {
        PeoplePlaceholderFrontFace(tile = tile, settings = settings)
        return
    }

    val isExtraTilesMode = settings.mediumColumns >= 4
    val showLabel = tile.size != TileSize.SMALL || (!settings.hideLabelsOnSmallTiles && !isExtraTilesMode)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isVeryCompact = maxWidth < 52.dp || maxHeight < 52.dp
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp

        val outerPad = when {
            tile.size == TileSize.SMALL && isVeryCompact -> 2.dp
            tile.size == TileSize.SMALL -> 3.dp
            isCompact -> 3.5.dp
            else -> 6.dp
        }
        val gap = when {
            tile.size == TileSize.SMALL && isVeryCompact -> 1.5.dp
            tile.size == TileSize.SMALL -> 2.dp
            isCompact -> 2.dp
            else -> 3.5.dp
        }

        if (contacts.size == 1 && tile.size != TileSize.SMALL) {
            PeopleSingleContactFace(
                contact = contacts.first(),
                label = tile.label,
                isWide = tile.size == TileSize.WIDE,
                isCompact = isCompact || maxWidth < 210.dp && tile.size == TileSize.WIDE,
                outerPad = outerPad,
                showLabel = showLabel
            )
            return@BoxWithConstraints
        }

        val layout = remember(tile.size, contacts.size) {
            resolvePeopleBubbleLayout(tile.size, contacts.size)
        }
        val shouldCycle = tile.liveTileEnabled && contacts.size > layout.slots.size

        PeopleBubbleLattice(
            layout = layout,
            contacts = contacts,
            shouldCycle = shouldCycle,
            tilePhase = tilePhase,
            outerPad = outerPad,
            gap = gap
        )

        if (showLabel && tile.size != TileSize.SMALL) {
            PeopleSubtleCornerLabel(
                label = tile.label,
                isCompact = isCompact || (tile.size == TileSize.WIDE && maxHeight < 100.dp)
            )
        }
    }
}

/**
 * Pure flat circular silhouette mosaic shown before Contacts permission is granted.
 * Mirrors the exact Windows 10 Mobile bubble geometry without borders or divider lines.
 */
@Composable
fun PeoplePlaceholderFrontFace(
    tile: TileItem,
    settings: LauncherSettings
) {
    val isExtraTilesMode = settings.mediumColumns >= 4
    val showLabel = tile.size != TileSize.SMALL || (!settings.hideLabelsOnSmallTiles && !isExtraTilesMode)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isVeryCompact = maxWidth < 52.dp || maxHeight < 52.dp
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp

        val outerPad = when {
            tile.size == TileSize.SMALL && isVeryCompact -> 2.dp
            tile.size == TileSize.SMALL -> 3.dp
            isCompact -> 4.dp
            else -> 7.dp
        }
        val gap = when {
            tile.size == TileSize.SMALL && isVeryCompact -> 1.5.dp
            tile.size == TileSize.SMALL -> 2.dp
            isCompact -> 2.5.dp
            else -> 4.dp
        }

        // Use the iconic full bubble layout for placeholder silhouettes on every tile size
        val layout = remember(tile.size) {
            val previewCount = when (tile.size) {
                TileSize.SMALL -> 4
                TileSize.MEDIUM -> 9
                TileSize.WIDE, TileSize.FULL_WIDE -> 12
                TileSize.LARGE, TileSize.FULL_LARGE -> 10
            }
            resolvePeopleBubbleLayout(tile.size, previewCount)
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPad),
            contentAlignment = Alignment.Center
        ) {
            val cellW = (maxWidth - gap * (layout.cols - 1)) / layout.cols
            val cellH = (maxHeight - gap * (layout.rows - 1)) / layout.rows
            val unitSize = minOf(cellW, cellH).coerceAtLeast(8.dp)
            val totalW = unitSize * layout.cols + gap * (layout.cols - 1)
            val totalH = unitSize * layout.rows + gap * (layout.rows - 1)

            Box(modifier = Modifier.size(width = totalW, height = totalH)) {
                layout.slots.forEachIndexed { idx, slot ->
                    val diameter = unitSize * slot.span + gap * (slot.span - 1)
                    val x = (unitSize + gap) * slot.col
                    val y = (unitSize + gap) * slot.row
                    val isHero = slot.span >= 2
                    val fillAlpha = when {
                        isHero -> 0.24f
                        idx % 3 == 0 -> 0.18f
                        idx % 2 == 0 -> 0.13f
                        else -> 0.10f
                    }
                    val iconAlpha = when {
                        isHero -> 0.94f
                        idx % 3 == 0 -> 0.78f
                        idx % 2 == 0 -> 0.60f
                        else -> 0.45f
                    }

                    Box(
                        modifier = Modifier
                            .offset(x = x, y = y)
                            .size(diameter)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = fillAlpha), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = if (idx == 0) tile.label else null,
                            tint = Color.White.copy(alpha = iconAlpha),
                            modifier = Modifier.size(diameter * 0.58f)
                        )
                    }
                }
            }
        }

        if (showLabel && tile.size != TileSize.SMALL) {
            PeopleSubtleCornerLabel(
                label = tile.label,
                isCompact = isCompact || (tile.size == TileSize.WIDE && maxHeight < 100.dp)
            )
        }
    }
}

@Composable
private fun PeopleSingleContactFace(
    contact: ContactPreviewItem,
    label: String,
    isWide: Boolean,
    isCompact: Boolean,
    outerPad: Dp,
    showLabel: Boolean
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPad)
    ) {
        val diameter = if (isWide) {
            minOf(maxWidth * 0.42f, maxHeight * 0.80f)
        } else {
            minOf(maxWidth, maxHeight) * 0.62f
        }.coerceAtLeast(24.dp)

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isCompact) 4.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
            ) {
                ContactFlatCircleAvatar(
                    contact = contact,
                    diameter = diameter,
                    isHero = true,
                    modifier = Modifier.size(diameter)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = contact.displayName,
                        color = Color.White,
                        fontSize = if (isCompact) 12.sp else 16.sp,
                        fontWeight = FontWeight.Light,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (showLabel) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = label,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = if (isCompact) 9.5.sp else 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ContactFlatCircleAvatar(
                    contact = contact,
                    diameter = diameter,
                    isHero = true,
                    modifier = Modifier.size(diameter)
                )
                Spacer(Modifier.height(if (isCompact) 2.dp else 4.dp))
                Text(
                    text = contact.displayName,
                    color = Color.White,
                    fontSize = if (isCompact) 9.5.sp else 12.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PeopleBubbleLattice(
    layout: PeopleBubbleLayout,
    contacts: List<ContactPreviewItem>,
    shouldCycle: Boolean,
    tilePhase: Int,
    outerPad: Dp,
    gap: Dp
) {
    val slotCount = layout.slots.size

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPad),
        contentAlignment = Alignment.Center
    ) {
        val cellW = (maxWidth - gap * (layout.cols - 1)) / layout.cols
        val cellH = (maxHeight - gap * (layout.rows - 1)) / layout.rows
        val unitSize = minOf(cellW, cellH).coerceAtLeast(8.dp)
        val totalW = unitSize * layout.cols + gap * (layout.cols - 1)
        val totalH = unitSize * layout.rows + gap * (layout.rows - 1)

        Box(modifier = Modifier.size(width = totalW, height = totalH)) {
            layout.slots.forEachIndexed { slotIdx, slot ->
                val diameter = unitSize * slot.span + gap * (slot.span - 1)
                val x = (unitSize + gap) * slot.col
                val y = (unitSize + gap) * slot.row
                val isHero = slot.span >= 2

                // Rotate one bubble per calm tick in a visually scattered coprime sequence
                val effectiveShift = if (shouldCycle) {
                    val fullRounds = tilePhase / slotCount
                    val rem = tilePhase % slotCount
                    val slotOrder = (slotIdx * 7) % slotCount
                    val slotCycles = fullRounds + if (slotOrder < rem) 1 else 0
                    slotCycles * slotCount
                } else {
                    0
                }
                val contact = contacts[(slotIdx + effectiveShift) % contacts.size]
                val useScalePop = slotIdx % 2 == 1

                Box(
                    modifier = Modifier
                        .offset(x = x, y = y)
                        .size(diameter)
                        .clip(CircleShape)
                ) {
                    AnimatedContent(
                        targetState = contact,
                        transitionSpec = {
                            if (useScalePop) {
                                (scaleIn(tween(420, easing = PeopleBubbleEasing), initialScale = 0.72f) +
                                    fadeIn(tween(280)))
                                    .togetherWith(
                                        scaleOut(tween(340, easing = PeopleBubbleEasing), targetScale = 0.72f) +
                                            fadeOut(tween(220))
                                    )
                            } else {
                                (slideInVertically(tween(440, easing = PeopleBubbleEasing)) { it } +
                                    fadeIn(tween(260)))
                                    .togetherWith(
                                        slideOutVertically(tween(440, easing = PeopleBubbleEasing)) { -it } +
                                            fadeOut(tween(220))
                                    )
                            }
                        },
                        label = "peopleBubble_${slot.col}_${slot.row}"
                    ) { targetContact ->
                        ContactFlatCircleAvatar(
                            contact = targetContact,
                            diameter = diameter,
                            isHero = isHero,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Authentic Windows 10 Mobile tile label placed directly at BottomStart (automatically BottomRight in RTL)
 * with only a feather-light text shadow and ultra-subtle corner fade so contact faces stay bright.
 */
@Composable
private fun BoxScope.PeopleSubtleCornerLabel(label: String, isCompact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isCompact) 18.dp else 24.dp)
            .align(Alignment.BottomCenter)
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f))
                )
            )
    )
    Text(
        text = label,
        color = Color.White,
        style = TextStyle(
            fontSize = if (isCompact) 9.5.sp else 11.5.sp,
            fontWeight = FontWeight.Normal,
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.55f),
                offset = Offset(0f, 1f),
                blurRadius = 3f
            )
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(
                start = if (isCompact) 5.dp else 7.dp,
                end = if (isCompact) 16.dp else 22.dp,
                bottom = if (isCompact) 2.5.dp else 4.dp
            )
    )
}

/**
 * Pure flat circular contact avatar matching Windows 10 Mobile:
 * no double halo ring, no white border stroke, no glossy gradient.
 */
@Composable
private fun ContactFlatCircleAvatar(
    contact: ContactPreviewItem,
    diameter: Dp,
    isHero: Boolean,
    modifier: Modifier = Modifier
) {
    val monogram = remember(contact.displayName, isHero, diameter) {
        buildContactMonogram(contact.displayName, allowTwoChars = isHero && diameter >= 44.dp)
    }
    val flatTint = PeopleFlatMonogramColors[
        abs(contact.displayName.hashCode()) % PeopleFlatMonogramColors.size
    ]
    val fontSize = when {
        diameter >= 68.dp -> 24.sp
        diameter >= 50.dp -> 18.sp
        diameter >= 38.dp -> 14.sp
        diameter >= 28.dp -> 11.5.sp
        diameter >= 20.dp -> 9.sp
        else -> 7.5.sp
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(flatTint, CircleShape),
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
                text = monogram,
                color = Color.White,
                fontSize = fontSize,
                fontWeight = if (isHero) FontWeight.Light else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

private fun buildContactMonogram(displayName: String, allowTwoChars: Boolean): String {
    val trimmed = displayName.trim()
    if (trimmed.isEmpty()) return "?"
    val parts = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (allowTwoChars && parts.size >= 2) {
        val first = parts.first().firstOrNull()
        val last = parts.last().firstOrNull()
        // Use 2-letter monogram only for Latin/Cyrillic characters so RTL scripts stay cleanly legible
        if (first != null && last != null && first.code < 0x0590 && last.code < 0x0590) {
            return "${first.uppercaseChar()}${last.uppercaseChar()}"
        }
    }
    return trimmed.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
}

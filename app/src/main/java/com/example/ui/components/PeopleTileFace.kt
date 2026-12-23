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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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

private val PeopleSlideEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

/**
 * Curated jewel-toned Metro portrait palette (top highlight -> deep base) for cohesive
 * contact monograms across dark, light, and translucent glass Start themes.
 */
private val PeopleGradientPalettes = listOf(
    Color(0xFF00C2BE) to Color(0xFF008B8A), // Teal
    Color(0xFFE03389) to Color(0xFFB1005B), // Magenta
    Color(0xFFF6AD2B) to Color(0xFFC97800), // Amber
    Color(0xFF4BB54F) to Color(0xFF287D2C), // Metro Green
    Color(0xFF39B7EF) to Color(0xFF007FC2), // Cyan
    Color(0xFFA75EFF) to Color(0xFF721FD4), // Violet
    Color(0xFFEC4C47) to Color(0xFFB91A16), // Crimson
    Color(0xFF5B8DEF) to Color(0xFF2B59C3), // Cobalt
    Color(0xFF26A69A) to Color(0xFF00695C)  // Emerald
)

/**
 * Authentic, refined Windows 10 Mobile People / Contacts Live Tile:
 * - Adaptive layout that avoids ugly repeated avatars when contact count is small
 * - Wide & Large spotlight layouts featuring a prominent hero portrait paired with a crisp circular mosaic
 * - Harmonious jewel-toned monogram gradients with subtle inner specular rims
 * - Smooth vertical shutter cycling 1 avatar slot at a time when contacts exceed visible slots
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

    val showLabel = tile.size != TileSize.SMALL || !settings.hideLabelsOnSmallTiles

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 96.dp
        val outerPad = when {
            tile.size == TileSize.SMALL -> 3.dp
            isCompact -> 5.dp
            else -> 7.dp
        }
        val gap = when {
            tile.size == TileSize.SMALL -> 2.5.dp
            isCompact -> 3.dp
            else -> 4.dp
        }

        when {
            // Single contact spotlight across Medium/Wide/Large
            contacts.size == 1 && tile.size != TileSize.SMALL -> {
                PeopleSingleSpotlightFace(
                    contact = contacts.first(),
                    label = tile.label,
                    isWideOrLarge = tile.size == TileSize.WIDE || tile.size == TileSize.LARGE,
                    isCompact = isCompact,
                    outerPad = outerPad
                )
            }

            // Wide: Hero spotlight portrait beside a crisp mosaic of circular contacts
            tile.size == TileSize.WIDE && contacts.size >= 4 -> {
                PeopleWideSpotlightFace(
                    contacts = contacts,
                    liveEnabled = tile.liveTileEnabled,
                    tilePhase = tilePhase,
                    outerPad = outerPad,
                    gap = gap,
                    isCompact = maxWidth < 190.dp,
                    label = tile.label,
                    showLabel = showLabel
                )
            }

            // Large: Editorial hero row (1 large + 2 medium) above a rich circular mosaic
            tile.size == TileSize.LARGE && contacts.size >= 5 -> {
                PeopleLargeEditorialFace(
                    contacts = contacts,
                    liveEnabled = tile.liveTileEnabled,
                    tilePhase = tilePhase,
                    outerPad = outerPad,
                    gap = gap,
                    isCompact = maxWidth < 190.dp,
                    label = tile.label,
                    showLabel = showLabel
                )
            }

            // Small & Medium (or compact counts): clean adaptive mosaic without ugly repetition
            else -> {
                val (cols, rows) = resolveAdaptiveGrid(tile.size, contacts.size)
                PeopleMosaicGrid(
                    contacts = contacts,
                    cols = cols,
                    rows = rows,
                    outerPad = outerPad,
                    gap = gap,
                    liveEnabled = tile.liveTileEnabled,
                    tilePhase = tilePhase,
                    bottomLabelReserve = if (showLabel && tile.size != TileSize.SMALL) 14.dp else 0.dp
                )
                if (showLabel && tile.size != TileSize.SMALL) {
                    PeopleBottomLabelScrim(label = tile.label, isCompact = isCompact)
                }
            }
        }
    }
}

/**
 * Elegant silhouette mosaic displayed on the People tile when Contacts permission
 * has not yet been granted or no contacts exist — far richer than a plain static icon.
 */
@Composable
fun PeoplePlaceholderFrontFace(
    tile: TileItem,
    settings: LauncherSettings
) {
    val showLabel = tile.size != TileSize.SMALL || !settings.hideLabelsOnSmallTiles

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 96.dp
        val outerPad = when {
            tile.size == TileSize.SMALL -> 4.dp
            isCompact -> 6.dp
            else -> 10.dp
        }
        val gap = if (tile.size == TileSize.SMALL) 2.5.dp else 4.dp

        val (cols, rows) = when (tile.size) {
            TileSize.SMALL -> 2 to 2
            TileSize.MEDIUM -> 3 to 2
            TileSize.WIDE -> 4 to 2
            TileSize.LARGE -> 3 to 3
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPad)
                .padding(bottom = if (showLabel && tile.size != TileSize.SMALL) 14.dp else 0.dp),
            contentAlignment = Alignment.Center
        ) {
            val cellW = (maxWidth - gap * (cols - 1)) / cols
            val cellH = (maxHeight - gap * (rows - 1)) / rows
            val diameter = minOf(cellW, cellH).coerceAtLeast(10.dp)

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
                            val idx = r * cols + c
                            val fillAlpha = when {
                                idx % 4 == 0 -> 0.24f
                                idx % 3 == 0 -> 0.17f
                                else -> 0.11f
                            }
                            val iconAlpha = when {
                                idx % 4 == 0 -> 0.92f
                                idx % 3 == 0 -> 0.72f
                                else -> 0.48f
                            }
                            Box(
                                modifier = Modifier
                                    .size(diameter)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = fillAlpha), CircleShape)
                                    .border(0.75.dp, Color.White.copy(alpha = fillAlpha + 0.10f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = if (idx == 0) tile.label else null,
                                    tint = Color.White.copy(alpha = iconAlpha),
                                    modifier = Modifier.size(diameter * 0.56f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showLabel && tile.size != TileSize.SMALL) {
            PeopleBottomLabelScrim(label = tile.label, isCompact = isCompact)
        }
    }
}

private fun resolveAdaptiveGrid(size: TileSize, contactCount: Int): Pair<Int, Int> {
    return when (size) {
        TileSize.SMALL -> when {
            contactCount <= 1 -> 1 to 1
            else -> 2 to 2
        }
        TileSize.MEDIUM -> when {
            contactCount <= 4 -> 2 to 2
            else -> 3 to 3
        }
        TileSize.WIDE -> when {
            contactCount <= 2 -> 2 to 1
            contactCount <= 3 -> 3 to 1
            else -> 4 to 2
        }
        TileSize.LARGE -> when {
            contactCount <= 4 -> 2 to 2
            else -> 3 to 3
        }
    }
}

@Composable
private fun PeopleSingleSpotlightFace(
    contact: ContactPreviewItem,
    label: String,
    isWideOrLarge: Boolean,
    isCompact: Boolean,
    outerPad: Dp
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPad)
    ) {
        val diameter = if (isWideOrLarge) {
            minOf(maxWidth * 0.44f, maxHeight * 0.72f)
        } else {
            minOf(maxWidth, maxHeight) * 0.58f
        }.coerceAtLeast(24.dp)

        if (isWideOrLarge) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(diameter)
                        .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                        .padding(2.dp)
                ) {
                    ContactCircleAvatar(
                        contact = contact,
                        diameter = diameter - 4.dp,
                        isHero = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = contact.displayName,
                        color = Color.White,
                        fontSize = if (isCompact) 13.sp else 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        color = Color.White.copy(alpha = 0.76f),
                        fontSize = if (isCompact) 10.sp else 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(diameter)
                        .border(1.25.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                        .padding(2.dp)
                ) {
                    ContactCircleAvatar(
                        contact = contact,
                        diameter = diameter - 4.dp,
                        isHero = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = contact.displayName,
                    color = Color.White,
                    fontSize = if (isCompact) 10.sp else 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PeopleWideSpotlightFace(
    contacts: List<ContactPreviewItem>,
    liveEnabled: Boolean,
    tilePhase: Int,
    outerPad: Dp,
    gap: Dp,
    isCompact: Boolean,
    label: String,
    showLabel: Boolean
) {
    val heroIndex = if (liveEnabled && contacts.size > 1) tilePhase % contacts.size else 0
    val heroContact = contacts[heroIndex]
    val gridContacts = remember(contacts, heroIndex) {
        contacts.filterIndexed { i, _ -> i != heroIndex }.ifEmpty { contacts }
    }
    val cols = if (gridContacts.size >= 8) 4 else 3
    val rows = 2

    Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPad)
                .padding(bottom = if (showLabel) 8.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
        ) {
            // Left: Featured circular portrait with subtle halo ring
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(0.42f),
                contentAlignment = Alignment.Center
            ) {
                val heroDiameter = (minOf(maxWidth, maxHeight) * 0.90f).coerceAtLeast(28.dp)
                Box(
                    modifier = Modifier
                        .size(heroDiameter)
                        .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        .padding(2.dp)
                        .clip(CircleShape)
                ) {
                    AnimatedContent(
                        targetState = heroContact,
                        transitionSpec = {
                            (slideInVertically(tween(460, easing = PeopleSlideEasing)) { it } + fadeIn(tween(300)))
                                .togetherWith(slideOutVertically(tween(460, easing = PeopleSlideEasing)) { -it } + fadeOut(tween(240)))
                        },
                        label = "peopleWideHero"
                    ) { target ->
                        ContactCircleAvatar(
                            contact = target,
                            diameter = heroDiameter - 4.dp,
                            isHero = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Right: Tight clean mosaic of secondary circular contacts
            Box(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                PeopleMosaicGrid(
                    contacts = gridContacts,
                    cols = cols,
                    rows = rows,
                    outerPad = 0.dp,
                    gap = gap,
                    liveEnabled = liveEnabled,
                    tilePhase = tilePhase,
                    bottomLabelReserve = 0.dp
                )
            }
        }

        if (showLabel) {
            PeopleBottomLabelScrim(label = label, isCompact = isCompact)
        }
    }
}

@Composable
private fun PeopleLargeEditorialFace(
    contacts: List<ContactPreviewItem>,
    liveEnabled: Boolean,
    tilePhase: Int,
    outerPad: Dp,
    gap: Dp,
    isCompact: Boolean,
    label: String,
    showLabel: Boolean
) {
    val heroIndex = if (liveEnabled && contacts.size > 1) tilePhase % contacts.size else 0
    val heroContact = contacts[heroIndex]
    val secondaryPool = remember(contacts, heroIndex) {
        contacts.filterIndexed { i, _ -> i != heroIndex }.ifEmpty { contacts }
    }
    val upperPair = secondaryPool.take(2)
    val lowerPool = secondaryPool.drop(2).ifEmpty { secondaryPool }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPad)
                .padding(bottom = if (showLabel) 14.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            // Top spotlight band: 1 hero avatar + name caption + 2 stacked companion avatars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.18f),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1.65f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    val heroDiameter = (minOf(maxWidth, maxHeight) * 0.88f).coerceAtLeast(36.dp)
                    Box(
                        modifier = Modifier
                            .size(heroDiameter)
                            .border(1.5.dp, Color.White.copy(alpha = 0.48f), CircleShape)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                    ) {
                        AnimatedContent(
                            targetState = heroContact,
                            transitionSpec = {
                                (slideInVertically(tween(460, easing = PeopleSlideEasing)) { it } + fadeIn(tween(300)))
                                    .togetherWith(slideOutVertically(tween(460, easing = PeopleSlideEasing)) { -it } + fadeOut(tween(240)))
                            },
                            label = "peopleLargeHero"
                        ) { target ->
                            ContactCircleAvatar(
                                contact = target,
                                diameter = heroDiameter - 5.dp,
                                isHero = true,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    upperPair.forEach { companion ->
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            val compD = (minOf(maxWidth, maxHeight) * 0.94f).coerceAtLeast(20.dp)
                            ContactCircleAvatar(
                                contact = companion,
                                diameter = compD,
                                isHero = false,
                                modifier = Modifier.size(compD)
                            )
                        }
                    }
                }
            }

            // Bottom subtle divider + dense portrait mosaic
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.14f))
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val (lowerCols, lowerRows) = if (lowerPool.size >= 8) 4 to 2 else 4 to 1
                PeopleMosaicGrid(
                    contacts = lowerPool,
                    cols = lowerCols,
                    rows = lowerRows,
                    outerPad = 0.dp,
                    gap = gap,
                    liveEnabled = liveEnabled,
                    tilePhase = tilePhase,
                    bottomLabelReserve = 0.dp
                )
            }
        }

        if (showLabel) {
            PeopleBottomLabelScrim(label = label, isCompact = isCompact)
        }
    }
}

@Composable
private fun PeopleMosaicGrid(
    contacts: List<ContactPreviewItem>,
    cols: Int,
    rows: Int,
    outerPad: Dp,
    gap: Dp,
    liveEnabled: Boolean,
    tilePhase: Int,
    bottomLabelReserve: Dp
) {
    val slots = cols * rows
    val shouldCycle = liveEnabled && contacts.size > slots

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPad)
            .padding(bottom = bottomLabelReserve),
        contentAlignment = Alignment.Center
    ) {
        val circleW = (maxWidth - gap * (cols - 1)) / cols
        val circleH = (maxHeight - gap * (rows - 1)) / rows
        val diameter = minOf(circleW, circleH).coerceAtLeast(10.dp)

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
                        // Rotate exactly one circle per calm tick using a step coprime to slot counts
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
                                    diameter = diameter,
                                    isHero = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.PeopleBottomLabelScrim(label: String, isCompact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isCompact) 22.dp else 28.dp)
            .align(Alignment.BottomCenter)
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.50f))
                )
            )
    )
    Text(
        text = label,
        color = Color.White,
        fontSize = if (isCompact) 10.sp else 11.5.sp,
        fontWeight = FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 7.dp, end = 22.dp, bottom = 4.dp)
    )
}

@Composable
private fun ContactCircleAvatar(
    contact: ContactPreviewItem,
    diameter: Dp,
    isHero: Boolean,
    modifier: Modifier = Modifier
) {
    val monogram = remember(contact.displayName, isHero, diameter) {
        buildContactMonogram(contact.displayName, allowTwoChars = isHero && diameter >= 46.dp)
    }
    val (topTint, bottomTint) = PeopleGradientPalettes[
        abs(contact.displayName.hashCode()) % PeopleGradientPalettes.size
    ]
    val fontSize = when {
        diameter >= 64.dp -> 22.sp
        diameter >= 48.dp -> 17.sp
        diameter >= 36.dp -> 13.5.sp
        diameter >= 26.dp -> 11.sp
        diameter >= 18.dp -> 9.sp
        else -> 7.5.sp
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(topTint.copy(alpha = 0.96f), bottomTint.copy(alpha = 0.96f))
                ),
                CircleShape
            )
            .border(
                width = if (isHero) 0.9.dp else 0.6.dp,
                color = Color.White.copy(alpha = 0.22f),
                shape = CircleShape
            ),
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
                fontWeight = if (isHero) FontWeight.SemiBold else FontWeight.Medium,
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

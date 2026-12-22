package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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

/**
 * Authentic Windows 10 Mobile People / Contacts Live Tile front face:
 * Renders a crisp mosaic of circular contact avatars (photos or initials) that rotate smoothly
 * across the user's real device contacts on every [tilePhase] tick.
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
            rows = 2
        }
        TileSize.WIDE -> {
            cols = 5
            rows = 2
        }
        TileSize.LARGE -> {
            cols = 4
            rows = 3
        }
    }
    val slots = cols * rows
    val showLabel = tile.size != TileSize.SMALL || !settings.hideLabelsOnSmallTiles
    val bottomPadding = if (showLabel) 20.dp else 4.dp

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (tile.size == TileSize.SMALL) 4.dp else 7.dp,
                    end = if (tile.size == TileSize.SMALL) 4.dp else 7.dp,
                    top = if (tile.size == TileSize.SMALL) 4.dp else 7.dp,
                    bottom = if (tile.size == TileSize.SMALL) 4.dp else bottomPadding
                ),
            verticalArrangement = Arrangement.spacedBy(if (tile.size == TileSize.SMALL) 3.dp else 5.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (tile.size == TileSize.SMALL) 3.dp else 5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (c in 0 until cols) {
                        val slotIdx = r * cols + c
                        val contactIdx = (slotIdx + tilePhase) % contacts.size
                        val contact = contacts[contactIdx]

                        AnimatedContent(
                            targetState = contact,
                            transitionSpec = {
                                (fadeIn(tween(360)) + scaleIn(tween(360), initialScale = 0.85f))
                                    .togetherWith(fadeOut(tween(260)) + scaleOut(tween(260), targetScale = 0.85f))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f),
                            label = "peopleSlot_${r}_$c"
                        ) { targetContact ->
                            ContactCircleAvatar(
                                contact = targetContact,
                                isSmallTile = tile.size == TileSize.SMALL,
                                modifier = Modifier.fillMaxSize()
                            )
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
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f))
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

/**
 * Back/live face of the People tile highlighting a featured contact with photo & name.
 */
@Composable
fun PeopleLiveTileBackFace(
    tile: TileItem,
    contacts: List<ContactPreviewItem>,
    settings: LauncherSettings,
    tilePhase: Int
) {
    val featured = contacts[tilePhase % contacts.size]
    val showLabel = tile.size != TileSize.SMALL || !settings.hideLabelsOnSmallTiles

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (tile.size == TileSize.SMALL) 5.dp else 10.dp)
    ) {
        if (tile.size == TileSize.SMALL) {
            ContactCircleAvatar(
                contact = featured,
                isSmallTile = false,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
            )
        } else if (tile.size == TileSize.WIDE) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ContactCircleAvatar(
                    contact = featured,
                    isSmallTile = false,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = featured.displayName,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${contacts.size} contacts",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = if (showLabel) 14.dp else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ContactCircleAvatar(
                    contact = featured,
                    isSmallTile = false,
                    modifier = Modifier.size(if (tile.size == TileSize.LARGE) 78.dp else 44.dp)
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = featured.displayName,
                    color = Color.White,
                    fontSize = if (tile.size == TileSize.LARGE) 15.sp else 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (showLabel && tile.size != TileSize.SMALL) {
            Text(
                text = tile.label,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
    }
}

@Composable
private fun ContactCircleAvatar(
    contact: ContactPreviewItem,
    isSmallTile: Boolean,
    modifier: Modifier = Modifier
) {
    val initial = contact.displayName
        .trim()
        .firstOrNull()
        ?.uppercaseChar()
        ?.toString()
        ?: "?"

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.24f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.42f), CircleShape),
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
                fontSize = if (isSmallTile) 9.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

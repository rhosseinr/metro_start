package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTileEffectMode
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private val WindowsFlipEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

private val BuiltinPhotosCarousel = listOf(
    R.drawable.img_wallpaper_hero to "Creators Update",
    R.drawable.img_wallpaper_aurora to "Northern Lights",
    R.drawable.img_wallpaper_sunset to "Evening Horizon"
)

/**
 * Resolves the effective Live Tile animation behavior for [tile] given its live [payload]
 * and the user's selected [effectMode]. Pure function for easy unit testing.
 */
fun resolveEffectiveLiveTileAnimation(
    tile: TileItem,
    payload: LiveTilePayload?,
    effectMode: LiveTileEffectMode
): LiveTileAnimationType {
    if (!tile.liveTileEnabled || tile.isFolder || tile.tileType == TileType.WIDGET) {
        return LiveTileAnimationType.STATIC
    }
    if (tile.tileType == TileType.PHOTOS) {
        return when (effectMode) {
            LiveTileEffectMode.FLIP_3D -> LiveTileAnimationType.FLIP_3D
            LiveTileEffectMode.PULSE -> LiveTileAnimationType.PULSE
            else -> LiveTileAnimationType.PEEK_CAROUSEL
        }
    }
    if (tile.tileType == TileType.CONTACT) {
        return when (effectMode) {
            LiveTileEffectMode.FLIP_3D -> LiveTileAnimationType.FLIP_3D
            LiveTileEffectMode.PULSE -> LiveTileAnimationType.PULSE
            LiveTileEffectMode.SLIDE_PEEK -> LiveTileAnimationType.SLIDE_UP
            LiveTileEffectMode.WINDOWS_MIXED -> LiveTileAnimationType.SLIDE_UP
        }
    }
    val hasRichBackFace = payload != null && (
        tile.tileType == TileType.CLOCK ||
            tile.tileType == TileType.CALENDAR ||
            tile.tileType == TileType.WEATHER ||
            payload.title.isNotBlank() ||
            payload.body.isNotBlank()
        )

    return when (effectMode) {
        LiveTileEffectMode.FLIP_3D -> LiveTileAnimationType.FLIP_3D
        LiveTileEffectMode.PULSE -> LiveTileAnimationType.PULSE
        LiveTileEffectMode.SLIDE_PEEK -> {
            if (hasRichBackFace) LiveTileAnimationType.SLIDE_UP else LiveTileAnimationType.PULSE
        }
        LiveTileEffectMode.WINDOWS_MIXED -> {
            if (!hasRichBackFace) {
                LiveTileAnimationType.PULSE
            } else {
                payload.animationType.takeIf { it != LiveTileAnimationType.STATIC }
                    ?: LiveTileAnimationType.FLIP_3D
            }
        }
    }
}

/**
 * Snapshot of real-time GPU transform and lighting values applied directly to a [MetroTileView].
 */
@Immutable
data class LiveTileMotionState(
    val effectiveAnimation: LiveTileAnimationType,
    val flipAngleDeg: Float,
    val showFlippedBackFace: Boolean,
    val showUpdatedFace: Boolean,
    val flipDepthScale: Float,
    val flipShadeAlpha: Float,
    val pulseScale: Float,
    val pulseSweepProgress: Float,
    val pulseGlowAlpha: Float
)

/**
 * Drives authentic Windows 10 Mobile 3D perspective tile flips, slide transitions, and subtle
 * luminous pulse sweeps strictly when a tile's real content actually updates (no idle spinning
 * or pointless periodic pulsing on static tiles).
 */
@Composable
fun rememberLiveTileMotionState(
    tile: TileItem,
    payload: LiveTilePayload?,
    tilePhase: Int,
    settings: LauncherSettings,
    isEditMode: Boolean,
    hasContacts: Boolean = false
): LiveTileMotionState {
    val canAnimate = tile.liveTileEnabled &&
        settings.liveTilesEnabled &&
        !settings.performanceMode &&
        !isEditMode &&
        !tile.isFolder &&
        tile.tileType != TileType.WIDGET &&
        tile.tileType != TileType.CONTACT

    val effectiveAnim = remember(tile.id, tile.liveTileEnabled, tile.tileType, payload?.animationType, payload?.title, payload?.body, settings.liveTileEffectMode, canAnimate) {
        if (canAnimate) {
            resolveEffectiveLiveTileAnimation(tile, payload, settings.liveTileEffectMode)
        } else {
            LiveTileAnimationType.STATIC
        }
    }

    val hasRichBackFace = payload != null && (
        tile.tileType == TileType.CLOCK ||
            tile.tileType == TileType.CALENDAR ||
            tile.tileType == TileType.WEATHER ||
            tile.tileType == TileType.PHOTOS ||
            payload.title.isNotBlank() ||
            payload.body.isNotBlank()
        )

    // Deterministic fingerprint of the tile's live content to detect real updates
    val payloadSignature = remember(payload) {
        if (payload == null) {
            ""
        } else {
            "${payload.title}|${payload.body}|${payload.subtitle}|${payload.badgeCount}|${payload.imageUri.orEmpty()}|${payload.drawableResId ?: 0}"
        }
    }

    // Tracks whether this tile has real text/content eligible to flip periodically
    val hasActiveTextContent = payload != null && (
        payload.title.isNotBlank() ||
            payload.body.isNotBlank()
        )
    val shouldCycleWithPhase = canAnimate &&
        hasRichBackFace &&
        (hasActiveTextContent ||
            tile.tileType == TileType.CLOCK ||
            tile.tileType == TileType.CALENDAR ||
            tile.tileType == TileType.WEATHER ||
            tile.tileType == TileType.PHOTOS)

    var lastSignature by remember(tile.id) { mutableStateOf<String?>(null) }
    var lastSeenPhase by remember(tile.id) { mutableIntStateOf(tilePhase) }
    var updateCount by remember(tile.id) { mutableIntStateOf(0) }
    var showUpdatedFace by remember(tile.id) { mutableStateOf(false) }

    LaunchedEffect(payloadSignature, canAnimate, hasRichBackFace) {
        val previous = lastSignature
        if (previous == null) {
            lastSignature = payloadSignature
            lastSeenPhase = tilePhase
            showUpdatedFace = false
            return@LaunchedEffect
        }
        if (previous != payloadSignature) {
            lastSignature = payloadSignature
            lastSeenPhase = tilePhase
            if (canAnimate && payloadSignature.isNotEmpty()) {
                updateCount++
                if (hasRichBackFace) {
                    // Always flip straight to the back face when new text/notification arrives
                    showUpdatedFace = true
                }
            } else if (payloadSignature.isEmpty()) {
                showUpdatedFace = false
            }
        }
    }

    // Periodically alternate between front (icon + count) and back (notification text) on scheduler ticks
    LaunchedEffect(tilePhase, shouldCycleWithPhase) {
        if (!shouldCycleWithPhase) {
            lastSeenPhase = tilePhase
            if (!hasRichBackFace) {
                showUpdatedFace = false
            }
            return@LaunchedEffect
        }
        if (tilePhase != lastSeenPhase) {
            lastSeenPhase = tilePhase
            showUpdatedFace = !showUpdatedFace
        }
    }

    // 1. True 3D X-axis hinge flip angle driven strictly by real content updates
    val targetFlipAngle = when {
        !canAnimate || effectiveAnim != LiveTileAnimationType.FLIP_3D -> 0f
        hasRichBackFace && showUpdatedFace -> 180f
        else -> 0f
    }

    val twoFaceFlipAngle by animateFloatAsState(
        targetValue = targetFlipAngle,
        animationSpec = tween(durationMillis = 600, easing = WindowsFlipEasing),
        label = "windowsTileFlip3d"
    )

    // One-shot crisp 360° flip when a badge-only or non-back-face tile receives a real update in FLIP_3D mode
    val fullTurnFlip = remember(tile.id) { Animatable(0f) }

    // 2. One-shot Metro breathing pulse + diagonal luminous sweep triggered strictly on real updates
    val pulseScaleAnim = remember(tile.id) { Animatable(1f) }
    val pulseSweepAnim = remember(tile.id) { Animatable(-0.6f) }
    val pulseGlowAnim = remember(tile.id) { Animatable(0f) }

    LaunchedEffect(updateCount, canAnimate, effectiveAnim, hasRichBackFace) {
        if (!canAnimate || updateCount <= 0) {
            pulseScaleAnim.snapTo(1f)
            pulseGlowAnim.snapTo(0f)
            fullTurnFlip.snapTo(0f)
            return@LaunchedEffect
        }

        if (effectiveAnim == LiveTileAnimationType.FLIP_3D && !hasRichBackFace) {
            fullTurnFlip.snapTo(0f)
            launch {
                fullTurnFlip.animateTo(
                    targetValue = 360f,
                    animationSpec = tween(durationMillis = 680, easing = WindowsFlipEasing)
                )
                fullTurnFlip.snapTo(0f)
            }
        }

        val shouldPulse = effectiveAnim == LiveTileAnimationType.PULSE ||
            effectiveAnim == LiveTileAnimationType.SLIDE_UP ||
            (settings.liveTileEffectMode == LiveTileEffectMode.WINDOWS_MIXED && !hasRichBackFace)

        if (shouldPulse) {
            val peakScale = if (effectiveAnim == LiveTileAnimationType.PULSE) 1.035f else 1.02f
            val peakGlow = if (effectiveAnim == LiveTileAnimationType.PULSE) 1f else 0.65f
            launch {
                pulseScaleAnim.snapTo(1f)
                pulseScaleAnim.animateTo(peakScale, tween(240, easing = FastOutSlowInEasing))
                pulseScaleAnim.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            }
            launch {
                pulseSweepAnim.snapTo(-0.5f)
                pulseSweepAnim.animateTo(1.5f, tween(640, easing = FastOutSlowInEasing))
            }
            launch {
                pulseGlowAnim.snapTo(0f)
                pulseGlowAnim.animateTo(peakGlow, tween(220, easing = FastOutSlowInEasing))
                pulseGlowAnim.animateTo(0f, tween(440, easing = FastOutSlowInEasing))
            }
        }
    }

    val activeFlipAngle = if (effectiveAnim == LiveTileAnimationType.FLIP_3D && !hasRichBackFace) {
        fullTurnFlip.value
    } else {
        twoFaceFlipAngle
    }

    val normalizedRad = (activeFlipAngle % 180f) * (PI.toFloat() / 180f)
    val midFlipSine = abs(sin(normalizedRad))
    val flipDepthScale = 1f - (0.048f * midFlipSine)
    val flipShadeAlpha = 0.28f * midFlipSine
    val showFlippedBackFace = effectiveAnim == LiveTileAnimationType.FLIP_3D &&
        hasRichBackFace &&
        activeFlipAngle > 90f

    return LiveTileMotionState(
        effectiveAnimation = effectiveAnim,
        flipAngleDeg = activeFlipAngle,
        showFlippedBackFace = showFlippedBackFace,
        showUpdatedFace = canAnimate && hasRichBackFace && showUpdatedFace,
        flipDepthScale = flipDepthScale,
        flipShadeAlpha = flipShadeAlpha,
        pulseScale = pulseScaleAnim.value,
        pulseSweepProgress = pulseSweepAnim.value,
        pulseGlowAlpha = pulseGlowAnim.value
    )
}

/**
 * Draws realistic 3D flip lighting/shading and the Metro diagonal luminous pulse sheen
 * directly over a flat tile surface without allocating offscreen layers.
 */
@Composable
fun MetroLiveTileLightingOverlay(
    motion: LiveTileMotionState,
    modifier: Modifier = Modifier
) {
    if (motion.flipShadeAlpha <= 0.005f && motion.pulseGlowAlpha <= 0.005f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        // Mid-flip 3D directional shadow & top hinge highlight
        if (motion.flipShadeAlpha > 0.005f) {
            drawRect(color = Color.Black.copy(alpha = motion.flipShadeAlpha))
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = motion.flipShadeAlpha * 0.45f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.35f
                )
            )
        }

        // Metro breathing pulse diagonal luminous sweep
        if (motion.pulseGlowAlpha > 0.005f) {
            val diag = size.width + size.height
            val centerOffset = motion.pulseSweepProgress * diag
            val bandHalfWidth = (size.minDimension * 0.55f).coerceAtLeast(36f)
            val start = Offset(centerOffset - bandHalfWidth, 0f)
            val end = Offset(centerOffset + bandHalfWidth, size.height)

            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.24f * motion.pulseGlowAlpha),
                        Color.Transparent
                    ),
                    start = start,
                    end = end
                )
            )
            // Soft overall luminance breath
            drawRect(color = Color.White.copy(alpha = 0.08f * motion.pulseGlowAlpha))
        }
    }
}

/**
 * Windows 10 Mobile Photos Live Tile with staggered vertical peek/carousel transitions
 * across user-selected photos or the bundled gallery artwork on every [tilePhase] tick.
 */
@Composable
fun PhotosCarouselLiveFace(
    tile: TileItem,
    payload: LiveTilePayload,
    settings: LauncherSettings,
    tilePhase: Int,
    showCaptionPeek: Boolean
) {
    val context = LocalContext.current
    val orderedUserUris = remember(settings.photoTileUris, settings.photoTileShuffle) {
        if (settings.photoTileShuffle && settings.photoTileUris.size > 1) {
            settings.photoTileUris.shuffled(Random(settings.photoTileUris.size * 31 + 7))
        } else {
            settings.photoTileUris
        }
    }
    val hasUserPhotos = orderedUserUris.isNotEmpty()
    val slideIndex = if (hasUserPhotos) {
        tilePhase % orderedUserUris.size
    } else {
        tilePhase % BuiltinPhotosCarousel.size
    }

    val kenBurnsScale by animateFloatAsState(
        targetValue = if (tilePhase % 2 == 0) 1.0f else 1.07f,
        animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
        label = "photosKenBurns"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isVeryCompact = maxWidth < 52.dp || maxHeight < 52.dp
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp
        val showLabel = tile.size != TileSize.SMALL || (!settings.hideLabelsOnSmallTiles && !isVeryCompact)

        AnimatedContent(
            targetState = slideIndex,
            transitionSpec = {
                (slideInVertically(tween(520, easing = WindowsFlipEasing)) { it } + fadeIn(tween(380)))
                    .togetherWith(slideOutVertically(tween(520, easing = WindowsFlipEasing)) { -it / 2 } + fadeOut(tween(260)))
            },
            label = "photosCarouselSlide"
        ) { idx ->
            if (hasUserPhotos) {
                val uri = orderedUserUris[idx % orderedUserUris.size]
                val fallbackRes = BuiltinPhotosCarousel[idx % BuiltinPhotosCarousel.size].first
                val request = remember(context, uri, fallbackRes) {
                    ImageRequest.Builder(context)
                        .data(uri)
                        .crossfade(true)
                        .error(fallbackRes)
                        .fallback(fallbackRes)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = tile.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = kenBurnsScale
                            scaleY = kenBurnsScale
                        }
                )
            } else {
                val (resId, _) = BuiltinPhotosCarousel[idx % BuiltinPhotosCarousel.size]
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = tile.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = kenBurnsScale
                            scaleY = kenBurnsScale
                        }
                )
            }
        }

        // Bottom readability scrim scaled to tile height
        if (showLabel) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 26.dp else 44.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                        )
                    )
            )
        }

        // Subtle animated top caption peek on alternating phases (respects user toggle)
        if (showCaptionPeek && settings.photoTileShowCaption && tile.size != TileSize.SMALL) {
            val caption = if (hasUserPhotos) {
                payload.body
            } else {
                "Google Photos · ${BuiltinPhotosCarousel[slideIndex % BuiltinPhotosCarousel.size].second}"
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .background(Color.Black.copy(alpha = 0.50f))
                    .padding(horizontal = if (isCompact) 5.dp else 8.dp, vertical = if (isCompact) 3.dp else 5.dp)
            ) {
                Text(
                    text = caption,
                    color = Color.White,
                    fontSize = if (isCompact) 9.sp else 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (showLabel) {
            Text(
                text = tile.label,
                color = Color.White,
                fontSize = when {
                    tile.size == TileSize.SMALL -> 9.5.sp
                    isCompact -> 10.sp
                    else -> 12.sp
                },
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(
                        start = if (isCompact) 5.dp else 7.dp,
                        end = if (isCompact) 14.dp else 24.dp,
                        bottom = if (isCompact) 3.dp else 5.dp
                    )
            )
        }
    }
}

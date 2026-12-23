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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTileEffectMode
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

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
                payload?.animationType?.takeIf { it != LiveTileAnimationType.STATIC }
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

    // Tracks whether a real update arrived so we animate ONCE per update (never idly!)
    var lastSignature by remember(tile.id) { mutableStateOf<String?>(null) }
    var updateCount by remember(tile.id) { mutableIntStateOf(0) }
    var showUpdatedFace by remember(tile.id) { mutableStateOf(false) }

    LaunchedEffect(payloadSignature, canAnimate, hasRichBackFace) {
        val previous = lastSignature
        if (previous == null) {
            lastSignature = payloadSignature
            showUpdatedFace = false
            return@LaunchedEffect
        }
        if (previous != payloadSignature) {
            lastSignature = payloadSignature
            if (canAnimate && payloadSignature.isNotEmpty()) {
                updateCount++
                if (hasRichBackFace) {
                    showUpdatedFace = !showUpdatedFace
                }
            } else if (payloadSignature.isEmpty()) {
                showUpdatedFace = false
            }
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
 * Minimalist Windows 10 Mobile analog clock dial shown on the back face of the Clock Live Tile
 * when it flips in 3D, giving a crisp live mechanical feel alongside the digital front face.
 */
@Composable
fun ClockAnalogBackFace(
    tile: TileItem,
    payload: LiveTilePayload,
    settings: LauncherSettings
) {
    val calendar = remember(payload.timestampMillis) {
        Calendar.getInstance().apply { timeInMillis = payload.timestampMillis }
    }
    val hour = calendar.get(Calendar.HOUR)
    val minute = calendar.get(Calendar.MINUTE)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (tile.size == TileSize.SMALL) 6.dp else 10.dp)
    ) {
        if (tile.size == TileSize.SMALL) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = payload.subtitle.ifBlank { payload.body },
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 16.dp)
            ) {
                val radius = (size.minDimension * 0.42f).coerceAtLeast(12f)
                val center = Offset(size.width / 2f, size.height / 2f)

                // Outer crisp watch ring
                drawCircle(
                    color = Color.White.copy(alpha = 0.30f),
                    radius = radius,
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                )

                // 12 minimalist cardinal & hour ticks
                for (i in 0 until 12) {
                    val angleRad = (i * 30.0 - 90.0) * (PI / 180.0)
                    val isCardinal = i % 3 == 0
                    val innerR = radius * if (isCardinal) 0.78f else 0.87f
                    val outerR = radius * 0.96f
                    drawLine(
                        color = Color.White.copy(alpha = if (isCardinal) 0.95f else 0.55f),
                        start = Offset(
                            center.x + (innerR * cos(angleRad)).toFloat(),
                            center.y + (innerR * sin(angleRad)).toFloat()
                        ),
                        end = Offset(
                            center.x + (outerR * cos(angleRad)).toFloat(),
                            center.y + (outerR * sin(angleRad)).toFloat()
                        ),
                        strokeWidth = if (isCardinal) 2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Hour hand
                val hourAngle = ((hour + minute / 60f) * 30f - 90f) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = center,
                    end = Offset(
                        center.x + (radius * 0.52f * cos(hourAngle)).toFloat(),
                        center.y + (radius * 0.52f * sin(hourAngle)).toFloat()
                    ),
                    strokeWidth = 2.8.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Minute hand
                val minAngle = (minute * 6f - 90f) * (PI / 180.0)
                drawLine(
                    color = Color.White.copy(alpha = 0.92f),
                    start = center,
                    end = Offset(
                        center.x + (radius * 0.74f * cos(minAngle)).toFloat(),
                        center.y + (radius * 0.74f * sin(minAngle)).toFloat()
                    ),
                    strokeWidth = 1.9.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Center pin
                drawCircle(
                    color = Color.White,
                    radius = 2.8.dp.toPx(),
                    center = center
                )
            }

            Text(
                text = "${payload.body} · ${payload.subtitle}",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart)
            )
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
    val userUris = settings.photoTileUris
    val slideIndex = if (userUris.isNotEmpty()) {
        tilePhase % userUris.size
    } else {
        tilePhase % BuiltinPhotosCarousel.size
    }

    val kenBurnsScale by animateFloatAsState(
        targetValue = if (tilePhase % 2 == 0) 1.0f else 1.07f,
        animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
        label = "photosKenBurns"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = slideIndex,
            transitionSpec = {
                (slideInVertically(tween(520, easing = WindowsFlipEasing)) { it } + fadeIn(tween(380)))
                    .togetherWith(slideOutVertically(tween(520, easing = WindowsFlipEasing)) { -it / 2 } + fadeOut(tween(260)))
            },
            label = "photosCarouselSlide"
        ) { idx ->
            if (userUris.isNotEmpty()) {
                val uri = userUris[idx % userUris.size]
                AsyncImage(
                    model = uri,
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

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                    )
                )
        )

        // Subtle animated top caption peek on alternating phases
        if (showCaptionPeek && tile.size != TileSize.SMALL) {
            val caption = if (userUris.isNotEmpty()) {
                payload.body
            } else {
                BuiltinPhotosCarousel[slideIndex % BuiltinPhotosCarousel.size].second
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = caption,
                    color = Color.White,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (tile.size != TileSize.SMALL || !settings.hideLabelsOnSmallTiles) {
            Text(
                text = tile.label,
                color = Color.White,
                fontSize = if (tile.size == TileSize.SMALL) 10.sp else 12.sp,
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

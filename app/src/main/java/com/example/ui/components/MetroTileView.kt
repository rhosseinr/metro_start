package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MotionPhotosOff
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.icon.TileIconCache
import com.example.domain.model.BackgroundDisplayMode
import com.example.domain.model.ContactPreviewItem
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import com.example.domain.model.TileType
import com.example.domain.model.WallpaperMode
import com.example.widget.MetroWidgetHost

/**
 * Authentic Windows 10 Mobile sharp-edged flat tile with:
 * - 3D pointer-position press tilt
 * - Live Tile 3D flip / slide-up / peek animations
 * - Monochrome white glyph icon rendering via [TileIconCache]
 * - Folder 2x2 icon mosaic preview
 * - Windows 10 Mobile Edit Mode: unselected dim/shrink, elevated selected tile,
 *   unclipped corner controls (Unpin top-right, directional cycle Resize bottom-right, Customize top-left)
 */
@Composable
fun MetroTileView(
    tile: TileItem,
    settings: LauncherSettings,
    livePayload: LiveTilePayload?,
    tilePhase: Int,
    isEditMode: Boolean,
    isSelectedInEdit: Boolean,
    isDropFolderTarget: Boolean,
    isLaunching: Boolean,
    turnstileDelayMs: Int,
    iconCache: TileIconCache,
    widgetHost: MetroWidgetHost,
    onTap: () -> Unit,
    onUnpin: () -> Unit,
    onRequestResize: () -> Unit,
    onCustomize: () -> Unit,
    modifier: Modifier = Modifier,
    contacts: List<ContactPreviewItem> = emptyList(),
    isDraggingInEdit: Boolean = false
) {
    val density = LocalDensity.current.density
    var pressTiltX by remember { mutableFloatStateOf(0f) }
    var pressTiltY by remember { mutableFloatStateOf(0f) }

    val animTiltX by animateFloatAsState(
        targetValue = if (settings.performanceMode) 0f else pressTiltX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tileTiltX"
    )
    val animTiltY by animateFloatAsState(
        targetValue = if (settings.performanceMode) 0f else pressTiltY,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tileTiltY"
    )

    // Windows 10 Mobile edit mode scale: unselected tiles shrink slightly while selected tile stays elevated
    val editScale by animateFloatAsState(
        targetValue = when {
            isDropFolderTarget -> 1.05f
            isDraggingInEdit -> 1.03f
            isEditMode && isSelectedInEdit -> 1.0f
            isEditMode -> 0.90f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "editScale"
    )

    // Windows 10 Mobile edit mode dim: unselected tiles fade back so the active tile pops clearly
    val editAlpha by animateFloatAsState(
        targetValue = when {
            !isEditMode -> 1f
            isDropFolderTarget || isDraggingInEdit || isSelectedInEdit -> 1f
            else -> 0.48f
        },
        animationSpec = tween(durationMillis = 180),
        label = "editAlpha"
    )

    // Windows 10 Mobile Turnstile launch tilt-away animation
    val turnstileRotationY by animateFloatAsState(
        targetValue = if (isLaunching && !settings.performanceMode) -72f else 0f,
        animationSpec = tween(durationMillis = 220, delayMillis = turnstileDelayMs.coerceAtMost(90)),
        label = "turnstileRotY"
    )
    val turnstileAlpha by animateFloatAsState(
        targetValue = if (isLaunching && !settings.performanceMode) 0f else 1f,
        animationSpec = tween(durationMillis = 200, delayMillis = turnstileDelayMs.coerceAtMost(90)),
        label = "turnstileAlpha"
    )

    val hasActiveBackground = settings.showBackgroundPicture &&
        !settings.performanceMode &&
        settings.wallpaperMode != WallpaperMode.NONE
    val isTilesOnlyMode = hasActiveBackground &&
        settings.backgroundDisplayMode == BackgroundDisplayMode.TILES_ONLY
    val isGlassMode = settings.glassModeEnabled && !settings.performanceMode
    val isGlassTileSurface = isGlassMode && tile.tileType != TileType.WIDGET
    val isAcrylicOverlayTile = isGlassTileSurface && !(tile.tileType == TileType.PHOTOS && tile.liveTileEnabled)

    val baseColor = Color(tile.customColorHex ?: settings.accentColorHex)
    val effectiveAlpha = when {
        settings.performanceMode -> 1f
        isGlassTileSurface -> MetroGlassStyle.tileTintAlpha(settings, hasActiveBackground)
        isTilesOnlyMode && settings.transparentTiles -> settings.tileOpacity.coerceAtMost(0.86f)
        isTilesOnlyMode -> 0.72f
        settings.transparentTiles && hasActiveBackground -> settings.tileOpacity
        settings.transparentTiles -> settings.tileOpacity.coerceAtLeast(0.55f)
        else -> 1f
    }
    val tileSurfaceColor = baseColor.copy(alpha = effectiveAlpha)

    val effectiveTilePhase = if (tile.liveTileEnabled) tilePhase else 0
    val motion = rememberLiveTileMotionState(
        tile = tile,
        payload = livePayload,
        tilePhase = effectiveTilePhase,
        settings = settings,
        isEditMode = isEditMode,
        hasContacts = contacts.isNotEmpty()
    )

    val isHighlightedBorder = isDropFolderTarget || (isEditMode && isSelectedInEdit)
    val borderColor = when {
        isHighlightedBorder -> Color.White
        motion.pulseGlowAlpha > 0.05f -> Color.White.copy(alpha = 0.16f + 0.44f * motion.pulseGlowAlpha)
        isTilesOnlyMode -> Color.White.copy(alpha = 0.22f)
        settings.transparentTiles -> Color.White.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    val borderWidth = if (isHighlightedBorder) 2.dp else 1.dp

    val combinedScale = editScale * motion.flipDepthScale * motion.pulseScale
    val showBackByPhase = tile.liveTileEnabled &&
        (effectiveTilePhase % 2 == 1) &&
        motion.effectiveAnimation != LiveTileAnimationType.STATIC

    Box(
        modifier = modifier
            .testTag("tile_${tile.id}")
            .graphicsLayer {
                scaleX = combinedScale
                scaleY = combinedScale
                rotationX = animTiltX + motion.flipAngleDeg
                rotationY = animTiltY + turnstileRotationY
                alpha = turnstileAlpha
                cameraDistance = 12f * density
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = editAlpha
                }
                .pointerInput(isEditMode, settings.performanceMode) {
                    if (isEditMode || settings.performanceMode) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.coerceAtLeast(1)
                        val h = size.height.coerceAtLeast(1)
                        val normX = ((down.position.x / w) - 0.5f) * 2f
                        val normY = ((down.position.y / h) - 0.5f) * 2f
                        pressTiltY = normX * 11f
                        pressTiltX = -normY * 11f
                        waitForUpOrCancellation()
                        pressTiltX = 0f
                        pressTiltY = 0f
                    }
                }
                .background(tileSurfaceColor, RectangleShape)
                .then(
                    when {
                        isHighlightedBorder -> Modifier.border(2.dp, Color.White, RectangleShape)
                        isGlassTileSurface -> Modifier.border(
                            width = if (motion.pulseGlowAlpha > 0.05f) 1.5.dp else 1.dp,
                            brush = MetroGlassStyle.glassBorderBrush(
                                intensity = settings.glassIntensity,
                                highlighted = motion.pulseGlowAlpha > 0.45f
                            ),
                            shape = RectangleShape
                        )
                        else -> Modifier.border(borderWidth, borderColor, RectangleShape)
                    }
                )
                .clipToBounds()
                .clickable(onClick = onTap)
        ) {
            if (isAcrylicOverlayTile) {
                MetroGlassPaneOverlay(
                    intensity = settings.glassIntensity,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Counter-rotate inner content by 180° whenever the whole tile is flipped onto its back face
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationX = if (motion.showFlippedBackFace) 180f else 0f
                    }
            ) {
                when {
                    tile.isFolder -> FolderTilePreviewContent(
                    tile = tile,
                    monochromeIcons = settings.monochromeIcons,
                    hideLabelsOnSmallTiles = settings.hideLabelsOnSmallTiles,
                    accentColorHex = settings.accentColorHex,
                    iconCache = iconCache
                )

                tile.tileType == TileType.WIDGET && tile.widgetId >= 0 -> WidgetTileContent(
                    tile = tile,
                    widgetHost = widgetHost
                )

                !tile.liveTileEnabled -> StandardTileFrontFace(
                    tile = tile,
                    payload = null,
                    settings = settings,
                    iconCache = iconCache
                )

                tile.tileType == TileType.CONTACT && contacts.isNotEmpty() -> {
                    LiveTileFaceSwitcher(
                        effectiveAnimation = motion.effectiveAnimation,
                        showBackFace = if (motion.effectiveAnimation == LiveTileAnimationType.FLIP_3D) {
                            motion.showFlippedBackFace
                        } else {
                            showBackByPhase
                        },
                        front = {
                            PeopleLiveTileFrontFace(
                                tile = tile,
                                contacts = contacts,
                                settings = settings,
                                tilePhase = effectiveTilePhase
                            )
                        },
                        back = {
                            PeopleLiveTileBackFace(
                                tile = tile,
                                contacts = contacts,
                                settings = settings,
                                tilePhase = effectiveTilePhase
                            )
                        }
                    )
                }

                tile.tileType == TileType.PHOTOS && livePayload != null -> {
                    if (motion.effectiveAnimation == LiveTileAnimationType.FLIP_3D) {
                        if (motion.showFlippedBackFace) {
                            LiveTileBackFace(tile = tile, payload = livePayload, settings = settings)
                        } else {
                            PhotosCarouselLiveFace(
                                tile = tile,
                                payload = livePayload,
                                settings = settings,
                                tilePhase = effectiveTilePhase,
                                showCaptionPeek = false
                            )
                        }
                    } else {
                        PhotosCarouselLiveFace(
                            tile = tile,
                            payload = livePayload,
                            settings = settings,
                            tilePhase = effectiveTilePhase,
                            showCaptionPeek = showBackByPhase
                        )
                    }
                }

                tile.tileType == TileType.CLOCK && livePayload != null -> {
                    LiveTileFaceSwitcher(
                        effectiveAnimation = motion.effectiveAnimation,
                        showBackFace = if (motion.effectiveAnimation == LiveTileAnimationType.FLIP_3D) {
                            motion.showFlippedBackFace
                        } else {
                            showBackByPhase
                        },
                        front = {
                            ClockLiveTileContent(
                                tile = tile,
                                payload = livePayload,
                                settings = settings
                            )
                        },
                        back = {
                            ClockAnalogBackFace(
                                tile = tile,
                                payload = livePayload,
                                settings = settings
                            )
                        }
                    )
                }

                livePayload != null && motion.effectiveAnimation != LiveTileAnimationType.STATIC -> {
                    val hasTextBackFace = tile.tileType == TileType.CALENDAR ||
                        tile.tileType == TileType.WEATHER ||
                        livePayload.title.isNotBlank() ||
                        livePayload.body.isNotBlank()

                    if (hasTextBackFace) {
                        LiveTileFaceSwitcher(
                            effectiveAnimation = motion.effectiveAnimation,
                            showBackFace = if (motion.effectiveAnimation == LiveTileAnimationType.FLIP_3D) {
                                motion.showFlippedBackFace
                            } else {
                                showBackByPhase
                            },
                            front = {
                                StandardTileFrontFace(
                                    tile = tile,
                                    payload = livePayload,
                                    settings = settings,
                                    iconCache = iconCache
                                )
                            },
                            back = {
                                LiveTileBackFace(
                                    tile = tile,
                                    payload = livePayload,
                                    settings = settings
                                )
                            }
                        )
                    } else {
                        StandardTileFrontFace(
                            tile = tile,
                            payload = livePayload,
                            settings = settings,
                            iconCache = iconCache
                        )
                    }
                }

                else -> StandardTileFrontFace(
                    tile = tile,
                    payload = livePayload,
                    settings = settings,
                    iconCache = iconCache
                )
            }

            // Badge count (bottom-right corner, Windows 10 Mobile style)
            val badgeCount = livePayload?.badgeCount ?: 0
            if (badgeCount > 0 && !isEditMode && !tile.isFolder) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    color = Color.White,
                    fontSize = if (tile.size == TileSize.SMALL) 13.sp else 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 6.dp)
                )
            }

        }

        // Dynamic 3D flip lighting & Metro luminous pulse sweep overlay
        MetroLiveTileLightingOverlay(motion = motion)
        }
    }
}

@Composable
private fun LiveTileFaceSwitcher(
    effectiveAnimation: LiveTileAnimationType,
    showBackFace: Boolean,
    front: @Composable () -> Unit,
    back: @Composable () -> Unit
) {
    when (effectiveAnimation) {
        LiveTileAnimationType.FLIP_3D -> {
            if (showBackFace) back() else front()
        }

        LiveTileAnimationType.SLIDE_UP, LiveTileAnimationType.PEEK_CAROUSEL -> {
            AnimatedContent(
                targetState = showBackFace,
                transitionSpec = {
                    (slideInVertically(tween(460)) { it } + fadeIn(tween(320)))
                        .togetherWith(slideOutVertically(tween(460)) { -it } + fadeOut(tween(240)))
                },
                label = "liveTileSlideUp"
            ) { isBack ->
                if (isBack) back() else front()
            }
        }

        LiveTileAnimationType.PULSE -> {
            AnimatedContent(
                targetState = showBackFace,
                transitionSpec = {
                    fadeIn(tween(340)).togetherWith(fadeOut(tween(260)))
                },
                label = "liveTilePulseSwap"
            ) { isBack ->
                if (isBack) back() else front()
            }
        }

        LiveTileAnimationType.STATIC -> front()
    }
}

@Composable
private fun StandardTileFrontFace(
    tile: TileItem,
    payload: LiveTilePayload?,
    settings: LauncherSettings,
    iconCache: TileIconCache
) {
    // Weather & Calendar show rich live metrics directly on Medium/Wide/Large front face
    if (tile.tileType == TileType.WEATHER && payload != null && tile.size != TileSize.SMALL) {
        WeatherFrontFace(tile = tile, payload = payload)
        return
    }
    if (tile.tileType == TileType.CALENDAR && payload != null && tile.size != TileSize.SMALL) {
        CalendarFrontFace(tile = tile, payload = payload)
        return
    }

    var bitmap by remember(tile.packageName, tile.className, settings.monochromeIcons) {
        mutableStateOf(
            if (tile.packageName.isNotBlank() && !tile.packageName.startsWith("builtin.")) {
                iconCache.getCachedSync(tile.packageName, tile.className, settings.monochromeIcons)
            } else {
                null
            }
        )
    }

    LaunchedEffect(tile.packageName, tile.className, settings.monochromeIcons) {
        if (tile.packageName.isNotBlank() && !tile.packageName.startsWith("builtin.")) {
            bitmap = iconCache.getOrLoadIcon(tile.packageName, tile.className, settings.monochromeIcons)
        }
    }

    val iconSize = when (tile.size) {
        TileSize.SMALL -> 26.dp
        TileSize.MEDIUM -> 44.dp
        TileSize.WIDE -> 52.dp
        TileSize.LARGE -> 68.dp
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = tile.label,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(iconSize)
            )
        } else {
            Icon(
                imageVector = fallbackMetroIcon(tile),
                contentDescription = tile.label,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(iconSize)
            )
        }

        val showLabel = tile.size != TileSize.SMALL || !settings.hideLabelsOnSmallTiles
        if (showLabel) {
            TileBottomLabel(text = tile.label, isSmall = tile.size == TileSize.SMALL)
        }
    }
}

@Composable
private fun LiveTileBackFace(
    tile: TileItem,
    payload: LiveTilePayload,
    settings: LauncherSettings
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (tile.size == TileSize.SMALL) 6.dp else 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = payload.title.ifBlank { tile.label },
                    color = Color.White,
                    fontSize = if (tile.size == TileSize.SMALL) 11.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (tile.size == TileSize.SMALL) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (payload.body.isNotBlank() && tile.size != TileSize.SMALL) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = payload.body,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = if (tile.size == TileSize.LARGE) 6 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (payload.subtitle.isNotBlank() && tile.size != TileSize.SMALL) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = payload.subtitle,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (tile.size != TileSize.SMALL || !settings.hideLabelsOnSmallTiles) {
                Text(
                    text = tile.label,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WeatherFrontFace(tile: TileItem, payload: LiveTilePayload) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Cloud,
                contentDescription = "Weather condition",
                tint = Color.White,
                modifier = Modifier.size(if (tile.size == TileSize.MEDIUM) 26.dp else 34.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = payload.title,
                color = Color.White,
                fontSize = if (tile.size == TileSize.MEDIUM) 26.sp else 36.sp,
                fontWeight = FontWeight.Light
            )
        }
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                text = payload.body,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (payload.subtitle.isNotBlank()) {
                Text(
                    text = payload.subtitle,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CalendarFrontFace(tile: TileItem, payload: LiveTilePayload) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = payload.title,
                color = Color.White,
                fontSize = if (tile.size == TileSize.MEDIUM) 34.sp else 44.sp,
                fontWeight = FontWeight.Light
            )
            if (tile.size == TileSize.WIDE || tile.size == TileSize.LARGE) {
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = payload.body,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (payload.subtitle.isNotBlank()) {
                        Text(
                            text = payload.subtitle,
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        TileBottomLabel(text = tile.label, isSmall = false)
    }
}

@Composable
private fun ClockLiveTileContent(
    tile: TileItem,
    payload: LiveTilePayload,
    settings: LauncherSettings
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (tile.size == TileSize.SMALL) 4.dp else 10.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = payload.title,
                color = Color.White,
                fontSize = when (tile.size) {
                    TileSize.SMALL -> 15.sp
                    TileSize.MEDIUM -> 28.sp
                    else -> 38.sp
                },
                fontWeight = FontWeight.Light
            )
            if (tile.size != TileSize.SMALL) {
                Text(
                    text = "${payload.body}, ${payload.subtitle}",
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (tile.size != TileSize.SMALL || !settings.hideLabelsOnSmallTiles) {
            TileBottomLabel(text = tile.label, isSmall = tile.size == TileSize.SMALL)
        }
    }
}

@Composable
private fun WidgetTileContent(tile: TileItem, widgetHost: MetroWidgetHost) {
    val view = remember(tile.widgetId) { widgetHost.createHostView(tile.widgetId) }
    if (view != null) {
        AndroidView(
            factory = { view },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Widgets, contentDescription = tile.label, tint = Color.White)
                Text(tile.label, color = Color.White, fontSize = 12.sp)
            }
        }
    }
}

/**
 * Windows 10 Mobile Edit Mode floating corner controls rendered inside a padded sibling Box
 * (`tileWidth + 2 * 24.dp`, `tileHeight + 2 * 24.dp`) in the grid container so the full 48.dp
 * touch targets protruding past tile edges (especially on 1x1 Small tiles) remain completely
 * inside hit-testable bounds while taps on the tile center pass cleanly through.
 */
val SELECTED_TILE_OVERLAY_PAD_DP = 24.dp

@Composable
fun SelectedTileEditOverlay(
    tile: TileItem,
    unitColumns: Int,
    accentColor: Color,
    onUnpin: () -> Unit,
    onRequestResize: () -> Unit,
    onCustomize: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleLiveTile: ((Boolean) -> Unit)? = null
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val nextSize = if (tile.isFolder) tile.size.nextForFolder() else tile.size.nextForTile(unitColumns)

    // Iconic Windows 10 Mobile directional arrow angle matching the next size transition
    // (relative to AutoMirrored.ArrowForward which points toward End):
    // SMALL -> MEDIUM (expand down-end): +45°
    // MEDIUM (app) -> WIDE (expand end): 0°
    // MEDIUM (folder) -> SMALL (shrink up-start): -135°
    // WIDE -> LARGE (expand down): +90°
    // LARGE -> SMALL (shrink up-start): -135°
    val baseArrowDegrees = when {
        tile.size == TileSize.SMALL -> 45f
        tile.size == TileSize.MEDIUM && !tile.isFolder -> 0f
        tile.size == TileSize.MEDIUM && tile.isFolder -> -135f
        tile.size == TileSize.WIDE -> 90f
        else -> -135f
    }
    // AutoMirrored.ArrowForward already points left (180°) in RTL, so negate rotation to mirror direction
    val targetArrowDegrees = if (isRtl) -baseArrowDegrees else baseArrowDegrees
    val arrowRotation by animateFloatAsState(
        targetValue = targetArrowDegrees,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "resizeArrowRot_${tile.id}"
    )

    // Because the parent box is padded by 24.dp on every side and each touch box is 48.dp,
    // a 5.dp padding places the visual circle center 5.dp inside the tile corner while keeping
    // the entire 48.dp touch target strictly inside hit-testable bounds.
    val edgeInset = 5.dp

    Box(modifier = modifier) {
        // Customize gear button (top-start corner)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = edgeInset, top = edgeInset)
                .size(48.dp)
                .clickable(onClick = onCustomize)
                .testTag("customize_${tile.id}"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(Color(0xFF1A1A1A), CircleShape)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "Customize ${tile.label}",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Unpin button (top-end corner)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = edgeInset, top = edgeInset)
                .size(48.dp)
                .clickable(onClick = onUnpin)
                .testTag("unpin_${tile.id}"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(Color(0xFF1A1A1A), CircleShape)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Unpin ${tile.label}",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        // Quick Live Tile toggle button (bottom-start corner for Medium/Wide/Large non-folder, non-widget tiles)
        if (onToggleLiveTile != null &&
            !tile.isFolder &&
            tile.tileType != TileType.WIDGET &&
            tile.size != TileSize.SMALL
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = edgeInset, bottom = edgeInset)
                    .size(48.dp)
                    .clickable { onToggleLiveTile(!tile.liveTileEnabled) }
                    .testTag("toggle_live_${tile.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(
                            if (tile.liveTileEnabled) accentColor else Color(0xFF1A1A1A),
                            CircleShape
                        )
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (tile.liveTileEnabled) {
                            Icons.Default.MotionPhotosOn
                        } else {
                            Icons.Default.MotionPhotosOff
                        },
                        contentDescription = if (tile.liveTileEnabled) {
                            "Turn live tile off for ${tile.label}"
                        } else {
                            "Turn live tile on for ${tile.label}"
                        },
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // Windows 10 Mobile Resize cycle button (bottom-end corner with animated directional arrow)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = edgeInset, bottom = edgeInset)
                .size(48.dp)
                .clickable(onClick = onRequestResize)
                .testTag("resize_${tile.id}"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(accentColor, CircleShape)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Resize ${tile.label} to ${nextSize.displayName}",
                    tint = Color.White,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer {
                            rotationZ = arrowRotation
                        }
                )
            }
        }
    }
}

@Composable
private fun BoxScope.TileBottomLabel(text: String, isSmall: Boolean) {
    Text(
        text = text,
        color = Color.White,
        fontSize = if (isSmall) 10.sp else 12.sp,
        fontWeight = FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 7.dp, end = 24.dp, bottom = 5.dp)
    )
}

fun fallbackMetroIcon(tile: TileItem): ImageVector {
    val hint = "${tile.tileType.name} ${tile.packageName} ${tile.label}".lowercase()
    return when {
        tile.tileType == TileType.WEBSITE -> Icons.Default.Public
        tile.tileType == TileType.WEATHER || "weather" in hint -> Icons.Default.Cloud
        tile.tileType == TileType.CLOCK || "clock" in hint -> Icons.Default.AccessTime
        tile.tileType == TileType.CALENDAR || "calendar" in hint -> Icons.Default.CalendarToday
        tile.tileType == TileType.PHOTOS || "photo" in hint || "gallery" in hint -> Icons.Default.PhotoLibrary
        "phone" in hint || "dial" in hint -> Icons.Default.Call
        "messag" in hint || "sms" in hint -> Icons.AutoMirrored.Filled.Message
        "people" in hint || "contact" in hint -> Icons.Default.People
        "camera" in hint -> Icons.Default.CameraAlt
        "edge" in hint || "chrome" in hint || "browser" in hint -> Icons.Default.Language
        "mail" in hint || "gmail" in hint -> Icons.Default.Email
        "map" in hint -> Icons.Default.Map
        "music" in hint || "spotify" in hint -> Icons.Default.MusicNote
        "setting" in hint -> Icons.Default.Settings
        "store" in hint || "play" in hint -> Icons.Default.ShoppingBag
        else -> Icons.Default.Apps
    }
}

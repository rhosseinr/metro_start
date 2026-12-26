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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderOff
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.icon.IconRenderConfig
import com.example.data.icon.TileIconCache
import com.example.data.weather.WeatherSnapshot
import com.example.domain.model.BackgroundDisplayMode
import com.example.domain.model.ContactPreviewItem
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.LiveTileSource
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
    isDraggingInEdit: Boolean = false,
    weatherSnapshot: WeatherSnapshot? = null,
    folderUnreadCount: Int = 0,
    folderBadgeSource: LiveTileSource? = null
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
    val isWidget = tile.tileType == TileType.WIDGET
    val isWidgetTransparent = isWidget && tile.customColorHex == 0x00000000L
    val isGlassMode = settings.glassModeEnabled && !settings.performanceMode
    val isGlassTileSurface = isGlassMode && !isWidgetTransparent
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
    val tileSurfaceColor = if (isWidgetTransparent) Color.Transparent else baseColor.copy(alpha = effectiveAlpha)

    val effectiveTilePhase = if (tile.liveTileEnabled) tilePhase else 0
    val motion = rememberLiveTileMotionState(
        tile = tile,
        payload = livePayload,
        tilePhase = effectiveTilePhase,
        settings = settings,
        isEditMode = isEditMode,
        hasContacts = contacts.isNotEmpty()
    )

    val isWin11 = settings.windows11Mode
    val tileCorner = MetroWin11Style.tileCornerRadius(tile.size, isWin11)
    val tileShape = MetroWin11Style.tileShape(tile.size, isWin11)

    val isHighlightedBorder = isDropFolderTarget || (isEditMode && isSelectedInEdit)
    val borderColor = when {
        isHighlightedBorder -> Color.White
        isWidgetTransparent -> Color.Transparent
        motion.pulseGlowAlpha > 0.05f -> Color.White.copy(alpha = 0.16f + 0.44f * motion.pulseGlowAlpha)
        isTilesOnlyMode -> Color.White.copy(alpha = 0.22f)
        settings.transparentTiles -> Color.White.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    val borderWidth = if (isHighlightedBorder) 2.dp else 1.dp

    val combinedScale = editScale * motion.flipDepthScale * motion.pulseScale
    val showBackByUpdate = motion.showUpdatedFace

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
                .pointerInput(isEditMode, settings.performanceMode, isWidget) {
                    if (isEditMode || settings.performanceMode || isWidget) return@pointerInput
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
                .clip(tileShape)
                .background(tileSurfaceColor, tileShape)
                .then(
                    if (isWin11 && !isWidgetTransparent) {
                        Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.11f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.08f)
                                )
                            ),
                            tileShape
                        )
                    } else {
                        Modifier
                    }
                )
                .then(
                    when {
                        isHighlightedBorder -> Modifier.border(2.dp, Color.White, tileShape)
                        isGlassTileSurface -> Modifier.border(
                            width = if (motion.pulseGlowAlpha > 0.05f) 1.5.dp else 1.dp,
                            brush = MetroGlassStyle.glassBorderBrush(
                                intensity = settings.glassIntensity,
                                highlighted = motion.pulseGlowAlpha > 0.45f
                            ),
                            shape = tileShape
                        )
                        isWin11 && !isWidgetTransparent -> Modifier.border(
                            width = if (motion.pulseGlowAlpha > 0.05f) 1.5.dp else 1.dp,
                            brush = MetroWin11Style.tileBorderBrush(
                                highlighted = motion.pulseGlowAlpha > 0.45f
                            ),
                            shape = tileShape
                        )
                        else -> Modifier.border(borderWidth, borderColor, tileShape)
                    }
                )
                .clipToBounds()
                .then(
                    if (isWidget && !isEditMode) Modifier else Modifier.clickable(onClick = onTap)
                )
        ) {
            if (isAcrylicOverlayTile) {
                MetroGlassPaneOverlay(
                    intensity = settings.glassIntensity,
                    cornerRadius = tileCorner,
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
                    iconCache = iconCache,
                    iconRenderConfig = remember(settings) { IconRenderConfig.fromSettings(settings) },
                    iconSizeScale = settings.iconScaleFor(tile.size),
                    reserveForBadge = folderUnreadCount > 0 && !isEditMode && tile.size != TileSize.SMALL
                )

                tile.tileType == TileType.WIDGET && tile.widgetId >= 0 -> WidgetTileContent(
                    tile = tile,
                    widgetHost = widgetHost,
                    isEditMode = isEditMode,
                    isTransparent = isWidgetTransparent,
                    onEditTap = onTap,
                    onMissingTap = onTap
                )

                !tile.liveTileEnabled -> StandardTileFrontFace(
                    tile = tile,
                    payload = livePayload,
                    settings = settings,
                    iconCache = iconCache,
                    showNotificationBadge = !isEditMode && !tile.isFolder
                )

                tile.tileType == TileType.CONTACT -> {
                    PeopleLiveTileFrontFace(
                        tile = tile,
                        contacts = contacts,
                        settings = settings,
                        tilePhase = effectiveTilePhase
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
                            showCaptionPeek = showBackByUpdate
                        )
                    }
                }

                tile.tileType == TileType.CLOCK && livePayload != null -> {
                    when (settings.clockTileStyle) {
                        com.example.domain.model.ClockTileStyle.ANALOG -> {
                            ClockAnalogBackFace(
                                tile = tile,
                                payload = livePayload,
                                settings = settings
                            )
                        }
                        com.example.domain.model.ClockTileStyle.DIGITAL,
                        com.example.domain.model.ClockTileStyle.DUAL -> {
                            ClockLiveTileContent(
                                tile = tile,
                                payload = livePayload,
                                settings = settings
                            )
                        }
                        com.example.domain.model.ClockTileStyle.FLIP_HYBRID -> {
                            LiveTileFaceSwitcher(
                                effectiveAnimation = motion.effectiveAnimation,
                                showBackFace = if (motion.effectiveAnimation == LiveTileAnimationType.FLIP_3D) {
                                    motion.showFlippedBackFace
                                } else {
                                    showBackByUpdate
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
                    }
                }

                tile.tileType == TileType.WEATHER -> {
                    LiveTileFaceSwitcher(
                        effectiveAnimation = motion.effectiveAnimation,
                        showBackFace = if (motion.effectiveAnimation == LiveTileAnimationType.FLIP_3D) {
                            motion.showFlippedBackFace
                        } else {
                            showBackByUpdate
                        },
                        front = {
                            WeatherTileFrontFace(
                                tile = tile,
                                payload = livePayload,
                                snapshot = weatherSnapshot,
                                settings = settings
                            )
                        },
                        back = {
                            WeatherForecastBackFace(
                                tile = tile,
                                payload = livePayload,
                                snapshot = weatherSnapshot,
                                settings = settings
                            )
                        }
                    )
                }

                livePayload != null && motion.effectiveAnimation != LiveTileAnimationType.STATIC -> {
                    val hasTextBackFace = tile.tileType == TileType.CALENDAR ||
                        livePayload.title.isNotBlank() ||
                        livePayload.body.isNotBlank()

                    if (hasTextBackFace) {
                        LiveTileFaceSwitcher(
                            effectiveAnimation = motion.effectiveAnimation,
                            showBackFace = if (motion.effectiveAnimation == LiveTileAnimationType.FLIP_3D) {
                                motion.showFlippedBackFace
                            } else {
                                showBackByUpdate
                            },
                            front = {
                                StandardTileFrontFace(
                                    tile = tile,
                                    payload = livePayload,
                                    settings = settings,
                                    iconCache = iconCache,
                                    showNotificationBadge = !isEditMode && !tile.isFolder
                                )
                            },
                            back = {
                                if (tile.tileType == TileType.CALENDAR) {
                                    CalendarAgendaBackFace(
                                        tile = tile,
                                        payload = livePayload,
                                        settings = settings
                                    )
                                } else {
                                    LiveTileBackFace(
                                        tile = tile,
                                        payload = livePayload,
                                        settings = settings
                                    )
                                }
                            }
                        )
                    } else {
                        StandardTileFrontFace(
                            tile = tile,
                            payload = livePayload,
                            settings = settings,
                            iconCache = iconCache,
                            showNotificationBadge = !isEditMode && !tile.isFolder
                        )
                    }
                }

                else -> StandardTileFrontFace(
                    tile = tile,
                    payload = livePayload,
                    settings = settings,
                    iconCache = iconCache,
                    showNotificationBadge = !isEditMode && !tile.isFolder
                )
            }

            // Corner badge for special live faces AND aggregated unread badge for folder tiles
            val usesSpecialFrontFace = tile.tileType == TileType.CONTACT ||
                tile.tileType == TileType.PHOTOS ||
                tile.tileType == TileType.CLOCK ||
                tile.tileType == TileType.WEATHER ||
                tile.tileType == TileType.CALENDAR
            val badgeCount = when {
                tile.isFolder -> folderUnreadCount
                else -> livePayload?.badgeCount ?: 0
            }
            val badgeSource = if (tile.isFolder) folderBadgeSource else livePayload?.source
            val showCornerBadge = badgeCount > 0 && !isEditMode && (usesSpecialFrontFace || tile.isFolder)
            if (showCornerBadge) {
                val isExtraTiles = settings.mediumColumns >= 4
                val isSmallFolder = tile.isFolder && tile.size == TileSize.SMALL
                val isMissedCall = badgeSource == LiveTileSource.PHONE
                val isMessage = badgeSource == LiveTileSource.MESSAGES
                val badgeCd = when (badgeSource) {
                    LiveTileSource.PHONE -> stringResource(R.string.tile_badge_missed_call_cd, tile.label, badgeCount)
                    LiveTileSource.MESSAGES -> stringResource(R.string.tile_badge_message_cd, tile.label, badgeCount)
                    else -> stringResource(R.string.tile_badge_cd, tile.label, badgeCount)
                }
                val badgeShape = if (isWin11) RoundedCornerShape(999.dp) else RectangleShape
                val badgeBg = when {
                    isMissedCall -> Color(0xFFD83B3B)
                    tile.isFolder && isWin11 -> Color.Black.copy(alpha = 0.68f)
                    tile.isFolder -> Color.Black.copy(alpha = 0.62f)
                    isWin11 -> Color.Black.copy(alpha = 0.56f)
                    else -> Color.Black.copy(alpha = 0.42f)
                }
                val badgeAlign = if (isSmallFolder) Alignment.TopEnd else Alignment.BottomEnd
                Row(
                    modifier = Modifier
                        .align(badgeAlign)
                        .padding(
                            top = if (isSmallFolder) 3.dp else 0.dp,
                            end = if (isExtraTiles || isSmallFolder) 4.dp else 7.dp,
                            bottom = if (isSmallFolder) 0.dp else if (isExtraTiles) 3.dp else 5.dp
                        )
                        .background(badgeBg, badgeShape)
                        .then(
                            if (isWin11 && !isMissedCall) {
                                Modifier.border(0.75.dp, Color.White.copy(alpha = 0.22f), badgeShape)
                            } else {
                                Modifier
                            }
                        )
                        .padding(
                            horizontal = if (isSmallFolder || isExtraTiles) 4.dp else 6.dp,
                            vertical = if (isSmallFolder || isExtraTiles) 1.dp else 2.dp
                        )
                        .semantics { contentDescription = badgeCd }
                        .testTag("tile_badge_${tile.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (isMissedCall || (isMessage && !isSmallFolder)) {
                        Icon(
                            imageVector = if (isMissedCall) Icons.Default.CallMissed else Icons.AutoMirrored.Filled.Message,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(
                                when {
                                    isSmallFolder -> 9.dp
                                    isExtraTiles -> 10.dp
                                    else -> 12.dp
                                }
                            )
                        )
                    }
                    Text(
                        text = formatBadgeCount(badgeCount),
                        color = Color.White,
                        style = TextStyle(
                            fontSize = when {
                                tile.size == TileSize.SMALL && isExtraTiles -> 9.5.sp
                                tile.size == TileSize.SMALL -> 11.sp
                                isExtraTiles -> 11.5.sp
                                else -> 13.sp
                            },
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                }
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
    iconCache: TileIconCache,
    showNotificationBadge: Boolean = false
) {
    // Calendar & People show rich live content directly on the front face
    if (tile.tileType == TileType.CALENDAR && payload != null) {
        CalendarFrontFace(tile = tile, payload = payload, settings = settings)
        return
    }
    if (tile.tileType == TileType.CONTACT && tile.size != TileSize.SMALL) {
        PeoplePlaceholderFrontFace(tile = tile, settings = settings)
        return
    }

    val iconConfig = remember(
        settings.monochromeIcons,
        settings.iconPackPackage,
        settings.monochromeIconStyle,
        settings.monochromeContrast,
        settings.monochromeApplyToIconPack
    ) {
        IconRenderConfig.fromSettings(settings)
    }

    var bitmap by remember(tile.packageName, tile.className, iconConfig) {
        mutableStateOf(
            if (tile.packageName.isNotBlank() && !tile.packageName.startsWith("builtin.")) {
                iconCache.getCachedSync(tile.packageName, tile.className, iconConfig)
            } else {
                null
            }
        )
    }

    LaunchedEffect(tile.packageName, tile.className, iconConfig) {
        if (tile.packageName.isNotBlank() && !tile.packageName.startsWith("builtin.")) {
            bitmap = iconCache.getOrLoadIcon(tile.packageName, tile.className, iconConfig, 144)
        }
    }

    val badgeCount = if (showNotificationBadge) (payload?.badgeCount ?: 0) else 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val minDim = if (maxWidth < maxHeight) maxWidth else maxHeight
        val isVeryCompact = maxWidth < 52.dp || maxHeight < 52.dp
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp

        val showLabel = tile.size != TileSize.SMALL || (!settings.hideLabelsOnSmallTiles && !isVeryCompact)
        // Generous proportional Windows 10 Mobile icon sizing scaled by user preference per tile size
        val baseIconSize = when {
            tile.size == TileSize.SMALL && isVeryCompact -> (minDim * 0.58f).coerceIn(24.dp, 30.dp)
            tile.size == TileSize.SMALL -> (minDim * 0.56f).coerceIn(SMALL_TILE_ICON_SIZE_DP, 38.dp)
            tile.size == TileSize.LARGE -> (minDim * 0.42f).coerceIn(LARGE_TILE_ICON_SIZE_DP, 108.dp)
            isCompact -> (minDim * 0.54f).coerceIn(COMPACT_MEDIUM_ICON_SIZE_DP, 52.dp)
            else -> (minDim * 0.52f).coerceIn(STANDARD_TILE_ICON_SIZE_DP, 70.dp)
        }
        val safeReserve = when {
            !showLabel -> 6.dp
            tile.size == TileSize.SMALL -> 12.dp
            else -> 20.dp
        }
        val maxAllowedIcon = (minDim - safeReserve).coerceAtLeast(18.dp)
        val scaledIconSize = (baseIconSize * settings.iconScaleFor(tile.size)).coerceIn(16.dp, maxAllowedIcon)
        val iconBottomPad = when {
            !showLabel -> 0.dp
            tile.size == TileSize.SMALL -> 8.dp
            isCompact -> 12.dp
            else -> 14.dp
        }

        val loaded = bitmap
        if (badgeCount > 0) {
            // Classic Windows Phone / Windows 10 Mobile style: icon paired with notification count right beside it
            val badgeText = formatBadgeCount(badgeCount)
            val pairIconSize = when {
                tile.size == TileSize.SMALL && isVeryCompact -> (scaledIconSize * 0.66f).coerceIn(15.dp, 20.dp)
                tile.size == TileSize.SMALL -> (scaledIconSize * 0.68f).coerceIn(18.dp, 26.dp)
                isCompact -> (scaledIconSize * 0.78f).coerceIn(26.dp, 40.dp)
                tile.size == TileSize.LARGE -> (scaledIconSize * 0.88f).coerceIn(48.dp, 86.dp)
                else -> (scaledIconSize * 0.82f).coerceIn(36.dp, 58.dp)
            }
            val countFontSize = when {
                tile.size == TileSize.SMALL && isVeryCompact -> 11.sp
                tile.size == TileSize.SMALL -> 13.5.sp
                isCompact -> 19.sp
                tile.size == TileSize.LARGE -> 40.sp
                else -> 27.sp
            }
            val pairSpacing = when {
                tile.size == TileSize.SMALL -> 2.5.dp
                isCompact -> 4.dp
                tile.size == TileSize.LARGE -> 10.dp
                else -> 7.dp
            }
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = iconBottomPad, start = 3.dp, end = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (loaded != null) {
                    Image(
                        bitmap = loaded.asImageBitmap(),
                        contentDescription = tile.label,
                        modifier = Modifier.size(pairIconSize)
                    )
                } else {
                    Icon(
                        imageVector = fallbackMetroIcon(tile),
                        contentDescription = tile.label,
                        tint = Color.White,
                        modifier = Modifier.size(pairIconSize)
                    )
                }
                Spacer(Modifier.width(pairSpacing))
                val isMissedCall = payload?.source == LiveTileSource.PHONE
                val isMessage = payload?.source == LiveTileSource.MESSAGES
                val badgeCd = when (payload?.source) {
                    LiveTileSource.PHONE -> stringResource(R.string.tile_badge_missed_call_cd, tile.label, badgeCount)
                    LiveTileSource.MESSAGES -> stringResource(R.string.tile_badge_message_cd, tile.label, badgeCount)
                    else -> stringResource(R.string.tile_badge_cd, tile.label, badgeCount)
                }
                val isWin11Badge = com.example.ui.theme.LocalIsWindows11.current
                val pillShape = if (isWin11Badge) RoundedCornerShape(999.dp) else RectangleShape
                if (isMissedCall) {
                    Row(
                        modifier = Modifier
                            .background(Color(0xFFD83B3B), pillShape)
                            .padding(
                                horizontal = if (tile.size == TileSize.SMALL) 3.dp else 6.dp,
                                vertical = if (tile.size == TileSize.SMALL) 1.dp else 2.dp
                            )
                            .semantics { contentDescription = badgeCd }
                            .testTag("tile_badge_${tile.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (tile.size != TileSize.SMALL) {
                            Icon(
                                imageVector = Icons.Default.CallMissed,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(if (isCompact) 12.dp else 15.dp)
                            )
                        }
                        Text(
                            text = badgeText,
                            color = Color.White,
                            style = TextStyle(
                                fontSize = if (tile.size == TileSize.SMALL) countFontSize * 0.85f else countFontSize * 0.82f,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1
                        )
                    }
                } else if (isWin11Badge) {
                    Row(
                        modifier = Modifier
                            .background(
                                if (isMessage) Color.Black.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.22f),
                                pillShape
                            )
                            .border(0.75.dp, Color.White.copy(alpha = 0.22f), pillShape)
                            .padding(
                                horizontal = if (tile.size == TileSize.SMALL) 3.5.dp else 7.dp,
                                vertical = if (tile.size == TileSize.SMALL) 1.dp else 2.dp
                            )
                            .semantics { contentDescription = badgeCd }
                            .testTag("tile_badge_${tile.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = Color.White,
                            style = TextStyle(
                                fontSize = if (tile.size == TileSize.SMALL) countFontSize * 0.88f else countFontSize * 0.84f,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        style = TextStyle(
                            fontSize = countFontSize,
                            fontWeight = if (tile.size == TileSize.SMALL) FontWeight.SemiBold else FontWeight.Light,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1,
                        modifier = Modifier
                            .semantics { contentDescription = badgeCd }
                            .testTag("tile_badge_${tile.id}")
                    )
                }
            }
        } else {
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = tile.label,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = iconBottomPad)
                        .size(scaledIconSize)
                )
            } else {
                Icon(
                    imageVector = fallbackMetroIcon(tile),
                    contentDescription = tile.label,
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = iconBottomPad)
                        .size(scaledIconSize)
                )
            }
        }

        if (showLabel) {
            UnifiedTileBottomLabel(
                text = tile.label,
                tileSize = tile.size,
                isCompact = isCompact,
                reserveForBadge = false
            )
        }
    }
}

@Composable
private fun LiveTileBackFace(
    tile: TileItem,
    payload: LiveTilePayload,
    settings: LauncherSettings
) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val isVeryCompact = maxWidth < 52.dp || maxHeight < 52.dp
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp
        val isWideCompact = tile.size == TileSize.WIDE && (maxWidth < 210.dp || maxHeight < 104.dp)
        val pad = when {
            tile.size == TileSize.SMALL && isVeryCompact -> 3.dp
            tile.size == TileSize.SMALL -> 6.dp
            isCompact || isWideCompact -> 6.dp
            else -> 10.dp
        }
        val showBottomLabel = (tile.size != TileSize.SMALL || !settings.hideLabelsOnSmallTiles) && !isVeryCompact

        val badgeText = if (payload.badgeCount > 0) formatBadgeCount(payload.badgeCount) else null
        val smallPrimaryText = payload.body.ifBlank { payload.title.ifBlank { tile.label } }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = pad,
                    top = pad,
                    end = pad,
                    bottom = if (showBottomLabel) 20.dp else pad
                ),
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = if (tile.size == TileSize.SMALL) smallPrimaryText else payload.title.ifBlank { tile.label },
                color = Color.White,
                fontSize = when {
                    tile.size == TileSize.SMALL && isVeryCompact -> 8.5.sp
                    tile.size == TileSize.SMALL -> 10.sp
                    isCompact || isWideCompact -> 11.5.sp
                    else -> 15.sp
                },
                lineHeight = when {
                    tile.size == TileSize.SMALL && isVeryCompact -> 10.sp
                    tile.size == TileSize.SMALL -> 12.sp
                    isCompact || isWideCompact -> 13.5.sp
                    else -> 18.sp
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = if (tile.size == TileSize.SMALL) 3 else if (isCompact) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
            if (payload.body.isNotBlank() && tile.size != TileSize.SMALL) {
                Spacer(Modifier.height(if (isCompact || isWideCompact) 2.dp else 3.dp))
                Text(
                    text = payload.body,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = if (isCompact || isWideCompact) 9.5.sp else 12.sp,
                    lineHeight = if (isCompact || isWideCompact) 12.sp else 16.sp,
                    maxLines = when {
                        tile.size == TileSize.LARGE && isCompact -> 4
                        tile.size == TileSize.LARGE -> 6
                        isCompact || isWideCompact -> 2
                        else -> 3
                    },
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (payload.subtitle.isNotBlank() && tile.size != TileSize.SMALL && !isCompact) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = payload.subtitle,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = if (isWideCompact) 9.sp else 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showBottomLabel) {
            UnifiedTileBottomLabel(
                text = tile.label,
                tileSize = tile.size,
                isCompact = isCompact || isWideCompact,
                color = Color.White.copy(alpha = 0.90f),
                reserveForBadge = badgeText != null
            )
            if (badgeText != null) {
                val isMissedCallBack = payload.source == LiveTileSource.PHONE
                val isMessageBack = payload.source == LiveTileSource.MESSAGES
                val isWin11Back = com.example.ui.theme.LocalIsWindows11.current
                val backBadgeShape = if (isWin11Back) RoundedCornerShape(999.dp) else RectangleShape
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = TileLabelMetrics.startInset(tile.size == TileSize.SMALL, isCompact || isWideCompact),
                            bottom = TileLabelMetrics.bottomInset(tile.size == TileSize.SMALL, isCompact || isWideCompact)
                        )
                        .then(
                            if (isMissedCallBack) {
                                Modifier
                                    .background(Color(0xFFD83B3B), backBadgeShape)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            } else if (isWin11Back) {
                                Modifier
                                    .background(Color.Black.copy(alpha = 0.28f), backBadgeShape)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            } else {
                                Modifier
                            }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (isMissedCallBack || isMessageBack) {
                        Icon(
                            imageVector = if (isMissedCallBack) Icons.Default.CallMissed else Icons.AutoMirrored.Filled.Message,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(if (isCompact || isWideCompact) 9.dp else 11.dp)
                        )
                    }
                    Text(
                        text = badgeText,
                        color = Color.White,
                        style = TextStyle(
                            fontSize = if (isCompact || isWideCompact) 10.sp else 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

internal fun formatBadgeCount(count: Int): String = when {
    count <= 0 -> ""
    count > 99 -> "99+"
    else -> count.toString()
}

private val SMALL_TILE_ICON_SIZE_DP = 34.dp
private val COMPACT_MEDIUM_ICON_SIZE_DP = 46.dp
private val STANDARD_TILE_ICON_SIZE_DP = 62.dp
private val LARGE_TILE_ICON_SIZE_DP = 84.dp

@Composable
private fun WidgetTileContent(
    tile: TileItem,
    widgetHost: MetroWidgetHost,
    isEditMode: Boolean,
    isTransparent: Boolean,
    onEditTap: () -> Unit,
    onMissingTap: () -> Unit
) {
    val context = LocalContext.current
    val hostView = remember(tile.widgetId, context) {
        widgetHost.createHostView(context, tile.widgetId)
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp
        val contentPadding = when {
            isTransparent -> 0.dp
            isCompact -> 4.dp
            else -> 6.dp
        }
        val widthDp = (maxWidth - contentPadding * 2).value.toInt().coerceAtLeast(40)
        val heightDp = (maxHeight - contentPadding * 2).value.toInt().coerceAtLeast(40)

        if (hostView != null) {
            LaunchedEffect(hostView, widthDp, heightDp) {
                widgetHost.updateHostViewSize(hostView, widthDp, heightDp)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .clipToBounds()
            ) {
                AndroidView(
                    factory = { hostView },
                    update = { view ->
                        widgetHost.updateHostViewSize(view, widthDp, heightDp)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                )
            }
            // Block internal widget clicks while arranging tiles in Edit Mode
            if (isEditMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.08f))
                        .clickable(onClick = onEditTap)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isTransparent) {
                            Modifier
                                .background(Color(0xFF222222).copy(alpha = 0.82f), RectangleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RectangleShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable(onClick = onMissingTap)
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Widgets,
                        contentDescription = tile.label,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = tile.label.ifBlank { stringResource(com.example.R.string.widget_unavailable_label) },
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(com.example.R.string.widget_unavailable_hint),
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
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
    onToggleLiveTile: ((Boolean) -> Unit)? = null,
    onUngroupFolder: (() -> Unit)? = null
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val nextSize = when {
        tile.isFolder -> tile.size.nextForFolder()
        tile.tileType == TileType.WIDGET -> tile.size.nextForWidget()
        else -> tile.size.nextForTile(unitColumns)
    }

    // Iconic Windows 10 Mobile directional arrow angle matching the next size transition
    // (relative to AutoMirrored.ArrowForward which points toward End):
    // SMALL -> MEDIUM (expand down-end): +45°
    // MEDIUM (app/widget) -> WIDE (expand end): 0°
    // MEDIUM (folder) -> SMALL (shrink up-start): -135°
    // WIDE -> LARGE / FULL_WIDE (expand down/end): +90° / 0°
    // FULL_WIDE -> LARGE: +90°
    // LARGE / FULL_LARGE -> shrink: -135°
    val baseArrowDegrees = when {
        tile.size == TileSize.SMALL -> 45f
        tile.size == TileSize.MEDIUM && !tile.isFolder -> 0f
        tile.size == TileSize.MEDIUM && tile.isFolder -> -135f
        tile.size == TileSize.WIDE -> if (tile.tileType == TileType.WIDGET) 0f else 90f
        tile.size == TileSize.FULL_WIDE -> 90f
        tile.size == TileSize.LARGE -> if (tile.tileType == TileType.WIDGET) 0f else -135f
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

        // Quick Ungroup button (bottom-start corner when a folder tile is selected on Start)
        if (onUngroupFolder != null && tile.isFolder) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = edgeInset, bottom = edgeInset)
                    .size(48.dp)
                    .clickable(onClick = onUngroupFolder)
                    .testTag("ungroup_${tile.id}"),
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
                        imageVector = Icons.Default.FolderOff,
                        contentDescription = "Ungroup ${tile.label}",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        } else if (onToggleLiveTile != null &&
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

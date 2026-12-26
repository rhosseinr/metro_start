package com.example.ui.screens

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.icon.IconRenderConfig
import com.example.data.icon.TileIconCache
import com.example.domain.model.AppEntry
import com.example.domain.model.BackgroundDisplayMode
import com.example.domain.model.IconPackInfo
import com.example.domain.model.LauncherSettings
import com.example.domain.model.TileSize
import com.example.domain.model.WallpaperMode
import com.example.domain.model.WindowsAccentPalette
import com.example.ui.components.MetroGlassPaneOverlay
import com.example.ui.components.MetroGlassStyle
import com.example.ui.components.metroGlassBorder
import com.example.ui.components.rememberBlurredDrawableBitmap
import com.example.ui.components.rememberBlurredSystemWallpaperBitmap
import com.example.ui.components.rememberBlurredUriBitmap
import java.util.Locale

/**
 * Single unified live Start preview shared across the Personalization category hub
 * and every Personalization subcategory page.
 *
 * Reflects background source, blur intensity, display mode, theme surface, accent color,
 * tile transparency, grid column density, small-tile label visibility, icon pack,
 * monochrome glyph style/contrast, and per-tile-size icon scaling simultaneously.
 */
@Composable
fun PersonalizationLivePreview(
    settings: LauncherSettings,
    accent: Color,
    installedIconPacks: List<IconPackInfo>,
    sampleApps: List<AppEntry>,
    iconCache: TileIconCache?,
    modifier: Modifier = Modifier
) {
    val iconConfig = remember(settings) { IconRenderConfig.fromSettings(settings) }
    val previewApps = remember(sampleApps) { sampleApps.take(5) }
    val activePackLabel = remember(settings.iconPackPackage, installedIconPacks) {
        if (settings.iconPackPackage.isNullOrBlank()) {
            null
        } else {
            installedIconPacks.firstOrNull { it.packageName == settings.iconPackPackage }?.label
                ?: settings.iconPackPackage.substringAfterLast('.')
        }
    }

    val hasActiveBg = settings.showBackgroundPicture &&
        !settings.performanceMode &&
        settings.wallpaperMode != WallpaperMode.NONE
    val isBlurEnabled = hasActiveBg && settings.glassModeEnabled && !settings.performanceMode
    val blurRadiusDp = if (isBlurEnabled) MetroGlassStyle.blurRadiusDp(settings.glassIntensity) else 0.dp
    val isTilesOnly = hasActiveBg && settings.backgroundDisplayMode == BackgroundDisplayMode.TILES_ONLY
    val tileAlpha = when {
        settings.performanceMode -> 1f
        isBlurEnabled -> MetroGlassStyle.tileTintAlpha(settings, hasActiveBackground = true)
        settings.transparentTiles -> settings.tileOpacity.coerceIn(0.2f, 1f)
        else -> 1f
    }
    val hexText = remember(settings.accentColorHex) {
        String.format(Locale.US, "#%06X", settings.accentColorHex and 0x00FFFFFFL)
    }
    val swatchName = remember(settings.accentColorHex) {
        WindowsAccentPalette.findByHex(settings.accentColorHex)?.name
    }
    val iconContentColor = if (!isTilesOnly && tileAlpha > 0.7f && accent.luminance() > 0.62f) {
        Color(0xFF141414)
    } else {
        Color.White
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("personalization_unified_preview"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.personalization_preview_label),
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
            val summaryParts = buildList {
                add(if (settings.windows11Mode) "Win 11" else "Win 10")
                add(if (settings.mediumColumns == 4) "4 cols" else "3 cols")
                add(if (swatchName != null) "$swatchName ($hexText)" else hexText)
                if (activePackLabel != null) add(activePackLabel)
                if (settings.monochromeIcons) add("Mono")
            }
            Text(
                text = summaryParts.joinToString(" · "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        val previewFrameShape = com.example.ui.components.MetroWin11Style.panelShape(settings.windows11Mode)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .clip(previewFrameShape)
                .background(MaterialTheme.colorScheme.background, previewFrameShape)
                .border(1.dp, MaterialTheme.colorScheme.outline, previewFrameShape)
                .clipToBounds()
        ) {
            // 1. Live background layer (reused from StartScreen logic)
            if (hasActiveBg) {
                PreviewWallpaperLayer(
                    settings = settings,
                    isBlurEnabled = isBlurEnabled,
                    blurRadiusDp = blurRadiusDp
                )
                val scrimAlpha = if (isBlurEnabled) {
                    MetroGlassStyle.blurBackdropScrimAlpha(
                        intensity = settings.glassIntensity,
                        supportsNativeBlur = true
                    )
                } else {
                    0.18f
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (isTilesOnly) {
                                MaterialTheme.colorScheme.background.copy(alpha = 0.58f)
                            } else {
                                Color.Black.copy(alpha = scrimAlpha)
                            }
                        )
                )
            }

            // 2. Realistic miniature Start layout showcasing Small, Medium, Wide, and Large tiles
            val gap = if (settings.windows11Mode) 5.dp else 4.dp
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                // Left column: 2×2 Small cluster over 1 Wide tile
                Column(
                    modifier = Modifier
                        .weight(if (settings.mediumColumns == 4) 1.65f else 1.5f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        PreviewMiniTile(
                            sizeLabel = "1×1",
                            appLabel = previewApps.getOrNull(0)?.label ?: "Mail",
                            app = previewApps.getOrNull(0),
                            fallbackIcon = Icons.Outlined.Email,
                            baseIconDp = 24f,
                            iconScale = settings.iconScaleFor(TileSize.SMALL),
                            maxIconDp = 38f,
                            showLabel = !settings.hideLabelsOnSmallTiles,
                            accent = accent,
                            tileAlpha = tileAlpha,
                            isBlurEnabled = isBlurEnabled,
                            isTilesOnly = isTilesOnly,
                            glassIntensity = settings.glassIntensity,
                            contentColor = iconContentColor,
                            iconConfig = iconConfig,
                            iconCache = iconCache,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        PreviewMiniTile(
                            sizeLabel = "1×1",
                            appLabel = previewApps.getOrNull(1)?.label ?: "People",
                            app = previewApps.getOrNull(1),
                            fallbackIcon = Icons.Outlined.People,
                            baseIconDp = 24f,
                            iconScale = settings.iconScaleFor(TileSize.SMALL),
                            maxIconDp = 38f,
                            showLabel = !settings.hideLabelsOnSmallTiles,
                            accent = accent,
                            tileAlpha = tileAlpha,
                            isBlurEnabled = isBlurEnabled,
                            isTilesOnly = isTilesOnly,
                            glassIntensity = settings.glassIntensity,
                            contentColor = iconContentColor,
                            iconConfig = iconConfig,
                            iconCache = iconCache,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    PreviewMiniTile(
                        sizeLabel = "4×2",
                        appLabel = previewApps.getOrNull(2)?.label ?: "Weather",
                        app = previewApps.getOrNull(2),
                        fallbackIcon = Icons.Outlined.WbSunny,
                        baseIconDp = 30f,
                        iconScale = settings.iconScaleFor(TileSize.WIDE),
                        maxIconDp = 44f,
                        showLabel = true,
                        accent = accent,
                        tileAlpha = tileAlpha,
                        isBlurEnabled = isBlurEnabled,
                        isTilesOnly = isTilesOnly,
                        glassIntensity = settings.glassIntensity,
                        contentColor = iconContentColor,
                        iconConfig = iconConfig,
                        iconCache = iconCache,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }

                // Middle column: 1 Medium tile over subtle density indicator / second Medium tile
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    PreviewMiniTile(
                        sizeLabel = "2×2",
                        appLabel = previewApps.getOrNull(3)?.label ?: "Camera",
                        app = previewApps.getOrNull(3),
                        fallbackIcon = Icons.Outlined.CameraAlt,
                        baseIconDp = 28f,
                        iconScale = settings.iconScaleFor(TileSize.MEDIUM),
                        maxIconDp = 42f,
                        showLabel = true,
                        accent = accent,
                        tileAlpha = tileAlpha,
                        isBlurEnabled = isBlurEnabled,
                        isTilesOnly = isTilesOnly,
                        glassIntensity = settings.glassIntensity,
                        contentColor = iconContentColor,
                        iconConfig = iconConfig,
                        iconCache = iconCache,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    if (settings.mediumColumns == 4) {
                        PreviewMiniTile(
                            sizeLabel = "2×2",
                            appLabel = previewApps.getOrNull(4)?.label ?: "Settings",
                            app = previewApps.getOrNull(4),
                            fallbackIcon = Icons.Outlined.Settings,
                            baseIconDp = 28f,
                            iconScale = settings.iconScaleFor(TileSize.MEDIUM),
                            maxIconDp = 42f,
                            showLabel = true,
                            accent = accent,
                            tileAlpha = tileAlpha,
                            isBlurEnabled = isBlurEnabled,
                            isTilesOnly = isTilesOnly,
                            glassIntensity = settings.glassIntensity,
                            contentColor = iconContentColor,
                            iconConfig = iconConfig,
                            iconCache = iconCache,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(
                                    color = if (isTilesOnly) Color.Transparent else accent.copy(alpha = (tileAlpha * 0.72f).coerceIn(0.18f, 1f)),
                                    shape = RectangleShape
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.22f), RectangleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (settings.transparentTiles) {
                                    "${(settings.tileOpacity * 100).toInt()}%"
                                } else {
                                    "Solid"
                                },
                                color = iconContentColor.copy(alpha = 0.9f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Right column: Large (4×4) tile preview
                PreviewMiniTile(
                    sizeLabel = "4×4",
                    appLabel = previewApps.getOrNull(4)?.label ?: "Apps",
                    app = previewApps.getOrNull(4),
                    fallbackIcon = Icons.Default.Apps,
                    baseIconDp = 46f,
                    iconScale = settings.iconScaleFor(TileSize.LARGE),
                    maxIconDp = 82f,
                    showLabel = true,
                    accent = accent,
                    tileAlpha = tileAlpha,
                    isBlurEnabled = isBlurEnabled,
                    isTilesOnly = isTilesOnly,
                    glassIntensity = settings.glassIntensity,
                    contentColor = iconContentColor,
                    iconConfig = iconConfig,
                    iconCache = iconCache,
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun PreviewWallpaperLayer(
    settings: LauncherSettings,
    isBlurEnabled: Boolean,
    blurRadiusDp: androidx.compose.ui.unit.Dp
) {
    val renderBlurModifier = Modifier
        .fillMaxSize()
        .then(
            if (isBlurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(radius = blurRadiusDp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            } else {
                Modifier
            }
        )

    when (settings.wallpaperMode) {
        WallpaperMode.BUILTIN_AURORA -> DrawablePreviewBg(R.drawable.img_wallpaper_aurora, settings.glassIntensity, isBlurEnabled, renderBlurModifier)
        WallpaperMode.BUILTIN_SUNSET -> DrawablePreviewBg(R.drawable.img_wallpaper_sunset, settings.glassIntensity, isBlurEnabled, renderBlurModifier)
        WallpaperMode.CUSTOM_URI -> {
            if (!settings.customWallpaperUri.isNullOrBlank()) {
                val blurred = rememberBlurredUriBitmap(settings.customWallpaperUri, settings.glassIntensity, isBlurEnabled)
                if (blurred != null) {
                    Image(bitmap = blurred, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    AsyncImage(model = settings.customWallpaperUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = renderBlurModifier)
                }
            } else {
                DrawablePreviewBg(R.drawable.img_wallpaper_hero, settings.glassIntensity, isBlurEnabled, renderBlurModifier)
            }
        }
        WallpaperMode.SYSTEM_WALLPAPER -> {
            val blurredSys = rememberBlurredSystemWallpaperBitmap(settings.glassIntensity, isBlurEnabled)
            if (blurredSys != null) {
                Image(bitmap = blurredSys, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                DrawablePreviewBg(R.drawable.img_wallpaper_hero, settings.glassIntensity, isBlurEnabled, renderBlurModifier)
            }
        }
        WallpaperMode.BUILTIN_HERO -> DrawablePreviewBg(R.drawable.img_wallpaper_hero, settings.glassIntensity, isBlurEnabled, renderBlurModifier)
        WallpaperMode.NONE -> Unit
    }
}

@Composable
private fun DrawablePreviewBg(
    resId: Int,
    glassIntensity: Float,
    isBlurEnabled: Boolean,
    fallbackModifier: Modifier
) {
    val blurred = rememberBlurredDrawableBitmap(resId = resId, intensity = glassIntensity, enabled = isBlurEnabled)
    if (blurred != null) {
        Image(bitmap = blurred, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    } else {
        Image(painter = painterResource(id = resId), contentDescription = null, contentScale = ContentScale.Crop, modifier = fallbackModifier)
    }
}

@Composable
private fun PreviewMiniTile(
    sizeLabel: String,
    appLabel: String,
    app: AppEntry?,
    fallbackIcon: ImageVector,
    baseIconDp: Float,
    iconScale: Float,
    maxIconDp: Float,
    showLabel: Boolean,
    accent: Color,
    tileAlpha: Float,
    isBlurEnabled: Boolean,
    isTilesOnly: Boolean,
    glassIntensity: Float,
    contentColor: Color,
    iconConfig: IconRenderConfig,
    iconCache: TileIconCache?,
    modifier: Modifier = Modifier
) {
    var bmp by remember(app?.componentKey, iconConfig, iconCache) {
        mutableStateOf<Bitmap?>(
            if (app != null && iconCache != null) {
                iconCache.getCachedSync(app.packageName, app.className, iconConfig)
            } else {
                null
            }
        )
    }
    LaunchedEffect(app?.componentKey, iconConfig, iconCache) {
        if (app != null && iconCache != null) {
            bmp = iconCache.getOrLoadIcon(app.packageName, app.className, iconConfig, 144)
        } else {
            bmp = null
        }
    }

    val iconDp = (baseIconDp * iconScale).coerceIn(12f, maxIconDp).dp
    val bottomPadding = if (showLabel) 10.dp else 0.dp

    val isWin11Preview = com.example.ui.theme.LocalIsWindows11.current
    val previewCorner = if (isWin11Preview) {
        if (sizeLabel == "1×1") 6.dp else 9.dp
    } else {
        0.dp
    }
    val previewShape = if (isWin11Preview) {
        androidx.compose.foundation.shape.RoundedCornerShape(previewCorner)
    } else {
        RectangleShape
    }

    Box(
        modifier = modifier
            .clip(previewShape)
            .background(
                if (isTilesOnly) {
                    Color.Transparent
                } else {
                    accent.copy(alpha = tileAlpha)
                },
                previewShape
            )
            .then(
                when {
                    isBlurEnabled && !isTilesOnly -> Modifier.metroGlassBorder(
                        intensity = glassIntensity,
                        shape = previewShape
                    )
                    isTilesOnly -> Modifier.border(1.dp, Color.White.copy(alpha = 0.28f), previewShape)
                    isWin11Preview -> Modifier.border(
                        1.dp,
                        com.example.ui.components.MetroWin11Style.tileBorderBrush(),
                        previewShape
                    )
                    tileAlpha < 0.99f -> Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), previewShape)
                    else -> Modifier
                }
            )
            .clipToBounds()
    ) {
        if (isBlurEnabled && !isTilesOnly) {
            MetroGlassPaneOverlay(
                intensity = glassIntensity,
                cornerRadius = previewCorner,
                modifier = Modifier.fillMaxSize()
            )
        }

        val loaded = bmp
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = appLabel,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = bottomPadding)
                    .size(iconDp)
            )
        } else {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = appLabel,
                tint = contentColor,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = bottomPadding)
                    .size((iconDp.value * 0.85f).dp)
            )
        }

        // Tiny corner badge indicating tile size slot (1×1 / 2×2 / 4×2 / 4×4)
        Text(
            text = sizeLabel,
            color = contentColor.copy(alpha = 0.65f),
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 3.dp, vertical = 1.dp)
        )

        if (showLabel) {
            Text(
                text = appLabel,
                color = contentColor,
                fontSize = 8.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

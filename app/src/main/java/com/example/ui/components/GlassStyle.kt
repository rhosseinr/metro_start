package com.example.ui.components

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.LauncherSettings
import com.example.domain.model.TileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Shared visual tokens for switching between sharp Windows 10 Mobile Metro style
 * and rounded Windows 11 Fluent / Mica style while preserving the exact same layout.
 */
object MetroWin11Style {
    fun tileCornerRadius(size: TileSize, windows11Mode: Boolean): Dp = when {
        !windows11Mode -> 0.dp
        size == TileSize.SMALL -> 10.dp
        else -> 14.dp
    }

    fun tileShape(size: TileSize, windows11Mode: Boolean): Shape =
        if (windows11Mode) RoundedCornerShape(tileCornerRadius(size, true)) else RectangleShape

    fun miniCellCornerRadius(windows11Mode: Boolean): Dp = if (windows11Mode) 4.dp else 0.dp

    fun miniCellShape(windows11Mode: Boolean): Shape =
        if (windows11Mode) RoundedCornerShape(4.dp) else RectangleShape

    fun panelCornerRadius(windows11Mode: Boolean): Dp = if (windows11Mode) 14.dp else 0.dp

    fun panelShape(windows11Mode: Boolean): Shape =
        if (windows11Mode) RoundedCornerShape(14.dp) else RectangleShape

    fun cardCornerRadius(windows11Mode: Boolean): Dp = if (windows11Mode) 10.dp else 0.dp

    fun cardShape(windows11Mode: Boolean): Shape =
        if (windows11Mode) RoundedCornerShape(10.dp) else RectangleShape

    fun controlCornerRadius(windows11Mode: Boolean): Dp = if (windows11Mode) 8.dp else 0.dp

    fun controlShape(windows11Mode: Boolean): Shape =
        if (windows11Mode) RoundedCornerShape(8.dp) else RectangleShape

    fun tileBorderBrush(highlighted: Boolean = false): Brush = if (highlighted) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f),
                Color.White.copy(alpha = 0.58f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.08f),
                Color.Black.copy(alpha = 0.14f)
            )
        )
    }

    fun isAcrylicActive(settings: LauncherSettings): Boolean =
        settings.windows11Mode && !settings.performanceMode && settings.win11AcrylicBlurIntensity > 0.01f

    fun isBackdropBlurEnabled(settings: LauncherSettings): Boolean =
        !settings.performanceMode && (settings.glassModeEnabled || isAcrylicActive(settings))

    fun effectiveBackdropBlurIntensity(settings: LauncherSettings): Float {
        if (settings.performanceMode) return 0f
        val glass = if (settings.glassModeEnabled) settings.glassIntensity.coerceIn(0.2f, 1.0f) else 0f
        val acrylic = if (settings.windows11Mode) settings.win11AcrylicBlurIntensity.coerceIn(0.0f, 1.0f) else 0f
        return maxOf(glass, acrylic)
    }

    fun acrylicBlurRadiusDp(intensity: Float): Dp {
        val k = intensity.coerceIn(0.0f, 1.0f)
        if (k <= 0.01f) return 0.dp
        return (2f + k * 30f).dp
    }

    fun acrylicBlurRadiusPx(intensity: Float, density: Float): Int {
        val k = intensity.coerceIn(0.0f, 1.0f)
        if (k <= 0.01f) return 0
        return ((4f + k * 32f) * density).toInt().coerceIn(0, 140)
    }

    fun acrylicBackgroundScrimAlpha(intensity: Float, isAllApps: Boolean = false): Float {
        val k = intensity.coerceIn(0.0f, 1.0f)
        return if (isAllApps) {
            (0.68f - 0.30f * k).coerceIn(0.32f, 0.72f)
        } else {
            (0.10f + 0.18f * k).coerceIn(0.08f, 0.32f)
        }
    }

    fun acrylicPanelBrush(baseColor: Color, intensity: Float): Brush {
        val k = intensity.coerceIn(0.0f, 1.0f)
        val topAlpha = (0.94f - 0.36f * k).coerceIn(0.56f, 0.94f)
        val bottomAlpha = (0.96f - 0.28f * k).coerceIn(0.66f, 0.96f)
        return Brush.verticalGradient(
            colors = listOf(
                baseColor.copy(alpha = topAlpha),
                baseColor.copy(alpha = bottomAlpha)
            )
        )
    }

    fun acrylicCardColor(baseColor: Color, intensity: Float): Color {
        val k = intensity.coerceIn(0.0f, 1.0f)
        val alpha = (0.92f - 0.36f * k).coerceIn(0.52f, 0.92f)
        return baseColor.copy(alpha = alpha)
    }
}

/**
 * Shared visual tokens & helpers for MetroStart's frosted acrylic Glass Mode.
 */
object MetroGlassStyle {

    /**
     * Converts the normalized blur intensity slider (0.2..1.0) into a smooth GPU blur radius in dp.
     */
    fun blurRadiusDp(intensity: Float): Dp {
        val k = intensity.coerceIn(0.2f, 1.0f)
        return (4f + k * 24f).dp
    }

    /**
     * Converts the normalized blur intensity slider (0.2..1.0) into Android 12+ Window
     * `blurBehindRadius` pixels for blurring the real system wallpaper behind transparent windows.
     */
    fun blurRadiusPx(intensity: Float, density: Float): Int {
        val k = intensity.coerceIn(0.2f, 1.0f)
        return ((6f + k * 26f) * density).toInt().coerceIn(8, 120)
    }

    /**
     * Subtle translucent backdrop veil paired with real blur (or stronger frosted softening
     * on Android < 12 where RenderEffect/FLAG_BLUR_BEHIND are unavailable).
     */
    fun blurBackdropScrimAlpha(intensity: Float, supportsNativeBlur: Boolean): Float {
        val k = intensity.coerceIn(0.2f, 1.0f)
        return if (supportsNativeBlur) {
            0.16f + 0.14f * k
        } else {
            0.34f + 0.30f * k
        }
    }

    fun tileTintAlpha(settings: LauncherSettings, hasActiveBackground: Boolean): Float {
        val intensity = settings.glassIntensity.coerceIn(0.2f, 1.0f)
        val opacityBias = settings.tileOpacity.coerceIn(0.2f, 1.0f)
        val raw = if (hasActiveBackground) {
            0.12f + (0.28f * opacityBias * (0.55f + 0.45f * intensity))
        } else {
            0.22f + (0.30f * opacityBias * (0.65f + 0.35f * intensity))
        }
        return raw.coerceIn(0.10f, 0.56f)
    }

    fun glassBorderBrush(intensity: Float, highlighted: Boolean = false): Brush {
        val k = intensity.coerceIn(0.2f, 1.0f)
        return if (highlighted) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color.White.copy(alpha = 0.65f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.34f + 0.34f * k).coerceAtMost(0.75f)),
                    Color.White.copy(alpha = (0.10f + 0.14f * k).coerceAtMost(0.32f)),
                    Color.White.copy(alpha = (0.18f + 0.22f * k).coerceAtMost(0.45f))
                )
            )
        }
    }

    fun glassSheetBackground(baseColor: Color, intensity: Float): Brush {
        val k = intensity.coerceIn(0.2f, 1.0f)
        return Brush.verticalGradient(
            colors = listOf(
                baseColor.copy(alpha = (0.52f + 0.20f * k).coerceAtMost(0.78f)),
                baseColor.copy(alpha = (0.64f + 0.20f * k).coerceAtMost(0.88f))
            )
        )
    }
}

/**
 * Applies the translucent frosted glass fill, subtle diagonal specular sheen,
 * and crisp beveled reflective border to a sharp-edged Metro surface.
 */
@Composable
fun MetroGlassPaneOverlay(
    intensity: Float,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 0.dp
) {
    val k = intensity.coerceIn(0.2f, 1.0f)
    val clipShape = if (cornerRadius > 0.dp) RoundedCornerShape(cornerRadius) else RectangleShape
    Canvas(modifier = modifier.fillMaxSize().clip(clipShape)) {
        val radiusPx = cornerRadius.toPx()
        val cr = CornerRadius(radiusPx, radiusPx)
        // Frosted milky acrylic veil
        if (radiusPx > 0f) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f + 0.12f * k),
                        Color.White.copy(alpha = 0.04f + 0.06f * k),
                        Color.Black.copy(alpha = 0.08f * k)
                    )
                ),
                cornerRadius = cr
            )
            // Diagonal specular light reflection across the glass pane
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.20f + 0.16f * k),
                        Color.White.copy(alpha = 0.05f * k),
                        Color.Transparent,
                        Color.White.copy(alpha = 0.07f + 0.08f * k)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                cornerRadius = cr
            )
            val rimStroke = 1.dp.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.34f + 0.28f * k),
                        Color.White.copy(alpha = 0.12f + 0.12f * k),
                        Color.Black.copy(alpha = 0.16f + 0.10f * k)
                    )
                ),
                cornerRadius = cr,
                style = Stroke(width = rimStroke)
            )
        } else {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f + 0.12f * k),
                        Color.White.copy(alpha = 0.04f + 0.06f * k),
                        Color.Black.copy(alpha = 0.08f * k)
                    )
                )
            )

            // Diagonal specular light reflection across the glass pane
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.20f + 0.16f * k),
                        Color.White.copy(alpha = 0.05f * k),
                        Color.Transparent,
                        Color.White.copy(alpha = 0.07f + 0.08f * k)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
            )

            // Crisp 1dp top & left inner specular rim highlights
            val rimStroke = 1.dp.toPx()
            drawLine(
                color = Color.White.copy(alpha = 0.36f + 0.32f * k),
                start = Offset(0f, rimStroke / 2f),
                end = Offset(size.width, rimStroke / 2f),
                strokeWidth = rimStroke
            )
            drawLine(
                color = Color.White.copy(alpha = 0.18f + 0.18f * k),
                start = Offset(rimStroke / 2f, rimStroke),
                end = Offset(rimStroke / 2f, size.height - rimStroke),
                strokeWidth = rimStroke
            )

            // Subtle bottom inner refraction bevel for glass thickness
            drawLine(
                color = Color.Black.copy(alpha = 0.16f + 0.12f * k),
                start = Offset(0f, size.height - rimStroke / 2f),
                end = Offset(size.width, size.height - rimStroke / 2f),
                strokeWidth = rimStroke
            )
        }
    }
}

fun Modifier.metroGlassBorder(
    intensity: Float,
    width: Dp = 1.dp,
    highlighted: Boolean = false,
    shape: Shape = RectangleShape
): Modifier = border(
    width = width,
    brush = MetroGlassStyle.glassBorderBrush(intensity = intensity, highlighted = highlighted),
    shape = shape
)

fun Modifier.metroGlassSurface(
    baseColor: Color,
    settings: LauncherSettings,
    hasActiveBackground: Boolean,
    highlighted: Boolean = false,
    borderWidth: Dp = 1.dp,
    shape: Shape = RectangleShape
): Modifier {
    val alpha = MetroGlassStyle.tileTintAlpha(settings, hasActiveBackground)
    return this
        .background(baseColor.copy(alpha = alpha), shape)
        .metroGlassBorder(
            intensity = settings.glassIntensity,
            width = borderWidth,
            highlighted = highlighted,
            shape = shape
        )
}

/**
 * Returns whether Android 12+ cross-window background blur is currently active on this device.
 */
@Composable
fun rememberIsCrossWindowBlurEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.isCrossWindowBlurEnabled == true
        } else {
            false
        }
    }
}

/**
 * Generates a downscaled, smoothly blurred [ImageBitmap] for real frosted glass backgrounds
 * that renders identically across all Android versions (API 24+) and emulators/GPUs.
 */
@Composable
fun rememberBlurredDrawableBitmap(
    @DrawableRes resId: Int,
    intensity: Float,
    enabled: Boolean
): ImageBitmap? {
    val context = LocalContext.current
    var blurred by remember(resId, enabled) { mutableStateOf<ImageBitmap?>(null) }
    val active = enabled && intensity > 0.01f
    val radiusBucket = (intensity.coerceIn(0.0f, 1.0f) * 16f).roundToInt().coerceIn(2, 16)

    LaunchedEffect(resId, radiusBucket, active) {
        if (!active) {
            blurred = null
            return@LaunchedEffect
        }
        blurred = withContext(Dispatchers.Default) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                val raw = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return@runCatching null
                val result = fastBlurBitmap(raw, radiusBucket)
                if (raw !== result) raw.recycle()
                result.asImageBitmap()
            }.getOrNull()
        }
    }
    return blurred
}

/**
 * Generates a downscaled, smoothly blurred [ImageBitmap] from a custom user wallpaper [uriString].
 */
@Composable
fun rememberBlurredUriBitmap(
    uriString: String?,
    intensity: Float,
    enabled: Boolean
): ImageBitmap? {
    val context = LocalContext.current
    var blurred by remember(uriString, enabled) { mutableStateOf<ImageBitmap?>(null) }
    val active = enabled && intensity > 0.01f
    val radiusBucket = (intensity.coerceIn(0.0f, 1.0f) * 16f).roundToInt().coerceIn(2, 16)

    LaunchedEffect(uriString, radiusBucket, active) {
        if (!active || uriString.isNullOrBlank()) {
            blurred = null
            return@LaunchedEffect
        }
        blurred = withContext(Dispatchers.Default) {
            runCatching {
                val uri = Uri.parse(uriString)
                val opts = BitmapFactory.Options().apply { inSampleSize = 6 }
                val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: return@runCatching null
                val result = fastBlurBitmap(raw, radiusBucket)
                if (raw !== result) raw.recycle()
                result.asImageBitmap()
            }.getOrNull()
        }
    }
    return blurred
}

/**
 * Safely attempts to read and blur the current Android system wallpaper without requesting
 * prohibited storage permissions. Returns null on Android 13+ devices that restrict direct
 * wallpaper pixel access, letting the caller fall back to window blur + frosted acrylic veil.
 */
@Composable
fun rememberBlurredSystemWallpaperBitmap(
    intensity: Float,
    enabled: Boolean
): ImageBitmap? {
    val context = LocalContext.current
    var blurred by remember(enabled) { mutableStateOf<ImageBitmap?>(null) }
    val active = enabled && intensity > 0.01f
    val radiusBucket = (intensity.coerceIn(0.0f, 1.0f) * 16f).roundToInt().coerceIn(2, 16)

    LaunchedEffect(radiusBucket, active) {
        if (!active) {
            blurred = null
            return@LaunchedEffect
        }
        blurred = withContext(Dispatchers.Default) {
            runCatching {
                val wm = WallpaperManager.getInstance(context)
                val drawable = wm.peekDrawable() ?: wm.drawable ?: return@runCatching null
                val raw = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                    drawable.bitmap
                } else {
                    val w = drawable.intrinsicWidth.coerceIn(64, 160)
                    val h = drawable.intrinsicHeight.coerceIn(64, 320)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = AndroidCanvas(bmp)
                    drawable.setBounds(0, 0, w, h)
                    drawable.draw(canvas)
                    bmp
                }
                fastBlurBitmap(raw, radiusBucket).asImageBitmap()
            }.getOrNull()
        }
    }
    return blurred
}

/**
 * Fast 3-pass box blur on a downscaled copy (~108px wide) producing a creamy Gaussian-like
 * frosted glass bitmap in a few milliseconds on any Android version.
 */
private fun fastBlurBitmap(source: Bitmap, radius: Int): Bitmap {
    val targetWidth = 108
    val aspect = source.height.toFloat() / source.width.coerceAtLeast(1).toFloat()
    val targetHeight = (targetWidth * aspect).roundToInt().coerceIn(64, 240)
    val scaled = Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
    val w = scaled.width
    val h = scaled.height
    val pixels = IntArray(w * h)
    scaled.getPixels(pixels, 0, w, 0, 0, w, h)
    val temp = IntArray(w * h)
    val r = radius.coerceIn(2, 20)

    repeat(3) {
        // Horizontal pass
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                var rs = 0
                var gs = 0
                var bs = 0
                var count = 0
                val xStart = (x - r).coerceAtLeast(0)
                val xEnd = (x + r).coerceAtMost(w - 1)
                for (i in xStart..xEnd) {
                    val c = pixels[rowOffset + i]
                    rs += (c shr 16) and 0xFF
                    gs += (c shr 8) and 0xFF
                    bs += c and 0xFF
                    count++
                }
                temp[rowOffset + x] = (0xFF shl 24) or ((rs / count) shl 16) or ((gs / count) shl 8) or (bs / count)
            }
        }
        // Vertical pass
        for (x in 0 until w) {
            for (y in 0 until h) {
                var rs = 0
                var gs = 0
                var bs = 0
                var count = 0
                val yStart = (y - r).coerceAtLeast(0)
                val yEnd = (y + r).coerceAtMost(h - 1)
                for (j in yStart..yEnd) {
                    val c = temp[j * w + x]
                    rs += (c shr 16) and 0xFF
                    gs += (c shr 8) and 0xFF
                    bs += c and 0xFF
                    count++
                }
                pixels[y * w + x] = (0xFF shl 24) or ((rs / count) shl 16) or ((gs / count) shl 8) or (bs / count)
            }
        }
    }

    val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    output.setPixels(pixels, 0, w, 0, 0, w, h)
    if (scaled !== source) scaled.recycle()
    return output
}

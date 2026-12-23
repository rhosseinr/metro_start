package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.LauncherSettings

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
    modifier: Modifier = Modifier
) {
    val k = intensity.coerceIn(0.2f, 1.0f)
    Canvas(modifier = modifier.fillMaxSize()) {
        // Frosted milky acrylic veil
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

fun Modifier.metroGlassBorder(
    intensity: Float,
    width: Dp = 1.dp,
    highlighted: Boolean = false
): Modifier = border(
    width = width,
    brush = MetroGlassStyle.glassBorderBrush(intensity = intensity, highlighted = highlighted),
    shape = RectangleShape
)

fun Modifier.metroGlassSurface(
    baseColor: Color,
    settings: LauncherSettings,
    hasActiveBackground: Boolean,
    highlighted: Boolean = false,
    borderWidth: Dp = 1.dp
): Modifier {
    val alpha = MetroGlassStyle.tileTintAlpha(settings, hasActiveBackground)
    return this
        .background(baseColor.copy(alpha = alpha), RectangleShape)
        .metroGlassBorder(
            intensity = settings.glassIntensity,
            width = borderWidth,
            highlighted = highlighted
        )
}

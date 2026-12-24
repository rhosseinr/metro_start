package com.example.data.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.example.domain.model.MonochromeIconStyle
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Upgraded Windows 10 Mobile monochrome glyph renderer.
 *
 * Improvements over naive luminance thresholding:
 * - Prefers native Android 13+ (API 33+) [AdaptiveIconDrawable.getMonochrome] when available
 * - Border-aware background color detection strips BOTH light/white AND solid colored card backgrounds
 *   cleanly (so dark glyphs on white tiles and white glyphs on colored tiles both render crisply)
 * - Smooth anti-aliased alpha ramps (no jagged 1-bit edges)
 * - Supports 3 distinct styles: [MonochromeIconStyle.CRISP_GLYPH], [MonochromeIconStyle.EDGE_OUTLINE],
 *   and [MonochromeIconStyle.DUOTONE]
 * - User-adjustable contrast (`0.5f..1.5f`) and automatic optical bounding-box normalization
 */
object MonochromeGlyphRenderer {

    fun render(
        drawable: Drawable,
        sizePx: Int,
        style: MonochromeIconStyle,
        contrast: Float = 1.0f,
        preferNativeMonochrome: Boolean = true
    ): Bitmap {
        val safeContrast = contrast.coerceIn(0.5f, 1.5f)

        // 1. Prefer Android 13+ AdaptiveIconDrawable monochrome layer when appropriate
        if (preferNativeMonochrome &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            drawable is AdaptiveIconDrawable
        ) {
            val mono = drawable.monochrome
            if (mono != null) {
                val base = renderNativeMonochrome(mono, sizePx)
                return when (style) {
                    MonochromeIconStyle.EDGE_OUTLINE -> {
                        val outlined = applyEdgeOutline(base, sizePx, safeContrast)
                        base.recycle()
                        normalizeOpticalBounds(outlined, sizePx)
                    }
                    else -> normalizeOpticalBounds(base, sizePx)
                }
            }
        }

        // 2. Render source drawable (use AdaptiveIcon foreground layer when available to skip forced background plates)
        val isAdaptive = drawable is AdaptiveIconDrawable && drawable.foreground != null
        val sourceDrawable = if (isAdaptive) {
            (drawable as AdaptiveIconDrawable).foreground ?: drawable
        } else {
            drawable
        }

        val temp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val tempCanvas = Canvas(temp)
        val pad = if (isAdaptive) -(sizePx * 0.16f).toInt() else (sizePx * 0.04f).toInt()
        val copy = sourceDrawable.constantState?.newDrawable()?.mutate() ?: sourceDrawable
        copy.setBounds(pad, pad, sizePx - pad, sizePx - pad)
        copy.draw(tempCanvas)

        val result = when (style) {
            MonochromeIconStyle.EDGE_OUTLINE -> applyEdgeOutline(temp, sizePx, safeContrast)
            MonochromeIconStyle.DUOTONE -> applyDuotoneShading(temp, sizePx, safeContrast)
            MonochromeIconStyle.CRISP_GLYPH -> applyCrispBorderAwareGlyph(temp, sizePx, safeContrast)
        }
        temp.recycle()

        return normalizeOpticalBounds(result, sizePx)
    }

    private fun renderNativeMonochrome(mono: Drawable, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val inset = (sizePx * 0.12f).toInt()
        val copy = mono.constantState?.newDrawable()?.mutate() ?: mono.mutate()
        copy.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        copy.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
        copy.draw(canvas)
        return out
    }

    private fun applyCrispBorderAwareGlyph(source: Bitmap, sizePx: Int, contrast: Float): Bitmap {
        val pixels = IntArray(sizePx * sizePx)
        source.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)

        val fillInfo = analyzeIconBackground(pixels, sizePx)
        val outPixels = IntArray(pixels.size)

        if (fillInfo.opaqueRatio < 0.62f) {
            // Transparent icon / glyph (most icon packs, AdaptiveIcon foregrounds, line icons)
            // Keep smooth alpha mask tinted pure white with contrast boost
            for (i in pixels.indices) {
                val p = pixels[i]
                val a = Color.alpha(p)
                if (a < 18) {
                    outPixels[i] = Color.TRANSPARENT
                } else {
                    val boosted = ((a / 255f) * contrast).coerceIn(0f, 1f)
                    val outA = (smoothStep(0.08f, 0.72f, boosted) * 255f).toInt().coerceIn(0, 255)
                    outPixels[i] = Color.argb(outA, 255, 255, 255)
                }
            }
        } else {
            // Solid/card-backed icon: strip border background color perceptually and preserve crisp foreground glyph
            val lowThreshold = (0.16f / contrast).coerceIn(0.06f, 0.28f)
            val highThreshold = (0.42f / contrast).coerceIn(0.18f, 0.64f)

            for (i in pixels.indices) {
                val p = pixels[i]
                val a = Color.alpha(p)
                if (a < 24) {
                    outPixels[i] = Color.TRANSPARENT
                    continue
                }
                val r = Color.red(p)
                val g = Color.green(p)
                val b = Color.blue(p)
                val dist = perceptualColorDistance(r, g, b, fillInfo.bgR, fillInfo.bgG, fillInfo.bgB)
                val lum = luminance(r, g, b)
                val lumDelta = abs(lum - fillInfo.bgLum)
                val score = max(dist, lumDelta * 0.92f)

                val fgAlpha = smoothStep(lowThreshold, highThreshold, score) * (a / 255f)
                val outA = (fgAlpha * 255f).toInt().coerceIn(0, 255)
                outPixels[i] = if (outA < 12) Color.TRANSPARENT else Color.argb(outA, 255, 255, 255)
            }

            // Safety fallback: if background detection stripped almost everything (e.g., busy photo icon),
            // fall back cleanly to duotone shading so the tile never looks blank!
            val visiblePixels = outPixels.count { Color.alpha(it) > 64 }
            if (visiblePixels < pixels.size * 0.025f) {
                return applyDuotoneShading(source, sizePx, contrast)
            }
        }

        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    private fun applyDuotoneShading(source: Bitmap, sizePx: Int, contrast: Float): Bitmap {
        val pixels = IntArray(sizePx * sizePx)
        source.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        val fillInfo = analyzeIconBackground(pixels, sizePx)
        val outPixels = IntArray(pixels.size)

        val isSolidCard = fillInfo.opaqueRatio >= 0.62f

        for (i in pixels.indices) {
            val p = pixels[i]
            val a = Color.alpha(p)
            if (a < 18) {
                outPixels[i] = Color.TRANSPARENT
                continue
            }
            val r = Color.red(p)
            val g = Color.green(p)
            val b = Color.blue(p)
            val lum = luminance(r, g, b)

            val tone = if (isSolidCard) {
                val dist = perceptualColorDistance(r, g, b, fillInfo.bgR, fillInfo.bgG, fillInfo.bgB)
                val rel = max(dist * 1.15f, abs(lum - fillInfo.bgLum))
                ((rel * contrast * 1.15f)).coerceIn(0f, 1f)
            } else {
                // Keep subtle tonal shading on transparent icons while staying clearly white
                (0.45f + lum * 0.55f * contrast).coerceIn(0.35f, 1f)
            }

            val outA = (tone * (a / 255f) * 255f).toInt().coerceIn(0, 255)
            outPixels[i] = if (outA < 10) Color.TRANSPARENT else Color.argb(outA, 255, 255, 255)
        }

        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    private fun applyEdgeOutline(source: Bitmap, sizePx: Int, contrast: Float): Bitmap {
        val pixels = IntArray(sizePx * sizePx)
        source.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)

        // Precompute intensity field combining luminance & alpha so both interior details and outer silhouettes draw crisply
        val field = FloatArray(pixels.size)
        val alphaField = FloatArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            val a = Color.alpha(p) / 255f
            alphaField[i] = a
            val lum = luminance(Color.red(p), Color.green(p), Color.blue(p))
            field[i] = (0.55f * lum + 0.45f) * a
        }

        val outPixels = IntArray(pixels.size)
        val edgeGain = 2.3f * contrast
        val minEdge = (0.14f / contrast).coerceIn(0.06f, 0.24f)

        for (y in 1 until sizePx - 1) {
            val rowOff = y * sizePx
            for (x in 1 until sizePx - 1) {
                val tl = field[rowOff - sizePx + x - 1]
                val tc = field[rowOff - sizePx + x]
                val tr = field[rowOff - sizePx + x + 1]
                val ml = field[rowOff + x - 1]
                val mr = field[rowOff + x + 1]
                val bl = field[rowOff + sizePx + x - 1]
                val bc = field[rowOff + sizePx + x]
                val br = field[rowOff + sizePx + x + 1]

                val gx = -tl - 2f * ml - bl + tr + 2f * mr + br
                val gy = -tl - 2f * tc - tr + bl + 2f * bc + br
                val mag = sqrt(gx * gx + gy * gy) * 0.5f

                // Also reinforce sharp alpha outer boundary
                val aC = alphaField[rowOff + x]
                val aGrad = max(
                    abs(alphaField[rowOff + x - 1] - alphaField[rowOff + x + 1]),
                    abs(alphaField[rowOff - sizePx + x] - alphaField[rowOff + sizePx + x])
                )
                val combined = max(mag, aGrad * 0.9f)
                val outAlpha = if (combined < minEdge && aC < 0.05f) {
                    0
                } else {
                    (smoothStep(minEdge, minEdge + 0.30f, combined * edgeGain * 0.48f) * 255f)
                        .toInt()
                        .coerceIn(0, 255)
                }
                outPixels[rowOff + x] = if (outAlpha < 14) Color.TRANSPARENT else Color.argb(outAlpha, 255, 255, 255)
            }
        }

        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    /**
     * Trims excessive transparent padding and recenters the visible glyph optically inside [sizePx]
     * so icons from different apps and icon packs share a cohesive Start screen scale.
     */
    private fun normalizeOpticalBounds(bitmap: Bitmap, sizePx: Int): Bitmap {
        val pixels = IntArray(sizePx * sizePx)
        bitmap.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)

        var minX = sizePx
        var minY = sizePx
        var maxX = -1
        var maxY = -1
        for (y in 0 until sizePx) {
            val rowOff = y * sizePx
            for (x in 0 until sizePx) {
                if (Color.alpha(pixels[rowOff + x]) > 28) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX <= minX || maxY <= minY) return bitmap
        val contentW = maxX - minX + 1
        val contentH = maxY - minY + 1
        val maxContentDim = max(contentW, contentH)

        // Already balanced (64%..92% of box) — avoid unnecessary resampling
        if (maxContentDim in (sizePx * 64 / 100)..(sizePx * 92 / 100)) {
            return bitmap
        }

        val targetSpan = (sizePx * 0.84f).toInt().coerceAtLeast(1)
        val scale = targetSpan.toFloat() / maxContentDim.toFloat()
        val drawW = (contentW * scale).toInt().coerceAtLeast(1)
        val drawH = (contentH * scale).toInt().coerceAtLeast(1)
        val left = (sizePx - drawW) / 2
        val top = (sizePx - drawH) / 2

        val normalized = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(normalized)
        val srcRect = Rect(minX, minY, maxX + 1, maxY + 1)
        val dstRect = Rect(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(bitmap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        bitmap.recycle()
        return normalized
    }

    private fun analyzeIconBackground(pixels: IntArray, sizePx: Int): BackgroundStats {
        var opaqueCount = 0
        for (p in pixels) {
            if (Color.alpha(p) > 210) opaqueCount++
        }
        val opaqueRatio = opaqueCount.toFloat() / pixels.size.toFloat()

        // Sample inner rim pixels (around 12% inset to avoid rounded-corner transparent cutouts)
        val inset = (sizePx * 0.14f).toInt().coerceIn(1, sizePx / 4)
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var samples = 0
        val step = max(1, sizePx / 16)

        fun samplePixel(x: Int, y: Int) {
            val p = pixels[y * sizePx + x]
            if (Color.alpha(p) > 180) {
                sumR += Color.red(p)
                sumG += Color.green(p)
                sumB += Color.blue(p)
                samples++
            }
        }

        var x = inset
        while (x < sizePx - inset) {
            samplePixel(x, inset)
            samplePixel(x, sizePx - 1 - inset)
            x += step
        }
        var y = inset
        while (y < sizePx - inset) {
            samplePixel(inset, y)
            samplePixel(sizePx - 1 - inset, y)
            y += step
        }

        val bgR = if (samples > 0) (sumR / samples).toInt() else 255
        val bgG = if (samples > 0) (sumG / samples).toInt() else 255
        val bgB = if (samples > 0) (sumB / samples).toInt() else 255
        return BackgroundStats(
            opaqueRatio = opaqueRatio,
            bgR = bgR,
            bgG = bgG,
            bgB = bgB,
            bgLum = luminance(bgR, bgG, bgB)
        )
    }

    internal fun luminance(r: Int, g: Int, b: Int): Float =
        (0.299f * r + 0.587f * g + 0.114f * b) / 255f

    internal fun perceptualColorDistance(r1: Int, g1: Int, b1: Int, r2: Int, g2: Int, b2: Int): Float {
        val dr = (r1 - r2) / 255f
        val dg = (g1 - g2) / 255f
        val db = (b1 - b2) / 255f
        return sqrt((0.299f * dr * dr + 0.587f * dg * dg + 0.114f * db * db) * 2.2f).coerceIn(0f, 1f)
    }

    internal fun smoothStep(edge0: Float, edge1: Float, value: Float): Float {
        if (edge1 <= edge0) return if (value >= edge1) 1f else 0f
        val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private data class BackgroundStats(
        val opaqueRatio: Float,
        val bgR: Int,
        val bgG: Int,
        val bgB: Int,
        val bgLum: Float
    )
}

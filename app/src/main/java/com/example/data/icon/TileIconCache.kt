package com.example.data.icon

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Memory-bounded LruCache + disk thumbnail cache for pre-rendered launcher icons.
 *
 * Supports two rendering modes:
 * 1. Windows 10 Mobile Monochrome White Glyph:
 *    - Uses Android 13+ (API 33+) [AdaptiveIconDrawable.getMonochrome] when available.
 *    - Falls back to foreground-layer alpha silhouette extraction tinted pure white.
 * 2. Standard full-color icon rendered at exact tile thumbnail dimensions (96px) to minimize RSS.
 */
@Singleton
class TileIconCache @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val cacheDir = File(context.cacheDir, "metro_icon_thumbs_v1").apply { mkdirs() }

    // Bound memory cache to 12 MB max to stay well under 120 MB RSS target
    private val memoryCache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    fun getCachedSync(packageName: String, className: String, monochrome: Boolean): Bitmap? {
        val key = cacheKey(packageName, className, monochrome)
        return memoryCache.get(key)
    }

    suspend fun getOrLoadIcon(
        packageName: String,
        className: String,
        monochrome: Boolean,
        targetSizePx: Int = 96
    ): Bitmap? {
        val key = cacheKey(packageName, className, monochrome)
        memoryCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            // Check disk thumbnail cache first
            val diskFile = File(cacheDir, "${key.hashCode()}_${if (monochrome) "m" else "c"}.png")
            if (diskFile.exists()) {
                val decoded = BitmapFactory.decodeFile(diskFile.absolutePath)
                if (decoded != null) {
                    memoryCache.put(key, decoded)
                    return@withContext decoded
                }
            }

            // Load from PackageManager & pre-render at thumbnail size
            val drawable = loadActivityDrawable(packageName, className) ?: return@withContext null
            val rendered = if (monochrome) {
                renderMonochromeWhiteGlyph(drawable, targetSizePx)
            } else {
                renderColorThumbnail(drawable, targetSizePx)
            }

            memoryCache.put(key, rendered)
            runCatching {
                FileOutputStream(diskFile).use { out ->
                    rendered.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
            }
            rendered
        }
    }

    fun evictPackage(packageName: String) {
        memoryCache.evictAll()
        runCatching {
            cacheDir.listFiles()?.forEach { file ->
                if (file.name.contains(packageName.hashCode().toString())) {
                    file.delete()
                }
            }
        }
    }

    fun clearAll() {
        memoryCache.evictAll()
        runCatching { cacheDir.listFiles()?.forEach { it.delete() } }
    }

    private fun loadActivityDrawable(packageName: String, className: String): Drawable? {
        val pm = context.packageManager
        return runCatching {
            if (className.isNotBlank()) {
                pm.getActivityIcon(ComponentName(packageName, className))
            } else {
                pm.getApplicationIcon(packageName)
            }
        }.getOrElse {
            runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
        }
    }

    private fun renderColorThumbnail(drawable: Drawable, sizePx: Int): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bmp
    }

    private fun renderMonochromeWhiteGlyph(drawable: Drawable, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // 1. Prefer Android 13+ AdaptiveIconDrawable monochrome layer
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawable is AdaptiveIconDrawable) {
            val mono = drawable.monochrome
            if (mono != null) {
                val inset = (sizePx * 0.10f).toInt()
                val copy = mono.constantState?.newDrawable()?.mutate() ?: mono.mutate()
                copy.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
                copy.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
                copy.draw(canvas)
                return out
            }
        }

        // 2. Fallback: extract AdaptiveIcon foreground (or full icon) alpha silhouette as crisp white glyph
        val sourceDrawable = if (drawable is AdaptiveIconDrawable && drawable.foreground != null) {
            drawable.foreground
        } else {
            drawable
        }

        val temp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val tempCanvas = Canvas(temp)
        val pad = if (drawable is AdaptiveIconDrawable) -(sizePx * 0.14f).toInt() else (sizePx * 0.08f).toInt()
        sourceDrawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
        sourceDrawable.draw(tempCanvas)

        // Convert high-alpha pixels or luminance-contrasted pixels into a crisp white Windows silhouette
        val pixels = IntArray(sizePx * sizePx)
        temp.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)

        var opaqueCount = 0
        for (p in pixels) {
            if (Color.alpha(p) > 220) opaqueCount++
        }
        val fillRatio = opaqueCount.toFloat() / pixels.size.toFloat()

        for (i in pixels.indices) {
            val p = pixels[i]
            val a = Color.alpha(p)
            if (a < 32) {
                pixels[i] = Color.TRANSPARENT
            } else if (fillRatio > 0.72f) {
                // Solid square legacy icon: preserve bright foreground detail via luminance threshold
                val lum = (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p))
                val outAlpha = if (lum > 145f) 255 else 90
                pixels[i] = Color.argb(outAlpha, 255, 255, 255)
            } else {
                // Clean alpha-masked silhouette tinted pure white
                pixels[i] = Color.argb(a, 255, 255, 255)
            }
        }

        out.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        temp.recycle()
        return out
    }

    private fun cacheKey(packageName: String, className: String, monochrome: Boolean): String =
        "$packageName|$className|${if (monochrome) "mono" else "color"}"
}

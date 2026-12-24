package com.example.data.icon

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.runtime.Immutable
import com.example.domain.model.IconPackInfo
import com.example.domain.model.LauncherSettings
import com.example.domain.model.MonochromeIconStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Immutable rendering configuration for app icons across Start tiles, folders, and All apps.
 */
@Immutable
data class IconRenderConfig(
    val monochrome: Boolean = true,
    val iconPackPackage: String? = null,
    val monochromeStyle: MonochromeIconStyle = MonochromeIconStyle.CRISP_GLYPH,
    val monochromeContrast: Float = 1.0f,
    val monochromeApplyToIconPack: Boolean = true
) {
    companion object {
        fun fromSettings(settings: LauncherSettings): IconRenderConfig = IconRenderConfig(
            monochrome = settings.monochromeIcons,
            iconPackPackage = settings.iconPackPackage,
            monochromeStyle = settings.monochromeIconStyle,
            monochromeContrast = settings.monochromeContrast,
            monochromeApplyToIconPack = settings.monochromeApplyToIconPack
        )
    }
}

/**
 * Memory-bounded LruCache + disk thumbnail cache for pre-rendered launcher icons.
 *
 * Supports:
 * - Third-party installed Android icon packs via [IconPackRepository] (`appfilter.xml`, dynamic
 *   calendar icons, and unthemed iconback/iconmask/iconupon compositing)
 * - Upgraded monochrome white glyph rendering via [MonochromeGlyphRenderer] (border-aware
 *   background removal, Crisp Glyph / Outline / Shaded modes, adjustable contrast, API 33+ native
 *   adaptive monochrome support, and optical bounds normalization)
 * - Full-color rendering at crisp 144px tile thumbnail dimensions
 */
@Singleton
class TileIconCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val iconPackRepository: IconPackRepository
) {
    private val cacheDir = File(context.cacheDir, "metro_icon_thumbs_v3").apply { mkdirs() }

    // Bound memory cache to 16 MB max while storing crisp 144px icons
    private val memoryCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    suspend fun discoverIconPacks(): List<IconPackInfo> = iconPackRepository.discoverIconPacks()

    suspend fun getPackIconBitmap(packPackage: String, sizePx: Int = 96): Bitmap? {
        val key = "pack_badge|$packPackage|$sizePx"
        memoryCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val drawable = iconPackRepository.loadPackAppIcon(packPackage) ?: return@withContext null
            val bmp = renderColorThumbnail(drawable, sizePx)
            memoryCache.put(key, bmp)
            bmp
        }
    }

    fun isPackInstalled(packPackage: String): Boolean = iconPackRepository.isPackInstalled(packPackage)

    fun getCachedSync(packageName: String, className: String, monochrome: Boolean): Bitmap? =
        getCachedSync(packageName, className, IconRenderConfig(monochrome = monochrome))

    fun getCachedSync(packageName: String, className: String, config: IconRenderConfig): Bitmap? {
        val key = cacheKey(packageName, className, config)
        return memoryCache.get(key)
    }

    suspend fun getOrLoadIcon(
        packageName: String,
        className: String,
        monochrome: Boolean,
        targetSizePx: Int = 144
    ): Bitmap? = getOrLoadIcon(
        packageName = packageName,
        className = className,
        config = IconRenderConfig(monochrome = monochrome),
        targetSizePx = targetSizePx
    )

    suspend fun getOrLoadIcon(
        packageName: String,
        className: String,
        config: IconRenderConfig,
        targetSizePx: Int = 144
    ): Bitmap? {
        val key = cacheKey(packageName, className, config)
        memoryCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val diskFile = File(cacheDir, "${key.hashCode().toUInt().toString(16)}_$targetSizePx.png")
            if (diskFile.exists()) {
                val decoded = BitmapFactory.decodeFile(diskFile.absolutePath)
                if (decoded != null) {
                    memoryCache.put(key, decoded)
                    return@withContext decoded
                }
            }

            val systemDrawable = loadActivityDrawable(packageName, className)
            val packPkg = config.iconPackPackage?.takeIf { it.isNotBlank() }
            val packDrawable = if (packPkg != null) {
                iconPackRepository.loadIconDrawable(
                    packPackage = packPkg,
                    packageName = packageName,
                    className = className,
                    fallbackDrawable = systemDrawable,
                    targetSizePx = targetSizePx
                )
            } else {
                null
            }

            val usedPackDrawable = packDrawable != null
            val sourceDrawable = packDrawable ?: systemDrawable ?: return@withContext null

            val shouldRenderMonochrome = config.monochrome &&
                (!usedPackDrawable || config.monochromeApplyToIconPack)

            val rendered = if (shouldRenderMonochrome) {
                MonochromeGlyphRenderer.render(
                    drawable = sourceDrawable,
                    sizePx = targetSizePx,
                    style = config.monochromeStyle,
                    contrast = config.monochromeContrast,
                    preferNativeMonochrome = !usedPackDrawable
                )
            } else {
                renderColorThumbnail(sourceDrawable, targetSizePx)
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
        iconPackRepository.clearCache()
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
        iconPackRepository.clearCache()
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

    private fun cacheKey(packageName: String, className: String, config: IconRenderConfig): String {
        val contrastBucket = (config.monochromeContrast.coerceIn(0.5f, 1.5f) * 20f).toInt()
        return "$packageName|$className|${config.iconPackPackage ?: "sys"}|${config.monochrome}|" +
            "${config.monochromeStyle.name}|$contrastBucket|${config.monochromeApplyToIconPack}"
    }
}

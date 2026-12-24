package com.example.data.icon

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.example.domain.model.IconPackInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Discovers installed Android icon packs (Nova, ADW, Apex, Go, Lawnchair, etc.)
 * and resolves app icons from `appfilter.xml` (including dynamic calendars and
 * iconback/iconmask/iconupon fallbacks for unthemed apps).
 */
@Singleton
class IconPackRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val packCache = ConcurrentHashMap<String, ParsedIconPack>()

    companion object {
        private val ICON_PACK_INTENT_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "org.adw.launcher.icons.ACTION_PICK_ICON",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.fede.launcher.THEME_ICONPACK",
            "ginlemon.iconpack.THEMES",
            "com.dlto.atom.launcher.THEME",
            "net.oneplus.launcher.icons.ACTION_PICK_ICON",
            "com.phonemetra.turbo.launcher.icons.ACTION_PICK_ICON"
        )
    }

    /**
     * Queries installed compatible icon packs on the device, sorted alphabetically.
     */
    suspend fun discoverIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val found = LinkedHashMap<String, IconPackInfo>()

        for (action in ICON_PACK_INTENT_ACTIONS) {
            val intent = Intent(action)
            val resolves = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        intent,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                }
            }.getOrDefault(emptyList())

            for (ri in resolves) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || found.containsKey(pkg)) continue
                val label = runCatching {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(appInfo).toString()
                }.getOrElse {
                    ri.loadLabel(pm).toString()
                }.ifBlank { pkg }
                found[pkg] = IconPackInfo(packageName = pkg, label = label)
            }
        }

        found.values.sortedBy { it.label.lowercase() }
    }

    /**
     * Loads the pack's custom icon drawable for `(packageName, className)`, or composites
     * `fallbackDrawable` with the pack's `iconback`/`iconmask`/`iconupon` if unthemed.
     * Returns `null` if the pack does not exist or provides no icon or mask for this app.
     */
    fun loadIconDrawable(
        packPackage: String,
        packageName: String,
        className: String,
        fallbackDrawable: Drawable?,
        targetSizePx: Int
    ): Drawable? {
        val pack = getOrLoadPack(packPackage) ?: return null
        val normalizedPkg = packageName.lowercase()
        val fullCls = when {
            className.isBlank() -> ""
            className.startsWith(".") -> "$packageName$className"
            else -> className
        }

        // 1. Dynamic calendar prefix match (e.g., calendar_23)
        val calKeyExact = "ComponentInfo{$packageName/$fullCls}".lowercase()
        val calPrefix = pack.calendarPrefixes[calKeyExact]
            ?: pack.packageCalendarPrefixes[normalizedPkg]
        if (calPrefix != null) {
            val day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
            loadDrawableByName(pack.resources, packPackage, "$calPrefix$day")?.let { return it }
        }

        // 2. Exact ComponentInfo{pkg/cls} match
        val exactMatch = pack.componentDrawables[calKeyExact]
            ?: if (className.isNotBlank()) {
                pack.componentDrawables["ComponentInfo{$packageName/$className}".lowercase()]
            } else {
                null
            }
        if (exactMatch != null) {
            loadDrawableByName(pack.resources, packPackage, exactMatch)?.let { return it }
        }

        // 3. Package-level fallback match
        pack.packageDrawables[normalizedPkg]?.let { drawableName ->
            loadDrawableByName(pack.resources, packPackage, drawableName)?.let { return it }
        }

        // 4. Composite unthemed system icon using iconback / iconmask / iconupon + scale
        if (fallbackDrawable != null && (pack.iconBacks.isNotEmpty() || pack.iconMaskName != null || pack.iconUponName != null)) {
            val composited = compositeWithPackTemplate(pack, packPackage, packageName, fallbackDrawable, targetSizePx)
            if (composited != null) return BitmapDrawable(context.resources, composited)
        }

        return null
    }

    /**
     * Loads the icon pack's own launcher icon (used inside Settings picker).
     */
    fun loadPackAppIcon(packPackage: String): Drawable? = runCatching {
        context.packageManager.getApplicationIcon(packPackage)
    }.getOrNull()

    fun isPackInstalled(packPackage: String): Boolean = runCatching {
        context.packageManager.getApplicationInfo(packPackage, 0)
        true
    }.getOrDefault(false)

    fun clearCache() {
        packCache.clear()
    }

    private fun getOrLoadPack(packPackage: String): ParsedIconPack? {
        packCache[packPackage]?.let { return it }
        val loaded = runCatching { parseIconPack(packPackage) }.getOrNull() ?: return null
        packCache[packPackage] = loaded
        return loaded
    }

    @SuppressLint("DiscouragedApi")
    private fun parseIconPack(packPackage: String): ParsedIconPack? {
        val resources = context.packageManager.getResourcesForApplication(packPackage)
        val components = HashMap<String, String>(512)
        val packages = HashMap<String, String>(256)
        val calendars = HashMap<String, String>(16)
        val packageCalendars = HashMap<String, String>(16)
        val iconBacks = ArrayList<String>(4)
        var iconMaskName: String? = null
        var iconUponName: String? = null
        var scaleFactor = 1.0f

        fun readParser(parser: XmlPullParser) {
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    when (parser.name?.lowercase()) {
                        "item" -> {
                            val component = parser.getAttributeValue(null, "component")?.trim()
                            val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                            if (!component.isNullOrEmpty() && !drawable.isNullOrEmpty()) {
                                val lower = component.lowercase()
                                components[lower] = drawable
                                extractPackageFromComponent(lower)?.let { pkg ->
                                    packages.putIfAbsent(pkg, drawable)
                                }
                            }
                        }
                        "calendar" -> {
                            val component = parser.getAttributeValue(null, "component")?.trim()
                            val prefix = parser.getAttributeValue(null, "prefix")?.trim()
                            if (!component.isNullOrEmpty() && !prefix.isNullOrEmpty()) {
                                val lower = component.lowercase()
                                calendars[lower] = prefix
                                extractPackageFromComponent(lower)?.let { pkg ->
                                    packageCalendars.putIfAbsent(pkg, prefix)
                                }
                            }
                        }
                        "iconback" -> {
                            for (i in 0 until parser.attributeCount) {
                                val value = parser.getAttributeValue(i)?.trim()
                                if (!value.isNullOrEmpty()) iconBacks.add(value)
                            }
                        }
                        "iconmask" -> {
                            iconMaskName = parser.getAttributeValue(null, "img1")?.trim()
                                ?: if (parser.attributeCount > 0) parser.getAttributeValue(0)?.trim() else null
                        }
                        "iconupon" -> {
                            iconUponName = parser.getAttributeValue(null, "img1")?.trim()
                                ?: if (parser.attributeCount > 0) parser.getAttributeValue(0)?.trim() else null
                        }
                        "scale" -> {
                            val raw = parser.getAttributeValue(null, "factor")?.toFloatOrNull()
                            if (raw != null && raw in 0.3f..1.5f) {
                                scaleFactor = raw
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        }

        // Try res/xml/appfilter.xml first, then assets/appfilter.xml
        val xmlResId = resources.getIdentifier("appfilter", "xml", packPackage)
        if (xmlResId != 0) {
            runCatching {
                resources.getXml(xmlResId).use { parser -> readParser(parser) }
            }
        }

        if (components.isEmpty() && calendars.isEmpty()) {
            runCatching {
                resources.assets.open("appfilter.xml").use { input ->
                    val factory = XmlPullParserFactory.newInstance()
                    factory.isNamespaceAware = false
                    val parser = factory.newPullParser()
                    parser.setInput(input, "UTF-8")
                    readParser(parser)
                }
            }
        }

        return ParsedIconPack(
            resources = resources,
            componentDrawables = components,
            packageDrawables = packages,
            calendarPrefixes = calendars,
            packageCalendarPrefixes = packageCalendars,
            iconBacks = iconBacks,
            iconMaskName = iconMaskName,
            iconUponName = iconUponName,
            scaleFactor = scaleFactor
        )
    }

    @SuppressLint("DiscouragedApi")
    private fun loadDrawableByName(
        resources: Resources,
        packPackage: String,
        drawableName: String
    ): Drawable? {
        if (drawableName.isBlank()) return null
        val resId = resources.getIdentifier(drawableName, "drawable", packPackage)
        if (resId == 0) return null
        return runCatching {
            resources.getDrawableForDensity(resId, resources.displayMetrics.densityDpi, null)
                ?: resources.getDrawable(resId, null)
        }.getOrNull()
    }

    private fun compositeWithPackTemplate(
        pack: ParsedIconPack,
        packPackage: String,
        appPackage: String,
        fallbackDrawable: Drawable,
        sizePx: Int
    ): Bitmap? = runCatching {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(out)

        // Draw deterministic iconback matching this app package
        if (pack.iconBacks.isNotEmpty()) {
            val backIdx = (appPackage.hashCode() and Int.MAX_VALUE) % pack.iconBacks.size
            loadDrawableByName(pack.resources, packPackage, pack.iconBacks[backIdx])?.let { back ->
                back.setBounds(0, 0, sizePx, sizePx)
                back.draw(outCanvas)
            }
        }

        // Render scaled foreground app icon onto a temp layer
        val fgBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val fgCanvas = Canvas(fgBitmap)
        val inset = ((1f - pack.scaleFactor) * sizePx / 2f).toInt().coerceIn(0, sizePx / 3)
        fallbackDrawable.setBounds(inset, inset, sizePx - inset, sizePx - inset)
        fallbackDrawable.draw(fgCanvas)

        // Apply iconmask if present (DST_OUT removes areas outside opaque mask)
        val maskName = pack.iconMaskName
        if (!maskName.isNullOrBlank()) {
            loadDrawableByName(pack.resources, packPackage, maskName)?.let { maskDrawable ->
                val maskBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val maskCanvas = Canvas(maskBitmap)
                maskDrawable.setBounds(0, 0, sizePx, sizePx)
                maskDrawable.draw(maskCanvas)
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                }
                fgCanvas.drawBitmap(maskBitmap, 0f, 0f, maskPaint)
                maskBitmap.recycle()
            }
        }

        outCanvas.drawBitmap(fgBitmap, 0f, 0f, null)
        fgBitmap.recycle()

        // Overlay iconupon if present
        pack.iconUponName?.let { uponName ->
            loadDrawableByName(pack.resources, packPackage, uponName)?.let { upon ->
                upon.setBounds(0, 0, sizePx, sizePx)
                upon.draw(outCanvas)
            }
        }

        out
    }.getOrNull()

    private fun extractPackageFromComponent(lowerComponent: String): String? {
        val start = lowerComponent.indexOf('{')
        val slash = lowerComponent.indexOf('/')
        if (start == -1 || slash <= start + 1) return null
        return lowerComponent.substring(start + 1, slash).takeIf { it.isNotBlank() }
    }

    private data class ParsedIconPack(
        val resources: Resources,
        val componentDrawables: Map<String, String>,
        val packageDrawables: Map<String, String>,
        val calendarPrefixes: Map<String, String>,
        val packageCalendarPrefixes: Map<String, String>,
        val iconBacks: List<String>,
        val iconMaskName: String?,
        val iconUponName: String?,
        val scaleFactor: Float
    )
}

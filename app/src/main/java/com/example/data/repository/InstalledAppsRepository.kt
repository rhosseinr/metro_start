package com.example.data.repository

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import com.example.data.icon.TileIconCache
import com.example.domain.model.AppEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scans installed launchable apps once via [LauncherApps] and maintains an incremental in-memory
 * cache updated exclusively via [LauncherApps.Callback] (zero polling).
 */
@Singleton
class InstalledAppsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val iconCache: TileIconCache
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val _isInitialScanComplete = MutableStateFlow(false)
    val isInitialScanComplete: StateFlow<Boolean> = _isInitialScanComplete.asStateFlow()

    private val recentlyAddedWindowMs = 7L * 24L * 60L * 60L * 1000L // 7 days

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            iconCache.evictPackage(packageName)
            _apps.value = _apps.value.filterNot { it.packageName == packageName }
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            scope.launch { refreshPackage(packageName, user) }
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            iconCache.evictPackage(packageName)
            scope.launch { refreshPackage(packageName, user) }
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            scope.launch { fullScan() }
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            val removed = packageNames.toSet()
            _apps.value = _apps.value.filterNot { it.packageName in removed }
        }
    }

    init {
        runCatching { launcherApps.registerCallback(callback) }
        scope.launch { fullScan() }
    }

    suspend fun fullScan() {
        val now = System.currentTimeMillis()
        val pm = context.packageManager
        val selfPkg = context.packageName
        val activities = runCatching {
            launcherApps.getActivityList(null, Process.myUserHandle())
        }.getOrDefault(emptyList())

        val entries = activities
            .filter { it.applicationInfo.packageName != selfPkg }
            .map { info ->
                val pkg = info.applicationInfo.packageName
                val installTime = runCatching {
                    pm.getPackageInfo(pkg, 0).firstInstallTime
                }.getOrDefault(0L)
                AppEntry(
                    packageName = pkg,
                    className = info.componentName.className,
                    label = info.label.toString().ifBlank { pkg },
                    installTimeMillis = installTime,
                    isRecentlyAdded = installTime > 0L && (now - installTime) < recentlyAddedWindowMs
                )
            }
            .distinctBy { it.componentKey }
            .sortedBy { it.label.lowercase() }

        _apps.value = entries
        _isInitialScanComplete.value = true
    }

    private fun refreshPackage(packageName: String, user: UserHandle) {
        if (packageName == context.packageName) return
        val now = System.currentTimeMillis()
        val pm = context.packageManager
        val activities = runCatching {
            launcherApps.getActivityList(packageName, user)
        }.getOrDefault(emptyList())

        val updatedEntries = activities.map { info ->
            val installTime = runCatching {
                pm.getPackageInfo(packageName, 0).firstInstallTime
            }.getOrDefault(now)
            AppEntry(
                packageName = packageName,
                className = info.componentName.className,
                label = info.label.toString().ifBlank { packageName },
                installTimeMillis = installTime,
                isRecentlyAdded = (now - installTime) < recentlyAddedWindowMs
            )
        }

        _apps.value = (_apps.value.filterNot { it.packageName == packageName } + updatedEntries)
            .sortedBy { it.label.lowercase() }
    }

    fun launchApp(packageName: String, className: String): Boolean {
        return runCatching {
            if (className.isNotBlank()) {
                launcherApps.startMainActivity(
                    ComponentName(packageName, className),
                    Process.myUserHandle(),
                    null,
                    null
                )
                true
            } else {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    true
                } else {
                    false
                }
            }
        }.getOrElse {
            val fallback = context.packageManager.getLaunchIntentForPackage(packageName)
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(fallback); true }.getOrDefault(false)
            } else {
                false
            }
        }
    }

    fun openWebsite(url: String) {
        runCatching {
            val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openAppInfo(packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun requestUninstall(packageName: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Resolves an installed app matching a semantic Windows Start category (Phone, Messages, Browser, etc.)
     * using intent resolution and keyword heuristics so the default layout works on any Android device.
     */
    fun resolveCategoryApp(category: DefaultAppCategory, installed: List<AppEntry>): AppEntry? {
        if (category == DefaultAppCategory.GALLERY) {
            installed.firstOrNull { it.packageName == PhotoTileRepository.GOOGLE_PHOTOS_PACKAGE }
                ?.let { return it }
        }
        val pm = context.packageManager
        for (intent in category.resolveIntents()) {
            val intentPkg = runCatching {
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            }.getOrNull()
            if (intentPkg != null && intentPkg != "android" && intentPkg != context.packageName) {
                installed.firstOrNull { it.packageName == intentPkg }?.let { return it }
            }
        }
        for (hint in category.packageHints) {
            installed.firstOrNull {
                it.packageName.contains(hint, ignoreCase = true) ||
                    it.label.contains(hint, ignoreCase = true)
            }?.let { return it }
        }
        return null
    }

    /**
     * Launches Google Photos directly when installed; otherwise falls back to the default gallery app.
     */
    fun launchGooglePhotosOrGallery(): Boolean {
        val photosApp = _apps.value.firstOrNull { it.packageName == PhotoTileRepository.GOOGLE_PHOTOS_PACKAGE }
        if (photosApp != null && launchApp(photosApp.packageName, photosApp.className)) {
            return true
        }
        val explicitIntent = runCatching {
            context.packageManager.getLaunchIntentForPackage(PhotoTileRepository.GOOGLE_PHOTOS_PACKAGE)
        }.getOrNull()
        if (explicitIntent != null) {
            explicitIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(explicitIntent); true }.getOrDefault(false)) {
                return true
            }
        }
        return launchCategoryFallback(DefaultAppCategory.GALLERY)
    }

    /**
     * Attempts to launch a semantic app category using its installed package match first,
     * then falling back to standard Android implicit intents.
     */
    fun launchCategoryFallback(category: DefaultAppCategory): Boolean {
        val resolved = resolveCategoryApp(category, _apps.value)
        if (resolved != null && launchApp(resolved.packageName, resolved.className)) {
            return true
        }
        for (intent in category.resolveIntents()) {
            val launched = runCatching {
                val safeIntent = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(safeIntent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }
        return false
    }

    fun openSystemSettings(): Boolean = runCatching {
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}

enum class DefaultAppCategory(
    val displayLabel: String,
    val packageHints: List<String>
) {
    PHONE("Phone", listOf("dialer", "telecom", "phone", "call", "تلفن")),
    MESSAGES("Messaging", listOf("messaging", "mms", "sms", "messages", "پیام")),
    CONTACTS("People", listOf("contacts", "people", "مخاطب")),
    CAMERA("Camera", listOf("camera", "دوربین")),
    GALLERY("Photos", listOf("com.google.android.apps.photos", "google photos", "photos", "gallery", "media", "گوگل فوتو", "فوتو", "گالری", "تصاویر")),
    BROWSER("Edge", listOf("chrome", "browser", "firefox", "edge", "safari", "مرورگر")),
    EMAIL("Mail", listOf("gm", "gmail", "mail", "outlook", "email", "ایمیل")),
    CALENDAR("Calendar", listOf("calendar", "تقویم")),
    CLOCK("Alarms & Clock", listOf("deskclock", "clock", "alarm", "ساعت")),
    SETTINGS("Settings", listOf("settings", "تنظیمات")),
    PLAY_STORE("Store", listOf("vending", "play", "store", "فروشگاه")),
    MAPS("Maps", listOf("maps", "navigation", "neshan", "balad", "نقشه")),
    MUSIC("Groove Music", listOf("music", "spotify", "youtube.music", "audio", "موزیک"));

    fun resolveIntent(): Intent? = resolveIntents().firstOrNull()

    fun resolveIntents(): List<Intent> = when (this) {
        PHONE -> listOf(
            Intent(Intent.ACTION_DIAL)
        )
        MESSAGES -> listOf(
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)
        )
        CONTACTS -> listOf(
            Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS)
        )
        CAMERA -> listOf(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        )
        GALLERY -> listOf(
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY),
            Intent(Intent.ACTION_VIEW).apply { type = "image/*" }
        )
        BROWSER -> listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
        )
        EMAIL -> listOf(
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        )
        CALENDAR -> listOf(
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR),
            Intent(
                Intent.ACTION_VIEW,
                CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
            )
        )
        CLOCK -> listOf(
            Intent(AlarmClock.ACTION_SHOW_ALARMS)
        )
        SETTINGS -> listOf(
            Intent(Settings.ACTION_SETTINGS)
        )
        PLAY_STORE -> listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store"))
        )
        MAPS -> listOf(
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS),
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))
        )
        MUSIC -> listOf(
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
        )
    }

    companion object {
        fun fromDefaultTileId(tileId: String): DefaultAppCategory? {
            if (!tileId.startsWith("default_")) return null
            val key = tileId.removePrefix("default_").uppercase()
            return entries.firstOrNull { it.name == key }
        }

        fun fromPackageOrType(tileId: String, packageName: String): DefaultAppCategory? {
            fromDefaultTileId(tileId)?.let { return it }
            if (packageName.startsWith("builtin.")) {
                val key = packageName.removePrefix("builtin.").uppercase()
                return entries.firstOrNull { it.name == key }
            }
            return null
        }
    }
}

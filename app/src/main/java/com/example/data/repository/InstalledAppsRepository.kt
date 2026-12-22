package com.example.data.repository

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.os.UserHandle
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
        val pm = context.packageManager
        val intentPkg = category.resolveIntent()?.let { intent ->
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }
        if (intentPkg != null && intentPkg != "android" && intentPkg != context.packageName) {
            installed.firstOrNull { it.packageName == intentPkg }?.let { return it }
        }
        for (hint in category.packageHints) {
            installed.firstOrNull {
                it.packageName.contains(hint, ignoreCase = true) ||
                    it.label.contains(hint, ignoreCase = true)
            }?.let { return it }
        }
        return null
    }
}

enum class DefaultAppCategory(
    val displayLabel: String,
    val packageHints: List<String>
) {
    PHONE("Phone", listOf("dialer", "telecom", "phone", "call")),
    MESSAGES("Messaging", listOf("messaging", "mms", "sms", "messages")),
    CONTACTS("People", listOf("contacts", "people")),
    CAMERA("Camera", listOf("camera")),
    GALLERY("Photos", listOf("photos", "gallery", "media")),
    BROWSER("Edge", listOf("chrome", "browser", "firefox", "edge", "webview")),
    EMAIL("Mail", listOf("gm", "mail", "outlook", "email")),
    CALENDAR("Calendar", listOf("calendar")),
    CLOCK("Alarms & Clock", listOf("deskclock", "clock", "alarm")),
    SETTINGS("Settings", listOf("settings")),
    PLAY_STORE("Store", listOf("vending", "play", "store")),
    MAPS("Maps", listOf("maps", "navigation")),
    MUSIC("Groove Music", listOf("music", "spotify", "youtube.music", "audio"));

    fun resolveIntent(): Intent? = when (this) {
        PHONE -> Intent(Intent.ACTION_DIAL)
        MESSAGES -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
        BROWSER -> Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
        CAMERA -> Intent("android.media.action.IMAGE_CAPTURE")
        SETTINGS -> Intent(Settings.ACTION_SETTINGS)
        else -> null
    }
}

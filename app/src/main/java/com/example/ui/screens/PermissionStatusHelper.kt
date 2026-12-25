package com.example.ui.screens

import android.Manifest
import android.app.AppOpsManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.service.MetroNotificationListener
import com.example.service.ScreenLockAccessibilityService

enum class PermissionKind {
    RUNTIME,
    SPECIAL_ACCESS
}

enum class PermissionFilter(val label: String) {
    ALL("All"),
    GRANTED("Granted"),
    NOT_GRANTED("Not granted")
}

enum class AppPermissionId(
    val title: String,
    val featureLabel: String,
    val description: String,
    val kind: PermissionKind,
    val runtimePermission: String? = null,
    val testTag: String
) {
    NOTIFICATIONS_POST(
        title = "Notifications",
        featureLabel = "Launcher alerts & status updates",
        description = "Allows MetroStart to post optional status alerts and reminders on Android 13+.",
        kind = PermissionKind.RUNTIME,
        runtimePermission = Manifest.permission.POST_NOTIFICATIONS,
        testTag = "setting_permission_post_notifications"
    ),
    CALENDAR(
        title = "Calendar access",
        featureLabel = "Calendar Live Tile",
        description = "Shows your upcoming appointments and today's schedule directly on the Calendar tile.",
        kind = PermissionKind.RUNTIME,
        runtimePermission = Manifest.permission.READ_CALENDAR,
        testTag = "setting_permission_calendar"
    ),
    CONTACTS(
        title = "Contacts access",
        featureLabel = "People Live Tile avatars",
        description = "Displays your contacts as animated circular avatars on the People tile.",
        kind = PermissionKind.RUNTIME,
        runtimePermission = Manifest.permission.READ_CONTACTS,
        testTag = "setting_permission_contacts"
    ),
    LOCATION(
        title = "Location access",
        featureLabel = "Weather auto-location",
        description = "Uses coarse device location to automatically update your local weather forecast.",
        kind = PermissionKind.RUNTIME,
        runtimePermission = Manifest.permission.ACCESS_COARSE_LOCATION,
        testTag = "setting_permission_location"
    ),
    NOTIFICATION_LISTENER(
        title = "Notification access",
        featureLabel = "Action Center, badges & Live Tiles",
        description = "Enables grouped notifications, swipe-to-dismiss, corner badge counts, and live tile flips.",
        kind = PermissionKind.SPECIAL_ACCESS,
        testTag = "setting_permission_notification_access"
    ),
    ACCESSIBILITY(
        title = "Accessibility service",
        featureLabel = "Double-tap to lock screen",
        description = "Locks the screen on double-tap of empty Start space while keeping biometrics active. No screen content is read.",
        kind = PermissionKind.SPECIAL_ACCESS,
        testTag = "setting_permission_accessibility"
    ),
    WRITE_SETTINGS(
        title = "Modify system settings",
        featureLabel = "Brightness & rotation lock",
        description = "Lets Quick Actions toggle screen brightness and auto-rotate directly from Action Center.",
        kind = PermissionKind.SPECIAL_ACCESS,
        testTag = "setting_permission_write_settings"
    ),
    USAGE_STATS(
        title = "Usage access",
        featureLabel = "App usage awareness",
        description = "Optional access for enhanced launcher insights without sending any data off your device.",
        kind = PermissionKind.SPECIAL_ACCESS,
        testTag = "setting_permission_usage_stats"
    )
}

@Immutable
data class PermissionStatusItem(
    val id: AppPermissionId,
    val isGranted: Boolean,
    val detailNote: String? = null
)

@Immutable
data class AppPermissionsSnapshot(
    val items: List<PermissionStatusItem> = emptyList(),
    val isDefaultHome: Boolean = false
) {
    val totalCount: Int get() = items.size
    val grantedCount: Int get() = items.count { it.isGranted }
    val missingCount: Int get() = items.count { !it.isGranted }

    fun isGranted(id: AppPermissionId): Boolean =
        items.firstOrNull { it.id == id }?.isGranted == true

    fun filtered(filter: PermissionFilter): List<PermissionStatusItem> = when (filter) {
        PermissionFilter.ALL -> items
        PermissionFilter.GRANTED -> items.filter { it.isGranted }
        PermissionFilter.NOT_GRANTED -> items.filter { !it.isGranted }
    }
}

object PermissionStatusHelper {

    fun checkAll(context: Context): AppPermissionsSnapshot {
        val postNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isRuntimeGranted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        val postNotifNote = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            "Allowed automatically on this Android version"
        } else {
            null
        }

        val calendarGranted = isRuntimeGranted(context, Manifest.permission.READ_CALENDAR)
        val contactsGranted = isRuntimeGranted(context, Manifest.permission.READ_CONTACTS)
        val coarseGranted = isRuntimeGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        val fineGranted = isRuntimeGranted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val locationGranted = coarseGranted || fineGranted
        val locationNote = when {
            fineGranted -> "Precise location granted"
            coarseGranted -> "Approximate location granted"
            else -> null
        }

        val notifListenerGranted = isNotificationListenerEnabled(context)
        val accessibilityGranted = isAccessibilityServiceEnabled(context)
        val writeSettingsGranted = isWriteSettingsEnabled(context)
        val usageStatsGranted = isUsageStatsEnabled(context)

        val items = listOf(
            PermissionStatusItem(
                id = AppPermissionId.NOTIFICATIONS_POST,
                isGranted = postNotifGranted,
                detailNote = postNotifNote
            ),
            PermissionStatusItem(
                id = AppPermissionId.CALENDAR,
                isGranted = calendarGranted
            ),
            PermissionStatusItem(
                id = AppPermissionId.CONTACTS,
                isGranted = contactsGranted
            ),
            PermissionStatusItem(
                id = AppPermissionId.LOCATION,
                isGranted = locationGranted,
                detailNote = locationNote
            ),
            PermissionStatusItem(
                id = AppPermissionId.NOTIFICATION_LISTENER,
                isGranted = notifListenerGranted
            ),
            PermissionStatusItem(
                id = AppPermissionId.ACCESSIBILITY,
                isGranted = accessibilityGranted
            ),
            PermissionStatusItem(
                id = AppPermissionId.WRITE_SETTINGS,
                isGranted = writeSettingsGranted
            ),
            PermissionStatusItem(
                id = AppPermissionId.USAGE_STATS,
                isGranted = usageStatsGranted
            )
        )

        return AppPermissionsSnapshot(
            items = items,
            isDefaultHome = isDefaultHomeApp(context)
        )
    }

    fun isRuntimeGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        if (context.packageName in enabledPackages) return true

        val flat = runCatching {
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        }.getOrNull().orEmpty()
        val expected = ComponentName(context, MetroNotificationListener::class.java).flattenToString()
        return flat.split(':').any { it.equals(expected, ignoreCase = true) || it.startsWith("${context.packageName}/") }
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expected = ComponentName(context, ScreenLockAccessibilityService::class.java)
        val expectedFull = expected.flattenToString()
        val expectedShort = expected.flattenToShortString()
        val enabledServices = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull().orEmpty()
        if (enabledServices.split(':').any {
                it.equals(expectedFull, ignoreCase = true) || it.equals(expectedShort, ignoreCase = true)
            }
        ) {
            return true
        }
        return ScreenLockAccessibilityService.isEnabled()
    }

    fun isWriteSettingsEnabled(context: Context): Boolean =
        runCatching { Settings.System.canWrite(context) }.getOrDefault(false)

    @Suppress("DEPRECATION")
    fun isUsageStatsEnabled(context: Context): Boolean = runCatching {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return@runCatching false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        if (mode == AppOpsManager.MODE_DEFAULT) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.PACKAGE_USAGE_STATS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }.getOrDefault(false)

    fun isDefaultHomeApp(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return@runCatching roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolved = context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        resolved?.activityInfo?.packageName == context.packageName
    }.getOrDefault(false)

    fun appDetailsSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }

    fun specialAccessIntent(context: Context, id: AppPermissionId): Intent = when (id) {
        AppPermissionId.NOTIFICATION_LISTENER -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        AppPermissionId.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        AppPermissionId.WRITE_SETTINGS -> Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        AppPermissionId.USAGE_STATS -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        else -> appDetailsSettingsIntent(context)
    }
}

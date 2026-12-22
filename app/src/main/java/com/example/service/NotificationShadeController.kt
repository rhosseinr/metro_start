package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import java.lang.reflect.Method

/**
 * Expands the Android system notification shade using the install-time EXPAND_STATUS_BAR
 * permission (via StatusBarManager reflection) with an AccessibilityService fallback.
 */
object NotificationShadeController {

    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandSystemNotificationShade(context: Context): Boolean {
        val expandedViaStatusBar = runCatching {
            val statusBarService = context.getSystemService("statusbar") ?: return@runCatching false
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val method: Method = statusBarManager.getMethod("expandNotificationsPanel")
            method.invoke(statusBarService)
            true
        }.getOrDefault(false)

        if (expandedViaStatusBar) return true

        return ScreenLockAccessibilityService.openNotifications()
    }
}

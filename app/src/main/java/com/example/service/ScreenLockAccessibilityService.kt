package com.example.service

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

/**
 * Minimal AccessibilityService used strictly to lock the screen on double-tap of empty Start space
 * via [AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN] (Android 9+, preserves fingerprint/biometric unlock,
 * unlike deprecated DevicePolicyManager.lockNow which forces PIN entry).
 */
class ScreenLockAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no-op: no window content is inspected.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instanceRef = null
        super.onDestroy()
    }

    companion object {
        private var instanceRef: WeakReference<ScreenLockAccessibilityService>? = null

        fun isEnabled(): Boolean = instanceRef?.get() != null

        fun lockScreen(): Boolean {
            val service = instanceRef?.get() ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            } else {
                false
            }
        }

        fun openNotifications(): Boolean {
            val service = instanceRef?.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        }
    }
}

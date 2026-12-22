package com.example.service

import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import com.example.domain.model.QuickActionState
import com.example.domain.model.QuickActionType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Executes real Android system APIs and Settings Panels for the Windows 10 Mobile Action Center
 * Quick Actions grid.
 */
@Singleton
class QuickActionsController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    fun readStates(order: List<QuickActionType>): List<QuickActionState> {
        return order.map { type ->
            when (type) {
                QuickActionType.WIFI -> QuickActionState(type, isActive = isWifiEnabled())
                QuickActionType.BLUETOOTH -> QuickActionState(type, isActive = isBluetoothEnabled())
                QuickActionType.FLASHLIGHT -> QuickActionState(type, isActive = _torchEnabled.value)
                QuickActionType.AIRPLANE -> QuickActionState(type, isActive = isAirplaneModeEnabled())
                QuickActionType.ROTATION_LOCK -> QuickActionState(type, isActive = isRotationLocked())
                QuickActionType.LOCATION -> QuickActionState(type, isActive = isLocationEnabled())
                QuickActionType.DO_NOT_DISTURB -> QuickActionState(type, isActive = isDndEnabled())
                QuickActionType.BRIGHTNESS -> {
                    val pct = currentBrightnessPercent()
                    QuickActionState(type, isActive = pct >= 50, subtitle = "$pct%")
                }
                QuickActionType.HOTSPOT -> QuickActionState(type, isActive = false)
                QuickActionType.SETTINGS -> QuickActionState(type, isActive = false)
            }
        }
    }

    fun executeAction(type: QuickActionType, onOpenSettings: () -> Unit): String? {
        return when (type) {
            QuickActionType.WIFI -> {
                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_WIFI)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
                startActivitySafely(intent)
                null
            }
            QuickActionType.BLUETOOTH -> {
                startActivitySafely(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                null
            }
            QuickActionType.FLASHLIGHT -> toggleFlashlight()
            QuickActionType.AIRPLANE -> {
                startActivitySafely(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
                null
            }
            QuickActionType.ROTATION_LOCK -> toggleRotationLock()
            QuickActionType.LOCATION -> {
                startActivitySafely(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                null
            }
            QuickActionType.DO_NOT_DISTURB -> toggleDnd()
            QuickActionType.BRIGHTNESS -> cycleBrightness()
            QuickActionType.HOTSPOT -> {
                val intent = Intent().apply {
                    setClassName("com.android.settings", "com.android.settings.TetherSettings")
                }
                if (!startActivitySafely(intent)) {
                    startActivitySafely(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                }
                null
            }
            QuickActionType.SETTINGS -> {
                onOpenSettings()
                null
            }
        }
    }

    private fun toggleFlashlight(): String? {
        return runCatching {
            val camMgr = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = camMgr.cameraIdList.firstOrNull { id ->
                camMgr.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "No flashlight hardware detected"

            val next = !_torchEnabled.value
            camMgr.setTorchMode(cameraId, next)
            _torchEnabled.value = next
            null
        }.getOrElse { "Flashlight unavailable on this device" }
    }

    private fun toggleRotationLock(): String? {
        if (!Settings.System.canWrite(context)) {
            startActivitySafely(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            return "Grant Modify System Settings for one-tap rotation lock"
        }
        return runCatching {
            val locked = isRotationLocked()
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (locked) 1 else 0
            )
            null
        }.getOrElse { "Unable to toggle rotation lock" }
    }

    private fun toggleDnd(): String? {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            startActivitySafely(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return "Grant Do Not Disturb access to toggle Quiet Hours"
        }
        return runCatching {
            val nextFilter = if (isDndEnabled()) {
                NotificationManager.INTERRUPTION_FILTER_ALL
            } else {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            }
            nm.setInterruptionFilter(nextFilter)
            null
        }.getOrElse { "Unable to toggle Quiet Hours" }
    }

    private fun cycleBrightness(): String? {
        if (!Settings.System.canWrite(context)) {
            startActivitySafely(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            return "Grant Modify System Settings to cycle brightness"
        }
        return runCatching {
            val current = currentBrightnessPercent()
            val nextPct = when {
                current < 35 -> 50
                current < 75 -> 100
                else -> 25
            }
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                (nextPct * 255 / 100).coerceIn(15, 255)
            )
            "Brightness set to $nextPct%"
        }.getOrElse { "Unable to change brightness" }
    }

    private fun isWifiEnabled(): Boolean = runCatching {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wm.isWifiEnabled
    }.getOrDefault(false)

    private fun isBluetoothEnabled(): Boolean = runCatching {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bm.adapter?.isEnabled == true
    }.getOrDefault(false)

    private fun isAirplaneModeEnabled(): Boolean = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
    }.getOrDefault(false)

    private fun isRotationLocked(): Boolean = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0
    }.getOrDefault(false)

    private fun isLocationEnabled(): Boolean = runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }.getOrDefault(false)

    private fun isDndEnabled(): Boolean = runCatching {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    }.getOrDefault(false)

    private fun currentBrightnessPercent(): Int = runCatching {
        val raw = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        ((raw / 255f) * 100).toInt().coerceIn(0, 100)
    }.getOrDefault(50)

    private fun startActivitySafely(intent: Intent): Boolean {
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

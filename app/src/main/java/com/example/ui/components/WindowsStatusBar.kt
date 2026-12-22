package com.example.ui.components

import android.content.Context
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MinWindowsStatusBarHeight = 28.dp

/**
 * Computes the height of the Windows 10 Mobile status bar slot so it seamlessly occupies
 * the top status bar band (and adapts cleanly around camera cutouts/notches).
 */
@Composable
fun rememberWindowsStatusBarHeight(): Dp {
    val density = LocalDensity.current
    val cutoutTopDp = with(density) { WindowInsets.displayCutout.getTop(density).toDp() }
    return if (cutoutTopDp > MinWindowsStatusBarHeight) cutoutTopDp else MinWindowsStatusBarHeight
}

/**
 * Applies top inset padding that reserves space for either our Windows 10 Mobile replacement
 * status bar or Android's native status bar — never both at once.
 */
fun Modifier.metroTopBarPadding(
    useWindowsStatusBar: Boolean,
    windowsStatusBarHeight: Dp
): Modifier = if (useWindowsStatusBar) {
    this.padding(top = windowsStatusBarHeight)
} else {
    this.statusBarsPadding()
}

/**
 * Windows 10 Mobile styled status bar that directly replaces Android's status bar at the
 * top edge of the display. Left icons (signal, Wi-Fi) and right telemetry (battery, clock)
 * sit at opposite corners to naturally clear centered punch-hole cutouts.
 */
@Composable
fun WindowsStatusBar(
    accentColorHex: Long,
    barHeight: Dp = rememberWindowsStatusBarHeight(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var clockText by remember { mutableStateOf(formatNow()) }
    var batteryPct by remember { mutableIntStateOf(readBatteryLevel(context)) }
    var isCharging by remember { mutableStateOf(readIsCharging(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = formatNow()
            batteryPct = readBatteryLevel(context)
            isCharging = readIsCharging(context)
            delay(10_000L)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .background(Color(accentColorHex).copy(alpha = 0.90f))
            .padding(horizontal = 12.dp)
            .testTag("windows_status_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.SignalCellularAlt,
                contentDescription = "Signal",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.Wifi,
                contentDescription = "Wi-Fi",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                contentDescription = if (isCharging) "Battery charging" else "Battery",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = "$batteryPct%",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = clockText,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun formatNow(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

private fun readBatteryLevel(context: Context): Int = runCatching {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
}.getOrDefault(100)

private fun readIsCharging(context: Context): Boolean = runCatching {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    bm.isCharging
}.getOrDefault(false)

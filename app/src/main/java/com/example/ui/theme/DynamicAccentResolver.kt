package com.example.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Resolves the active Android dynamic theme accent color:
 * - API 31+ (Android 12+ Material You): uses `system_accent1_500` (Dark) / `system_accent1_600` (Light)
 *   for authentic system palette matching with crisp contrast against white Metro labels and icons.
 * - API 27–30 (Android 8.1–11): extracts the dominant primary color from the system wallpaper via
 *   zero-permission [WallpaperManager.getWallpaperColors].
 * - Older APIs or errors: falls back cleanly to [fallbackHex].
 */
fun resolveAndroidDynamicAccentHex(
    context: Context,
    useDark: Boolean,
    fallbackHex: Long
): Long {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            runCatching {
                val resId = if (useDark) {
                    android.R.color.system_accent1_500
                } else {
                    android.R.color.system_accent1_600
                }
                val colorInt = ContextCompat.getColor(context, resId)
                0xFF000000L or (colorInt.toLong() and 0x00FFFFFFL)
            }.getOrDefault(fallbackHex)
        }

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 -> {
            runCatching {
                val wallpaperColors: WallpaperColors? =
                    WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                val primaryArgb = wallpaperColors?.primaryColor?.toArgb()
                if (primaryArgb != null) {
                    0xFF000000L or (primaryArgb.toLong() and 0x00FFFFFFL)
                } else {
                    fallbackHex
                }
            }.getOrDefault(fallbackHex)
        }

        else -> fallbackHex
    }
}

fun isDynamicAccentSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1

fun isMaterialYouSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Reactively observes Android's dynamic accent color and refreshes automatically whenever
 * the user resumes the launcher, changes configuration (theme/locale), or updates their wallpaper.
 */
@Composable
fun rememberAndroidDynamicAccentHex(
    useDark: Boolean,
    fallbackHex: Long
): Long {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var dynamicHex by remember(context, useDark, configuration, fallbackHex) {
        mutableLongStateOf(resolveAndroidDynamicAccentHex(context, useDark, fallbackHex))
    }

    DisposableEffect(context, lifecycleOwner, useDark, fallbackHex) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                dynamicHex = resolveAndroidDynamicAccentHex(context, useDark, fallbackHex)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val wallpaperListener = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            WallpaperManager.OnColorsChangedListener { _, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    dynamicHex = resolveAndroidDynamicAccentHex(context, useDark, fallbackHex)
                }
            }.also { listener ->
                runCatching {
                    WallpaperManager.getInstance(context)
                        .addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
                }
            }
        } else {
            null
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperListener != null) {
                runCatching {
                    WallpaperManager.getInstance(context).removeOnColorsChangedListener(wallpaperListener)
                }
            }
        }
    }

    return dynamicHex
}

package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import java.util.function.Consumer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.ui.screens.LauncherRootScreen
import com.example.ui.state.LauncherViewModel
import dagger.hilt.android.AndroidEntryPoint

/**
 * Primary HOME launcher activity for MetroStart.
 *
 * Manages edge-to-edge rendering, system status bar replacement when the Windows-style
 * status bar is enabled, lifecycle-aware Live Tile throttling (screen off / battery saver),
 * AppWidgetHost listening lifecycle, and Home button navigation back to Start.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private var homePressSignal by mutableIntStateOf(0)
    private var receiverRegistered = false
    private var hideSystemStatusBar = false
    private var lastRequestedSystemBlurPx = 0
    private var crossWindowBlurListener: Consumer<Boolean>? = null

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> viewModel.onScreenStateChanged(false)
                Intent.ACTION_SCREEN_ON -> viewModel.onScreenStateChanged(true)
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                    val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                    viewModel.onPowerSaveChanged(pm.isPowerSaveMode)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        registerReceiver(powerReceiver, filter)
        receiverRegistered = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val listener = Consumer<Boolean> { applySystemWallpaperBlur(lastRequestedSystemBlurPx) }
            crossWindowBlurListener = listener
            wm?.addCrossWindowBlurEnabledListener(mainExecutor, listener)
        }

        setContent {
            LauncherRootScreen(
                viewModel = viewModel,
                homePressSignal = homePressSignal,
                onReplaceSystemStatusBarChanged = ::applySystemStatusBarVisibility,
                onUseSystemWallpaperChanged = ::applySystemWallpaperFlag,
                onBackgroundBlurChanged = ::applySystemWallpaperBlur
            )
        }
    }

    private fun applySystemWallpaperFlag(useSystemWallpaper: Boolean) {
        if (useSystemWallpaper) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setFormat(PixelFormat.TRANSLUCENT)
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
        }
    }

    private fun applySystemWallpaperBlur(blurRadiusPx: Int) {
        lastRequestedSystemBlurPx = blurRadiusPx
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val canBlur = wm?.isCrossWindowBlurEnabled == true
            if (blurRadiusPx > 0 && canBlur) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.setBackgroundBlurRadius(blurRadiusPx)
                window.attributes = window.attributes.apply {
                    blurBehindRadius = blurRadiusPx
                }
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.setBackgroundBlurRadius(0)
                window.attributes = window.attributes.apply {
                    blurBehindRadius = 0
                }
            }
        }
    }

    private fun applySystemStatusBarVisibility(replaceWithWindowsBar: Boolean) {
        hideSystemStatusBar = replaceWithWindowsBar
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (replaceWithWindowsBar) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applySystemStatusBarVisibility(hideSystemStatusBar)
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.widgetHost.startListening()
    }

    override fun onResume() {
        super.onResume()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        viewModel.onLauncherResumed(isPowerSave = pm.isPowerSaveMode)
        applySystemStatusBarVisibility(hideSystemStatusBar)
        applySystemWallpaperBlur(lastRequestedSystemBlurPx)
    }

    override fun onPause() {
        viewModel.onLauncherPaused()
        super.onPause()
    }

    override fun onStop() {
        viewModel.widgetHost.stopListening()
        super.onStop()
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            crossWindowBlurListener?.let { listener ->
                val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                runCatching { wm?.removeCrossWindowBlurEnabledListener(listener) }
            }
            crossWindowBlurListener = null
        }
        if (receiverRegistered) {
            runCatching { unregisterReceiver(powerReceiver) }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME) || intent.action == Intent.ACTION_MAIN) {
            homePressSignal++
        }
    }
}

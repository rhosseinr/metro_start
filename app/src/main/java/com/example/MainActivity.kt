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
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.activity.result.contract.ActivityResultContracts
import com.example.domain.model.TileSize
import com.example.ui.screens.LauncherRootScreen
import com.example.ui.state.LauncherViewModel
import com.example.widget.MetroWidgetHost
import com.example.widget.WidgetProviderItem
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

    private var pendingWidgetId: Int = -1
    private var pendingWidgetLabel: String = ""
    private var pendingWidgetSize: TileSize = TileSize.FULL_WIDE
    private var pendingWidgetInfo: AppWidgetProviderInfo? = null

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
            ?: pendingWidgetId
        val info = pendingWidgetInfo ?: viewModel.widgetHost.getProviderInfo(widgetId)
        val label = pendingWidgetLabel
        val size = pendingWidgetSize
        if (result.resultCode == RESULT_OK && widgetId >= 0 && info != null) {
            onWidgetBound(widgetId, info, label, size)
        } else {
            cancelPendingWidget(R.string.widget_bind_denied)
        }
    }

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
                onBackgroundBlurChanged = ::applySystemWallpaperBlur,
                onRequestAddWidget = ::beginAddWidget,
                onRequestReconfigureWidget = ::reconfigureWidget
            )
        }
    }

    private fun beginAddWidget(item: WidgetProviderItem) {
        if (pendingWidgetId >= 0) {
            viewModel.widgetHost.deleteWidgetId(pendingWidgetId)
            clearPendingWidget()
        }
        val widgetId = runCatching { viewModel.widgetHost.allocateWidgetId() }.getOrElse {
            viewModel.showWidgetFeedback(getString(R.string.widget_configure_failed))
            return
        }
        pendingWidgetId = widgetId
        pendingWidgetLabel = item.widgetLabel
        pendingWidgetSize = item.suggestedSize
        pendingWidgetInfo = item.info

        if (viewModel.widgetHost.tryBindWidget(widgetId, item.info)) {
            onWidgetBound(widgetId, item.info, item.widgetLabel, item.suggestedSize)
        } else {
            val launched = runCatching {
                bindWidgetLauncher.launch(viewModel.widgetHost.createBindIntent(widgetId, item.info))
                true
            }.getOrDefault(false)
            if (!launched) {
                cancelPendingWidget(R.string.widget_configure_failed)
            }
        }
    }

    private fun onWidgetBound(
        widgetId: Int,
        info: AppWidgetProviderInfo,
        label: String,
        size: TileSize
    ) {
        if (viewModel.widgetHost.needsInitialConfiguration(info)) {
            val launched = viewModel.widgetHost.startConfigureActivity(
                activity = this,
                widgetId = widgetId,
                requestCode = MetroWidgetHost.REQUEST_CONFIGURE_WIDGET
            )
            if (!launched) {
                cancelPendingWidget(R.string.widget_configure_failed)
            }
        } else {
            finalizeWidgetPin(widgetId, label, size)
        }
    }

    private fun finalizeWidgetPin(widgetId: Int, label: String, size: TileSize) {
        clearPendingWidget()
        viewModel.pinWidgetToStart(widgetId = widgetId, label = label, size = size)
    }

    private fun cancelPendingWidget(messageResId: Int) {
        if (pendingWidgetId >= 0) {
            viewModel.widgetHost.deleteWidgetId(pendingWidgetId)
        }
        clearPendingWidget()
        viewModel.showWidgetFeedback(getString(messageResId))
    }

    private fun clearPendingWidget() {
        pendingWidgetId = -1
        pendingWidgetLabel = ""
        pendingWidgetSize = TileSize.FULL_WIDE
        pendingWidgetInfo = null
    }

    private fun reconfigureWidget(widgetId: Int) {
        val launched = viewModel.widgetHost.startConfigureActivity(
            activity = this,
            widgetId = widgetId,
            requestCode = MetroWidgetHost.REQUEST_RECONFIGURE_WIDGET
        )
        if (!launched) {
            viewModel.showWidgetFeedback(getString(R.string.widget_configure_failed))
        }
    }

    @Deprecated("Required by AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            MetroWidgetHost.REQUEST_CONFIGURE_WIDGET -> {
                val widgetId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
                    ?: pendingWidgetId
                if (resultCode == RESULT_OK && widgetId >= 0) {
                    finalizeWidgetPin(widgetId, pendingWidgetLabel, pendingWidgetSize)
                } else {
                    cancelPendingWidget(R.string.widget_configure_cancelled)
                }
            }
            MetroWidgetHost.REQUEST_RECONFIGURE_WIDGET -> {
                // Provider updates its own RemoteViews when configuration completes.
            }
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

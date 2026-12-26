package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.runtime.Immutable
import com.example.domain.model.TileSize
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

@Immutable
data class WidgetProviderItem(
    val providerKey: String,
    val info: AppWidgetProviderInfo,
    val packageName: String,
    val appLabel: String,
    val widgetLabel: String,
    val description: String?,
    val minWidthDp: Int,
    val minHeightDp: Int,
    val cellWidthLabel: Int,
    val cellHeightLabel: Int,
    val suggestedSize: TileSize,
    val requiresConfiguration: Boolean,
    val isReconfigurable: Boolean
)

@Immutable
data class WidgetAppGroup(
    val packageName: String,
    val appLabel: String,
    val widgets: List<WidgetProviderItem>
)

/**
 * Custom [AppWidgetHostView] used inside MetroStart Start screen tiles.
 */
class MetroAppWidgetHostView(context: Context) : AppWidgetHostView(context) {
    init {
        setPadding(0, 0, 0, 0)
        clipToPadding = false
        clipChildren = true
    }
}

/**
 * Full-featured [AppWidgetHost] wrapper managing Android widget discovery, binding,
 * configuration, size updates, view creation, and ID lifecycle cleanup.
 */
@Singleton
class MetroWidgetHost @Inject constructor(
    @ApplicationContext private val appContext: Context
) {
    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    private val appWidgetHost: AppWidgetHost = object : AppWidgetHost(appContext, HOST_ID) {
        override fun onCreateView(
            context: Context,
            appWidgetId: Int,
            appWidget: AppWidgetProviderInfo?
        ): AppWidgetHostView {
            return MetroAppWidgetHostView(context)
        }
    }

    fun startListening() {
        runCatching { appWidgetHost.startListening() }
    }

    fun stopListening() {
        runCatching { appWidgetHost.stopListening() }
    }

    fun allocateWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteWidgetId(widgetId: Int) {
        if (widgetId >= 0) {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
        }
    }

    fun deleteOrphanedWidgets(activeWidgetIds: Set<Int>) {
        val allocated = runCatching { appWidgetHost.appWidgetIds }.getOrNull() ?: return
        allocated.forEach { id ->
            if (id !in activeWidgetIds) {
                deleteWidgetId(id)
            }
        }
    }

    fun getInstalledProviders(): List<AppWidgetProviderInfo> =
        runCatching { appWidgetManager.installedProviders }.getOrDefault(emptyList())

    fun getProviderInfo(widgetId: Int): AppWidgetProviderInfo? {
        if (widgetId < 0) return null
        return runCatching { appWidgetManager.getAppWidgetInfo(widgetId) }.getOrNull()
    }

    fun getProviderDisplayName(widgetId: Int): String? {
        val info = getProviderInfo(widgetId) ?: return null
        val pm = appContext.packageManager
        return runCatching { info.loadLabel(pm).toString() }.getOrNull()
    }

    fun getProviderAppLabel(widgetId: Int): String? {
        val info = getProviderInfo(widgetId) ?: return null
        val pm = appContext.packageManager
        val pkg = info.provider.packageName
        return runCatching {
            val appInfo = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(appInfo).toString()
        }.getOrNull()
    }

    suspend fun loadGroupedProviders(): List<WidgetAppGroup> = withContext(Dispatchers.IO) {
        val pm = appContext.packageManager
        val providers = getInstalledProviders()
        val items = providers.mapNotNull { info ->
            val component = info.provider ?: return@mapNotNull null
            val pkg = component.packageName
            val appLabel = runCatching {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg.substringAfterLast('.'))

            val widgetLabel = runCatching {
                info.loadLabel(pm).toString().ifBlank { appLabel }
            }.getOrDefault(appLabel)

            val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { info.loadDescription(appContext)?.toString()?.takeIf { it.isNotBlank() } }.getOrNull()
            } else {
                null
            }

            val density = appContext.resources.displayMetrics.density.coerceAtLeast(1f)
            val minWDp = (info.minWidth / density).roundToIntSafe().coerceAtLeast(40)
            val minHDp = (info.minHeight / density).roundToIntSafe().coerceAtLeast(40)

            val approxCellsW = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
                info.targetCellWidth
            } else {
                ceil((minWDp + 30.0) / 70.0).toInt().coerceIn(1, 5)
            }
            val approxCellsH = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
                info.targetCellHeight
            } else {
                ceil((minHDp + 30.0) / 70.0).toInt().coerceIn(1, 5)
            }

            val suggestedSize = suggestTileSize(approxCellsW, approxCellsH)

            WidgetProviderItem(
                providerKey = component.flattenToString(),
                info = info,
                packageName = pkg,
                appLabel = appLabel,
                widgetLabel = widgetLabel,
                description = description,
                minWidthDp = minWDp,
                minHeightDp = minHDp,
                cellWidthLabel = approxCellsW,
                cellHeightLabel = approxCellsH,
                suggestedSize = suggestedSize,
                requiresConfiguration = needsInitialConfiguration(info),
                isReconfigurable = canReconfigureInfo(info)
            )
        }

        items
            .groupBy { it.packageName }
            .map { (pkg, widgets) ->
                WidgetAppGroup(
                    packageName = pkg,
                    appLabel = widgets.first().appLabel,
                    widgets = widgets.sortedBy { it.widgetLabel.lowercase() }
                )
            }
            .sortedBy { it.appLabel.lowercase() }
    }

    fun loadPreviewDrawable(info: AppWidgetProviderInfo): Drawable? {
        val density = appContext.resources.displayMetrics.densityDpi
        val preview = runCatching { info.loadPreviewImage(appContext, density) }.getOrNull()
        if (preview != null) return preview
        return runCatching { info.loadIcon(appContext, density) }.getOrNull()
            ?: loadAppIconDrawable(info.provider.packageName)
    }

    fun loadAppIconDrawable(packageName: String): Drawable? {
        return runCatching {
            appContext.packageManager.getApplicationIcon(packageName)
        }.getOrNull()
    }

    fun tryBindWidget(
        widgetId: Int,
        info: AppWidgetProviderInfo,
        options: Bundle? = null
    ): Boolean {
        return runCatching {
            if (options != null) {
                appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.provider, options)
            } else {
                appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.provider)
            }
        }.getOrDefault(false)
    }

    fun createBindIntent(
        widgetId: Int,
        info: AppWidgetProviderInfo,
        options: Bundle? = null
    ): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            if (options != null) {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options)
            }
        }
    }

    fun needsInitialConfiguration(info: AppWidgetProviderInfo): Boolean {
        if (info.configure == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val features = info.widgetFeatures
            val isOptional = (features and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
            val isReconfig = (features and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0
            if (isOptional && isReconfig) return false
        }
        return true
    }

    fun canReconfigure(widgetId: Int): Boolean {
        val info = getProviderInfo(widgetId) ?: return false
        return canReconfigureInfo(info)
    }

    private fun canReconfigureInfo(info: AppWidgetProviderInfo): Boolean {
        if (info.configure == null) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0 ||
                info.configure != null
        } else {
            true
        }
    }

    fun startConfigureActivity(
        activity: Activity,
        widgetId: Int,
        requestCode: Int
    ): Boolean {
        val info = getProviderInfo(widgetId) ?: return false
        if (info.configure == null) return false
        return runCatching {
            appWidgetHost.startAppWidgetConfigureActivityForResult(
                activity,
                widgetId,
                0,
                requestCode,
                null
            )
            true
        }.getOrDefault(false)
    }

    fun createHostView(hostContext: Context, widgetId: Int): AppWidgetHostView? {
        if (widgetId < 0) return null
        val info = getProviderInfo(widgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(hostContext, widgetId, info).apply {
                setAppWidget(widgetId, info)
            }
        }.getOrNull()
    }

    fun createHostView(widgetId: Int): AppWidgetHostView? = createHostView(appContext, widgetId)

    fun updateHostViewSize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val safeW = widthDp.coerceAtLeast(40)
        val safeH = heightDp.coerceAtLeast(40)
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, safeW)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, safeW)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, safeH)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, safeH)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.updateAppWidgetSize(options, listOf(SizeF(safeW.toFloat(), safeH.toFloat())))
            } else {
                @Suppress("DEPRECATION")
                view.updateAppWidgetSize(options, safeW, safeH, safeW, safeH)
            }
        }
    }

    private fun suggestTileSize(cellsW: Int, cellsH: Int): TileSize = when {
        cellsW >= 4 && cellsH >= 3 -> TileSize.FULL_LARGE
        cellsW >= 4 -> TileSize.FULL_WIDE
        cellsW >= 3 && cellsH >= 3 -> TileSize.LARGE
        cellsW >= 3 -> TileSize.WIDE
        cellsH >= 3 -> TileSize.LARGE
        cellsW >= 2 && cellsH >= 2 -> TileSize.WIDE
        else -> TileSize.MEDIUM
    }

    private fun Float.roundToIntSafe(): Int =
        if (isNaN() || isInfinite()) 40 else kotlin.math.round(this).toInt()

    companion object {
        private const val HOST_ID = 0x573130 // "W10"
        const val REQUEST_CONFIGURE_WIDGET = 0x4102
        const val REQUEST_RECONFIGURE_WIDGET = 0x4103
    }
}

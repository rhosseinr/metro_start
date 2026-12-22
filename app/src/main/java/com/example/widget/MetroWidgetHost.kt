package com.example.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Experimental AppWidgetHost wrapper allowing Android widgets to be hosted inside Large/Wide
 * Start screen tiles.
 */
@Singleton
class MetroWidgetHost @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    private val appWidgetHost: AppWidgetHost = AppWidgetHost(context, HOST_ID)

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

    fun getInstalledProviders(): List<AppWidgetProviderInfo> =
        runCatching { appWidgetManager.installedProviders }.getOrDefault(emptyList())

    fun createHostView(widgetId: Int): AppWidgetHostView? {
        if (widgetId < 0) return null
        val info = appWidgetManager.getAppWidgetInfo(widgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(context, widgetId, info).apply {
                setAppWidget(widgetId, info)
            }
        }.getOrNull()
    }

    companion object {
        private const val HOST_ID = 0x573130 // "W10"
    }
}

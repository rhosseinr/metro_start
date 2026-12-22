package com.example

import android.app.Application
import com.example.service.WeatherSyncWorker
import dagger.hilt.android.HiltAndroidApp

/**
 * Root Hilt Application for MetroStart.
 */
@HiltAndroidApp
class MetroStartApp : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching { WeatherSyncWorker.schedule(this) }
    }
}

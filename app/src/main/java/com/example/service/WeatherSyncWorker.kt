package com.example.service

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.LiveTileCacheEntity
import com.example.data.preferences.LauncherSettingsStore
import com.example.data.weather.OpenMeteoClient
import com.example.domain.model.LiveTileAnimationType
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.LiveTileSource
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Battery-friendly WorkManager periodic worker for Open-Meteo weather live tile updates.
 * Runs at most every 45 minutes and only when network is connected (zero wakelocks, zero polling).
 */
class WeatherSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val settingsStore = LauncherSettingsStore(applicationContext)
        val settings = settingsStore.settingsFlow.first()
        if (!settings.liveTilesEnabled) return Result.success()

        val client = OpenMeteoClient(OkHttpClient())
        val fetched = client.fetchWeather(
            city = settings.weatherCity,
            lat = settings.weatherLat,
            lon = settings.weatherLon
        )

        return fetched.fold(
            onSuccess = { snapshot ->
                LiveTileDatabaseHolder.get(applicationContext).liveTileDao().upsert(
                    LiveTileCacheEntity.fromDomain(
                        LiveTilePayload(
                            key = "builtin.weather",
                            title = "${snapshot.temperatureC}°",
                            body = snapshot.conditionLabel,
                            subtitle = "${snapshot.city} · H:${snapshot.highC}° L:${snapshot.lowC}°",
                            animationType = LiveTileAnimationType.FLIP_3D,
                            source = LiveTileSource.WEATHER,
                            timestampMillis = snapshot.fetchedAtMillis
                        )
                    )
                )
                Result.success()
            },
            onFailure = { Result.retry() }
        )
    }

    companion object {
        private const val WORK_NAME = "metrostart_weather_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<WeatherSyncWorker>(
                45L, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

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
import com.example.data.repository.LiveTileRepository
import com.example.data.weather.DeviceLocationResult
import com.example.data.weather.OpenMeteoClient
import com.example.data.weather.WeatherLocationProvider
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

        var city = settings.weatherCity
        var lat = settings.weatherLat
        var lon = settings.weatherLon
        var fromLocation = false

        if (settings.weatherUseDeviceLocation) {
            val locationProvider = WeatherLocationProvider(applicationContext)
            when (val loc = locationProvider.resolveCurrentLocation()) {
                is DeviceLocationResult.Success -> {
                    city = loc.location.cityName
                    lat = loc.location.latitude
                    lon = loc.location.longitude
                    fromLocation = true
                    settingsStore.update {
                        it.copy(
                            weatherCity = city,
                            weatherLat = lat,
                            weatherLon = lon
                        )
                    }
                }
                else -> Unit
            }
        }

        val client = OpenMeteoClient(OkHttpClient())
        val fetched = client.fetchWeather(
            city = city,
            lat = lat,
            lon = lon,
            isFromDeviceLocation = fromLocation
        )

        return fetched.fold(
            onSuccess = { snapshot ->
                val dao = LiveTileDatabaseHolder.get(applicationContext).liveTileDao()
                val tempStr = OpenMeteoClient.formatTempString(snapshot.temperatureC, settings.weatherUseFahrenheit)
                val highStr = OpenMeteoClient.formatTempString(snapshot.highC, settings.weatherUseFahrenheit)
                val lowStr = OpenMeteoClient.formatTempString(snapshot.lowC, settings.weatherUseFahrenheit)

                dao.upsert(
                    LiveTileCacheEntity.fromDomain(
                        LiveTilePayload(
                            key = LiveTileRepository.WEATHER_TILE_KEY,
                            title = tempStr,
                            body = snapshot.conditionLabel,
                            subtitle = "${snapshot.city} · H:$highStr L:$lowStr",
                            animationType = LiveTileAnimationType.FLIP_3D,
                            source = LiveTileSource.WEATHER,
                            timestampMillis = snapshot.fetchedAtMillis
                        )
                    )
                )
                dao.upsert(
                    LiveTileCacheEntity.fromDomain(
                        LiveTilePayload(
                            key = LiveTileRepository.WEATHER_META_KEY,
                            title = snapshot.city,
                            body = snapshot.toJson(),
                            subtitle = "",
                            animationType = LiveTileAnimationType.STATIC,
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

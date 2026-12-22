package com.example.data.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class WeatherSnapshot(
    val city: String,
    val temperatureC: Int,
    val conditionLabel: String,
    val weatherCode: Int,
    val highC: Int,
    val lowC: Int,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Fetches live weather from Open-Meteo (free, open, no API key required).
 */
@Singleton
class OpenMeteoClient @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    suspend fun fetchWeather(city: String, lat: Double, lon: Double): Result<WeatherSnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,weather_code" +
                    "&daily=temperature_2m_max,temperature_2m_min" +
                    "&timezone=auto&forecast_days=1"

                val request = Request.Builder().url(url).get().build()
                okHttpClient.newCall(request).execute().use { response ->
                    check(response.isSuccessful) { "Open-Meteo HTTP ${response.code}" }
                    val body = response.body?.string() ?: error("Empty weather body")
                    val root = JSONObject(body)
                    val current = root.getJSONObject("current")
                    val daily = root.getJSONObject("daily")

                    val temp = current.getDouble("temperature_2m").roundToInt()
                    val code = current.getInt("weather_code")
                    val high = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt()
                    val low = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt()

                    WeatherSnapshot(
                        city = city,
                        temperatureC = temp,
                        conditionLabel = wmoCodeToCondition(code),
                        weatherCode = code,
                        highC = high,
                        lowC = low
                    )
                }
            }
        }

    private fun wmoCodeToCondition(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Fair"
    }
}

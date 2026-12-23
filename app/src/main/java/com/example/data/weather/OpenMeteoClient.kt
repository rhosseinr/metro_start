package com.example.data.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Serializable
data class HourlyForecastItem(
    val timeIso: String,
    val hourLabel: String,
    val temperatureC: Int,
    val weatherCode: Int,
    val isDay: Boolean,
    val precipitationProb: Int
)

@Serializable
data class DailyForecastItem(
    val dateIso: String,
    val dayLabel: String,
    val weatherCode: Int,
    val highC: Int,
    val lowC: Int,
    val precipitationProbMax: Int,
    val sunriseIso: String = "",
    val sunsetIso: String = ""
)

@Serializable
data class WeatherSnapshot(
    val city: String,
    val temperatureC: Int,
    val apparentTempC: Int = temperatureC,
    val conditionLabel: String,
    val weatherCode: Int,
    val isDay: Boolean = true,
    val highC: Int,
    val lowC: Int,
    val humidityPercent: Int = 0,
    val windSpeedKmh: Int = 0,
    val precipitationMm: Double = 0.0,
    val hourly: List<HourlyForecastItem> = emptyList(),
    val daily: List<DailyForecastItem> = emptyList(),
    val isFromDeviceLocation: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val fetchedAtMillis: Long = System.currentTimeMillis()
) {
    fun toJson(): String = weatherJson.encodeToString(serializer(), this)

    companion object {
        private val weatherJson = Json { ignoreUnknownKeys = true }

        fun fromJson(raw: String): WeatherSnapshot? =
            runCatching { weatherJson.decodeFromString(serializer(), raw) }.getOrNull()
    }
}

data class CitySearchResult(
    val name: String,
    val regionLabel: String,
    val latitude: Double,
    val longitude: Double
) {
    val displayTitle: String
        get() = if (regionLabel.isBlank()) name else "$name, $regionLabel"
}

/**
 * Fetches live weather and city geocoding from Open-Meteo (free, open, no API key required).
 */
@Singleton
class OpenMeteoClient @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    suspend fun fetchWeather(
        city: String,
        lat: Double,
        lon: Double,
        isFromDeviceLocation: Boolean = false
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=${String.format(Locale.US, "%.4f", lat)}" +
                "&longitude=${String.format(Locale.US, "%.4f", lon)}" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,wind_speed_10m" +
                "&hourly=temperature_2m,precipitation_probability,weather_code,is_day" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset" +
                "&timezone=auto&forecast_days=5"

            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "Open-Meteo HTTP ${response.code}" }
                val body = response.body?.string() ?: error("Empty weather body")
                parseForecastJson(
                    body = body,
                    city = city,
                    lat = lat,
                    lon = lon,
                    isFromDeviceLocation = isFromDeviceLocation
                )
            }
        }
    }

    suspend fun searchCities(query: String): Result<List<CitySearchResult>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext Result.success(emptyList())
            runCatching {
                val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
                val url = "https://geocoding-api.open-meteo.com/v1/search" +
                    "?name=$encoded&count=6&language=en&format=json"

                val request = Request.Builder().url(url).get().build()
                okHttpClient.newCall(request).execute().use { response ->
                    check(response.isSuccessful) { "Open-Meteo Geocoding HTTP ${response.code}" }
                    val body = response.body?.string() ?: return@use emptyList()
                    val root = JSONObject(body)
                    val results = root.optJSONArray("results") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until results.length()) {
                            val item = results.optJSONObject(i) ?: continue
                            val name = item.optString("name").takeIf { it.isNotBlank() } ?: continue
                            val admin1 = item.optString("admin1")
                            val country = item.optString("country")
                            val region = listOf(admin1, country)
                                .filter { it.isNotBlank() && !it.equals(name, ignoreCase = true) }
                                .joinToString(", ")
                            add(
                                CitySearchResult(
                                    name = name,
                                    regionLabel = region,
                                    latitude = item.getDouble("latitude"),
                                    longitude = item.getDouble("longitude")
                                )
                            )
                        }
                    }
                }
            }
        }

    private fun parseForecastJson(
        body: String,
        city: String,
        lat: Double,
        lon: Double,
        isFromDeviceLocation: Boolean
    ): WeatherSnapshot {
        val root = JSONObject(body)
        val current = root.getJSONObject("current")
        val dailyObj = root.optJSONObject("daily")
        val hourlyObj = root.optJSONObject("hourly")

        val temp = current.getDouble("temperature_2m").roundToInt()
        val apparent = current.optDouble("apparent_temperature", temp.toDouble()).roundToInt()
        val humidity = current.optDouble("relative_humidity_2m", 0.0).roundToInt()
        val wind = current.optDouble("wind_speed_10m", 0.0).roundToInt()
        val precip = current.optDouble("precipitation", 0.0)
        val isDay = current.optInt("is_day", 1) == 1
        val code = current.getInt("weather_code")
        val currentTimeIso = current.optString("time", "")

        val dailyList = parseDailyForecast(dailyObj)
        val hourlyList = parseHourlyForecast(hourlyObj, currentTimeIso)

        val todayHigh = dailyList.firstOrNull()?.highC ?: temp
        val todayLow = dailyList.firstOrNull()?.lowC ?: temp

        return WeatherSnapshot(
            city = city,
            temperatureC = temp,
            apparentTempC = apparent,
            conditionLabel = wmoCodeToCondition(code),
            weatherCode = code,
            isDay = isDay,
            highC = todayHigh,
            lowC = todayLow,
            humidityPercent = humidity,
            windSpeedKmh = wind,
            precipitationMm = precip,
            hourly = hourlyList,
            daily = dailyList,
            isFromDeviceLocation = isFromDeviceLocation,
            latitude = lat,
            longitude = lon,
            fetchedAtMillis = System.currentTimeMillis()
        )
    }

    private fun parseHourlyForecast(
        hourlyObj: JSONObject?,
        currentTimeIso: String
    ): List<HourlyForecastItem> {
        if (hourlyObj == null) return emptyList()
        val times = hourlyObj.optJSONArray("time") ?: return emptyList()
        val temps = hourlyObj.optJSONArray("temperature_2m") ?: return emptyList()
        val codes = hourlyObj.optJSONArray("weather_code") ?: return emptyList()
        val probs = hourlyObj.optJSONArray("precipitation_probability")
        val isDays = hourlyObj.optJSONArray("is_day")

        val hourPrefix = currentTimeIso.take(13) // e.g. "2026-12-23T05"
        var startIdx = 0
        if (hourPrefix.length == 13) {
            for (i in 0 until times.length()) {
                val t = times.optString(i)
                if (t.startsWith(hourPrefix)) {
                    startIdx = (i + 1).coerceAtMost((times.length() - 1).coerceAtLeast(0))
                    break
                }
            }
        }

        return buildList {
            val end = (startIdx + 6).coerceAtMost(times.length())
            for (i in startIdx until end) {
                val iso = times.optString(i)
                val hourPart = iso.substringAfter("T", "00:00").take(5)
                add(
                    HourlyForecastItem(
                        timeIso = iso,
                        hourLabel = hourPart,
                        temperatureC = temps.optDouble(i, 0.0).roundToInt(),
                        weatherCode = codes.optInt(i, 0),
                        isDay = isDays?.optInt(i, 1) == 1,
                        precipitationProb = probs?.optInt(i, 0) ?: 0
                    )
                )
            }
        }
    }

    private fun parseDailyForecast(dailyObj: JSONObject?): List<DailyForecastItem> {
        if (dailyObj == null) return emptyList()
        val dates = dailyObj.optJSONArray("time") ?: return emptyList()
        val highs = dailyObj.optJSONArray("temperature_2m_max") ?: return emptyList()
        val lows = dailyObj.optJSONArray("temperature_2m_min") ?: return emptyList()
        val codes = dailyObj.optJSONArray("weather_code") ?: return emptyList()
        val probs = dailyObj.optJSONArray("precipitation_probability_max")
        val sunrises = dailyObj.optJSONArray("sunrise")
        val sunsets = dailyObj.optJSONArray("sunset")

        return buildList {
            for (i in 0 until dates.length().coerceAtMost(5)) {
                val iso = dates.optString(i)
                add(
                    DailyForecastItem(
                        dateIso = iso,
                        dayLabel = formatShortDayLabel(iso, index = i),
                        weatherCode = codes.optInt(i, 0),
                        highC = highs.optDouble(i, 0.0).roundToInt(),
                        lowC = lows.optDouble(i, 0.0).roundToInt(),
                        precipitationProbMax = probs?.optInt(i, 0) ?: 0,
                        sunriseIso = sunrises?.optString(i, "") ?: "",
                        sunsetIso = sunsets?.optString(i, "") ?: ""
                    )
                )
            }
        }
    }

    private fun formatShortDayLabel(isoDate: String, index: Int): String {
        if (index == 0) return "Today"
        return runCatching {
            val parts = isoDate.split("-")
            val cal = java.util.Calendar.getInstance().apply {
                set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
            }
            java.text.SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
        }.getOrDefault(isoDate.takeLast(5))
    }

    companion object {
        fun formatTemp(tempC: Int, useFahrenheit: Boolean): Int =
            if (useFahrenheit) ((tempC * 9.0 / 5.0) + 32.0).roundToInt() else tempC

        fun formatTempString(tempC: Int, useFahrenheit: Boolean): String =
            "${formatTemp(tempC, useFahrenheit)}°"

        fun wmoCodeToCondition(code: Int): String = when (code) {
            0 -> "Clear sky"
            1 -> "Mainly clear"
            2 -> "Partly cloudy"
            3 -> "Overcast"
            45, 48 -> "Foggy"
            51, 53, 55 -> "Drizzle"
            56, 57 -> "Freezing drizzle"
            61, 63, 65 -> "Rain"
            66, 67 -> "Freezing rain"
            71, 73, 75, 77 -> "Snow"
            80, 81, 82 -> "Rain showers"
            85, 86 -> "Snow showers"
            95, 96, 99 -> "Thunderstorm"
            else -> "Fair"
        }
    }
}

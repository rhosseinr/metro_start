package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.weather.DailyForecastItem
import com.example.data.weather.HourlyForecastItem
import com.example.data.weather.OpenMeteoClient
import com.example.data.weather.WeatherSnapshot
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val WEATHER_TABULAR_NUMS = "tnum"

private enum class WeatherVisualKind {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY_DAY,
    PARTLY_CLOUDY_NIGHT,
    OVERCAST,
    FOG,
    RAIN,
    SNOW,
    STORM
}

private fun classifyWeather(code: Int, isDay: Boolean): WeatherVisualKind = when (code) {
    0, 1 -> if (isDay) WeatherVisualKind.CLEAR_DAY else WeatherVisualKind.CLEAR_NIGHT
    2 -> if (isDay) WeatherVisualKind.PARTLY_CLOUDY_DAY else WeatherVisualKind.PARTLY_CLOUDY_NIGHT
    3 -> WeatherVisualKind.OVERCAST
    45, 48 -> WeatherVisualKind.FOG
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherVisualKind.RAIN
    71, 73, 75, 77, 85, 86 -> WeatherVisualKind.SNOW
    95, 96, 99 -> WeatherVisualKind.STORM
    else -> if (isDay) WeatherVisualKind.PARTLY_CLOUDY_DAY else WeatherVisualKind.PARTLY_CLOUDY_NIGHT
}

/**
 * Subtle translucent sky atmosphere layered over the tile's accent/custom color
 * so live weather reads at a glance while honoring Windows transparency & glass mode.
 */
private fun Modifier.weatherAtmosphereBackdrop(
    code: Int,
    isDay: Boolean,
    isPerformanceMode: Boolean
): Modifier {
    if (isPerformanceMode) return this
    val kind = classifyWeather(code, isDay)
    return this.drawBehind {
        val (topTint, bottomTint) = when (kind) {
            WeatherVisualKind.CLEAR_DAY -> Color(0x55FFB84D) to Color(0x28000000)
            WeatherVisualKind.CLEAR_NIGHT -> Color(0x660B1538) to Color(0x4505091A)
            WeatherVisualKind.PARTLY_CLOUDY_DAY -> Color(0x40FFD27D) to Color(0x28000000)
            WeatherVisualKind.PARTLY_CLOUDY_NIGHT -> Color(0x58162244) to Color(0x3D090D1C)
            WeatherVisualKind.OVERCAST -> Color(0x366E7F91) to Color(0x34000000)
            WeatherVisualKind.FOG -> Color(0x3DCFD8DC) to Color(0x340A1018)
            WeatherVisualKind.RAIN -> Color(0x4D1E4F7A) to Color(0x44081A2E)
            WeatherVisualKind.SNOW -> Color(0x48D8ECFF) to Color(0x301B3654)
            WeatherVisualKind.STORM -> Color(0x661C1B38) to Color(0x52090817)
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(topTint, Color.Transparent, bottomTint)
            )
        )

        // Subtle atmospheric accents matching the live condition
        when (kind) {
            WeatherVisualKind.CLEAR_DAY -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x42FFE599), Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.14f),
                        radius = size.maxDimension * 0.55f
                    ),
                    center = Offset(size.width * 0.86f, size.height * 0.14f),
                    radius = size.maxDimension * 0.55f
                )
            }
            WeatherVisualKind.CLEAR_NIGHT, WeatherVisualKind.PARTLY_CLOUDY_NIGHT -> {
                val starCoords = listOf(
                    0.74f to 0.18f,
                    0.85f to 0.11f,
                    0.91f to 0.27f,
                    0.67f to 0.26f,
                    0.79f to 0.34f
                )
                starCoords.forEachIndexed { idx, (fx, fy) ->
                    drawCircle(
                        color = Color.White.copy(alpha = if (idx % 2 == 0) 0.52f else 0.30f),
                        radius = if (idx == 0) 2.2f else 1.5f,
                        center = Offset(size.width * fx, size.height * fy)
                    )
                }
            }
            WeatherVisualKind.RAIN, WeatherVisualKind.STORM -> {
                val streakColor = Color.White.copy(alpha = if (kind == WeatherVisualKind.STORM) 0.16f else 0.12f)
                val count = 6
                for (i in 0 until count) {
                    val x = size.width * (0.14f + i * 0.15f)
                    val y = size.height * (0.08f + (i % 3) * 0.26f)
                    drawLine(
                        color = streakColor,
                        start = Offset(x, y),
                        end = Offset(x - size.height * 0.08f, y + size.height * 0.18f),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                }
            }
            WeatherVisualKind.SNOW -> {
                val dots = listOf(
                    0.18f to 0.22f, 0.42f to 0.15f, 0.72f to 0.20f,
                    0.86f to 0.42f, 0.30f to 0.65f, 0.62f to 0.58f
                )
                dots.forEachIndexed { idx, (fx, fy) ->
                    drawCircle(
                        color = Color.White.copy(alpha = if (idx % 2 == 0) 0.34f else 0.20f),
                        radius = if (idx % 3 == 0) 3.0f else 2.0f,
                        center = Offset(size.width * fx, size.height * fy)
                    )
                }
            }
            WeatherVisualKind.FOG -> {
                for (i in 0..2) {
                    val y = size.height * (0.28f + i * 0.18f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.12f),
                        start = Offset(size.width * (0.08f + i * 0.06f), y),
                        end = Offset(size.width * (0.84f - i * 0.08f), y),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )
                }
            }
            else -> Unit
        }
    }
}

/**
 * Architectural Metro Weather Live Tile front face adapting cleanly across Small, Medium, Wide, and Large sizes.
 */
@Composable
fun WeatherTileFrontFace(
    tile: TileItem,
    payload: LiveTilePayload?,
    snapshot: WeatherSnapshot?,
    settings: LauncherSettings
) {
    val useFahrenheit = settings.weatherUseFahrenheit
    val code = snapshot?.weatherCode ?: 2
    val isDay = snapshot?.isDay ?: true
    val isFromLocation = snapshot?.isFromDeviceLocation ?: settings.weatherUseDeviceLocation
    val cityName = snapshot?.city ?: settings.weatherCity

    val tempText = snapshot?.let { OpenMeteoClient.formatTempString(it.temperatureC, useFahrenheit) }
        ?: payload?.title?.ifBlank { "--°" }
        ?: "--°"
    val conditionText = snapshot?.conditionLabel
        ?: payload?.body?.ifBlank { stringResource(R.string.weather_tile_tap_refresh) }
        ?: stringResource(R.string.weather_tile_tap_refresh)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .weatherAtmosphereBackdrop(
                code = code,
                isDay = isDay,
                isPerformanceMode = settings.performanceMode
            )
    ) {
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp
        val isVeryCompact = maxWidth < 52.dp || maxHeight < 52.dp
        val isWideCompact = maxWidth < 210.dp || maxHeight < 104.dp

        when (tile.size) {
            TileSize.SMALL -> WeatherSmallFace(
                tempText = tempText,
                code = code,
                isDay = isDay,
                isFromLocation = isFromLocation,
                isVeryCompact = isVeryCompact
            )

            TileSize.MEDIUM -> WeatherMediumFace(
                tempText = tempText,
                conditionText = conditionText,
                cityName = cityName,
                snapshot = snapshot,
                code = code,
                isDay = isDay,
                isFromLocation = isFromLocation,
                useFahrenheit = useFahrenheit,
                isCompact = isCompact
            )

            TileSize.WIDE, TileSize.FULL_WIDE -> WeatherWideFace(
                tempText = tempText,
                conditionText = conditionText,
                cityName = cityName,
                snapshot = snapshot,
                code = code,
                isDay = isDay,
                isFromLocation = isFromLocation,
                useFahrenheit = useFahrenheit,
                isCompact = isWideCompact
            )

            TileSize.LARGE, TileSize.FULL_LARGE -> WeatherLargeFace(
                tempText = tempText,
                conditionText = conditionText,
                cityName = cityName,
                snapshot = snapshot,
                code = code,
                isDay = isDay,
                isFromLocation = isFromLocation,
                useFahrenheit = useFahrenheit,
                isCompact = isWideCompact
            )
        }
    }
}

@Composable
private fun WeatherSmallFace(
    tempText: String,
    code: Int,
    isDay: Boolean,
    isFromLocation: Boolean,
    isVeryCompact: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isVeryCompact) 2.dp else 3.dp, vertical = if (isVeryCompact) 2.dp else 4.dp)
    ) {
        if (isFromLocation) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = stringResource(R.string.weather_location_badge_cd),
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(if (isVeryCompact) 7.dp else 10.dp)
            )
        }
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isVeryCompact) 1.dp else 2.dp)
        ) {
            WeatherConditionIcon(
                code = code,
                isDay = isDay,
                iconSize = if (isVeryCompact) 16.dp else 23.dp
            )
            Text(
                text = tempText,
                color = Color.White,
                style = TextStyle(
                    fontSize = if (isVeryCompact) 11.sp else 15.sp,
                    lineHeight = if (isVeryCompact) 12.sp else 16.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = WEATHER_TABULAR_NUMS
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WeatherMediumFace(
    tempText: String,
    conditionText: String,
    cityName: String,
    snapshot: WeatherSnapshot?,
    code: Int,
    isDay: Boolean,
    isFromLocation: Boolean,
    useFahrenheit: Boolean,
    isCompact: Boolean
) {
    val pad = if (isCompact) 6.dp else 10.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // City eyebrow with optional GPS location pin
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.5.dp)
        ) {
            if (isFromLocation) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = stringResource(R.string.weather_location_badge_cd),
                    tint = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.size(if (isCompact) 9.dp else 12.dp)
                )
            }
            Text(
                text = cityName,
                color = Color.White.copy(alpha = 0.90f),
                fontSize = if (isCompact) 9.sp else 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        // Temperature + custom weather icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = tempText,
                color = Color.White,
                style = TextStyle(
                    fontSize = if (isCompact) 22.sp else 36.sp,
                    lineHeight = if (isCompact) 23.sp else 37.sp,
                    fontWeight = FontWeight.Light,
                    fontFeatureSettings = WEATHER_TABULAR_NUMS,
                    letterSpacing = (-0.8).sp
                ),
                maxLines = 1
            )
            WeatherConditionIcon(
                code = code,
                isDay = isDay,
                iconSize = if (isCompact) 20.dp else 34.dp
            )
        }

        // Bottom condition + high/low
        Column(verticalArrangement = Arrangement.spacedBy(0.5.dp)) {
            Text(
                text = conditionText,
                color = Color.White,
                fontSize = if (isCompact) 8.5.sp else 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (snapshot != null) {
                val h = OpenMeteoClient.formatTempString(snapshot.highC, useFahrenheit)
                val l = OpenMeteoClient.formatTempString(snapshot.lowC, useFahrenheit)
                Text(
                    text = if (isCompact) "$l/$h" else "H:$h  L:$l",
                    color = Color.White.copy(alpha = 0.78f),
                    style = TextStyle(
                        fontSize = if (isCompact) 7.5.sp else 10.sp,
                        fontFeatureSettings = WEATHER_TABULAR_NUMS
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun WeatherWideFace(
    tempText: String,
    conditionText: String,
    cityName: String,
    snapshot: WeatherSnapshot?,
    code: Int,
    isDay: Boolean,
    isFromLocation: Boolean,
    useFahrenheit: Boolean,
    isCompact: Boolean
) {
    val pad = if (isCompact) 6.dp else 12.dp
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Hero Column: City + Icon + Monumental Temp + Condition
        Column(
            modifier = Modifier
                .weight(0.92f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.5.dp)
            ) {
                if (isFromLocation) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = stringResource(R.string.weather_location_badge_cd),
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(if (isCompact) 9.dp else 12.dp)
                    )
                }
                Text(
                    text = cityName,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = if (isCompact) 9.sp else 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 8.dp)
            ) {
                WeatherConditionIcon(
                    code = code,
                    isDay = isDay,
                    iconSize = if (isCompact) 18.dp else 36.dp
                )
                Text(
                    text = tempText,
                    color = Color.White,
                    style = TextStyle(
                        fontSize = if (isCompact) 22.sp else 40.sp,
                        lineHeight = if (isCompact) 23.sp else 40.sp,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = WEATHER_TABULAR_NUMS,
                        letterSpacing = if (isCompact) (-0.8).sp else (-1.2).sp
                    ),
                    maxLines = 1
                )
            }

            Column {
                Text(
                    text = conditionText,
                    color = Color.White,
                    fontSize = if (isCompact) 8.5.sp else 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (snapshot != null && !isCompact) {
                    val feels = OpenMeteoClient.formatTempString(snapshot.apparentTempC, useFahrenheit)
                    Text(
                        text = stringResource(R.string.weather_feels_like_short, feels),
                        color = Color.White.copy(alpha = 0.72f),
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontFeatureSettings = WEATHER_TABULAR_NUMS
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        // Architectural vertical divider
        Box(
            modifier = Modifier
                .padding(horizontal = if (isCompact) 5.dp else 10.dp, vertical = 3.dp)
                .width(1.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.22f))
        )

        // Right Forecast & Telemetry Column
        Column(
            modifier = Modifier
                .weight(1.08f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (snapshot != null) {
                val highStr = OpenMeteoClient.formatTempString(snapshot.highC, useFahrenheit)
                val lowStr = OpenMeteoClient.formatTempString(snapshot.lowC, useFahrenheit)
                Column(verticalArrangement = Arrangement.spacedBy(if (isCompact) 2.5.dp else 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isCompact) lowStr else "L:$lowStr",
                            color = Color.White.copy(alpha = 0.75f),
                            style = TextStyle(
                                fontSize = if (isCompact) 8.sp else 10.sp,
                                fontFeatureSettings = WEATHER_TABULAR_NUMS
                            )
                        )
                        TempRangeBar(
                            low = snapshot.lowC,
                            high = snapshot.highC,
                            globalLow = snapshot.lowC,
                            globalHigh = snapshot.highC,
                            current = snapshot.temperatureC,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = if (isCompact) 4.dp else 6.dp)
                                .height(if (isCompact) 3.dp else 4.dp)
                        )
                        Text(
                            text = if (isCompact) highStr else "H:$highStr",
                            color = Color.White,
                            style = TextStyle(
                                fontSize = if (isCompact) 8.sp else 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = WEATHER_TABULAR_NUMS
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WeatherMetricChip(
                            icon = Icons.Default.WaterDrop,
                            value = "${snapshot.humidityPercent}%",
                            isCompact = isCompact
                        )
                        WeatherMetricChip(
                            icon = Icons.Default.Air,
                            value = if (isCompact) "${snapshot.windSpeedKmh}" else "${snapshot.windSpeedKmh} km/h",
                            isCompact = isCompact
                        )
                    }
                }

                // Compact hourly strip (3 slots in 4-col compact mode so nothing collides)
                val previewHours = snapshot.hourly.take(if (isCompact) 3 else 4)
                if (previewHours.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        previewHours.forEach { hr ->
                            MiniHourlySlot(
                                item = hr,
                                useFahrenheit = useFahrenheit,
                                isCompact = isCompact
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.weather_tile_tap_refresh),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = if (isCompact) 10.sp else 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Open-Meteo",
                        color = Color.White.copy(alpha = 0.60f),
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherLargeFace(
    tempText: String,
    conditionText: String,
    cityName: String,
    snapshot: WeatherSnapshot?,
    code: Int,
    isDay: Boolean,
    isFromLocation: Boolean,
    useFahrenheit: Boolean,
    isCompact: Boolean
) {
    val pad = if (isCompact) 7.dp else 13.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header row: City + updated time badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (isFromLocation) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = stringResource(R.string.weather_location_badge_cd),
                        tint = Color.White,
                        modifier = Modifier.size(if (isCompact) 11.dp else 14.dp)
                    )
                }
                Text(
                    text = cityName,
                    color = Color.White,
                    fontSize = if (isCompact) 11.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (snapshot != null) {
                val updatedStr = remember(snapshot.fetchedAtMillis) {
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(snapshot.fetchedAtMillis))
                }
                Text(
                    text = updatedStr,
                    color = Color.White.copy(alpha = 0.68f),
                    style = TextStyle(
                        fontSize = if (isCompact) 8.5.sp else 10.5.sp,
                        fontFeatureSettings = WEATHER_TABULAR_NUMS
                    )
                )
            }
        }

        // Hero temp & condition icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = tempText,
                    color = Color.White,
                    style = TextStyle(
                        fontSize = if (isCompact) 32.sp else 54.sp,
                        lineHeight = if (isCompact) 33.sp else 55.sp,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = WEATHER_TABULAR_NUMS,
                        letterSpacing = if (isCompact) (-1.2).sp else (-1.6).sp
                    ),
                    maxLines = 1
                )
                Text(
                    text = conditionText,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = if (isCompact) 10.sp else 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
            WeatherConditionIcon(
                code = code,
                isDay = isDay,
                iconSize = if (isCompact) 34.dp else 58.dp
            )
        }

        // Telemetry row
        if (snapshot != null) {
            val feels = OpenMeteoClient.formatTempString(snapshot.apparentTempC, useFahrenheit)
            val highStr = OpenMeteoClient.formatTempString(snapshot.highC, useFahrenheit)
            val lowStr = OpenMeteoClient.formatTempString(snapshot.lowC, useFahrenheit)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = if (isCompact) 6.dp else 8.dp, vertical = if (isCompact) 3.dp else 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isCompact) {
                    Text(
                        text = stringResource(R.string.weather_feels_like_short, feels),
                        color = Color.White.copy(alpha = 0.90f),
                        style = TextStyle(
                            fontSize = 10.5.sp,
                            fontFeatureSettings = WEATHER_TABULAR_NUMS
                        )
                    )
                }
                WeatherMetricChip(
                    icon = Icons.Default.WaterDrop,
                    value = "${snapshot.humidityPercent}%",
                    isCompact = isCompact
                )
                WeatherMetricChip(
                    icon = Icons.Default.Air,
                    value = if (isCompact) "${snapshot.windSpeedKmh}" else "${snapshot.windSpeedKmh} km/h",
                    isCompact = isCompact
                )
                Text(
                    text = "$lowStr/$highStr",
                    color = Color.White,
                    style = TextStyle(
                        fontSize = if (isCompact) 8.5.sp else 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = WEATHER_TABULAR_NUMS
                    )
                )
            }

            // Hourly Forecast Strip
            if (snapshot.hourly.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    snapshot.hourly.take(if (isCompact) 4 else 5).forEach { hr ->
                        MiniHourlySlot(
                            item = hr,
                            useFahrenheit = useFahrenheit,
                            isCompact = isCompact,
                            showRainChance = !isCompact
                        )
                    }
                }
            }

            // Hairline divider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.20f))
            )

            // Daily Forecast List
            val days = snapshot.daily.take(if (isCompact) 3 else 4)
            if (days.isNotEmpty()) {
                val globalMin = days.minOf { it.lowC }
                val globalMax = days.maxOf { it.highC }.coerceAtLeast(globalMin + 1)
                Column(verticalArrangement = Arrangement.spacedBy(if (isCompact) 2.dp else 5.dp)) {
                    days.forEach { day ->
                        DailyForecastRow(
                            item = day,
                            globalLow = globalMin,
                            globalHigh = globalMax,
                            useFahrenheit = useFahrenheit,
                            isCompact = isCompact
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dedicated Weather Live Tile Back Face displayed during 3D flip / slide transitions.
 */
@Composable
fun WeatherForecastBackFace(
    tile: TileItem,
    payload: LiveTilePayload?,
    snapshot: WeatherSnapshot?,
    settings: LauncherSettings
) {
    val useFahrenheit = settings.weatherUseFahrenheit
    val code = snapshot?.weatherCode ?: 2
    val isDay = snapshot?.isDay ?: true

    if (tile.size == TileSize.SMALL) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .weatherAtmosphereBackdrop(code, isDay, settings.performanceMode)
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (snapshot?.city ?: settings.weatherCity).take(6),
                color = Color.White,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .weatherAtmosphereBackdrop(code, isDay, settings.performanceMode)
    ) {
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp ||
            ((tile.size == TileSize.WIDE || tile.size == TileSize.LARGE) && (maxWidth < 210.dp || maxHeight < 104.dp))
        val pad = if (isCompact) 6.dp else 12.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (snapshot?.isFromDeviceLocation == true || settings.weatherUseDeviceLocation) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = stringResource(R.string.weather_location_badge_cd),
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(if (isCompact) 10.dp else 12.dp)
                        )
                    }
                    Text(
                        text = if (tile.size == TileSize.MEDIUM) {
                            stringResource(R.string.weather_back_next_hours)
                        } else {
                            stringResource(R.string.weather_back_forecast)
                        },
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = if (isCompact) 8.5.sp else 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.7.sp,
                        maxLines = 1
                    )
                }
                Text(
                    text = snapshot?.city ?: settings.weatherCity,
                    color = Color.White,
                    fontSize = if (isCompact) 9.sp else 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (snapshot == null) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = payload?.body ?: settings.weatherCity,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = payload?.subtitle ?: stringResource(R.string.weather_tile_tap_refresh),
                        color = Color.White.copy(alpha = 0.76f),
                        fontSize = 11.sp
                    )
                }
            } else {
                when (tile.size) {
                    TileSize.MEDIUM -> {
                        val hrs = snapshot.hourly.take(3)
                        if (hrs.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                hrs.forEach { hr ->
                                    MiniHourlySlot(
                                        item = hr,
                                        useFahrenheit = useFahrenheit,
                                        isCompact = isCompact
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            WeatherMetricChip(
                                icon = Icons.Default.WaterDrop,
                                value = "${snapshot.humidityPercent}%",
                                isCompact = isCompact
                            )
                            WeatherMetricChip(
                                icon = Icons.Default.Air,
                                value = "${snapshot.windSpeedKmh} km/h",
                                isCompact = isCompact
                            )
                        }
                    }

                    TileSize.WIDE, TileSize.FULL_WIDE -> {
                        val days = snapshot.daily.take(4)
                        val globalMin = days.minOfOrNull { it.lowC } ?: snapshot.lowC
                        val globalMax = (days.maxOfOrNull { it.highC } ?: snapshot.highC).coerceAtLeast(globalMin + 1)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.SpaceEvenly
                        ) {
                            days.forEach { day ->
                                DailyForecastRow(
                                    item = day,
                                    globalLow = globalMin,
                                    globalHigh = globalMax,
                                    useFahrenheit = useFahrenheit,
                                    isCompact = isCompact
                                )
                            }
                        }
                    }

                    TileSize.LARGE, TileSize.FULL_LARGE -> {
                        val today = snapshot.daily.firstOrNull()
                        val sunrise = today?.sunriseIso?.substringAfter("T", "")?.take(5).orEmpty()
                        val sunset = today?.sunsetIso?.substringAfter("T", "")?.take(5).orEmpty()
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 8.dp)
                            ) {
                                WeatherDetailStatCard(
                                    label = stringResource(R.string.weather_stat_feels_like),
                                    value = OpenMeteoClient.formatTempString(snapshot.apparentTempC, useFahrenheit),
                                    isCompact = isCompact,
                                    modifier = Modifier.weight(1f)
                                )
                                WeatherDetailStatCard(
                                    label = stringResource(R.string.weather_stat_humidity),
                                    value = "${snapshot.humidityPercent}%",
                                    isCompact = isCompact,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 8.dp)
                            ) {
                                WeatherDetailStatCard(
                                    label = stringResource(R.string.weather_stat_wind),
                                    value = if (isCompact) "${snapshot.windSpeedKmh} km/h" else "${snapshot.windSpeedKmh} km/h",
                                    isCompact = isCompact,
                                    modifier = Modifier.weight(1f)
                                )
                                WeatherDetailStatCard(
                                    label = stringResource(R.string.weather_stat_precip),
                                    value = String.format(Locale.US, "%.1f mm", snapshot.precipitationMm),
                                    isCompact = isCompact,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (sunrise.isNotBlank() && sunset.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .padding(
                                            horizontal = if (isCompact) 6.dp else 10.dp,
                                            vertical = if (isCompact) 5.dp else 8.dp
                                        ),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 3.dp else 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.WbTwilight,
                                            contentDescription = null,
                                            tint = Color(0xFFFFD670),
                                            modifier = Modifier.size(if (isCompact) 12.dp else 16.dp)
                                        )
                                        Text(
                                            text = if (isCompact) sunrise else "Sunrise $sunrise",
                                            color = Color.White,
                                            style = TextStyle(
                                                fontSize = if (isCompact) 9.sp else 11.sp,
                                                fontFeatureSettings = WEATHER_TABULAR_NUMS
                                            )
                                        )
                                    }
                                    Text(
                                        text = if (isCompact) sunset else "Sunset $sunset",
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = TextStyle(
                                            fontSize = if (isCompact) 9.sp else 11.sp,
                                            fontFeatureSettings = WEATHER_TABULAR_NUMS
                                        )
                                    )
                                }
                            }
                        }
                    }

                    TileSize.SMALL -> Unit
                }
            }
        }
    }
}

@Composable
private fun MiniHourlySlot(
    item: HourlyForecastItem,
    useFahrenheit: Boolean,
    isCompact: Boolean,
    showRainChance: Boolean = false
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = item.hourLabel.take(2),
            color = Color.White.copy(alpha = 0.72f),
            style = TextStyle(
                fontSize = if (isCompact) 8.sp else 9.5.sp,
                fontFeatureSettings = WEATHER_TABULAR_NUMS
            ),
            maxLines = 1
        )
        WeatherConditionIcon(
            code = item.weatherCode,
            isDay = item.isDay,
            iconSize = if (isCompact) 14.dp else 17.dp
        )
        Text(
            text = OpenMeteoClient.formatTempString(item.temperatureC, useFahrenheit),
            color = Color.White,
            style = TextStyle(
                fontSize = if (isCompact) 8.5.sp else 10.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = WEATHER_TABULAR_NUMS
            ),
            maxLines = 1
        )
        if (showRainChance && item.precipitationProb >= 15) {
            Text(
                text = "${item.precipitationProb}%",
                color = Color(0xFFB3E5FC),
                style = TextStyle(
                    fontSize = 7.5.sp,
                    fontFeatureSettings = WEATHER_TABULAR_NUMS
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DailyForecastRow(
    item: DailyForecastItem,
    globalLow: Int,
    globalHigh: Int,
    useFahrenheit: Boolean,
    isCompact: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 3.5.dp else 6.dp)
    ) {
        Text(
            text = if (isCompact) item.dayLabel.take(3) else item.dayLabel,
            color = Color.White.copy(alpha = 0.90f),
            fontSize = if (isCompact) 8.sp else 10.5.sp,
            fontWeight = if (item.dayLabel == "Today") FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier.width(if (isCompact) 26.dp else 38.dp)
        )
        WeatherConditionIcon(
            code = item.weatherCode,
            isDay = true,
            iconSize = if (isCompact) 11.dp else 15.dp
        )
        Text(
            text = OpenMeteoClient.formatTempString(item.lowC, useFahrenheit),
            color = Color.White.copy(alpha = 0.70f),
            style = TextStyle(
                fontSize = if (isCompact) 8.sp else 10.sp,
                fontFeatureSettings = WEATHER_TABULAR_NUMS
            ),
            modifier = Modifier.width(if (isCompact) 18.dp else 24.dp)
        )
        TempRangeBar(
            low = item.lowC,
            high = item.highC,
            globalLow = globalLow,
            globalHigh = globalHigh,
            current = null,
            modifier = Modifier
                .weight(1f)
                .height(if (isCompact) 3.dp else 3.5.dp)
        )
        Text(
            text = OpenMeteoClient.formatTempString(item.highC, useFahrenheit),
            color = Color.White,
            style = TextStyle(
                fontSize = if (isCompact) 8.sp else 10.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = WEATHER_TABULAR_NUMS
            ),
            modifier = Modifier.width(if (isCompact) 18.dp else 24.dp)
        )
    }
}

@Composable
private fun TempRangeBar(
    low: Int,
    high: Int,
    globalLow: Int,
    globalHigh: Int,
    current: Int?,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val span = (globalHigh - globalLow).coerceAtLeast(1).toFloat()
        val startFrac = ((low - globalLow) / span).coerceIn(0f, 1f)
        val endFrac = ((high - globalLow) / span).coerceIn(startFrac + 0.08f, 1f)
        val r = size.height / 2f

        // Track
        drawRoundRect(
            color = Color.White.copy(alpha = 0.20f),
            cornerRadius = CornerRadius(r, r)
        )
        // Active temperature range
        val startX = size.width * startFrac
        val endX = size.width * endFrac
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF90CAF9), Color(0xFFFFD54F), Color(0xFFFFAB40)),
                startX = 0f,
                endX = size.width
            ),
            topLeft = Offset(startX, 0f),
            size = Size((endX - startX).coerceAtLeast(size.height), size.height),
            cornerRadius = CornerRadius(r, r)
        )
        // Current temp marker dot
        if (current != null) {
            val curFrac = ((current - globalLow) / span).coerceIn(0f, 1f)
            drawCircle(
                color = Color.White,
                radius = (size.height * 0.85f).coerceAtLeast(3f),
                center = Offset(size.width * curFrac, size.height / 2f)
            )
        }
    }
}

@Composable
private fun WeatherMetricChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    isCompact: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(if (isCompact) 10.dp else 11.5.dp)
        )
        Text(
            text = value,
            color = Color.White.copy(alpha = 0.88f),
            style = TextStyle(
                fontSize = if (isCompact) 8.5.sp else 10.sp,
                fontFeatureSettings = WEATHER_TABULAR_NUMS
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun WeatherDetailStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false
) {
    Column(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.14f))
            .padding(
                horizontal = if (isCompact) 6.dp else 10.dp,
                vertical = if (isCompact) 5.dp else 9.dp
            ),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 1.dp else 2.dp)
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.70f),
            fontSize = if (isCompact) 7.5.sp else 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = Color.White,
            style = TextStyle(
                fontSize = if (isCompact) 13.5.sp else 18.sp,
                fontWeight = FontWeight.Light,
                fontFeatureSettings = WEATHER_TABULAR_NUMS
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Clean Metro-style Canvas weather condition icon supporting WMO codes + Day/Night.
 */
@Composable
fun WeatherConditionIcon(
    code: Int,
    isDay: Boolean,
    iconSize: Dp,
    modifier: Modifier = Modifier
) {
    val kind = remember(code, isDay) { classifyWeather(code, isDay) }
    Canvas(modifier = modifier.size(iconSize)) {
        val w = size.width
        val h = size.height
        val sunColor = Color(0xFFFFD54F)
        val moonColor = Color(0xFFE3F2FD)
        val cloudLight = Color.White
        val cloudBack = Color.White.copy(alpha = 0.78f)
        val rainColor = Color(0xFF90CAF9)

        when (kind) {
            WeatherVisualKind.CLEAR_DAY -> {
                drawSun(center = Offset(w * 0.5f, h * 0.5f), radius = w * 0.24f, rayOuter = w * 0.44f, color = sunColor)
            }
            WeatherVisualKind.CLEAR_NIGHT -> {
                drawCrescentMoon(center = Offset(w * 0.5f, h * 0.52f), radius = w * 0.30f, color = moonColor)
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = w * 0.045f, center = Offset(w * 0.76f, h * 0.24f))
            }
            WeatherVisualKind.PARTLY_CLOUDY_DAY -> {
                drawSun(center = Offset(w * 0.64f, h * 0.32f), radius = w * 0.16f, rayOuter = w * 0.28f, color = sunColor)
                drawFlatCloud(offsetY = h * 0.26f, scale = 0.88f, color = cloudLight)
            }
            WeatherVisualKind.PARTLY_CLOUDY_NIGHT -> {
                drawCrescentMoon(center = Offset(w * 0.66f, h * 0.30f), radius = w * 0.19f, color = moonColor)
                drawFlatCloud(offsetY = h * 0.26f, scale = 0.88f, color = cloudLight)
            }
            WeatherVisualKind.OVERCAST -> {
                drawFlatCloud(offsetY = h * 0.08f, offsetX = w * 0.10f, scale = 0.74f, color = cloudBack)
                drawFlatCloud(offsetY = h * 0.24f, scale = 0.90f, color = cloudLight)
            }
            WeatherVisualKind.FOG -> {
                drawFlatCloud(offsetY = h * 0.06f, scale = 0.84f, color = cloudLight)
                val stroke = (h * 0.08f).coerceAtLeast(2f)
                drawLine(Color.White.copy(alpha = 0.82f), Offset(w * 0.12f, h * 0.72f), Offset(w * 0.88f, h * 0.72f), stroke, StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.60f), Offset(w * 0.22f, h * 0.88f), Offset(w * 0.78f, h * 0.88f), stroke, StrokeCap.Round)
            }
            WeatherVisualKind.RAIN -> {
                drawFlatCloud(offsetY = h * 0.04f, scale = 0.86f, color = cloudLight)
                val dropStroke = (w * 0.075f).coerceAtLeast(2f)
                listOf(0.28f, 0.50f, 0.72f).forEachIndexed { idx, fx ->
                    val topY = if (idx == 1) h * 0.68f else h * 0.65f
                    drawLine(
                        color = rainColor,
                        start = Offset(w * fx, topY),
                        end = Offset(w * (fx - 0.08f), topY + h * 0.22f),
                        strokeWidth = dropStroke,
                        cap = StrokeCap.Round
                    )
                }
            }
            WeatherVisualKind.SNOW -> {
                drawFlatCloud(offsetY = h * 0.04f, scale = 0.86f, color = cloudLight)
                val r = (w * 0.065f).coerceAtLeast(2f)
                drawCircle(Color.White, r, Offset(w * 0.28f, h * 0.76f))
                drawCircle(Color.White.copy(alpha = 0.85f), r, Offset(w * 0.50f, h * 0.86f))
                drawCircle(Color.White, r, Offset(w * 0.72f, h * 0.75f))
            }
            WeatherVisualKind.STORM -> {
                drawFlatCloud(offsetY = h * 0.02f, scale = 0.86f, color = cloudBack)
                val bolt = Path().apply {
                    moveTo(w * 0.55f, h * 0.54f)
                    lineTo(w * 0.38f, h * 0.76f)
                    lineTo(w * 0.52f, h * 0.76f)
                    lineTo(w * 0.43f, h * 0.96f)
                    lineTo(w * 0.66f, h * 0.70f)
                    lineTo(w * 0.52f, h * 0.70f)
                    close()
                }
                drawPath(path = bolt, color = sunColor)
            }
        }
    }
}

private fun DrawScope.drawSun(
    center: Offset,
    radius: Float,
    rayOuter: Float,
    color: Color
) {
    val rayInner = radius * 1.28f
    val rayWidth = (size.minDimension * 0.065f).coerceAtLeast(1.8f)
    for (i in 0 until 8) {
        val angle = (i * 45.0) * (PI / 180.0)
        drawLine(
            color = color,
            start = Offset(
                center.x + (cos(angle) * rayInner).toFloat(),
                center.y + (sin(angle) * rayInner).toFloat()
            ),
            end = Offset(
                center.x + (cos(angle) * rayOuter).toFloat(),
                center.y + (sin(angle) * rayOuter).toFloat()
            ),
            strokeWidth = rayWidth,
            cap = StrokeCap.Round
        )
    }
    drawCircle(color = color, radius = radius, center = center)
}

private fun DrawScope.drawCrescentMoon(
    center: Offset,
    radius: Float,
    color: Color
) {
    val outer = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = center.x - radius,
                top = center.y - radius,
                right = center.x + radius,
                bottom = center.y + radius
            )
        )
    }
    val cutout = Path().apply {
        val cx = center.x + radius * 0.40f
        val cy = center.y - radius * 0.28f
        val r = radius * 0.85f
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = cx - r,
                top = cy - r,
                right = cx + r,
                bottom = cy + r
            )
        )
    }
    val crescent = Path.combine(
        operation = androidx.compose.ui.graphics.PathOperation.Difference,
        path1 = outer,
        path2 = cutout
    )
    drawPath(path = crescent, color = color)
}

private fun DrawScope.drawFlatCloud(
    offsetY: Float,
    offsetX: Float = 0f,
    scale: Float = 1f,
    color: Color
) {
    val w = size.width * scale
    val h = size.height * scale
    val left = (size.width - w) * 0.42f + offsetX
    val baseY = offsetY + h * 0.62f
    val pillH = h * 0.30f

    drawRoundRect(
        color = color,
        topLeft = Offset(left + w * 0.04f, baseY - pillH),
        size = Size(w * 0.92f, pillH),
        cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
    )
    drawCircle(
        color = color,
        radius = w * 0.24f,
        center = Offset(left + w * 0.42f, baseY - pillH * 1.05f)
    )
    drawCircle(
        color = color,
        radius = w * 0.17f,
        center = Offset(left + w * 0.68f, baseY - pillH * 0.82f)
    )
}

package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.weather.CitySearchResult
import com.example.data.weather.OpenMeteoClient
import com.example.data.weather.WeatherSnapshot
import com.example.domain.model.LauncherSettings
import com.example.ui.components.WeatherConditionIcon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class WeatherCityPresetItem(val name: String, val lat: Double, val lon: Double)

private val defaultWeatherCityPresets = listOf(
    WeatherCityPresetItem("Tehran", 35.6892, 51.3890),
    WeatherCityPresetItem("Seattle", 47.6062, -122.3321),
    WeatherCityPresetItem("New York", 40.7128, -74.0060),
    WeatherCityPresetItem("London", 51.5074, -0.1278),
    WeatherCityPresetItem("Berlin", 52.5200, 13.4050),
    WeatherCityPresetItem("Tokyo", 35.6762, 139.6503)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeatherTileSettingsSection(
    settings: LauncherSettings,
    context: Context,
    accent: Color,
    weatherSnapshot: WeatherSnapshot?,
    hasLocationPermission: Boolean,
    isLocationServiceEnabled: Boolean,
    isRefreshingWeather: Boolean,
    citySearchResults: List<CitySearchResult>,
    isSearchingCities: Boolean,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onUpdateWeatherCity: (String, Double, Double) -> Unit,
    onToggleUseDeviceLocation: (Boolean) -> Unit,
    onDetectLocationNow: () -> Unit,
    onRefreshWeatherNow: () -> Unit,
    onSearchCities: (String) -> Unit,
    onClearCitySearch: () -> Unit
) {
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF111111) else Color.White
    var cityQuery by remember { mutableStateOf("") }
    var searchSubmitted by remember { mutableStateOf(false) }

    // Live Preview Banner Card
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(accent.copy(alpha = 0.90f), RectangleShape)
            .border(1.dp, Color.White.copy(alpha = 0.18f), RectangleShape)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WeatherConditionIcon(
            code = weatherSnapshot?.weatherCode ?: 2,
            isDay = weatherSnapshot?.isDay ?: true,
            iconSize = 42.dp
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (settings.weatherUseDeviceLocation || weatherSnapshot?.isFromDeviceLocation == true) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = stringResource(R.string.weather_location_badge_cd),
                        tint = onAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = weatherSnapshot?.city ?: settings.weatherCity,
                    color = onAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (weatherSnapshot != null) {
                    val temp = OpenMeteoClient.formatTempString(weatherSnapshot.temperatureC, settings.weatherUseFahrenheit)
                    val h = OpenMeteoClient.formatTempString(weatherSnapshot.highC, settings.weatherUseFahrenheit)
                    val l = OpenMeteoClient.formatTempString(weatherSnapshot.lowC, settings.weatherUseFahrenheit)
                    "$temp · ${weatherSnapshot.conditionLabel} · H:$h L:$l"
                } else {
                    stringResource(R.string.weather_tile_tap_refresh)
                },
                color = onAccent.copy(alpha = 0.92f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sourceText = if (settings.weatherUseDeviceLocation) {
                stringResource(R.string.weather_source_gps)
            } else {
                stringResource(R.string.weather_source_manual)
            }
            val updatedPart = weatherSnapshot?.let {
                " · " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.fetchedAtMillis))
            }.orEmpty()
            Text(
                text = "$sourceText$updatedPart",
                color = onAccent.copy(alpha = 0.72f),
                fontSize = 11.sp,
                maxLines = 1
            )
        }
        IconButton(
            onClick = onRefreshWeatherNow,
            enabled = !isRefreshingWeather,
            modifier = Modifier.testTag("weather_refresh_button")
        ) {
            if (isRefreshingWeather) {
                CircularProgressIndicator(
                    color = onAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.weather_refresh_button),
                    tint = onAccent
                )
            }
        }
    }

    // Location-based Weather Section
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MetroToggleRow(
            title = stringResource(R.string.weather_use_location_title),
            subtitle = stringResource(R.string.weather_use_location_subtitle),
            checked = settings.weatherUseDeviceLocation,
            onCheckedChange = onToggleUseDeviceLocation,
            testTag = "weather_use_location_toggle"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(accent, RectangleShape)
            .clickable(enabled = !isRefreshingWeather) { onDetectLocationNow() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("weather_detect_location_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.MyLocation,
            contentDescription = null,
            tint = onAccent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isRefreshingWeather) {
                stringResource(R.string.weather_refreshing)
            } else {
                stringResource(R.string.weather_detect_location_button)
            },
            color = onAccent,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }

    if (settings.weatherUseDeviceLocation && !hasLocationPermission) {
        Text(
            text = stringResource(R.string.weather_permission_denied_hint),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
    if (settings.weatherUseDeviceLocation && hasLocationPermission && !isLocationServiceEnabled) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.weather_location_disabled_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                    .border(1.dp, accent, RectangleShape)
                    .clickable {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.weather_open_location_settings),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
    }

    // Temperature unit selector
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.weather_unit_title),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        listOf(false to R.string.weather_unit_celsius, true to R.string.weather_unit_fahrenheit)
            .forEach { (isF, labelRes) ->
                val active = settings.weatherUseFahrenheit == isF
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .background(
                            if (active) accent else MaterialTheme.colorScheme.surfaceVariant,
                            RectangleShape
                        )
                        .border(
                            1.dp,
                            if (active) accent else MaterialTheme.colorScheme.outline,
                            RectangleShape
                        )
                        .clickable {
                            onUpdateSettings { it.copy(weatherUseFahrenheit = isF) }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag(if (isF) "weather_unit_f" else "weather_unit_c"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(labelRes),
                        color = if (active) onAccent else MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
    }
    }

    // Global City Search powered by Open-Meteo Geocoding
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.weather_search_hint),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
            .border(1.5.dp, MaterialTheme.colorScheme.outline, RectangleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RectangleShape)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f).padding(vertical = 12.dp)) {
            if (cityQuery.isEmpty()) {
                Text(
                    text = stringResource(R.string.weather_search_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp
                )
            }
            BasicTextField(
                value = cityQuery,
                onValueChange = {
                    cityQuery = it
                    if (it.isBlank()) {
                        searchSubmitted = false
                        onClearCitySearch()
                    }
                },
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 14.sp
                ),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (cityQuery.trim().length >= 2) {
                            searchSubmitted = true
                            onSearchCities(cityQuery)
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_city_search_input")
            )
        }
        if (cityQuery.isNotEmpty()) {
            IconButton(
                onClick = {
                    cityQuery = ""
                    searchSubmitted = false
                    onClearCitySearch()
                }
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.clear_search),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        IconButton(
            onClick = {
                if (cityQuery.trim().length >= 2) {
                    searchSubmitted = true
                    onSearchCities(cityQuery)
                }
            },
            modifier = Modifier
                .background(accent, RectangleShape)
                .testTag("weather_city_search_button")
        ) {
            if (isSearchingCities) {
                CircularProgressIndicator(
                    color = onAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.weather_search_button),
                    tint = onAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (citySearchResults.isNotEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RectangleShape),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            citySearchResults.forEach { result ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                        .clickable {
                            onUpdateWeatherCity(result.name, result.latitude, result.longitude)
                            cityQuery = ""
                            searchSubmitted = false
                            onClearCitySearch()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = result.name,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (result.regionLabel.isNotBlank()) {
                            Text(
                                text = result.regionLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    } else if (searchSubmitted && !isSearchingCities && cityQuery.trim().length >= 2) {
        Text(
            text = stringResource(R.string.weather_search_no_results),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
    }
    }

    // Quick preset cities
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.weather_preset_cities_title),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        defaultWeatherCityPresets.forEach { preset ->
            val active = !settings.weatherUseDeviceLocation && settings.weatherCity == preset.name
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .background(
                        if (active) accent else MaterialTheme.colorScheme.surfaceVariant,
                        RectangleShape
                    )
                    .border(
                        1.dp,
                        if (active) accent else MaterialTheme.colorScheme.outline,
                        RectangleShape
                    )
                    .clickable { onUpdateWeatherCity(preset.name, preset.lat, preset.lon) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = preset.name,
                    color = if (active) onAccent else MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }

    Text(
        text = "Powered by Open-Meteo (free, open, no API key). Updates periodically on network connection or when you tap the Weather tile.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        lineHeight = 18.sp
    )
    }
}

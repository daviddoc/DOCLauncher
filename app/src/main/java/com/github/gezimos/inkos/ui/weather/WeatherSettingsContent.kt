package com.github.gezimos.inkos.ui.weather

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.github.gezimos.common.showShortToast
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.data.Constants
import com.github.gezimos.inkos.data.Prefs
import com.github.gezimos.inkos.data.weather.SavedCity
import com.github.gezimos.inkos.data.weather.TemperatureUnit
import com.github.gezimos.inkos.data.weather.WeatherProvider
import com.github.gezimos.inkos.data.weather.WeatherRepository
import com.github.gezimos.inkos.data.weather.WindSpeedUnit
import com.github.gezimos.inkos.helper.sync.BackgroundSyncScheduler
import com.github.gezimos.inkos.style.SettingsTheme
import com.github.gezimos.inkos.style.Theme
import com.github.gezimos.inkos.ui.compose.SettingsComposable.SettingsSelect
import com.github.gezimos.inkos.ui.compose.SettingsComposable.SettingsSwitch
import com.github.gezimos.inkos.ui.dialogs.ComposeBottomSheetHost
import com.github.gezimos.inkos.ui.dialogs.SheetTitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WeatherSettingsContent(
    activity: Activity,
    fontSize: TextUnit,
    onOpenWeatherNow: () -> Unit
) {
    val context = LocalContext.current
    val titleFontSize = if (fontSize.isSpecified) (fontSize.value * 1.5).sp else fontSize
    val repository = remember(context) { WeatherRepository(context.applicationContext) }
    val prefs = remember(context) { Prefs(context.applicationContext) }
    val ink = Theme.colors.text
    val bg = Theme.colors.background

    var cities by remember { mutableStateOf(repository.getSavedCities()) }
    var activeCityId by remember { mutableStateOf(repository.getActiveCityId()) }
    var selectedProvider by remember { mutableStateOf(repository.getProvider()) }
    var tempUnit by remember { mutableStateOf(repository.getTemperatureUnit()) }
    var windUnit by remember { mutableStateOf(repository.getWindSpeedUnit()) }
    var showAirQuality by remember { mutableStateOf(repository.isShowAirQuality()) }
    var showSunMoon by remember { mutableStateOf(repository.isShowSunMoon()) }
    var showDateWeather by remember { mutableStateOf(prefs.showDateWeather) }
    var backgroundSyncEnabled by remember { mutableStateOf(prefs.backgroundSyncEnabled) }
    var backgroundSyncInterval by remember { mutableStateOf(prefs.backgroundSyncIntervalMinutes) }
    var backgroundSyncWifiOnly by remember { mutableStateOf(prefs.backgroundSyncWifiOnly) }

    fun openProviderPickerSheet() {
        val host = ComposeBottomSheetHost(activity)
        host.show {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SheetTitle(stringResource(R.string.weather_provider_title))
                Text(
                    text = stringResource(R.string.weather_provider_secrets_note),
                    style = SettingsTheme.typography.item.copy(fontSize = 12.sp, color = ink),
                    modifier = Modifier.alpha(0.75f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                WeatherProvider.entries.forEach { provider ->
                    val isSelected = provider == selectedProvider
                    val isConfigured = repository.isProviderConfigured(provider)
                    val badgeText = when {
                        !provider.requiresApiKey -> stringResource(R.string.weather_provider_badge_free)
                        isConfigured -> stringResource(R.string.weather_provider_badge_key_ready)
                        else -> stringResource(
                            R.string.weather_provider_badge_key_needed,
                            provider.secretEnvName.orEmpty()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = ink.copy(alpha = if (isSelected) 1f else 0.35f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .background(if (isSelected) ink else bg, RoundedCornerShape(8.dp))
                            .clickable {
                                selectedProvider = provider
                                repository.setProvider(provider)
                                host.dismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("weather_provider_option_${provider.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = provider.displayName,
                                style = SettingsTheme.typography.item.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) bg else ink
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = badgeText,
                                style = SettingsTheme.typography.item.copy(
                                    fontSize = 12.sp,
                                    color = if (isSelected) bg else ink
                                ),
                                modifier = Modifier.alpha(0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { host.dismiss() }) {
                        Text(
                            text = stringResource(android.R.string.cancel),
                            style = SettingsTheme.typography.button,
                            color = ink
                        )
                    }
                }
            }
        }
    }

    fun openAddCitySheet() {
        val host = ComposeBottomSheetHost(activity)
        host.show {
            var query by remember { mutableStateOf("") }
            var results by remember { mutableStateOf<List<SavedCity>>(emptyList()) }
            var searching by remember { mutableStateOf(false) }
            var searchError by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(query) {
                val trimmed = query.trim()
                if (trimmed.length < 2) {
                    results = emptyList()
                    searching = false
                    searchError = null
                    return@LaunchedEffect
                }
                delay(320)
                searching = true
                searchError = null
                repository.searchCities(trimmed).fold(
                    onSuccess = {
                        results = it
                        searching = false
                    },
                    onFailure = { err ->
                        searching = false
                        searchError = err.localizedMessage ?: err.message ?: "Error"
                    }
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SheetTitle(stringResource(R.string.weather_add_city))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .border(1.dp, ink.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.weather_search_city_hint),
                                style = SettingsTheme.typography.item.copy(color = ink),
                                modifier = Modifier.alpha(0.55f)
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            cursorBrush = SolidColor(ink),
                            textStyle = SettingsTheme.typography.item.copy(color = ink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weather_settings_city_search_input")
                        )
                    }
                    if (searching) {
                        CircularProgressIndicator(
                            color = ink,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (searchError != null) {
                    Text(
                        text = stringResource(R.string.weather_search_error, searchError!!),
                        style = SettingsTheme.typography.item.copy(fontSize = 13.sp, color = ink)
                    )
                }

                if (query.trim().length >= 2 && !searching && results.isEmpty() && searchError == null) {
                    Text(
                        text = stringResource(R.string.weather_search_no_results),
                        style = SettingsTheme.typography.item.copy(fontSize = 13.sp, color = ink),
                        modifier = Modifier.alpha(0.7f)
                    )
                }

                if (results.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(results, key = { index, city -> "settings_res_${index}_${city.id}" }) { _, city ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .border(1.dp, ink.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                    .clickable {
                                        cities = repository.addCity(city)
                                        activeCityId = city.id
                                        context.showShortToast(
                                            context.getString(R.string.weather_city_added, city.name)
                                        )
                                        host.dismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = ink,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = city.name,
                                        style = SettingsTheme.typography.item.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = ink
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = city.subtitle()
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = SettingsTheme.typography.item.copy(
                                                fontSize = 12.sp,
                                                color = ink
                                            ),
                                            modifier = Modifier.alpha(0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { host.dismiss() }) {
                        Text(
                            text = stringResource(android.R.string.cancel),
                            style = SettingsTheme.typography.button,
                            color = ink
                        )
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSelect(
            title = stringResource(R.string.weather_open_now),
            option = "",
            fontSize = titleFontSize,
            onClick = onOpenWeatherNow
        )

        SettingsSelect(
            title = stringResource(R.string.weather_provider_title),
            option = selectedProvider.displayName,
            fontSize = titleFontSize,
            onClick = { openProviderPickerSheet() }
        )

        SettingsSelect(
            title = stringResource(R.string.weather_add_city),
            option = if (cities.isEmpty()) {
                stringResource(R.string.weather_no_cities_summary)
            } else {
                stringResource(R.string.weather_cities_count_summary, cities.size)
            },
            fontSize = titleFontSize,
            onClick = { openAddCitySheet() }
        )

        if (cities.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.weather_saved_cities).uppercase(),
                    style = SettingsTheme.typography.item.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = ink
                    ),
                    modifier = Modifier.alpha(0.75f)
                )

                cities.forEachIndexed { index, city ->
                    val isActive = city.id == activeCityId || (activeCityId.isBlank() && index == 0)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .border(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = ink.copy(alpha = if (isActive) 1f else 0.35f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .background(if (isActive) ink else bg, RoundedCornerShape(8.dp))
                            .clickable {
                                repository.setActiveCityId(city.id)
                                activeCityId = city.id
                            }
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                            .testTag("weather_settings_city_${city.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = city.name,
                                style = SettingsTheme.typography.item.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActive) bg else ink
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = city.subtitle()
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = SettingsTheme.typography.item.copy(
                                        fontSize = 12.sp,
                                        color = if (isActive) bg else ink
                                    ),
                                    modifier = Modifier.alpha(0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (cities.size > 1) {
                            IconButton(
                                onClick = { cities = repository.moveCity(city.id, -1) },
                                enabled = index > 0,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = stringResource(R.string.home_widgets_move_up),
                                    tint = (if (isActive) bg else ink).copy(alpha = if (index > 0) 1f else 0.3f)
                                )
                            }
                            IconButton(
                                onClick = { cities = repository.moveCity(city.id, 1) },
                                enabled = index < cities.lastIndex,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.home_widgets_move_down),
                                    tint = (if (isActive) bg else ink).copy(alpha = if (index < cities.lastIndex) 1f else 0.3f)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                cities = repository.removeCity(city.id)
                                activeCityId = repository.getActiveCityId()
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.weather_remove_city),
                                tint = if (isActive) bg else ink
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                color = ink.copy(alpha = 0.2f)
            )
        }

        SettingsSelect(
            title = stringResource(R.string.weather_temp_unit_title),
            option = tempUnit.symbol,
            fontSize = titleFontSize,
            onClick = {
                val next = if (tempUnit == TemperatureUnit.CELSIUS) {
                    TemperatureUnit.FAHRENHEIT
                } else {
                    TemperatureUnit.CELSIUS
                }
                tempUnit = next
                repository.setTemperatureUnit(next)
            }
        )

        SettingsSelect(
            title = stringResource(R.string.weather_wind_unit_title),
            option = windUnit.label,
            fontSize = titleFontSize,
            onClick = {
                val entries = WindSpeedUnit.entries
                val next = entries[(entries.indexOf(windUnit) + 1) % entries.size]
                windUnit = next
                repository.setWindSpeedUnit(next)
            }
        )

        SettingsSwitch(
            text = stringResource(R.string.weather_show_air_quality),
            fontSize = titleFontSize,
            defaultState = showAirQuality,
            onCheckedChange = { enabled ->
                showAirQuality = enabled
                repository.setShowAirQuality(enabled)
            }
        )

        SettingsSwitch(
            text = stringResource(R.string.weather_show_sun_moon),
            fontSize = titleFontSize,
            defaultState = showSunMoon,
            onCheckedChange = { enabled ->
                showSunMoon = enabled
                repository.setShowSunMoon(enabled)
            }
        )

        SettingsSwitch(
            text = stringResource(R.string.weather_show_next_to_date),
            fontSize = titleFontSize,
            defaultState = showDateWeather,
            onCheckedChange = { enabled ->
                showDateWeather = enabled
                prefs.showDateWeather = enabled
            }
        )

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
            color = ink.copy(alpha = 0.2f)
        )

        Text(
            text = stringResource(R.string.background_sync_section).uppercase(),
            style = SettingsTheme.typography.item.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = ink
            ),
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 4.dp)
                .alpha(0.75f)
        )

        SettingsSwitch(
            text = stringResource(R.string.background_sync_enabled),
            fontSize = titleFontSize,
            defaultState = backgroundSyncEnabled,
            onCheckedChange = { enabled ->
                backgroundSyncEnabled = enabled
                prefs.backgroundSyncEnabled = enabled
                BackgroundSyncScheduler.scheduleOrCancel(context.applicationContext, prefs)
            }
        )

        if (backgroundSyncEnabled) {
            val intervalLabel = when (backgroundSyncInterval) {
                30 -> stringResource(R.string.background_sync_interval_30m)
                180 -> stringResource(R.string.background_sync_interval_3h)
                360 -> stringResource(R.string.background_sync_interval_6h)
                else -> stringResource(R.string.background_sync_interval_1h)
            }
            SettingsSelect(
                title = stringResource(R.string.background_sync_interval),
                option = intervalLabel,
                fontSize = titleFontSize,
                onClick = {
                    val options = Constants.BACKGROUND_SYNC_INTERVAL_OPTIONS
                    val idx = options.indexOf(backgroundSyncInterval).coerceAtLeast(0)
                    val next = options[(idx + 1) % options.size]
                    backgroundSyncInterval = next
                    prefs.backgroundSyncIntervalMinutes = next
                    BackgroundSyncScheduler.scheduleOrCancel(context.applicationContext, prefs)
                }
            )

            SettingsSwitch(
                text = stringResource(R.string.background_sync_wifi_only),
                fontSize = titleFontSize,
                defaultState = backgroundSyncWifiOnly,
                onCheckedChange = { wifiOnly ->
                    backgroundSyncWifiOnly = wifiOnly
                    prefs.backgroundSyncWifiOnly = wifiOnly
                    BackgroundSyncScheduler.scheduleOrCancel(context.applicationContext, prefs)
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

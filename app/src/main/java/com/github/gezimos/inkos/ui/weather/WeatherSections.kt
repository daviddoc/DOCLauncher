package com.github.gezimos.inkos.ui.weather

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.data.weather.AirQualitySnapshot
import com.github.gezimos.inkos.data.weather.DailyForecastItem
import com.github.gezimos.inkos.data.weather.TemperatureUnit
import com.github.gezimos.inkos.data.weather.WeatherFormatters
import com.github.gezimos.inkos.data.weather.WeatherSnapshot
import com.github.gezimos.inkos.data.weather.WindSpeedUnit
import com.github.gezimos.inkos.style.SettingsTheme
import com.github.gezimos.inkos.style.Theme
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
internal fun WeatherSectionFrame(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background
    val shape = RoundedCornerShape(8.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = ink.copy(alpha = 0.45f), shape = shape)
            .background(bg, shape)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title.uppercase(),
                style = SettingsTheme.typography.title.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = ink
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (trailing != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailing()
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 1.dp, color = ink.copy(alpha = 0.22f))
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
internal fun <T> MonochromeSegmentedTabs(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    testTagPrefix: String
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background
    Row(
        modifier = Modifier
            .border(1.dp, ink.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 32.dp)
                    .background(if (isSelected) ink else bg)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                    .testTag("${testTagPrefix}_${value.toString().lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = SettingsTheme.typography.item.copy(
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) bg else ink
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun CurrentWeatherHeroBlock(
    snapshot: WeatherSnapshot,
    subtitle: String,
    tempUnit: TemperatureUnit,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background
    val current = snapshot.current
    val today = snapshot.daily.firstOrNull()
    val conditionText = stringResource(current.condition.descriptionResId())
    val updatedText = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(snapshot.fetchedAtMillis))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(width = 1.5.dp, color = ink, shape = RoundedCornerShape(10.dp))
            .background(bg, RoundedCornerShape(10.dp))
            .padding(horizontal = 18.dp, vertical = 18.dp)
            .testTag("weather_hero_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = WeatherFormatters.formatTemperature(current.temperatureC, tempUnit, includeUnit = true),
                    style = SettingsTheme.typography.header.copy(
                        fontSize = 54.sp,
                        lineHeight = 58.sp,
                        fontWeight = FontWeight.Bold,
                        color = ink
                    ),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = conditionText,
                    style = SettingsTheme.typography.title.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = SettingsTheme.typography.item.copy(
                            fontSize = 13.sp,
                            color = ink
                        ),
                        modifier = Modifier.alpha(0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            WeatherConditionGlyph(
                condition = current.condition,
                isDay = current.isDay,
                inkColor = ink,
                backgroundColor = bg,
                contentDesc = conditionText,
                modifier = Modifier.size(84.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(thickness = 1.dp, color = ink.copy(alpha = 0.25f))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val summaryParts = buildList {
                add(
                    stringResource(
                        R.string.weather_feels_like_inline,
                        WeatherFormatters.formatTemperature(current.apparentTemperatureC, tempUnit)
                    )
                )
                if (today != null) {
                    add(
                        stringResource(
                            R.string.weather_high_low_inline,
                            WeatherFormatters.formatTemperature(today.tempMaxC, tempUnit),
                            WeatherFormatters.formatTemperature(today.tempMinC, tempUnit)
                        )
                    )
                }
            }
            Text(
                text = summaryParts.joinToString("  ·  "),
                style = SettingsTheme.typography.item.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = ink
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isRefreshing) {
                    stringResource(R.string.weather_refreshing_short)
                } else {
                    stringResource(R.string.weather_updated_at, updatedText)
                },
                style = SettingsTheme.typography.item.copy(
                    fontSize = 12.sp,
                    color = ink
                ),
                modifier = Modifier.alpha(0.7f),
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun HourlyForecastBlock(
    snapshot: WeatherSnapshot,
    selectedTab: HourlyTab,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit,
    onSelectTab: (HourlyTab) -> Unit,
    lazyListState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background
    val items = snapshot.hourly
    if (items.isEmpty()) return

    val sparkValues = when (selectedTab) {
        HourlyTab.TEMPERATURE -> items.map { WeatherFormatters.convertTemperature(it.temperatureC, tempUnit) }
        HourlyTab.PRECIPITATION -> items.map { it.precipitationProbability.toDouble() }
        HourlyTab.WIND -> items.map { WeatherFormatters.convertWindSpeed(it.windSpeedKmh, windUnit) }
    }

    WeatherSectionFrame(
        title = stringResource(R.string.weather_section_hourly),
        modifier = modifier.testTag("weather_hourly_section"),
        trailing = {
            MonochromeSegmentedTabs(
                options = listOf(
                    HourlyTab.TEMPERATURE to stringResource(R.string.weather_tab_temp),
                    HourlyTab.PRECIPITATION to stringResource(R.string.weather_tab_rain),
                    HourlyTab.WIND to stringResource(R.string.weather_tab_wind)
                ),
                selected = selectedTab,
                onSelect = onSelectTab,
                testTagPrefix = "weather_hourly_tab"
            )
        }
    ) {
        MonochromeSparkline(
            values = sparkValues,
            inkColor = ink,
            isBarStyle = selectedTab == HourlyTab.PRECIPITATION,
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            state = lazyListState,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            itemsIndexed(items, key = { idx, hour -> "${idx}_${hour.timeIso}" }) { idx, hour ->
                val isFirst = idx == 0
                Column(
                    modifier = Modifier
                        .width(64.dp)
                        .border(
                            width = if (isFirst) 1.5.dp else 1.dp,
                            color = ink.copy(alpha = if (isFirst) 0.9f else 0.25f),
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = if (isFirst) stringResource(R.string.weather_now) else hour.hourLabel(),
                        style = SettingsTheme.typography.item.copy(
                            fontSize = 12.sp,
                            fontWeight = if (isFirst) FontWeight.Bold else FontWeight.Normal,
                            color = ink
                        ),
                        maxLines = 1
                    )
                    WeatherConditionGlyph(
                        condition = hour.condition,
                        isDay = hour.isDay,
                        inkColor = ink,
                        backgroundColor = bg,
                        contentDesc = null,
                        modifier = Modifier.size(26.dp)
                    )
                    when (selectedTab) {
                        HourlyTab.TEMPERATURE -> {
                            Text(
                                text = WeatherFormatters.formatTemperature(hour.temperatureC, tempUnit),
                                style = SettingsTheme.typography.item.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ink
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = if (hour.precipitationProbability > 0) "${hour.precipitationProbability}%" else "·",
                                style = SettingsTheme.typography.item.copy(fontSize = 11.sp, color = ink),
                                modifier = Modifier.alpha(0.75f),
                                maxLines = 1
                            )
                        }
                        HourlyTab.PRECIPITATION -> {
                            Text(
                                text = "${hour.precipitationProbability}%",
                                style = SettingsTheme.typography.item.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ink
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = WeatherFormatters.formatPrecipitationMm(hour.precipitationMm),
                                style = SettingsTheme.typography.item.copy(fontSize = 10.sp, color = ink),
                                modifier = Modifier.alpha(0.75f),
                                maxLines = 1
                            )
                        }
                        HourlyTab.WIND -> {
                            WindDirectionArrow(
                                degrees = hour.windDirectionDeg,
                                inkColor = ink,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = WeatherFormatters.convertWindSpeed(hour.windSpeedKmh, windUnit)
                                    .roundToInt().toString() + " " + windUnit.label,
                                style = SettingsTheme.typography.item.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ink
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DailyForecastBlock(
    snapshot: WeatherSnapshot,
    selectedTab: DailyTab,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit,
    onSelectTab: (DailyTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background
    val days = snapshot.daily
    if (days.isEmpty()) return

    val finiteMins = days.mapNotNull { it.tempMinC.takeIf(Double::isFinite) }
    val finiteMaxs = days.mapNotNull { it.tempMaxC.takeIf(Double::isFinite) }
    val globalMin = finiteMins.minOrNull() ?: 0.0
    val globalMax = finiteMaxs.maxOrNull() ?: (globalMin + 1.0)
    val span = (globalMax - globalMin).takeIf { it.isFinite() && it > 0.0 }?.coerceAtLeast(1.0) ?: 1.0

    WeatherSectionFrame(
        title = stringResource(R.string.weather_section_daily, days.size),
        modifier = modifier.testTag("weather_daily_section"),
        trailing = {
            MonochromeSegmentedTabs(
                options = listOf(
                    DailyTab.TEMPERATURE to stringResource(R.string.weather_tab_temp),
                    DailyTab.PRECIPITATION to stringResource(R.string.weather_tab_rain),
                    DailyTab.WIND to stringResource(R.string.weather_tab_wind)
                ),
                selected = selectedTab,
                onSelect = onSelectTab,
                testTagPrefix = "weather_daily_tab"
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            days.forEachIndexed { index, day ->
                DailyRow(
                    day = day,
                    isToday = index == 0,
                    selectedTab = selectedTab,
                    tempUnit = tempUnit,
                    windUnit = windUnit,
                    globalMin = globalMin,
                    span = span,
                    ink = ink,
                    bg = bg
                )
                if (index < days.lastIndex) {
                    HorizontalDivider(thickness = 1.dp, color = ink.copy(alpha = 0.14f))
                }
            }
        }
    }
}

@Composable
private fun DailyRow(
    day: DailyForecastItem,
    isToday: Boolean,
    selectedTab: DailyTab,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit,
    globalMin: Double,
    span: Double,
    ink: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color
) {
    val label = if (isToday) {
        stringResource(R.string.weather_today)
    } else {
        WeatherFormatters.formatDayLabel(day.dateIso)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = SettingsTheme.typography.item.copy(
                fontSize = 14.sp,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                color = ink
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(78.dp)
        )

        WeatherConditionGlyph(
            condition = day.condition,
            isDay = true,
            inkColor = ink,
            backgroundColor = bg,
            contentDesc = stringResource(day.condition.descriptionResId()),
            modifier = Modifier.size(26.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        when (selectedTab) {
            DailyTab.TEMPERATURE -> {
                Text(
                    text = WeatherFormatters.formatTemperature(day.tempMinC, tempUnit),
                    style = SettingsTheme.typography.item.copy(fontSize = 13.sp, color = ink),
                    modifier = Modifier
                        .width(34.dp)
                        .alpha(0.75f),
                    maxLines = 1
                )

                val (startFrac, widthFrac, remFrac) = computeDailyTempBarFractions(
                    tempMinC = day.tempMinC,
                    tempMaxC = day.tempMaxC,
                    globalMin = globalMin,
                    span = span
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .border(1.dp, ink.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .padding(1.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        if (startFrac > 0.005f) {
                            Spacer(modifier = Modifier.weight(startFrac))
                        }
                        Box(
                            modifier = Modifier
                                .weight(widthFrac)
                                .height(6.dp)
                                .background(ink, RoundedCornerShape(3.dp))
                        )
                        if (remFrac > 0.005f) {
                            Spacer(modifier = Modifier.weight(remFrac))
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = WeatherFormatters.formatTemperature(day.tempMaxC, tempUnit),
                    style = SettingsTheme.typography.item.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ink
                    ),
                    modifier = Modifier.width(34.dp),
                    maxLines = 1
                )
            }

            DailyTab.PRECIPITATION -> {
                val probFrac = (day.precipitationProbabilityMax / 100f).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .border(1.dp, ink.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .padding(1.dp)
                ) {
                    if (probFrac > 0.02f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(probFrac)
                                .height(6.dp)
                                .background(ink, RoundedCornerShape(3.dp))
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${day.precipitationProbabilityMax}%",
                    style = SettingsTheme.typography.item.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ink
                    ),
                    modifier = Modifier.width(40.dp),
                    maxLines = 1
                )
                Text(
                    text = WeatherFormatters.formatPrecipitationMm(day.precipitationSumMm),
                    style = SettingsTheme.typography.item.copy(fontSize = 12.sp, color = ink),
                    modifier = Modifier
                        .width(56.dp)
                        .alpha(0.8f),
                    maxLines = 1
                )
            }

            DailyTab.WIND -> {
                Spacer(modifier = Modifier.weight(1f))
                WindDirectionArrow(
                    degrees = day.windDirectionDominantDeg,
                    inkColor = ink,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = WeatherFormatters.cardinalDirection(day.windDirectionDominantDeg),
                    style = SettingsTheme.typography.item.copy(fontSize = 13.sp, color = ink),
                    modifier = Modifier
                        .width(28.dp)
                        .alpha(0.8f),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = WeatherFormatters.formatWindSpeed(day.windSpeedMaxKmh, windUnit),
                    style = SettingsTheme.typography.item.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ink
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun DetailsGridBlock(
    snapshot: WeatherSnapshot,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit,
    modifier: Modifier = Modifier
) {
    val current = snapshot.current
    val uvValue = current.uvIndex ?: snapshot.daily.firstOrNull()?.uvIndexMax

    val metrics = listOf(
        Triple(
            stringResource(R.string.weather_metric_humidity),
            "${current.humidityPercent}%",
            current.dewPointC?.let {
                stringResource(
                    R.string.weather_dew_point_sub,
                    WeatherFormatters.formatTemperature(it, tempUnit)
                )
            }
        ),
        Triple(
            stringResource(R.string.weather_metric_wind),
            WeatherFormatters.formatWindSpeed(current.windSpeedKmh, windUnit),
            buildString {
                append(WeatherFormatters.cardinalDirection(current.windDirectionDeg))
                current.windGustsKmh?.let { gusts ->
                    if (gusts > current.windSpeedKmh + 2.0) {
                        append(" · ")
                        append(
                            stringResource(
                                R.string.weather_gusts_sub,
                                WeatherFormatters.formatWindSpeed(gusts, windUnit)
                            )
                        )
                    }
                }
            }
        ),
        Triple(
            stringResource(R.string.weather_metric_uv),
            uvValue?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "--",
            uvValue?.let { stringResource(WeatherFormatters.uvCategoryResId(it)) }
        ),
        Triple(
            stringResource(R.string.weather_metric_pressure),
            current.pressureHpa?.let { WeatherFormatters.formatPressure(it) } ?: "--",
            null
        ),
        Triple(
            stringResource(R.string.weather_metric_visibility),
            current.visibilityMeters?.let { WeatherFormatters.formatVisibility(it, windUnit) } ?: "--",
            null
        ),
        Triple(
            stringResource(R.string.weather_metric_cloud_cover),
            current.cloudCoverPercent?.let { "$it%" } ?: "--",
            if (current.precipitationMm > 0.0) {
                WeatherFormatters.formatPrecipitationMm(current.precipitationMm)
            } else null
        )
    )

    WeatherSectionFrame(
        title = stringResource(R.string.weather_section_details),
        modifier = modifier.testTag("weather_details_section")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            metrics.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { (label, value, sub) ->
                        MetricCell(
                            label = label,
                            value = value,
                            subtitle = sub,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    subtitle: String?,
    modifier: Modifier = Modifier
) {
    val ink = Theme.colors.text
    Column(
        modifier = modifier
            .border(1.dp, ink.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = SettingsTheme.typography.item.copy(
                fontSize = 11.sp,
                letterSpacing = 0.5.sp,
                color = ink
            ),
            modifier = Modifier.alpha(0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = SettingsTheme.typography.title.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = ink
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = SettingsTheme.typography.item.copy(fontSize = 12.sp, color = ink),
                modifier = Modifier.alpha(0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun AirQualityBlock(
    airQuality: AirQualitySnapshot,
    modifier: Modifier = Modifier
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background
    val aqi = airQuality.europeanAqi ?: airQuality.usAqi ?: return
    val category = stringResource(WeatherFormatters.europeanAqiCategoryResId(aqi))
    val progress = (aqi / 120f).coerceIn(0.04f, 1f)

    WeatherSectionFrame(
        title = stringResource(R.string.weather_section_air_quality),
        modifier = modifier.testTag("weather_aqi_section")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = aqi.toString(),
                    style = SettingsTheme.typography.header.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = ink
                    )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "EAQI",
                    style = SettingsTheme.typography.item.copy(fontSize = 12.sp, color = ink),
                    modifier = Modifier
                        .padding(bottom = 5.dp)
                        .alpha(0.7f)
                )
            }

            Box(
                modifier = Modifier
                    .background(ink, RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = category,
                    style = SettingsTheme.typography.item.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = bg
                    ),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .border(1.dp, ink.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                .padding(1.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .background(ink, RoundedCornerShape(3.dp))
            )
        }

        val pollutants = buildList {
            airQuality.pm25?.let { add("PM2.5" to String.format(java.util.Locale.US, "%.1f", it)) }
            airQuality.pm10?.let { add("PM10" to String.format(java.util.Locale.US, "%.1f", it)) }
            airQuality.nitrogenDioxide?.let { add("NO₂" to String.format(java.util.Locale.US, "%.0f", it)) }
            airQuality.ozone?.let { add("O₃" to String.format(java.util.Locale.US, "%.0f", it)) }
        }

        if (pollutants.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                pollutants.forEach { (name, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = name,
                            style = SettingsTheme.typography.item.copy(fontSize = 11.sp, color = ink),
                            modifier = Modifier.alpha(0.7f)
                        )
                        Text(
                            text = value,
                            style = SettingsTheme.typography.item.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = ink
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SunMoonBlock(
    snapshot: WeatherSnapshot,
    modifier: Modifier = Modifier
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background
    val today = snapshot.daily.firstOrNull() ?: return
    val sunrise = WeatherFormatters.extractTimeHHmm(today.sunriseIso)
    val sunset = WeatherFormatters.extractTimeHHmm(today.sunsetIso)
    val daylight = WeatherFormatters.computeDaylightDuration(today.sunriseIso, today.sunsetIso)
    val sunProgress = WeatherFormatters.computeSunProgress(
        snapshot.current.timeIso,
        today.sunriseIso,
        today.sunsetIso
    )
    val moon = WeatherFormatters.computeMoonPhase(today.dateIso)

    WeatherSectionFrame(
        title = stringResource(R.string.weather_section_sun_moon),
        modifier = modifier.testTag("weather_sun_moon_section")
    ) {
        SunArcDiagram(
            progress = sunProgress,
            inkColor = ink,
            backgroundColor = bg,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.weather_sunrise),
                    style = SettingsTheme.typography.item.copy(fontSize = 11.sp, color = ink),
                    modifier = Modifier.alpha(0.7f)
                )
                Text(
                    text = sunrise,
                    style = SettingsTheme.typography.item.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ink
                    )
                )
            }
            if (daylight != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.weather_daylight),
                        style = SettingsTheme.typography.item.copy(fontSize = 11.sp, color = ink),
                        modifier = Modifier.alpha(0.7f)
                    )
                    Text(
                        text = daylight,
                        style = SettingsTheme.typography.item.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink
                        )
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.weather_sunset),
                    style = SettingsTheme.typography.item.copy(fontSize = 11.sp, color = ink),
                    modifier = Modifier.alpha(0.7f)
                )
                Text(
                    text = sunset,
                    style = SettingsTheme.typography.item.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ink
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(thickness = 1.dp, color = ink.copy(alpha = 0.2f))
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MoonPhaseGlyph(
                    phaseFraction = moon.phaseFraction,
                    inkColor = ink,
                    backgroundColor = bg,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(moon.labelResId),
                        style = SettingsTheme.typography.item.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink
                        )
                    )
                    Text(
                        text = stringResource(R.string.weather_moon_illumination, moon.illuminationPercent),
                        style = SettingsTheme.typography.item.copy(fontSize = 12.sp, color = ink),
                        modifier = Modifier.alpha(0.75f)
                    )
                }
            }
        }
    }
}

/**
 * Computes safe (start, width, trailing) Compose weight fractions for a daily temperature range bar.
 * Guarantees no IEEE-754 empty-range `coerceIn` exceptions (note: `1f - 0.92f == 0.07999998f < 0.08f`)
 * and guarantees strictly positive finite weights even on malformed / NaN inputs.
 */
internal fun computeDailyTempBarFractions(
    tempMinC: Double,
    tempMaxC: Double,
    globalMin: Double,
    span: Double
): Triple<Float, Float, Float> {
    if (!tempMinC.isFinite() || !tempMaxC.isFinite() || !globalMin.isFinite() || !span.isFinite() || span <= 0.0) {
        return Triple(0f, 1f, 0f)
    }
    val minWidth = 0.08f
    val rawStart = ((tempMinC - globalMin) / span).toFloat()
    val startFrac = if (rawStart.isFinite()) rawStart.coerceIn(0f, 0.90f) else 0f
    val maxWidth = (1f - startFrac).coerceAtLeast(minWidth)
    val rawWidth = ((tempMaxC - tempMinC) / span).toFloat()
    val widthFrac = if (rawWidth.isFinite()) rawWidth.coerceIn(minWidth, maxWidth) else minWidth
    val remFrac = (1f - startFrac - widthFrac).coerceAtLeast(0f)
    return Triple(startFrac, widthFrac, remFrac)
}

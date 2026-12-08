package com.github.gezimos.inkos.ui.weather

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.data.weather.SavedCity
import com.github.gezimos.inkos.data.weather.WeatherCondition
import com.github.gezimos.inkos.style.SettingsTheme
import com.github.gezimos.inkos.style.Theme
import com.github.gezimos.inkos.ui.compose.inkOsSafeDrawingPadding
import kotlinx.coroutines.delay

@Composable
fun WeatherScreen(
    state: WeatherUiState,
    keyboardState: WeatherKeyboardState = WeatherKeyboardState(),
    onTouchInteraction: () -> Unit = {},
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCitySheet: () -> Unit,
    onCloseCitySheet: () -> Unit,
    onCitySearchQueryChange: (String) -> Unit,
    onSelectSavedCity: (SavedCity) -> Unit,
    onAddCity: (SavedCity) -> Unit,
    onRemoveCity: (String) -> Unit,
    onSelectHourlyTab: (HourlyTab) -> Unit,
    onSelectDailyTab: (DailyTab) -> Unit,
    onDismissError: () -> Unit
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .inkOsSafeDrawingPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            WeatherTopBar(
                activeCity = state.activeCity,
                isRefreshing = state.isRefreshing,
                focusedAction = if (!state.showCitySheet && keyboardState.isKeyboardActive && keyboardState.zone == WeatherFocusZone.TOP_BAR) {
                    keyboardState.topBarAction
                } else null,
                onBack = { onTouchInteraction(); onBack() },
                onOpenCitySheet = { onTouchInteraction(); onOpenCitySheet() },
                onRefresh = { onTouchInteraction(); onRefresh() },
                onOpenSettings = { onTouchInteraction(); onOpenSettings() }
            )
            HorizontalDivider(thickness = 1.dp, color = ink.copy(alpha = 0.25f))

            if (state.errorMessage != null) {
                WeatherErrorBanner(
                    message = state.errorMessage,
                    onRetry = { onTouchInteraction(); onRefresh() },
                    onDismiss = { onTouchInteraction(); onDismissError() }
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state.showCitySheet) {
                    CityManagerPanel(
                        state = state,
                        keyboardState = keyboardState,
                        onTouchInteraction = onTouchInteraction,
                        onClose = { onTouchInteraction(); onCloseCitySheet() },
                        onQueryChange = onCitySearchQueryChange,
                        onSelectSavedCity = { onTouchInteraction(); onSelectSavedCity(it) },
                        onAddCity = { onTouchInteraction(); onAddCity(it) },
                        onRemoveCity = { onTouchInteraction(); onRemoveCity(it) }
                    )
                } else if (state.activeCity == null) {
                    WeatherEmptyState(onAddCity = { onTouchInteraction(); onOpenCitySheet() })
                } else if (state.snapshot == null) {
                    WeatherLoadingOrErrorState(
                        cityName = state.activeCity.name,
                        isRefreshing = state.isRefreshing,
                        errorMessage = state.errorMessage,
                        onRetry = { onTouchInteraction(); onRefresh() }
                    )
                } else {
                    WeatherForecastBody(
                        state = state,
                        keyboardState = keyboardState,
                        onSelectHourlyTab = { onTouchInteraction(); onSelectHourlyTab(it) },
                        onSelectDailyTab = { onTouchInteraction(); onSelectDailyTab(it) }
                    )
                }
            }

            if (keyboardState.isKeyboardActive && !state.showCitySheet) {
                HorizontalDivider(thickness = 1.dp, color = ink.copy(alpha = 0.25f))
                Text(
                    text = stringResource(R.string.weather_keyboard_hint),
                    style = SettingsTheme.typography.item.copy(fontSize = 11.sp, color = ink),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(0.72f)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("weather_keyboard_hint")
                )
            }
        }
    }
}

@Composable
private fun WeatherTopBar(
    activeCity: SavedCity?,
    isRefreshing: Boolean,
    focusedAction: WeatherTopBarAction? = null,
    onBack: () -> Unit,
    onOpenCitySheet: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ink = Theme.colors.text
    val focusShape = RoundedCornerShape(8.dp)
    fun focusBorder(action: WeatherTopBarAction): Modifier = if (focusedAction == action) {
        Modifier.border(2.dp, ink, focusShape)
    } else Modifier

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .then(focusBorder(WeatherTopBarAction.BACK))
                .testTag("weather_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.bookmarks_back),
                tint = ink
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .then(focusBorder(WeatherTopBarAction.CITY_SELECTOR))
                .clickable(onClick = onOpenCitySheet)
                .padding(horizontal = 6.dp)
                .testTag("weather_city_selector"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activeCity?.name ?: stringResource(R.string.weather_title),
                style = SettingsTheme.typography.title.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = ink
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.weather_manage_cities),
                tint = ink,
                modifier = Modifier.size(20.dp)
            )
        }

        if (activeCity != null) {
            IconButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .then(focusBorder(WeatherTopBarAction.REFRESH))
                    .testTag("weather_refresh_button")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        color = ink,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.weather_refresh),
                        tint = ink
                    )
                }
            }
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .then(focusBorder(WeatherTopBarAction.SETTINGS))
                .testTag("weather_settings_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.weather_settings_title),
                tint = ink
            )
        }
    }
}

@Composable
private fun WeatherErrorBanner(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ink)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.weather_error_banner, message),
            style = SettingsTheme.typography.item.copy(fontSize = 13.sp, color = bg),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.weather_retry).uppercase(),
            style = SettingsTheme.typography.item.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = bg
            ),
            modifier = Modifier
                .clickable(onClick = onRetry)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("weather_retry_button")
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.bookmarks_dismiss_message),
                tint = bg,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun WeatherEmptyState(onAddCity: () -> Unit) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            WeatherConditionGlyph(
                condition = WeatherCondition.PARTLY_CLOUDY,
                isDay = true,
                inkColor = ink,
                backgroundColor = bg,
                contentDesc = null,
                modifier = Modifier.size(84.dp)
            )
            Text(
                text = stringResource(R.string.weather_empty_title),
                style = SettingsTheme.typography.title.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = ink
                ),
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.weather_empty_body),
                style = SettingsTheme.typography.item.copy(fontSize = 14.sp, color = ink),
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(0.78f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 180.dp, minHeight = 48.dp)
                    .background(ink, RoundedCornerShape(8.dp))
                    .clickable(onClick = onAddCity)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("weather_empty_add_city_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = bg,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.weather_add_city),
                        style = SettingsTheme.typography.item.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = bg
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherLoadingOrErrorState(
    cityName: String,
    isRefreshing: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isRefreshing) {
                CircularProgressIndicator(color = ink, strokeWidth = 2.5.dp)
                Text(
                    text = stringResource(R.string.weather_loading_city, cityName),
                    style = SettingsTheme.typography.item.copy(fontSize = 15.sp, color = ink)
                )
            } else {
                Text(
                    text = errorMessage ?: stringResource(R.string.weather_load_failed),
                    style = SettingsTheme.typography.item.copy(fontSize = 15.sp, color = ink),
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .background(ink, RoundedCornerShape(8.dp))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag("weather_initial_retry_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.weather_retry),
                        style = SettingsTheme.typography.item.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = bg
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherForecastBody(
    state: WeatherUiState,
    keyboardState: WeatherKeyboardState = WeatherKeyboardState(),
    onSelectHourlyTab: (HourlyTab) -> Unit,
    onSelectDailyTab: (DailyTab) -> Unit
) {
    val snapshot = state.snapshot ?: return
    val subtitle = state.activeCity?.subtitle().orEmpty()
    val ink = Theme.colors.text
    val portraitListState = rememberLazyListState()
    val leftColState = rememberLazyListState()
    val rightColState = rememberLazyListState()
    val hourlyListState = rememberLazyListState()
    val focusedSectionShape = RoundedCornerShape(8.dp)

    fun sectionFocusModifier(zone: WeatherFocusZone): Modifier {
        return if (keyboardState.isKeyboardActive && keyboardState.zone == zone) {
            Modifier.border(2.5.dp, ink, focusedSectionShape)
        } else {
            Modifier
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isTabletLandscape = maxWidth > maxHeight && maxWidth >= 600.dp

        LaunchedEffect(keyboardState.verticalScrollTick) {
            if (keyboardState.verticalScrollTick > 0 && keyboardState.verticalScrollDeltaPx != 0f) {
                val targetList = when {
                    !isTabletLandscape -> portraitListState
                    keyboardState.zone == WeatherFocusZone.DETAILS -> leftColState
                    else -> rightColState
                }
                runCatching { targetList.scrollBy(keyboardState.verticalScrollDeltaPx) }
            }
        }

        LaunchedEffect(keyboardState.horizontalHourlyScrollTick) {
            if (keyboardState.horizontalHourlyScrollTick > 0 && keyboardState.horizontalHourlyScrollDeltaPx != 0f) {
                runCatching { hourlyListState.scrollBy(keyboardState.horizontalHourlyScrollDeltaPx) }
            }
        }

        LaunchedEffect(keyboardState.scrollToZoneTick) {
            if (keyboardState.scrollToZoneTick > 0) {
                runCatching {
                    if (isTabletLandscape) {
                        when (keyboardState.zone) {
                            WeatherFocusZone.TOP_BAR -> {
                                leftColState.scrollToItem(0)
                                rightColState.scrollToItem(0)
                            }
                            WeatherFocusZone.HOURLY -> rightColState.scrollToItem(0)
                            WeatherFocusZone.DAILY -> rightColState.scrollToItem(1)
                            WeatherFocusZone.DETAILS -> leftColState.scrollToItem(1)
                        }
                    } else {
                        val idx = when (keyboardState.zone) {
                            WeatherFocusZone.TOP_BAR -> 0
                            WeatherFocusZone.HOURLY -> 1
                            WeatherFocusZone.DAILY -> 2
                            WeatherFocusZone.DETAILS -> 3
                        }
                        portraitListState.scrollToItem(idx)
                    }
                }
            }
        }

        if (isTabletLandscape) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1120.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LazyColumn(
                    state = leftColState,
                    modifier = Modifier.weight(0.45f),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "hero") {
                        CurrentWeatherHeroBlock(
                            snapshot = snapshot,
                            subtitle = subtitle,
                            tempUnit = state.tempUnit,
                            isRefreshing = state.isRefreshing
                        )
                    }
                    item(key = "details") {
                        DetailsGridBlock(
                            snapshot = snapshot,
                            tempUnit = state.tempUnit,
                            windUnit = state.windUnit,
                            modifier = sectionFocusModifier(WeatherFocusZone.DETAILS)
                        )
                    }
                    if (state.showAirQuality && snapshot.airQuality != null) {
                        item(key = "aqi") {
                            AirQualityBlock(airQuality = snapshot.airQuality)
                        }
                    }
                    if (state.showSunMoon) {
                        item(key = "sunmoon") {
                            SunMoonBlock(snapshot = snapshot)
                        }
                    }
                }

                LazyColumn(
                    state = rightColState,
                    modifier = Modifier.weight(0.55f),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "hourly") {
                        HourlyForecastBlock(
                            snapshot = snapshot,
                            selectedTab = state.selectedHourlyTab,
                            tempUnit = state.tempUnit,
                            windUnit = state.windUnit,
                            onSelectTab = onSelectHourlyTab,
                            lazyListState = hourlyListState,
                            modifier = sectionFocusModifier(WeatherFocusZone.HOURLY)
                        )
                    }
                    item(key = "daily") {
                        DailyForecastBlock(
                            snapshot = snapshot,
                            selectedTab = state.selectedDailyTab,
                            tempUnit = state.tempUnit,
                            windUnit = state.windUnit,
                            onSelectTab = onSelectDailyTab,
                            modifier = sectionFocusModifier(WeatherFocusZone.DAILY)
                        )
                    }
                    item(key = "attribution") {
                        Text(
                            text = stringResource(
                                R.string.weather_source_attribution,
                                snapshot.provider.displayName
                            ),
                            style = SettingsTheme.typography.item.copy(fontSize = 11.sp, color = ink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(0.6f)
                                .padding(vertical = 4.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = portraitListState,
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "hero") {
                    CurrentWeatherHeroBlock(
                        snapshot = snapshot,
                        subtitle = subtitle,
                        tempUnit = state.tempUnit,
                        isRefreshing = state.isRefreshing
                    )
                }
                item(key = "hourly") {
                    HourlyForecastBlock(
                        snapshot = snapshot,
                        selectedTab = state.selectedHourlyTab,
                        tempUnit = state.tempUnit,
                        windUnit = state.windUnit,
                        onSelectTab = onSelectHourlyTab,
                        lazyListState = hourlyListState,
                        modifier = sectionFocusModifier(WeatherFocusZone.HOURLY)
                    )
                }
                item(key = "daily") {
                    DailyForecastBlock(
                        snapshot = snapshot,
                        selectedTab = state.selectedDailyTab,
                        tempUnit = state.tempUnit,
                        windUnit = state.windUnit,
                        onSelectTab = onSelectDailyTab,
                        modifier = sectionFocusModifier(WeatherFocusZone.DAILY)
                    )
                }
                item(key = "details") {
                    DetailsGridBlock(
                        snapshot = snapshot,
                        tempUnit = state.tempUnit,
                        windUnit = state.windUnit,
                        modifier = sectionFocusModifier(WeatherFocusZone.DETAILS)
                    )
                }
                if (state.showAirQuality && snapshot.airQuality != null) {
                    item(key = "aqi") {
                        AirQualityBlock(airQuality = snapshot.airQuality)
                    }
                }
                if (state.showSunMoon) {
                    item(key = "sunmoon") {
                        SunMoonBlock(snapshot = snapshot)
                    }
                }
                item(key = "attribution") {
                    Text(
                        text = stringResource(
                            R.string.weather_source_attribution,
                            snapshot.provider.displayName
                        ),
                        style = SettingsTheme.typography.item.copy(fontSize = 11.sp, color = ink),
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(0.6f)
                            .padding(top = 2.dp, bottom = 10.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun CityManagerPanel(
    state: WeatherUiState,
    keyboardState: WeatherKeyboardState = WeatherKeyboardState(),
    onTouchInteraction: () -> Unit = {},
    onClose: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectSavedCity: (SavedCity) -> Unit,
    onAddCity: (SavedCity) -> Unit,
    onRemoveCity: (String) -> Unit
) {
    val ink = Theme.colors.text
    val bg = Theme.colors.background
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val cityListState = rememberLazyListState()

    val showingSearchResults = state.citySearchQuery.trim().length >= 2
    val searchResultsCount = if (showingSearchResults) state.citySearchResults.size else 0
    val isCityListFocused = keyboardState.isKeyboardActive && keyboardState.citySheetZone == WeatherCitySheetZone.LIST
    val isSearchFocused = keyboardState.isKeyboardActive && keyboardState.citySheetZone == WeatherCitySheetZone.SEARCH

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(keyboardState.citySearchFocusTick) {
        if (keyboardState.citySearchFocusTick > 0) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    LaunchedEffect(keyboardState.clearFocusTick) {
        if (keyboardState.clearFocusTick > 0) {
            runCatching {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
            }
        }
    }

    LaunchedEffect(keyboardState.cityListIndex, isCityListFocused) {
        if (isCityListFocused) {
            runCatching { cityListState.scrollToItem(keyboardState.cityListIndex.coerceAtLeast(0)) }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.weather_manage_cities).uppercase(),
                    style = SettingsTheme.typography.title.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = ink
                    )
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("weather_city_sheet_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.weather_close),
                        tint = ink
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .border(
                        width = if (isSearchFocused) 2.5.dp else 1.5.dp,
                        color = ink,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (state.citySearchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.weather_search_city_hint),
                            style = SettingsTheme.typography.item.copy(fontSize = 15.sp, color = ink),
                            modifier = Modifier.alpha(0.55f)
                        )
                    }
                    BasicTextField(
                        value = state.citySearchQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        cursorBrush = SolidColor(ink),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        textStyle = SettingsTheme.typography.item.copy(fontSize = 15.sp, color = ink),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("weather_city_search_input")
                    )
                }
                if (state.isSearchingCities) {
                    CircularProgressIndicator(
                        color = ink,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else if (state.citySearchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onTouchInteraction(); onQueryChange("") },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.bookmarks_clear_search),
                            tint = ink,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                state = cityListState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.citySearchError != null) {
                    item(key = "search_err") {
                        Text(
                            text = stringResource(R.string.weather_search_error, state.citySearchError),
                            style = SettingsTheme.typography.item.copy(fontSize = 13.sp, color = ink),
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }

                if (showingSearchResults) {
                    if (!state.isSearchingCities && state.citySearchResults.isEmpty() && state.citySearchError == null) {
                        item(key = "no_results") {
                            Text(
                                text = stringResource(R.string.weather_search_no_results),
                                style = SettingsTheme.typography.item.copy(fontSize = 14.sp, color = ink),
                                modifier = Modifier
                                    .alpha(0.7f)
                                    .padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        itemsIndexed(state.citySearchResults, key = { index, it -> "res_${index}_${it.id}" }) { index, result ->
                            val isKbdFocused = isCityListFocused && keyboardState.cityListIndex == index
                            val fg = if (isKbdFocused) bg else ink
                            val rowBg = if (isKbdFocused) ink else bg
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .border(
                                        width = if (isKbdFocused) 2.dp else 1.dp,
                                        color = if (isKbdFocused) ink else ink.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .background(rowBg, RoundedCornerShape(8.dp))
                                    .clickable { onAddCity(result) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("weather_search_result_${result.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = result.name,
                                        style = SettingsTheme.typography.item.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = fg
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = result.subtitle()
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = SettingsTheme.typography.item.copy(fontSize = 12.sp, color = fg),
                                            modifier = Modifier.alpha(0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.cities.isNotEmpty()) {
                    item(key = "saved_header") {
                        Text(
                            text = stringResource(R.string.weather_saved_cities).uppercase(),
                            style = SettingsTheme.typography.item.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = ink
                            ),
                            modifier = Modifier
                                .padding(top = 10.dp, bottom = 2.dp)
                                .alpha(0.75f)
                        )
                    }

                    itemsIndexed(state.cities, key = { index, it -> "saved_${index}_${it.id}" }) { index, city ->
                        val isActive = city.id == state.activeCity?.id
                        val isKbdFocused = isCityListFocused && keyboardState.cityListIndex == (searchResultsCount + index)
                        val inverted = isActive || isKbdFocused
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .border(
                                    width = if (isKbdFocused) 3.dp else if (isActive) 1.5.dp else 1.dp,
                                    color = if (isKbdFocused || isActive) ink else ink.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .background(if (inverted) ink else bg, RoundedCornerShape(8.dp))
                                .clickable { onSelectSavedCity(city) }
                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("weather_saved_city_${city.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationCity,
                                contentDescription = null,
                                tint = if (inverted) bg else ink,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = city.name,
                                    style = SettingsTheme.typography.item.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (inverted) bg else ink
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
                                            color = if (inverted) bg else ink
                                        ),
                                        modifier = Modifier.alpha(0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRemoveCity(city.id) },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("weather_remove_city_${city.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.weather_remove_city),
                                    tint = if (inverted) bg else ink,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.github.gezimos.inkos.ui.weather

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.github.gezimos.inkos.data.weather.SavedCity
import com.github.gezimos.inkos.data.weather.TemperatureUnit
import com.github.gezimos.inkos.data.weather.WeatherRepository
import com.github.gezimos.inkos.data.weather.WeatherSnapshot
import com.github.gezimos.inkos.data.weather.WindSpeedUnit
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HourlyTab { TEMPERATURE, PRECIPITATION, WIND }
enum class DailyTab { TEMPERATURE, PRECIPITATION, WIND }

data class WeatherUiState(
    val cities: List<SavedCity> = emptyList(),
    val activeCity: SavedCity? = null,
    val snapshot: WeatherSnapshot? = null,
    val provider: com.github.gezimos.inkos.data.weather.WeatherProvider = com.github.gezimos.inkos.data.weather.WeatherProvider.OPEN_METEO,
    val tempUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windUnit: WindSpeedUnit = WindSpeedUnit.KMH,
    val showAirQuality: Boolean = true,
    val showSunMoon: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val selectedHourlyTab: HourlyTab = HourlyTab.TEMPERATURE,
    val selectedDailyTab: DailyTab = DailyTab.TEMPERATURE,
    val showCitySheet: Boolean = false,
    val citySearchQuery: String = "",
    val citySearchResults: List<SavedCity> = emptyList(),
    val isSearchingCities: Boolean = false,
    val citySearchError: String? = null
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = WeatherRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(WeatherUiState())
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null
    private var searchJob: Job? = null

    init {
        reloadFromPrefs(autoRefreshIfStale = true)
    }

    fun reloadFromPrefs(autoRefreshIfStale: Boolean = true) {
        val cities = repository.getSavedCities()
        val activeCity = repository.getActiveCity()
        val provider = repository.getProvider()
        val tempUnit = repository.getTemperatureUnit()
        val windUnit = repository.getWindSpeedUnit()
        val showAirQuality = repository.isShowAirQuality()
        val showSunMoon = repository.isShowSunMoon()

        val activeChanged = activeCity?.id != _uiState.value.activeCity?.id ||
            provider != _uiState.value.provider

        _uiState.update {
            it.copy(
                cities = cities,
                activeCity = activeCity,
                provider = provider,
                tempUnit = tempUnit,
                windUnit = windUnit,
                showAirQuality = showAirQuality,
                showSunMoon = showSunMoon,
                snapshot = if (activeCity == null) null else if (activeChanged) null else it.snapshot,
                errorMessage = if (activeChanged) null else it.errorMessage
            )
        }

        if (activeCity != null) {
            loadCityForecast(activeCity, forceNetwork = false, autoRefreshIfStale = autoRefreshIfStale)
        }
    }

    fun selectCity(city: SavedCity) {
        val cityChanged = _uiState.value.activeCity?.id != city.id
        repository.setActiveCityId(city.id)
        _uiState.update {
            it.copy(
                activeCity = city,
                snapshot = if (cityChanged) null else it.snapshot,
                showCitySheet = false,
                errorMessage = null
            )
        }
        loadCityForecast(city, forceNetwork = false, autoRefreshIfStale = true)
    }

    fun selectAdjacentCity(delta: Int) {
        val currentState = _uiState.value
        val list = currentState.cities
        if (list.size <= 1) return
        val currentIdx = list.indexOfFirst { it.id == currentState.activeCity?.id }.coerceAtLeast(0)
        val nextIdx = (currentIdx + delta + list.size) % list.size
        selectCity(list[nextIdx])
    }

    fun addAndSelectCity(city: SavedCity) {
        val cityChanged = _uiState.value.activeCity?.id != city.id
        val updated = repository.addCity(city)
        _uiState.update {
            it.copy(
                cities = updated,
                activeCity = city,
                snapshot = if (cityChanged) null else it.snapshot,
                showCitySheet = false,
                citySearchQuery = "",
                citySearchResults = emptyList(),
                citySearchError = null,
                errorMessage = null
            )
        }
        loadCityForecast(city, forceNetwork = true, autoRefreshIfStale = true)
    }

    fun removeCity(cityId: String) {
        val updated = repository.removeCity(cityId)
        val nextActive = repository.getActiveCity()
        _uiState.update {
            it.copy(
                cities = updated,
                activeCity = nextActive,
                snapshot = if (nextActive == null) null else if (it.snapshot?.cityId == cityId) null else it.snapshot
            )
        }
        if (nextActive != null && _uiState.value.snapshot?.cityId != nextActive.id) {
            loadCityForecast(nextActive, forceNetwork = false, autoRefreshIfStale = true)
        }
    }

    fun refreshNow() {
        val city = _uiState.value.activeCity ?: return
        loadCityForecast(city, forceNetwork = true, autoRefreshIfStale = true)
    }

    fun selectHourlyTab(tab: HourlyTab) {
        _uiState.update { it.copy(selectedHourlyTab = tab) }
    }

    fun selectDailyTab(tab: DailyTab) {
        _uiState.update { it.copy(selectedDailyTab = tab) }
    }

    fun openCitySheet() {
        _uiState.update {
            it.copy(
                showCitySheet = true,
                citySearchError = null
            )
        }
    }

    fun closeCitySheet() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                showCitySheet = false,
                citySearchQuery = "",
                citySearchResults = emptyList(),
                isSearchingCities = false,
                citySearchError = null
            )
        }
    }

    fun onCitySearchQueryChange(query: String) {
        _uiState.update { it.copy(citySearchQuery = query, citySearchError = null) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(citySearchResults = emptyList(), isSearchingCities = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(320)
            _uiState.update { it.copy(isSearchingCities = true, citySearchError = null) }
            val result = repository.searchCities(trimmed)
            result.fold(
                onSuccess = { matches ->
                    _uiState.update {
                        it.copy(
                            citySearchResults = matches,
                            isSearchingCities = false,
                            citySearchError = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSearchingCities = false,
                            citySearchError = err.localizedMessage ?: err.message ?: "Network error"
                        )
                    }
                }
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun loadCityForecast(
        city: SavedCity,
        forceNetwork: Boolean,
        autoRefreshIfStale: Boolean
    ) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val cached = repository.loadCachedSnapshot(city.id)
            if (cached != null) {
                _uiState.update { it.copy(snapshot = cached) }
            }

            val shouldFetch = forceNetwork ||
                cached == null ||
                (autoRefreshIfStale && repository.isStale(cached))

            if (!shouldFetch) {
                _uiState.update { it.copy(isRefreshing = false, errorMessage = null) }
                return@launch
            }

            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            val result = repository.refreshCity(city)
            result.fold(
                onSuccess = { fresh ->
                    _uiState.update {
                        it.copy(
                            snapshot = fresh,
                            isRefreshing = false,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            errorMessage = err.localizedMessage ?: err.message ?: "Network error"
                        )
                    }
                }
            )
        }
    }
}

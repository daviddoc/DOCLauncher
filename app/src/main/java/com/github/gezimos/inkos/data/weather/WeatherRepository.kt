package com.github.gezimos.inkos.data.weather

import android.content.Context
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.data.Prefs
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class WeatherRepository(private val appContext: Context) {

    private val prefs = Prefs(appContext)
    private val gson = Gson()
    private val cacheDir = File(appContext.filesDir, "weather_cache").apply { mkdirs() }

    fun getProvider(): WeatherProvider = WeatherProvider.fromStored(prefs.weatherProvider)

    fun setProvider(provider: WeatherProvider) {
        prefs.weatherProvider = provider.name
    }

    fun isProviderConfigured(provider: WeatherProvider): Boolean = WeatherSecrets.isConfigured(provider)

    fun getSavedCities(): List<SavedCity> {
        val raw = prefs.weatherCitiesJson
        if (raw.isBlank()) return emptyList()
        return try {
            val type = object : TypeToken<List<SavedCity>>() {}.type
            gson.fromJson<List<SavedCity>>(raw, type)
                .orEmpty()
                .filter { city ->
                    @Suppress("SENSELESS_COMPARISON")
                    city != null &&
                        city.id != null &&
                        city.id.isNotBlank() &&
                        city.name != null &&
                        city.name.isNotBlank() &&
                        city.latitude.isFinite() &&
                        city.longitude.isFinite()
                }
                .distinctBy { it.id }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCities(cities: List<SavedCity>) {
        prefs.weatherCitiesJson = gson.toJson(cities)
    }

    fun getActiveCityId(): String = prefs.weatherActiveCityId

    fun setActiveCityId(cityId: String) {
        prefs.weatherActiveCityId = cityId
    }

    fun getActiveCity(): SavedCity? {
        val cities = getSavedCities()
        if (cities.isEmpty()) return null
        val activeId = getActiveCityId()
        return cities.firstOrNull { it.id == activeId } ?: cities.first()
    }

    fun addCity(city: SavedCity): List<SavedCity> {
        val existing = getSavedCities().toMutableList()
        if (existing.none { it.id == city.id }) {
            existing.add(city)
            saveCities(existing)
        }
        setActiveCityId(city.id)
        return existing
    }

    fun removeCity(cityId: String): List<SavedCity> {
        val updated = getSavedCities().filterNot { it.id == cityId }
        saveCities(updated)
        WeatherProvider.entries.forEach { provider ->
            runCatching { cacheFileFor(cityId, provider).delete() }
        }
        if (getActiveCityId() == cityId) {
            setActiveCityId(updated.firstOrNull()?.id.orEmpty())
        }
        return updated
    }

    fun moveCity(cityId: String, delta: Int): List<SavedCity> {
        val list = getSavedCities().toMutableList()
        val index = list.indexOfFirst { it.id == cityId }
        if (index < 0) return list
        val target = (index + delta).coerceIn(0, list.lastIndex)
        if (target == index) return list
        val item = list.removeAt(index)
        list.add(target, item)
        saveCities(list)
        return list
    }

    fun getTemperatureUnit(): TemperatureUnit = TemperatureUnit.fromStored(prefs.weatherTempUnit)

    fun setTemperatureUnit(unit: TemperatureUnit) {
        prefs.weatherTempUnit = unit.name
    }

    fun getWindSpeedUnit(): WindSpeedUnit = WindSpeedUnit.fromStored(prefs.weatherWindUnit)

    fun setWindSpeedUnit(unit: WindSpeedUnit) {
        prefs.weatherWindUnit = unit.name
    }

    fun isShowAirQuality(): Boolean = prefs.weatherShowAirQuality

    fun setShowAirQuality(show: Boolean) {
        prefs.weatherShowAirQuality = show
    }

    fun isShowSunMoon(): Boolean = prefs.weatherShowSunMoon

    fun setShowSunMoon(show: Boolean) {
        prefs.weatherShowSunMoon = show
    }

    suspend fun loadCachedSnapshot(
        cityId: String,
        provider: WeatherProvider = getProvider()
    ): WeatherSnapshot? = withContext(Dispatchers.IO) {
        val file = cacheFileFor(cityId, provider)
        if (!file.exists()) return@withContext null
        try {
            val parsed = gson.fromJson(file.readText(Charsets.UTF_8), WeatherSnapshot::class.java)
            @Suppress("SENSELESS_COMPARISON")
            val valid = parsed != null &&
                parsed.cityId != null &&
                parsed.cityName != null &&
                parsed.current != null &&
                parsed.hourly != null &&
                parsed.daily != null &&
                parsed.current.timeIso != null
            if (!valid) {
                runCatching { file.delete() }
                null
            } else {
                parsed
            }
        } catch (_: Exception) {
            runCatching { file.delete() }
            null
        }
    }

    suspend fun refreshCity(
        city: SavedCity,
        provider: WeatherProvider = getProvider()
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        try {
            val includeAqi = isShowAirQuality()
            val snapshot = when (provider) {
                WeatherProvider.OPEN_METEO -> OpenMeteoClient.fetchWeatherSnapshot(
                    city = city,
                    includeAirQuality = includeAqi
                )
                WeatherProvider.MET_NORWAY -> MetNorwayClient.fetchWeatherSnapshot(
                    city = city,
                    airQuality = if (includeAqi) OpenMeteoClient.fetchAirQualityOnly(city) else null
                )
                WeatherProvider.BRIGHT_SKY -> BrightSkyClient.fetchWeatherSnapshot(
                    city = city,
                    airQuality = if (includeAqi) OpenMeteoClient.fetchAirQualityOnly(city) else null
                )
                WeatherProvider.AEMET -> {
                    val key = requireApiKey(provider)
                    AemetClient.fetchWeatherSnapshot(
                        city = city,
                        apiKey = key,
                        cacheDir = cacheDir,
                        airQuality = if (includeAqi) OpenMeteoClient.fetchAirQualityOnly(city) else null
                    )
                }
                WeatherProvider.OPEN_WEATHER -> {
                    val key = requireApiKey(provider)
                    OpenWeatherMapClient.fetchWeatherSnapshot(
                        city = city,
                        apiKey = key,
                        includeAirQuality = includeAqi
                    )
                }
                WeatherProvider.PIRATE_WEATHER -> {
                    val key = requireApiKey(provider)
                    PirateWeatherClient.fetchWeatherSnapshot(
                        city = city,
                        apiKey = key,
                        airQuality = if (includeAqi) OpenMeteoClient.fetchAirQualityOnly(city) else null
                    )
                }
            }
            saveSnapshotToCache(snapshot, provider)
            Result.success(snapshot)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun requireApiKey(provider: WeatherProvider): String {
        return WeatherSecrets.getApiKey(provider) ?: throw IllegalStateException(
            appContext.getString(
                R.string.weather_missing_api_key_error,
                provider.displayName,
                provider.secretEnvName.orEmpty()
            )
        )
    }

    suspend fun searchCities(query: String): Result<List<SavedCity>> = withContext(Dispatchers.IO) {
        try {
            val results = OpenMeteoClient.searchCities(query, Locale.getDefault().language)
            Result.success(results)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isStale(snapshot: WeatherSnapshot?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (snapshot == null) return true
        return (nowMillis - snapshot.fetchedAtMillis) >= CACHE_TTL_MILLIS
    }

    private fun saveSnapshotToCache(snapshot: WeatherSnapshot, provider: WeatherProvider) {
        try {
            cacheFileFor(snapshot.cityId, provider).writeText(gson.toJson(snapshot), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    private fun cacheFileFor(cityId: String, provider: WeatherProvider): File {
        val safeCity = cityId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val safeProvider = provider.name.lowercase(Locale.US)
        return File(cacheDir, "city_${safeCity}_${safeProvider}.json")
    }

    companion object {
        const val CACHE_TTL_MILLIS = 30L * 60L * 1000L // 30 minutes
    }
}

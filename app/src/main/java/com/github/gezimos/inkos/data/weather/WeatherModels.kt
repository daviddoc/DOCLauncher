package com.github.gezimos.inkos.data.weather

import com.github.gezimos.inkos.R
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

enum class WeatherProvider(
    val displayName: String,
    val requiresApiKey: Boolean,
    val secretEnvName: String?
) {
    OPEN_METEO("Open-Meteo", requiresApiKey = false, secretEnvName = null),
    MET_NORWAY("MET Norway", requiresApiKey = false, secretEnvName = null),
    BRIGHT_SKY("Bright Sky (DWD)", requiresApiKey = false, secretEnvName = null),
    AEMET("AEMET (España)", requiresApiKey = true, secretEnvName = "AEMET_API_KEY"),
    OPEN_WEATHER("OpenWeatherMap", requiresApiKey = true, secretEnvName = "OPENWEATHER_API_KEY"),
    PIRATE_WEATHER("Pirate Weather", requiresApiKey = true, secretEnvName = "PIRATEWEATHER_API_KEY");

    companion object {
        fun fromStored(value: String?): WeatherProvider =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: OPEN_METEO
    }
}

enum class TemperatureUnit(val symbol: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F");

    companion object {
        fun fromStored(value: String?): TemperatureUnit =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CELSIUS
    }
}

enum class WindSpeedUnit(val label: String) {
    KMH("km/h"),
    MPH("mph"),
    MS("m/s");

    companion object {
        fun fromStored(value: String?): WindSpeedUnit =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: KMH
    }
}

enum class WeatherCondition {
    CLEAR,
    PARTLY_CLOUDY,
    OVERCAST,
    FOG,
    DRIZZLE,
    RAIN,
    SNOW,
    THUNDERSTORM,
    UNKNOWN;

    fun descriptionResId(): Int = when (this) {
        CLEAR -> R.string.weather_cond_clear
        PARTLY_CLOUDY -> R.string.weather_cond_partly_cloudy
        OVERCAST -> R.string.weather_cond_overcast
        FOG -> R.string.weather_cond_fog
        DRIZZLE -> R.string.weather_cond_drizzle
        RAIN -> R.string.weather_cond_rain
        SNOW -> R.string.weather_cond_snow
        THUNDERSTORM -> R.string.weather_cond_thunderstorm
        UNKNOWN -> R.string.weather_cond_unknown
    }

    fun toSyntheticWmoCode(): Int = when (this) {
        CLEAR -> 0
        PARTLY_CLOUDY -> 2
        OVERCAST -> 3
        FOG -> 45
        DRIZZLE -> 53
        RAIN -> 63
        SNOW -> 73
        THUNDERSTORM -> 95
        UNKNOWN -> -1
    }

    companion object {
        /** Maps WMO weather interpretation codes used by Open-Meteo / Breezy Weather. */
        fun fromWmoCode(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY_CLOUDY
            3 -> OVERCAST
            45, 48 -> FOG
            51, 53, 55, 56, 57 -> DRIZZLE
            61, 63, 65, 66, 67, 80, 81, 82 -> RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> THUNDERSTORM
            else -> UNKNOWN
        }

        /** Maps MET Norway locationforecast symbol_code (e.g., "partlycloudy_day", "heavyrainandthunder"). */
        fun fromMetNorwaySymbol(symbol: String?): Pair<WeatherCondition, Boolean> {
            val s = symbol?.lowercase()?.trim().orEmpty()
            val isDay = !s.endsWith("_night")
            val cond = when {
                s.contains("thunder") -> THUNDERSTORM
                s.contains("snow") || s.contains("sleet") -> SNOW
                s.contains("rain") -> RAIN
                s.contains("fog") -> FOG
                s.startsWith("clearsky") -> CLEAR
                s.startsWith("fair") || s.startsWith("partlycloudy") -> PARTLY_CLOUDY
                s.startsWith("cloudy") -> OVERCAST
                else -> UNKNOWN
            }
            return cond to isDay
        }

        /** Maps Bright Sky & Pirate Weather icon strings (e.g., "clear-day", "partly-cloudy-night"). */
        fun fromIconSlug(icon: String?): Pair<WeatherCondition, Boolean> {
            val s = icon?.lowercase()?.trim().orEmpty()
            val isDay = !s.contains("night")
            val cond = when {
                s.contains("thunder") -> THUNDERSTORM
                s.contains("snow") || s.contains("sleet") || s.contains("hail") -> SNOW
                s.contains("rain") -> RAIN
                s.contains("fog") -> FOG
                s.startsWith("clear") -> CLEAR
                s.contains("partly-cloudy") -> PARTLY_CLOUDY
                s.contains("cloudy") || s.contains("wind") -> OVERCAST
                else -> UNKNOWN
            }
            return cond to isDay
        }

        /** Maps OpenWeatherMap condition IDs (2xx-8xx) and icon suffix ("d"/"n"). */
        fun fromOpenWeatherId(id: Int, icon: String? = null): Pair<WeatherCondition, Boolean> {
            val isDay = icon?.endsWith("n") != true
            val cond = when (id) {
                in 200..299 -> THUNDERSTORM
                in 300..399 -> DRIZZLE
                in 500..599 -> RAIN
                in 600..699 -> SNOW
                in 700..799 -> FOG
                800 -> CLEAR
                801, 802 -> PARTLY_CLOUDY
                803, 804 -> OVERCAST
                else -> UNKNOWN
            }
            return cond to isDay
        }

        /** Maps AEMET OpenData estadoCielo codes (e.g., "11", "12n", "24", "51", "81"). */
        fun fromAemetSkyCode(code: String?): Pair<WeatherCondition, Boolean> {
            val raw = code?.trim().orEmpty()
            val isDay = !raw.endsWith("n", ignoreCase = true)
            val num = raw.filter { it.isDigit() }.toIntOrNull() ?: return UNKNOWN to isDay
            val cond = when (num) {
                11 -> CLEAR
                12, 13, 14, 17 -> PARTLY_CLOUDY
                15, 16 -> OVERCAST
                in 23..27, in 43..46 -> RAIN
                in 33..36, in 71..74 -> SNOW
                in 51..54, in 61..64 -> THUNDERSTORM
                in 81..83 -> FOG
                else -> UNKNOWN
            }
            return cond to isDay
        }
    }
}

data class SavedCity(
    val id: String,
    val name: String,
    val admin1: String = "",
    val country: String = "",
    val countryCode: String = "",
    val latitude: Double,
    val longitude: Double,
    val timezone: String = "auto"
) {
    fun subtitle(): String {
        val parts = listOf(admin1.trim(), country.trim()).filter { it.isNotEmpty() }
        return parts.joinToString(", ")
    }

    fun shortLabel(): String {
        return if (countryCode.isNotBlank()) "$name, $countryCode" else name
    }
}

data class CurrentWeather(
    val timeIso: String,
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val humidityPercent: Int,
    val dewPointC: Double?,
    val pressureHpa: Double?,
    val windSpeedKmh: Double,
    val windGustsKmh: Double?,
    val windDirectionDeg: Int,
    val precipitationMm: Double,
    val cloudCoverPercent: Int?,
    val visibilityMeters: Double?,
    val uvIndex: Double?,
    val weatherCode: Int,
    val isDay: Boolean
) {
    val condition: WeatherCondition
        get() = WeatherCondition.fromWmoCode(weatherCode)
}

data class HourlyForecastItem(
    val timeIso: String,
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val precipitationProbability: Int,
    val precipitationMm: Double,
    val windSpeedKmh: Double,
    val windDirectionDeg: Int,
    val uvIndex: Double?,
    val weatherCode: Int,
    val isDay: Boolean
) {
    val condition: WeatherCondition
        get() = WeatherCondition.fromWmoCode(weatherCode)

    fun hourLabel(): String {
        val idx = timeIso.indexOf('T')
        return if (idx >= 0 && timeIso.length >= idx + 6) {
            timeIso.substring(idx + 1, idx + 6)
        } else {
            timeIso.takeLast(5)
        }
    }
}

data class DailyForecastItem(
    val dateIso: String,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val apparentTempMaxC: Double?,
    val apparentTempMinC: Double?,
    val precipitationProbabilityMax: Int,
    val precipitationSumMm: Double,
    val windSpeedMaxKmh: Double,
    val windDirectionDominantDeg: Int,
    val uvIndexMax: Double?,
    val sunriseIso: String,
    val sunsetIso: String
) {
    val condition: WeatherCondition
        get() = WeatherCondition.fromWmoCode(weatherCode)
}

data class AirQualitySnapshot(
    val europeanAqi: Int?,
    val usAqi: Int?,
    val pm25: Double?,
    val pm10: Double?,
    val nitrogenDioxide: Double?,
    val ozone: Double?,
    val sulphurDioxide: Double?,
    val carbonMonoxide: Double?
)

data class WeatherSnapshot(
    val cityId: String,
    val cityName: String,
    val timezone: String,
    val fetchedAtMillis: Long,
    val current: CurrentWeather,
    val hourly: List<HourlyForecastItem>,
    val daily: List<DailyForecastItem>,
    val airQuality: AirQualitySnapshot? = null,
    val providerId: String = WeatherProvider.OPEN_METEO.name
) {
    val provider: WeatherProvider
        get() = WeatherProvider.fromStored(providerId)
}

data class MoonPhaseInfo(
    val phaseFraction: Double, // 0.0 = New, 0.5 = Full
    val illuminationPercent: Int,
    val labelResId: Int
)

object WeatherFormatters {

    private fun Double.safeRoundToInt(fallback: Int = 0): Int =
        if (isFinite()) roundToInt() else fallback

    fun convertTemperature(celsius: Double, unit: TemperatureUnit): Double {
        if (!celsius.isFinite()) return 0.0
        return when (unit) {
            TemperatureUnit.CELSIUS -> celsius
            TemperatureUnit.FAHRENHEIT -> (celsius * 9.0 / 5.0) + 32.0
        }
    }

    fun formatTemperature(celsius: Double, unit: TemperatureUnit, includeUnit: Boolean = false): String {
        if (!celsius.isFinite()) return if (includeUnit) "--${unit.symbol}" else "--°"
        val rounded = convertTemperature(celsius, unit).safeRoundToInt()
        return if (includeUnit) "$rounded${unit.symbol}" else "$rounded°"
    }

    fun convertWindSpeed(kmh: Double, unit: WindSpeedUnit): Double {
        if (!kmh.isFinite()) return 0.0
        return when (unit) {
            WindSpeedUnit.KMH -> kmh
            WindSpeedUnit.MPH -> kmh * 0.621371
            WindSpeedUnit.MS -> kmh / 3.6
        }
    }

    fun formatWindSpeed(kmh: Double, unit: WindSpeedUnit): String {
        if (!kmh.isFinite()) return "-- ${unit.label}"
        val value = convertWindSpeed(kmh, unit)
        val formatted = if (unit == WindSpeedUnit.MS) {
            String.format(java.util.Locale.US, "%.1f", value)
        } else {
            value.safeRoundToInt().toString()
        }
        return "$formatted ${unit.label}"
    }

    fun cardinalDirection(degrees: Int): String {
        val normalized = ((degrees % 360) + 360) % 360
        val directions = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val index = ((normalized + 22.5) / 45.0).toInt() % 8
        return directions[index]
    }

    fun formatPrecipitationMm(mm: Double): String {
        if (!mm.isFinite() || mm < 0.05) {
            return "0 mm"
        }
        return if (mm < 10.0) {
            String.format(java.util.Locale.US, "%.1f mm", mm)
        } else {
            "${mm.safeRoundToInt()} mm"
        }
    }

    fun formatVisibility(meters: Double, windUnit: WindSpeedUnit): String {
        if (!meters.isFinite() || meters < 0.0) return "--"
        return if (windUnit == WindSpeedUnit.MPH) {
            val miles = meters / 1609.34
            if (miles >= 10.0) "${miles.safeRoundToInt()} mi"
            else String.format(java.util.Locale.US, "%.1f mi", miles)
        } else {
            val km = meters / 1000.0
            if (km >= 10.0) "${km.safeRoundToInt()} km"
            else String.format(java.util.Locale.US, "%.1f km", km)
        }
    }

    fun formatPressure(hpa: Double): String =
        if (hpa.isFinite()) "${hpa.safeRoundToInt()} hPa" else "--"

    fun extractTimeHHmm(isoDateTime: String): String {
        val idx = isoDateTime.indexOf('T')
        return if (idx >= 0 && isoDateTime.length >= idx + 6) {
            isoDateTime.substring(idx + 1, idx + 6)
        } else {
            "--:--"
        }
    }

    fun computeDaylightDuration(sunriseIso: String, sunsetIso: String): String? {
        return try {
            val sunrise = LocalDateTime.parse(sunriseIso)
            val sunset = LocalDateTime.parse(sunsetIso)
            val duration = Duration.between(sunrise, sunset)
            if (duration.isNegative) return null
            val hours = duration.toHours()
            val minutes = duration.toMinutes() % 60
            "${hours}h ${minutes}m"
        } catch (_: Exception) {
            null
        }
    }

    /** Returns progress 0f..1f of current time between sunrise and sunset, or null if invalid. */
    fun computeSunProgress(currentIso: String, sunriseIso: String, sunsetIso: String): Float? {
        return try {
            val now = LocalDateTime.parse(currentIso)
            val sunrise = LocalDateTime.parse(sunriseIso)
            val sunset = LocalDateTime.parse(sunsetIso)
            val total = Duration.between(sunrise, sunset).toMinutes().toFloat()
            if (total <= 0f) return null
            val elapsed = Duration.between(sunrise, now).toMinutes().toFloat()
            (elapsed / total).coerceIn(0f, 1f)
        } catch (_: Exception) {
            null
        }
    }

    fun formatDayLabel(dateIso: String, locale: java.util.Locale = java.util.Locale.getDefault()): String {
        return try {
            val date = LocalDate.parse(dateIso)
            val formatter = DateTimeFormatter.ofPattern("EEE d", locale)
            date.format(formatter).replaceFirstChar { it.titlecase(locale) }
        } catch (_: Exception) {
            dateIso
        }
    }

    fun uvCategoryResId(uvIndex: Double): Int = when {
        uvIndex < 3.0 -> R.string.weather_uv_low
        uvIndex < 6.0 -> R.string.weather_uv_moderate
        uvIndex < 8.0 -> R.string.weather_uv_high
        uvIndex < 11.0 -> R.string.weather_uv_very_high
        else -> R.string.weather_uv_extreme
    }

    fun europeanAqiCategoryResId(aqi: Int): Int = when {
        aqi <= 20 -> R.string.weather_aqi_good
        aqi <= 40 -> R.string.weather_aqi_fair
        aqi <= 60 -> R.string.weather_aqi_moderate
        aqi <= 80 -> R.string.weather_aqi_poor
        aqi <= 100 -> R.string.weather_aqi_very_poor
        else -> R.string.weather_aqi_extremely_poor
    }

    /**
     * Computes astronomical moon phase fraction & illumination for a given ISO date (`yyyy-MM-dd`)
     * using the standard synodic month cycle (29.53058867 days) from reference new moon 2000-01-06 18:14 UTC.
     */
    fun computeMoonPhase(dateIso: String): MoonPhaseInfo {
        val date = try {
            LocalDate.parse(dateIso)
        } catch (_: Exception) {
            LocalDate.now()
        }
        val noonSeconds = date.atTime(12, 0).toEpochSecond(ZoneOffset.UTC).toDouble()
        val refNewMoonSeconds = 947182440.0 // 2000-01-06T18:14:00Z
        val synodicSeconds = 29.53058867 * 86400.0
        val cycles = (noonSeconds - refNewMoonSeconds) / synodicSeconds
        val phase = cycles - floor(cycles) // 0.0..1.0
        val illumination = ((1.0 - cos(2.0 * PI * phase)) / 2.0 * 100.0).roundToInt().coerceIn(0, 100)
        val labelRes = when {
            phase < 0.03 || phase >= 0.97 -> R.string.weather_moon_new
            phase < 0.22 -> R.string.weather_moon_waxing_crescent
            phase < 0.28 -> R.string.weather_moon_first_quarter
            phase < 0.47 -> R.string.weather_moon_waxing_gibbous
            phase < 0.53 -> R.string.weather_moon_full
            phase < 0.72 -> R.string.weather_moon_waning_gibbous
            phase < 0.78 -> R.string.weather_moon_last_quarter
            else -> R.string.weather_moon_waning_crescent
        }
        return MoonPhaseInfo(
            phaseFraction = phase,
            illuminationPercent = illumination,
            labelResId = labelRes
        )
    }

    /**
     * Computes approximate local sunrise and sunset ISO strings (`yyyy-MM-ddTHH:mm`) for providers
     * that do not return ephemeris directly (e.g. MET Norway, Bright Sky).
     */
    fun computeSunriseSunsetIso(
        latitude: Double,
        longitude: Double,
        dateIso: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<String, String> {
        return try {
            val date = LocalDate.parse(dateIso)
            val dayOfYear = date.dayOfYear.toDouble()
            val latRad = Math.toRadians(latitude.coerceIn(-66.0, 66.0))
            val declRad = Math.toRadians(23.44) * sin(2.0 * PI * (284.0 + dayOfYear) / 365.0)
            val cosH = (cos(Math.toRadians(90.833)) / (cos(latRad) * cos(declRad))) -
                (tan(latRad) * tan(declRad))
            if (cosH < -1.0 || cosH > 1.0) return "" to ""
            val halfDayHours = Math.toDegrees(acos(cosH)) / 15.0
            val b = 2.0 * PI * (dayOfYear - 81.0) / 364.0
            val eqOfTimeMin = 9.87 * sin(2.0 * b) - 7.53 * cos(b) - 1.5 * sin(b)
            val solarNoonUtcMin = 720.0 - 4.0 * longitude - eqOfTimeMin
            val sunriseUtcMin = solarNoonUtcMin - halfDayHours * 60.0
            val sunsetUtcMin = solarNoonUtcMin + halfDayHours * 60.0

            val dayStartUtc = date.atStartOfDay().toInstant(ZoneOffset.UTC)
            val sunriseLocal = Instant.ofEpochSecond(dayStartUtc.epochSecond + (sunriseUtcMin * 60.0).roundToInt())
                .atZone(zoneId).toLocalDateTime()
            val sunsetLocal = Instant.ofEpochSecond(dayStartUtc.epochSecond + (sunsetUtcMin * 60.0).roundToInt())
                .atZone(zoneId).toLocalDateTime()
            val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
            sunriseLocal.format(fmt) to sunsetLocal.format(fmt)
        } catch (_: Exception) {
            "" to ""
        }
    }

    fun resolveZoneId(timezone: String?): ZoneId {
        if (timezone.isNullOrBlank() || timezone.equals("auto", ignoreCase = true)) {
            return ZoneId.systemDefault()
        }
        return runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.systemDefault() }
    }
}

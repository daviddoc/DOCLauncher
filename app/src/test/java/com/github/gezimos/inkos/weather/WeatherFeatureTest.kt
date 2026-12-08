package com.github.gezimos.inkos.weather

import com.github.gezimos.inkos.data.weather.AemetClient
import com.github.gezimos.inkos.data.weather.BrightSkyClient
import com.github.gezimos.inkos.data.weather.MetNorwayClient
import com.github.gezimos.inkos.data.weather.OpenMeteoClient
import com.github.gezimos.inkos.data.weather.OpenWeatherMapClient
import com.github.gezimos.inkos.data.weather.PirateWeatherClient
import com.github.gezimos.inkos.data.weather.SavedCity
import com.github.gezimos.inkos.data.weather.TemperatureUnit
import com.github.gezimos.inkos.data.weather.WeatherCondition
import com.github.gezimos.inkos.data.weather.WeatherFormatters
import com.github.gezimos.inkos.data.weather.WeatherProvider
import com.github.gezimos.inkos.data.weather.WindSpeedUnit
import com.github.gezimos.inkos.ui.weather.computeDailyTempBarFractions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class WeatherFeatureTest {

    private val valladolid = SavedCity(
        id = "3106672",
        name = "Valladolid",
        admin1 = "Castilla y León",
        country = "Spain",
        countryCode = "ES",
        latitude = 41.655,
        longitude = -4.723,
        timezone = "Europe/Madrid"
    )

    @Test
    fun parseGeocodingResponse_extractsAndDeduplicatesCities() {
        val json = """
            {
              "results": [
                {
                  "id": 3106672,
                  "name": "Valladolid",
                  "latitude": 41.65518,
                  "longitude": -4.72372,
                  "country_code": "ES",
                  "timezone": "Europe/Madrid",
                  "country": "Spain",
                  "admin1": "Castille and León"
                },
                {
                  "id": 3106672,
                  "name": "Valladolid Duplicate",
                  "latitude": 41.65518,
                  "longitude": -4.72372
                },
                {
                  "id": 3514783,
                  "name": "Valladolid",
                  "latitude": 20.68964,
                  "longitude": -88.20225,
                  "country_code": "MX",
                  "country": "Mexico"
                }
              ]
            }
        """.trimIndent()

        val cities = OpenMeteoClient.parseGeocodingResponse(json)
        assertEquals(2, cities.size)
        assertEquals("Valladolid", cities[0].name)
        assertEquals("Castille and León, Spain", cities[0].subtitle())
        assertEquals("Valladolid, ES", cities[0].shortLabel())
        assertEquals("Mexico", cities[1].subtitle())
    }

    @Test
    fun parseGeocodingResponse_emptyWhenNoResults() {
        val cities = OpenMeteoClient.parseGeocodingResponse("""{"generationtime_ms": 0.4}""")
        assertTrue(cities.isEmpty())
    }

    @Test
    fun parseOpenMeteoForecastResponse_slicesHourlyFromCurrentHourAndExtractsDetails() {
        val forecastJson = """
            {
              "timezone": "Europe/Madrid",
              "current": {
                "time": "2026-11-26T10:15",
                "temperature_2m": 12.4,
                "relative_humidity_2m": 68,
                "apparent_temperature": 11.0,
                "is_day": 1,
                "precipitation": 0.2,
                "weather_code": 61,
                "cloud_cover": 80,
                "pressure_msl": 1016.4,
                "wind_speed_10m": 18.5,
                "wind_direction_10m": 225,
                "wind_gusts_10m": 29.0
              },
              "hourly": {
                "time": ["2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00", "2026-11-26T12:00"],
                "temperature_2m": [10.0, 12.4, 13.5, 14.2],
                "apparent_temperature": [9.0, 11.0, 12.3, 13.1],
                "dew_point_2m": [5.0, 6.8, 7.0, 7.1],
                "precipitation_probability": [20, 65, 50, 15],
                "precipitation": [0.0, 0.4, 0.2, 0.0],
                "weather_code": [3, 61, 61, 2],
                "visibility": [9000.0, 12400.0, 15000.0, 20000.0],
                "wind_speed_10m": [14.0, 18.5, 19.0, 16.0],
                "wind_direction_10m": [210, 225, 230, 240],
                "uv_index": [0.8, 2.3, 3.1, 3.4],
                "is_day": [1, 1, 1, 1]
              },
              "daily": {
                "time": ["2026-11-26", "2026-11-27"],
                "weather_code": [61, 0],
                "temperature_2m_max": [15.0, 17.5],
                "temperature_2m_min": [6.2, 4.8],
                "apparent_temperature_max": [14.0, 16.8],
                "apparent_temperature_min": [4.5, 3.2],
                "sunrise": ["2026-11-26T08:15", "2026-11-27T08:16"],
                "sunset": ["2026-11-26T17:55", "2026-11-27T17:54"],
                "uv_index_max": [3.4, 3.8],
                "precipitation_sum": [3.2, 0.0],
                "precipitation_probability_max": [75, 5],
                "wind_speed_10m_max": [24.0, 12.0],
                "wind_direction_10m_dominant": [225, 90]
              }
            }
        """.trimIndent()

        val aqiJson = """
            {
              "current": {
                "european_aqi": 24,
                "us_aqi": 31,
                "pm2_5": 6.4,
                "pm10": 11.2,
                "nitrogen_dioxide": 14.0,
                "ozone": 48.0
              }
            }
        """.trimIndent()

        val aqi = OpenMeteoClient.parseAirQualityResponse(aqiJson)
        assertNotNull(aqi)
        assertEquals(24, aqi!!.europeanAqi)

        val snapshot = OpenMeteoClient.parseForecastResponse(valladolid, forecastJson, aqi, 1_700_000_000_000L)
        assertEquals(WeatherProvider.OPEN_METEO, snapshot.provider)
        assertEquals(WeatherCondition.RAIN, snapshot.current.condition)
        assertEquals(6.8, snapshot.current.dewPointC!!, 0.01)
        assertEquals(3, snapshot.hourly.size)
        assertEquals("10:00", snapshot.hourly[0].hourLabel())
        assertEquals(2, snapshot.daily.size)
    }

    @Test
    fun parseMetNorwayResponse_parsesCurrentHourlyDailyAndWindConversion() {
        val metJson = """
            {
              "properties": {
                "timeseries": [
                  {
                    "time": "2026-11-26T11:00:00Z",
                    "data": {
                      "instant": {
                        "details": {
                          "air_pressure_at_sea_level": 1020.5,
                          "air_temperature": 14.0,
                          "cloud_area_fraction": 40.0,
                          "dew_point_temperature": 6.0,
                          "relative_humidity": 55.0,
                          "ultraviolet_index_clear_sky": 3.2,
                          "wind_from_direction": 180.0,
                          "wind_speed": 5.0,
                          "wind_speed_of_gust": 8.0
                        }
                      },
                      "next_1_hours": {
                        "summary": { "symbol_code": "partlycloudy_day" },
                        "details": { "precipitation_amount": 0.0, "probability_of_precipitation": 10.0 }
                      },
                      "next_6_hours": {
                        "summary": { "symbol_code": "rain" },
                        "details": { "air_temperature_max": 16.0, "air_temperature_min": 10.0, "precipitation_amount": 1.2 }
                      }
                    }
                  },
                  {
                    "time": "2026-11-27T11:00:00Z",
                    "data": {
                      "instant": {
                        "details": {
                          "air_temperature": 11.0,
                          "relative_humidity": 70.0,
                          "wind_from_direction": 90.0,
                          "wind_speed": 3.0
                        }
                      },
                      "next_6_hours": {
                        "summary": { "symbol_code": "clearsky_day" },
                        "details": { "air_temperature_max": 13.0, "air_temperature_min": 5.0, "precipitation_amount": 0.0 }
                      }
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val snap = MetNorwayClient.parseResponse(valladolid, metJson, null, 1_795_690_800_000L)
        assertEquals(WeatherProvider.MET_NORWAY, snap.provider)
        assertEquals(14.0, snap.current.temperatureC, 0.01)
        assertEquals(18.0, snap.current.windSpeedKmh, 0.01) // 5 m/s * 3.6
        assertEquals(WeatherCondition.PARTLY_CLOUDY, snap.current.condition)
        assertEquals(2, snap.daily.size)
        assertEquals(16.0, snap.daily[0].tempMaxC, 0.01)
        assertTrue(snap.daily[0].sunriseIso.contains("T"))
    }

    @Test
    fun parseBrightSkyResponse_parsesCurrentHourlyAndDaily() {
        val fetchedMs = java.time.OffsetDateTime.parse("2026-11-26T10:00:00+01:00").toInstant().toEpochMilli()
        val weatherJson = """
            {
              "weather": [
                {
                  "timestamp": "2026-11-26T10:00:00+01:00",
                  "temperature": 11.5,
                  "relative_humidity": 72,
                  "dew_point": 6.5,
                  "pressure_msl": 1018.0,
                  "wind_speed": 15.0,
                  "wind_gust_speed": 25.0,
                  "wind_direction": 270,
                  "precipitation": 0.5,
                  "precipitation_probability": 60,
                  "cloud_cover": 85,
                  "visibility": 11000,
                  "icon": "rain"
                },
                {
                  "timestamp": "2026-11-26T14:00:00+01:00",
                  "temperature": 14.0,
                  "relative_humidity": 65,
                  "wind_speed": 12.0,
                  "wind_direction": 260,
                  "precipitation": 0.0,
                  "precipitation_probability": 20,
                  "icon": "partly-cloudy-day"
                }
              ]
            }
        """.trimIndent()

        val snap = BrightSkyClient.parseResponse(valladolid, weatherJson, null, null, fetchedMs)
        assertEquals(WeatherProvider.BRIGHT_SKY, snap.provider)
        assertEquals(11.5, snap.current.temperatureC, 0.01)
        assertEquals(WeatherCondition.RAIN, snap.current.condition)
        assertEquals(2, snap.hourly.size)
        assertEquals(1, snap.daily.size)
        assertEquals(14.0, snap.daily[0].tempMaxC, 0.01)
        assertEquals(11.5, snap.daily[0].tempMinC, 0.01)
    }

    @Test
    fun parseOpenWeatherMapResponse_parsesCurrentForecastAndAirPollution() {
        val curJson = """
            {
              "dt": 1795687200,
              "timezone": 3600,
              "main": { "temp": 13.0, "feels_like": 12.2, "pressure": 1015, "humidity": 62 },
              "visibility": 10000,
              "wind": { "speed": 4.0, "deg": 120, "gust": 7.0 },
              "clouds": { "all": 30 },
              "weather": [{ "id": 801, "icon": "02d" }],
              "sys": { "sunrise": 1795677300, "sunset": 1795712100 }
            }
        """.trimIndent()

        val fcJson = """
            {
              "list": [
                {
                  "dt": 1795698000,
                  "main": { "temp": 15.0, "feels_like": 14.0, "temp_min": 14.0, "temp_max": 16.0 },
                  "weather": [{ "id": 500, "icon": "10d" }],
                  "wind": { "speed": 5.0, "deg": 180 },
                  "pop": 0.45,
                  "rain": { "3h": 1.4 }
                }
              ]
            }
        """.trimIndent()

        val airJson = """
            {
              "list": [
                { "main": { "aqi": 2 }, "components": { "pm2_5": 7.5, "pm10": 14.2, "no2": 12.0, "o3": 55.0 } }
              ]
            }
        """.trimIndent()

        val snap = OpenWeatherMapClient.parseResponse(valladolid, curJson, fcJson, airJson, 1795687200_000L)
        assertEquals(WeatherProvider.OPEN_WEATHER, snap.provider)
        assertEquals(13.0, snap.current.temperatureC, 0.01)
        assertEquals(14.4, snap.current.windSpeedKmh, 0.01)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, snap.current.condition)
        assertEquals(1, snap.hourly.size)
        assertEquals(45, snap.hourly[0].precipitationProbability)
        assertEquals(35, snap.airQuality?.europeanAqi)
    }

    @Test
    fun parsePirateWeatherResponse_parsesSiUnitsCorrectly() {
        val pirateJson = """
            {
              "timezone": "Europe/Madrid",
              "currently": {
                "time": 1795687200,
                "icon": "clear-night",
                "temperature": 9.5,
                "apparentTemperature": 8.0,
                "dewPoint": 4.2,
                "humidity": 0.74,
                "pressure": 1021.0,
                "windSpeed": 3.0,
                "windGust": 6.0,
                "windBearing": 315,
                "cloudCover": 0.1,
                "uvIndex": 0.0,
                "visibility": 16.0,
                "precipIntensity": 0.0
              },
              "hourly": {
                "data": [
                  { "time": 1795687200, "icon": "clear-night", "temperature": 9.5, "apparentTemperature": 8.0, "precipProbability": 0.1, "precipIntensity": 0.0, "windSpeed": 3.0, "windBearing": 315, "uvIndex": 0.0 }
                ]
              },
              "daily": {
                "data": [
                  { "time": 1795651200, "icon": "partly-cloudy-day", "sunriseTime": 1795677300, "sunsetTime": 1795712100, "temperatureHigh": 15.2, "temperatureLow": 4.1, "precipProbability": 0.25, "precipAccumulation": 0.3, "windSpeed": 4.5, "windBearing": 270, "uvIndex": 3.0 }
                ]
              }
            }
        """.trimIndent()

        val snap = PirateWeatherClient.parseResponse(valladolid, pirateJson, null, 1795687200_000L)
        assertEquals(WeatherProvider.PIRATE_WEATHER, snap.provider)
        assertEquals(WeatherCondition.CLEAR, snap.current.condition)
        assertFalse(snap.current.isDay)
        assertEquals(74, snap.current.humidityPercent)
        assertEquals(10.8, snap.current.windSpeedKmh, 0.01)
        assertEquals(16000.0, snap.current.visibilityMeters!!, 0.1)
        assertEquals(1, snap.daily.size)
        assertEquals(15.2, snap.daily[0].tempMaxC, 0.01)
    }

    @Test
    fun parseAemetMunicipiosAndForecasts_matchesSpainAndParsesDailyHourly() {
        val municipiosJson = """
            [
              { "id": "id28079", "nombre": "Madrid", "latitud_dec": "40.416775", "longitud_dec": "-3.703790" },
              { "id": "id47186", "nombre": "Valladolid", "latitud_dec": "41.652328", "longitud_dec": "-4.728541" }
            ]
        """.trimIndent()
        val list = AemetClient.parseMunicipiosList(municipiosJson)
        val nearest = AemetClient.findNearestMunicipio(41.655, -4.723, list)
        assertNotNull(nearest)
        assertEquals("47186", nearest!!.code5)
        assertNull(AemetClient.findNearestMunicipio(48.8566, 2.3522, list)) // Paris outside Spain

        val fetchedMs = java.time.OffsetDateTime.parse("2026-11-26T10:00:00+01:00").toInstant().toEpochMilli()
        val dailyJson = """
            [
              {
                "prediccion": {
                  "dia": [
                    {
                      "fecha": "2026-11-26T00:00:00",
                      "temperatura": { "maxima": 14, "minima": 3 },
                      "sensTermica": { "maxima": 13, "minima": 1 },
                      "probPrecipitacion": [{ "value": 40, "periodo": "00-24" }],
                      "estadoCielo": [{ "value": "14", "periodo": "00-24" }],
                      "viento": [{ "direccion": "SO", "velocidad": 15, "periodo": "00-24" }],
                      "uvMax": 3
                    }
                  ]
                }
              }
            ]
        """.trimIndent()
        val hourlyJson = """
            [
              {
                "prediccion": {
                  "dia": [
                    {
                      "fecha": "2026-11-26T00:00:00",
                      "orto": "08:15",
                      "ocaso": "17:55",
                      "temperatura": [{ "value": "11", "periodo": "10" }, { "value": "13", "periodo": "11" }],
                      "sensTermica": [{ "value": "10", "periodo": "10" }, { "value": "12", "periodo": "11" }],
                      "estadoCielo": [{ "value": "12", "periodo": "10" }, { "value": "24", "periodo": "11" }],
                      "precipitacion": [{ "value": "0", "periodo": "10" }, { "value": "Ip", "periodo": "11" }],
                      "probPrecipitacion": [{ "value": "35", "periodo": "0713" }],
                      "vientoAndRachaMax": [{ "direccion": ["SO"], "velocidad": ["16"], "periodo": "10" }]
                    }
                  ]
                }
              }
            ]
        """.trimIndent()

        val snap = AemetClient.parseResponse(valladolid, dailyJson, hourlyJson, null, fetchedMs)
        assertEquals(WeatherProvider.AEMET, snap.provider)
        assertEquals(11.0, snap.current.temperatureC, 0.01)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, snap.current.condition)
        assertEquals(2, snap.hourly.size)
        assertEquals(35, snap.hourly[0].precipitationProbability)
        assertEquals(WeatherCondition.RAIN, snap.hourly[1].condition)
        assertEquals("2026-11-26T08:15", snap.daily[0].sunriseIso)
        assertEquals("2026-11-26T17:55", snap.daily[0].sunsetIso)
    }

    @Test
    fun conditionMappersAndFormatters_coverAllProviders() {
        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmoCode(0))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromMetNorwaySymbol("heavyrainandthunder").first)
        assertEquals(WeatherCondition.SNOW, WeatherCondition.fromIconSlug("snow").first)
        assertEquals(WeatherCondition.DRIZZLE, WeatherCondition.fromOpenWeatherId(301, "09d").first)
        assertEquals(WeatherCondition.FOG, WeatherCondition.fromAemetSkyCode("81n").first)
        assertFalse(WeatherCondition.fromAemetSkyCode("81n").second)

        assertEquals("32°F", WeatherFormatters.formatTemperature(0.0, TemperatureUnit.FAHRENHEIT, includeUnit = true))
        assertEquals("10.0 m/s", WeatherFormatters.formatWindSpeed(36.0, WindSpeedUnit.MS))
        assertEquals("SW", WeatherFormatters.cardinalDirection(225))
        assertEquals("9h 40m", WeatherFormatters.computeDaylightDuration("2026-11-26T08:15", "2026-11-26T17:55"))

        val (sr, ss) = WeatherFormatters.computeSunriseSunsetIso(
            41.655, -4.723, "2026-06-21", ZoneId.of("Europe/Madrid")
        )
        assertTrue(sr.startsWith("2026-06-21T06:"))
        assertTrue(ss.startsWith("2026-06-21T21:") || ss.startsWith("2026-06-21T22:"))
    }

    @Test
    fun computeDailyTempBarFractions_handlesHighMinBoundaryAndNonFiniteValuesWithoutCrashing() {
        // Exact IEEE-754 regression case: (19 - 2) / 18 = 0.944 -> previously clamped to 0.92f,
        // where 1f - 0.92f == 0.07999998f < 0.08f threw IllegalArgumentException in coerceIn.
        val (start, width, end) = computeDailyTempBarFractions(
            tempMinC = 19.0,
            tempMaxC = 20.0,
            globalMin = 2.0,
            span = 18.0
        )
        assertTrue(start in 0f..0.90f)
        assertTrue(width >= 0.08f)
        assertTrue(end >= 0f)
        assertEquals(1f, start + width + end, 0.001f)

        // Edge cases: zero span, inverted min/max, NaN, Infinity
        val edgeCases = listOf(
            computeDailyTempBarFractions(10.0, 10.0, 10.0, 0.0),
            computeDailyTempBarFractions(18.0, 12.0, 5.0, 15.0),
            computeDailyTempBarFractions(Double.NaN, 15.0, 0.0, 20.0),
            computeDailyTempBarFractions(5.0, Double.POSITIVE_INFINITY, 0.0, 20.0),
            computeDailyTempBarFractions(5.0, 10.0, Double.NaN, Double.POSITIVE_INFINITY)
        )
        edgeCases.forEach { (s, w, e) ->
            assertTrue(s.isFinite() && s >= 0f)
            assertTrue(w.isFinite() && w >= 0.08f)
            assertTrue(e.isFinite() && e >= 0f)
            assertEquals(1f, s + w + e, 0.001f)
        }
    }

    @Test
    fun formatters_handleNonFiniteValuesSafely() {
        assertEquals("--°", WeatherFormatters.formatTemperature(Double.NaN, TemperatureUnit.CELSIUS))
        assertEquals("--°F", WeatherFormatters.formatTemperature(Double.POSITIVE_INFINITY, TemperatureUnit.FAHRENHEIT, includeUnit = true))
        assertEquals("-- km/h", WeatherFormatters.formatWindSpeed(Double.NaN, WindSpeedUnit.KMH))
        assertEquals("0 mm", WeatherFormatters.formatPrecipitationMm(Double.NaN))
        assertEquals("--", WeatherFormatters.formatVisibility(Double.POSITIVE_INFINITY, WindSpeedUnit.KMH))
        assertEquals("--", WeatherFormatters.formatPressure(Double.NaN))
    }
}

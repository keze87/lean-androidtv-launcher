package ar.carpincho.launcher

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

object LauncherApi {

    private const val USER_AGENT = "ElLauncherDelCarpincho/1.0 (AndroidTV)"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000

    private sealed interface HttpResult {
        data class Ok(val body: String) : HttpResult
        data class HttpError(val code: Int) : HttpResult
        data class NetworkError(val message: String) : HttpResult
    }

    fun buildWallhavenUrl(
        query: String,
        sorting: String,
        minResolution: String,
        apiKey: String,
        page: Int = 1
    ): String {
        val cleanQuery = query.trim()
        val cleanSorting = normalizeWallhavenSorting(sorting)
        val cleanRes = normalizeWallhavenResolution(minResolution)
        val queryParam = if (cleanQuery.isNotEmpty()) {
            "q=${URLEncoder.encode(cleanQuery, "UTF-8")}&"
        } else {
            ""
        }
        val encodedSorting = URLEncoder.encode(cleanSorting, "UTF-8")
        val encodedRes = URLEncoder.encode(cleanRes, "UTF-8")
        val keyParam = apiKey.trim().takeIf { it.isNotEmpty() }?.let {
            "&apikey=${URLEncoder.encode(it, "UTF-8")}"
        }.orEmpty()
        val pageParam = if (page > 1) "&page=$page" else ""
        return "https://wallhaven.cc/api/v1/search?${queryParam}sorting=$encodedSorting&ratios=16x9&atleast=$encodedRes&purity=100$keyParam$pageParam"
    }

    fun parseWallhavenJson(jsonText: String): WallhavenResult {
        return try {
            val root = JSONObject(jsonText)
            val data = root.optJSONArray("data")
                ?: return WallhavenResult.Error("Respuesta inesperada de Wallhaven", retryable = false)

            val seenUrls = mutableSetOf<String>()
            val items = buildList {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val path = item.optString("path", "").trim()
                    if (path.isBlank() || !seenUrls.add(path)) continue
                    add(
                        WallpaperItem(
                            id = item.optString("id", "wh-$i").ifBlank { "wh-$i" },
                            url = path,
                            resolution = item.optString("resolution", "1920x1080").ifBlank { "1920x1080" }
                        )
                    )
                }
            }
            if (items.isEmpty()) WallhavenResult.Empty else WallhavenResult.Success(items)
        } catch (_: JSONException) {
            WallhavenResult.Error("No se pudo interpretar la respuesta de Wallhaven", retryable = false)
        }
    }

    sealed interface WallhavenRawResult {
        data class Ok(val json: String) : WallhavenRawResult
        data class Error(val message: String, val retryable: Boolean) : WallhavenRawResult
    }

    suspend fun fetchWallhavenRaw(
        query: String,
        sorting: String,
        minResolution: String,
        apiKey: String,
        page: Int = 1
    ): WallhavenRawResult = withContext(Dispatchers.IO) {
        val endpoint = buildWallhavenUrl(query, sorting, minResolution, apiKey, page)
        when (val response = httpGet(endpoint)) {
            is HttpResult.Ok -> WallhavenRawResult.Ok(response.body)
            is HttpResult.HttpError -> when (response.code) {
                401, 403 -> WallhavenRawResult.Error("API Key de Wallhaven inválida o sin permisos", retryable = false)
                429 -> WallhavenRawResult.Error("Wallhaven limitó temporalmente las consultas", retryable = true)
                in 500..599 -> WallhavenRawResult.Error("Wallhaven no está disponible en este momento", retryable = true)
                else -> WallhavenRawResult.Error("Error al consultar Wallhaven (HTTP ${response.code})", retryable = false)
            }

            is HttpResult.NetworkError -> WallhavenRawResult.Error(response.message, retryable = true)
        }
    }

    fun buildWeatherUrl(city: String): String {
        val cleanCity = city.trim()
        val encodedPath = if (cleanCity.isEmpty()) {
            ""
        } else {
            URLEncoder.encode(cleanCity, "UTF-8").replace("+", "%20")
        }
        return "https://wttr.in/$encodedPath?format=j1&lang=es"
    }

    private fun translateMoonPhase(raw: String): String = when (raw) {
        "New Moon" -> "Luna nueva"
        "Waxing Crescent" -> "Luna creciente"
        "First Quarter" -> "Cuarto creciente"
        "Waxing Gibbous" -> "Gibosa creciente"
        "Full Moon" -> "Luna llena"
        "Waning Gibbous" -> "Gibosa menguante"
        "Last Quarter" -> "Cuarto menguante"
        "Waning Crescent" -> "Luna menguante"
        "" -> "--"
        else -> raw
    }

    fun parseWeatherJson(
        jsonText: String,
        requestedCity: String,
        useFahrenheit: Boolean
    ): WeatherState {
        return try {
            val root = JSONObject(jsonText)
            val current = root.optJSONArray("current_condition")?.optJSONObject(0)
                ?: return weatherErrorState(requestedCity, "Datos climáticos incompletos")
            val area = root.optJSONArray("nearest_area")?.optJSONObject(0)

            val tempUnit = if (useFahrenheit) "°F" else "°C"
            val speedUnit = if (useFahrenheit) "mph" else "km/h"
            val distanceUnit = if (useFahrenheit) "mi" else "km"

            val rawTemp = if (useFahrenheit) current.optString("temp_F", "") else current.optString("temp_C", "")
            val rawFeels =
                if (useFahrenheit) current.optString("FeelsLikeF", "") else current.optString("FeelsLikeC", "")
            val rawHumidity = current.optString("humidity", "").trim()
            val rawWindSpeed = if (useFahrenheit) {
                current.optString("windspeedMiles", "")
            } else {
                current.optString("windspeedKmph", "")
            }
            val windDir = current.optString("winddir16Point", "").trim()
            val rawPressure = current.optString("pressure", "").trim()
            val rawVisibility = if (useFahrenheit) {
                current.optString("visibilityMiles", "")
            } else {
                current.optString("visibility", "")
            }
            val rawUv = current.optString("uvIndex", "").trim()
            val rawCloud = current.optString("cloudcover", "").trim()
            val rawPrecip = current.optString("precipMM", "").trim()

            val weatherCode = current.optString("weatherCode", "").trim().toIntOrNull() ?: 113

            val descEs = current.optJSONArray("lang_es")?.optJSONObject(0)?.optString("value", "")?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: current.optJSONArray("weatherDesc")?.optJSONObject(0)?.optString("value", "")?.trim()
                    ?.takeIf { it.isNotEmpty() }
                ?: "Sin descripción"

            val resolvedCity = requestedCity.trim().ifBlank {
                area?.optJSONArray("areaName")?.optJSONObject(0)?.optString("value", "")?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: "Ubicación actual"
            }

            val windFormatted = formatNumberMetric(rawWindSpeed, " $speedUnit").let { base ->
                if (base != "--" && windDir.isNotEmpty()) "$base $windDir" else base
            }

            val weatherArr = root.optJSONArray("weather")
            fun parseDay(idx: Int, label: String): DayForecast? {
                val dayObj = weatherArr?.optJSONObject(idx) ?: return null
                val astro = dayObj.optJSONArray("astronomy")?.optJSONObject(0)
                val hourlyArr = dayObj.optJSONArray("hourly")
                val hourlyList = buildList {
                    if (hourlyArr != null) {
                        for (h in 0 until hourlyArr.length()) {
                            val hObj = hourlyArr.optJSONObject(h) ?: continue
                            val rawTime = hObj.optString("time", "").trim()
                            val hourInt = rawTime.toIntOrNull() ?: continue
                            val hourLabel = "%02dh".format((hourInt / 100).coerceIn(0, 23))
                            val hRawTemp =
                                if (useFahrenheit) hObj.optString("tempF", "") else hObj.optString("tempC", "")
                            val hRain = hObj.optString("chanceofrain", "").trim()
                            add(
                                HourlyForecast(
                                    hour = hourLabel,
                                    temp = formatNumberMetric(hRawTemp, tempUnit),
                                    chanceOfRain = formatNumberMetric(hRain, "%"),
                                    weatherCode = hObj.optString("weatherCode", "").trim().toIntOrNull() ?: 113
                                )
                            )
                        }
                    }
                }
                val rawMax = if (useFahrenheit) dayObj.optString("maxtempF", "") else dayObj.optString("maxtempC", "")
                val rawMin = if (useFahrenheit) dayObj.optString("mintempF", "") else dayObj.optString("mintempC", "")
                return DayForecast(
                    label = label,
                    date = dayObj.optString("date", "").trim().ifEmpty { "--" },
                    maxTemp = formatNumberMetric(rawMax, tempUnit),
                    minTemp = formatNumberMetric(rawMin, tempUnit),
                    sunrise = astro?.optString("sunrise", "")?.trim()?.ifEmpty { "--" } ?: "--",
                    sunset = astro?.optString("sunset", "")?.trim()?.ifEmpty { "--" } ?: "--",
                    moonPhase = translateMoonPhase(astro?.optString("moon_phase", "")?.trim().orEmpty()),
                    hourly = hourlyList
                )
            }

            WeatherState(
                temp = formatNumberMetric(rawTemp, tempUnit, fallback = "--°"),
                city = resolvedCity,
                description = descEs,
                weatherCode = weatherCode,
                isLoading = false,
                errorMessage = null,
                feelsLike = formatNumberMetric(rawFeels, tempUnit),
                humidity = formatNumberMetric(rawHumidity, "%"),
                wind = windFormatted,
                pressure = formatNumberMetric(rawPressure, " hPa"),
                visibility = formatNumberMetric(rawVisibility, " $distanceUnit"),
                uvIndex = rawUv.ifEmpty { "--" },
                cloudCover = formatNumberMetric(rawCloud, "%"),
                precipMm = formatNumberMetric(rawPrecip, " mm"),
                today = parseDay(0, "Hoy"),
                tomorrow = parseDay(1, "Mañana")
            )
        } catch (_: JSONException) {
            weatherErrorState(requestedCity, "No se pudo interpretar el pronóstico")
        }
    }

    sealed interface WeatherRawResult {
        data class Ok(val json: String) : WeatherRawResult
        data class Error(val message: String) : WeatherRawResult
    }

    suspend fun fetchWeatherRaw(city: String): WeatherRawResult = withContext(Dispatchers.IO) {
        val endpoint = buildWeatherUrl(city)
        when (val response = httpGet(endpoint)) {
            is HttpResult.Ok -> WeatherRawResult.Ok(response.body)
            is HttpResult.HttpError -> WeatherRawResult.Error(
                "Servicio climático no disponible (HTTP ${response.code})"
            )
            is HttpResult.NetworkError -> WeatherRawResult.Error(response.message)
        }
    }

    suspend fun fetchWeather(city: String, useFahrenheit: Boolean): WeatherState = withContext(Dispatchers.IO) {
        when (val raw = fetchWeatherRaw(city)) {
            is WeatherRawResult.Ok -> parseWeatherJson(raw.json, city, useFahrenheit)
            is WeatherRawResult.Error -> weatherErrorState(city, raw.message)
        }
    }

    fun weatherErrorState(city: String, reason: String): WeatherState = WeatherState(
        temp = "--°",
        city = city.trim().ifBlank { "Clima" },
        description = reason,
        isLoading = false,
        errorMessage = reason
    )

    private fun formatNumberMetric(raw: String, suffix: String, fallback: String = "--"): String {
        val clean = raw.trim()
        return if (clean.isNotEmpty() && clean.toDoubleOrNull() != null) "$clean$suffix" else fallback
    }

    private fun httpGet(urlStr: String): HttpResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                HttpResult.Ok(body)
            } else {
                HttpResult.HttpError(code)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            HttpResult.NetworkError("Sin conexión a internet")
        } catch (_: SocketTimeoutException) {
            HttpResult.NetworkError("Tiempo de espera agotado")
        } catch (_: IOException) {
            HttpResult.NetworkError("Error de red al conectar")
        } finally {
            conn?.disconnect()
        }
    }
}

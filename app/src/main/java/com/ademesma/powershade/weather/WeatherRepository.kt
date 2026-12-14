package com.ademesma.powershade.weather

import android.os.Build
import com.ademesma.powershade.core.util.Prefs
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Current conditions shown in the panel header. */
data class WeatherData(
    val city: String,
    val temperatureC: Int,
    val condition: String,
    val weatherCode: String,
    val highC: Int,
    val lowC: Int,
    val updatedAt: Long,
    val isDay: Boolean = true,
    val humidity: Int = 0,
    val windKph: Int = 0
)

/**
 * Fetches current weather from Open-Meteo (no API key required, free for
 * non-commercial use). The panel must never block on network I/O, so results are
 * cached in memory and in SharedPreferences, and the last good value is always
 * shown while a refresh is in flight.
 *
 * If the network is unavailable (very common on a lock screen) the cached value
 * is used. If there has never been a successful fetch, [weather] stays null and
 * the header simply hides the widget.
 */
class WeatherRepository(private val prefs: Prefs) {

    private val gson = Gson()

    private val _weather = MutableStateFlow(loadCached())
    val weather: StateFlow<WeatherData?> = _weather.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var lastAttempt = 0L

    /**
     * Refreshes at most once every 15 minutes unless [force] is set. Safe to call
     * on every panel expansion.
     */
    suspend fun refresh(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastAttempt < 15 * 60_000L) return
        if (_loading.value) return
        lastAttempt = now
        _loading.value = true
        _error.value = null
        val result = withContext(Dispatchers.IO) { fetch() }
        _loading.value = false
        result.onSuccess { data ->
            _weather.value = data
            persist(data)
        }.onFailure { error ->
            _error.value = error.message ?: "Weather unavailable"
        }
    }

    private fun fetch(): Result<WeatherData> = runCatching {
        val cityHint = prefs.headerWeatherCity.trim()
        val (lat, lon, resolvedCity) = if (cityHint.isNotEmpty()) {
            geocode(cityHint) ?: fallbackLocation(cityHint)
        } else {
            fallbackLocation("")
        }

        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m,is_day" +
                "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto"
        )
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "PowerShade/${Build.VERSION.RELEASE}")
        }
        val body = try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${connection.responseCode}")
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }

        val root = JSONObject(body)
        val current = root.getJSONObject("current")
        val daily = root.getJSONObject("daily")
        val code = current.optInt("weather_code", 0)
        WeatherData(
            city = resolvedCity.ifBlank { prefs.headerWeatherCity.ifBlank { "Local" } },
            temperatureC = current.optDouble("temperature_2m", 0.0).toInt(),
            condition = describe(code),
            weatherCode = code.toString(),
            highC = daily.optJSONArray("temperature_2m_max")?.optDouble(0, 0.0)?.toInt() ?: 0,
            lowC = daily.optJSONArray("temperature_2m_min")?.optDouble(0, 0.0)?.toInt() ?: 0,
            updatedAt = System.currentTimeMillis(),
            isDay = current.optInt("is_day", 1) == 1,
            humidity = current.optInt("relative_humidity_2m", 0),
            windKph = current.optDouble("wind_speed_10m", 0.0).toInt()
        )
    }

    /** Open-Meteo geocoding — turns "Addis Ababa" into coordinates. */
    private fun geocode(query: String): Triple<Double, Double, String>? = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
        }
        val body = try {
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
        val results = JSONObject(body).optJSONArray("results") ?: JSONArray()
        if (results.length() == 0) return null
        val first = results.getJSONObject(0)
        Triple(
            first.getDouble("latitude"),
            first.getDouble("longitude"),
            first.optString("name", query)
        )
    }.getOrNull()

    /**
     * Without a location permission we cannot ask the platform for a fix; use a
     * sensible default so the widget still shows something meaningful.
     */
    private fun fallbackLocation(cityHint: String): Triple<Double, Double, String> =
        Triple(9.0300, 38.7400, cityHint.ifBlank { "Addis Ababa" })

    private fun describe(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing rain"
        71, 73, 75 -> "Snow"
        77 -> "Snow grains"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Storm with hail"
        else -> "Unknown"
    }

    fun formattedUpdated(): String = _weather.value?.let {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.updatedAt))
    } ?: "—"

    private fun loadCached(): WeatherData? = prefs.weatherCacheJson?.let { json ->
        runCatching { gson.fromJson(json, WeatherData::class.java) }.getOrNull()
    }

    private fun persist(data: WeatherData) {
        prefs.weatherCacheJson = gson.toJson(data)
    }
}

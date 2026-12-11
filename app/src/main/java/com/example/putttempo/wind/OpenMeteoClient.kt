package com.example.putttempo.wind

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object OpenMeteoClient {

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000
    private val CURRENT_BLOCK_REGEX = Regex("\"current\"\\s*:\\s*\\{([^}]*)\\}")

    /**
     * Fetches current local wind, gusts, temperature, and elevation from Open-Meteo.
     * No API key required.
     */
    suspend fun fetchCurrentWeather(
        latitude: Double,
        longitude: Double
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val urlString = buildUrl(latitude, longitude)
            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }

            try {
                val statusCode = connection.responseCode
                if (statusCode !in 200..299) {
                    throw IOException("Open-Meteo HTTP $statusCode")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                parseOpenMeteoJson(
                    json = body,
                    latitude = latitude,
                    longitude = longitude,
                    fetchedAtMillis = System.currentTimeMillis()
                )
            } finally {
                connection.disconnect()
            }
        }
    }

    internal fun buildUrl(latitude: Double, longitude: Double): String {
        val lat = String.format(Locale.US, "%.4f", latitude)
        val lon = String.format(Locale.US, "%.4f", longitude)
        return "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,wind_speed_10m,wind_direction_10m,wind_gusts_10m" +
            "&wind_speed_unit=mph&temperature_unit=fahrenheit"
    }

    internal fun parseOpenMeteoJson(
        json: String,
        latitude: Double,
        longitude: Double,
        fetchedAtMillis: Long
    ): WeatherSnapshot {
        val currentBlock = CURRENT_BLOCK_REGEX.find(json)?.groupValues?.get(1)
            ?: throw IOException("Missing 'current' block in Open-Meteo response")

        val elevation = extractNumber(json, "elevation") ?: 0.0
        val windSpeed = extractNumber(currentBlock, "wind_speed_10m")
            ?: throw IOException("Missing wind_speed_10m in Open-Meteo response")
        val windGust = extractNumber(currentBlock, "wind_gusts_10m") ?: windSpeed
        val windDir = extractNumber(currentBlock, "wind_direction_10m")
            ?: throw IOException("Missing wind_direction_10m in Open-Meteo response")
        val tempF = extractNumber(currentBlock, "temperature_2m")
            ?: throw IOException("Missing temperature_2m in Open-Meteo response")

        return WeatherSnapshot(
            windSpeedMph = windSpeed,
            windGustMph = windGust,
            windFromDeg = WindCalculator.normalizeBearing(windDir),
            temperatureF = tempF,
            elevationMeters = elevation,
            latitude = latitude,
            longitude = longitude,
            fetchedAtMillis = fetchedAtMillis
        )
    }

    private fun extractNumber(source: String, key: String): Double? {
        val regex = Regex("\"$key\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
        return regex.find(source)?.groupValues?.get(1)?.toDoubleOrNull()
    }
}

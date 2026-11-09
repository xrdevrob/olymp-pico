package com.ambientintent.olymp.data.repository

import android.util.Log
import com.ambientintent.olymp.domain.model.Forecast
import com.ambientintent.olymp.domain.model.LiveWeather
import com.ambientintent.olymp.domain.usecase.LiveWeatherUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** The weather now and hour by hour ahead at a place; null when it cannot be had (offline, or the service is down). */
interface WeatherRepository {
    suspend fun forecast(lat: Double, lon: Double): Forecast?
}

/** No live weather: every hike shows its usual weather (tests, and builds without network). */
object NoWeatherRepository : WeatherRepository {
    override suspend fun forecast(lat: Double, lon: Double): Forecast? = null
}

/**
 * Current conditions from Open-Meteo (free, no key; data CC BY 4.0, credited in the app). Only the
 * trailhead's coordinates are sent.
 */
class OpenMeteoWeatherRepository(
    private val classify: LiveWeatherUseCase = LiveWeatherUseCase(),
    private val now: () -> Long = System::currentTimeMillis,
) : WeatherRepository {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun forecast(lat: Double, lon: Double): Forecast? = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(
                String.format(
                    Locale.ROOT,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                        "&current=$FIELDS&hourly=$FIELDS&forecast_days=$FORECAST_DAYS" +
                        "&wind_speed_unit=kmh&timeformat=unixtime",
                    lat, lon,
                ),
            )
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
            }
            try {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                parse(body)
            } finally {
                connection.disconnect()
            }
        }.onFailure { Log.w(TAG, "live weather unavailable", it) }.getOrNull()
    }

    internal fun parse(body: String): Forecast {
        val r = json.decodeFromString<Response>(body)
        val c = r.current
        val current = reading(c.time * 1000, c.weatherCode, c.cloudCover, c.windSpeed, c.windGusts, c.windDirection, c.temperature)
        val hourly = r.hourly?.let { h ->
            h.time.indices.mapNotNull { i ->
                reading(
                    h.time[i] * 1000,
                    h.weatherCode.getOrNull(i) ?: return@mapNotNull null,
                    h.cloudCover.getOrNull(i) ?: return@mapNotNull null,
                    h.windSpeed.getOrNull(i) ?: return@mapNotNull null,
                    h.windGusts?.getOrNull(i),
                    h.windDirection.getOrNull(i) ?: return@mapNotNull null,
                    h.temperature.getOrNull(i) ?: return@mapNotNull null,
                )
            }
        }.orEmpty()
        return Forecast(current, hourly, fetchedAtMs = now())
    }

    private fun reading(atMs: Long, code: Int, cloud: Int, wind: Double, gusts: Double?, from: Double, temperature: Double) = LiveWeather(
        kind = classify.kind(code, cloud, wind, gusts ?: wind),
        temperatureC = temperature,
        windKmh = wind,
        windFromDeg = from,
        atMs = atMs,
    )

    @Serializable
    private data class Response(val current: Current, val hourly: Hourly? = null)

    @Serializable
    private data class Current(
        val time: Long,
        @SerialName("temperature_2m") val temperature: Double,
        @SerialName("weather_code") val weatherCode: Int,
        @SerialName("cloud_cover") val cloudCover: Int,
        @SerialName("wind_speed_10m") val windSpeed: Double,
        @SerialName("wind_direction_10m") val windDirection: Double,
        @SerialName("wind_gusts_10m") val windGusts: Double? = null,
    )

    /** Hour by hour: one list per field, a value per [time] (null where the model has none). */
    @Serializable
    private data class Hourly(
        val time: List<Long>,
        @SerialName("temperature_2m") val temperature: List<Double?>,
        @SerialName("weather_code") val weatherCode: List<Int?>,
        @SerialName("cloud_cover") val cloudCover: List<Int?>,
        @SerialName("wind_speed_10m") val windSpeed: List<Double?>,
        @SerialName("wind_direction_10m") val windDirection: List<Double?>,
        @SerialName("wind_gusts_10m") val windGusts: List<Double?>? = null,
    )

    private companion object {
        const val TAG = "OpenMeteo"
        const val TIMEOUT_MS = 6000
        const val FIELDS = "temperature_2m,weather_code,cloud_cover,wind_speed_10m,wind_direction_10m,wind_gusts_10m"
        /** Today and the next two days, so the time slider can always reach 48 hours ahead. */
        const val FORECAST_DAYS = 3
    }
}

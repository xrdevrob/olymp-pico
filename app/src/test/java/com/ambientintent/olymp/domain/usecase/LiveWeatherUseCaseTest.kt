package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.data.repository.OpenMeteoWeatherRepository
import com.ambientintent.olymp.domain.model.WeatherKind
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveWeatherUseCaseTest {
    private val classify = LiveWeatherUseCase()

    @Test
    fun `falling rain or snow wins, then strong wind, then cloud`() {
        assertEquals(WeatherKind.Rain, classify.kind(61, 100, 50.0))
        assertEquals(WeatherKind.Rain, classify.kind(95, 100, 10.0)) // thunderstorm
        assertEquals(WeatherKind.Snow, classify.kind(73, 100, 50.0))
        assertEquals(WeatherKind.Wind, classify.kind(1, 20, 45.0))
        assertEquals(WeatherKind.Wind, classify.kind(3, 90, 20.0, gustKmh = 70.0))
        assertEquals(WeatherKind.Clouds, classify.kind(45, 0, 5.0)) // fog
        assertEquals(WeatherKind.Clouds, classify.kind(3, 95, 5.0))
        assertEquals(WeatherKind.Clear, classify.kind(0, 10, 5.0))
        assertEquals(WeatherKind.Clear, classify.kind(1, 30, 12.0))
    }

    @Test
    fun `an Open-Meteo forecast becomes the weather now and hour by hour`() {
        val body = """{"latitude":45.98,"longitude":7.66,"current":{"time":1794061800,"interval":900,
            "temperature_2m":-3.4,"weather_code":71,"cloud_cover":100,"wind_speed_10m":18.7,"wind_direction_10m":245,"wind_gusts_10m":40.3},
            "hourly":{"time":[1794060000,1794063600,1794067200],"temperature_2m":[-3.0,-2.0,null],"weather_code":[71,3,0],
            "cloud_cover":[100,80,0],"wind_speed_10m":[18.0,10.0,5.0],"wind_direction_10m":[240,250,260],"wind_gusts_10m":[40.0,20.0,9.0]}}"""
        val forecast = OpenMeteoWeatherRepository(now = { 42L }).parse(body)
        assertEquals(WeatherKind.Snow, forecast.current.kind)
        assertEquals(-3.4, forecast.current.temperatureC, 1e-9)
        assertEquals(245.0, forecast.current.windFromDeg, 1e-9)
        assertEquals(1794061800_000L, forecast.current.atMs)
        assertEquals(42L, forecast.fetchedAtMs)
        // An hour with a missing value is left out.
        assertEquals(listOf(WeatherKind.Snow, WeatherKind.Clouds), forecast.hourly.map { it.kind })
        // Within half an hour of now is now; further ahead is the nearest hour.
        assertEquals(forecast.current, forecast.at(1794061800_000L + 20 * 60_000L))
        assertEquals(WeatherKind.Clouds, forecast.at(1794063600_000L + 40 * 60_000L).kind)
    }
}

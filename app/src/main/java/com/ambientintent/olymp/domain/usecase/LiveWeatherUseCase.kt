package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.WeatherKind

/**
 * The weather right now at a trailhead, as Olymp draws it. Reads current conditions (WMO weather code,
 * cloud cover, wind) and picks the one condition worth showing over the terrain: falling rain or snow
 * first, then strong wind, then cloud, else clear.
 */
class LiveWeatherUseCase {
    fun kind(weatherCode: Int, cloudCoverPct: Int, windKmh: Double, gustKmh: Double = windKmh): WeatherKind = when {
        weatherCode in SNOW_CODES -> WeatherKind.Snow
        weatherCode in RAIN_CODES -> WeatherKind.Rain
        windKmh >= WINDY_KMH || gustKmh >= GUSTY_KMH -> WeatherKind.Wind
        weatherCode in FOG_CODES || cloudCoverPct >= CLOUDY_PCT || weatherCode >= 2 -> WeatherKind.Clouds
        else -> WeatherKind.Clear
    }

    companion object {
        // WMO codes (Open-Meteo): drizzle, rain, freezing rain, showers and thunderstorms; snow and snow showers; fog.
        private val RAIN_CODES = setOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99)
        private val SNOW_CODES = setOf(71, 73, 75, 77, 85, 86)
        private val FOG_CODES = setOf(45, 48)
        /** Beaufort 6 ("strong breeze"), when walking on a ridge gets hard; or gusts near gale. */
        const val WINDY_KMH = 39.0
        const val GUSTY_KMH = 60.0
        const val CLOUDY_PCT = 60
    }
}

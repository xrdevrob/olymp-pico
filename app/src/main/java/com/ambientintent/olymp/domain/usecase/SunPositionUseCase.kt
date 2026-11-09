package com.ambientintent.olymp.domain.usecase

import java.time.Instant
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Where the sun is in the sky at a place and instant (NOAA's solar calculator method, like
 * [SunTimesUseCase]), and what light that makes there: day, golden hour, twilight or night.
 */
class SunPositionUseCase {

    enum class Daylight { Day, GoldenHour, Twilight, Night }

    /** [elevationDeg] above the horizon (refraction included), [azimuthDeg] clockwise from north. */
    data class SunPosition(val elevationDeg: Double, val azimuthDeg: Double) {
        val daylight: Daylight
            get() = when {
                elevationDeg >= GOLDEN_HOUR_DEG -> Daylight.Day
                elevationDeg >= SUNSET_DEG -> Daylight.GoldenHour
                elevationDeg >= CIVIL_DUSK_DEG -> Daylight.Twilight
                else -> Daylight.Night
            }
    }

    operator fun invoke(lat: Double, lon: Double, instant: Instant): SunPosition {
        val jd = instant.toEpochMilli() / 86_400_000.0 + 2440587.5
        val t = (jd - 2451545.0) / 36525.0
        val l0 = (280.46646 + t * (36000.76983 + t * 0.0003032)).mod(360.0)
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val c = sin(rad(m)) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(rad(2 * m)) * (0.019993 - 0.000101 * t) + sin(rad(3 * m)) * 0.000289
        val omega = 125.04 - 1934.136 * t
        val lambda = l0 + c - 0.00569 - 0.00478 * sin(rad(omega))
        val eps0 = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60
        val eps = eps0 + 0.00256 * cos(rad(omega))
        val decl = asin(sin(rad(eps)) * sin(rad(lambda)))
        val y = tan(rad(eps / 2)).let { it * it }
        val eqTime = 4 * Math.toDegrees(
            y * sin(2 * rad(l0)) - 2 * e * sin(rad(m)) + 4 * e * y * sin(rad(m)) * cos(2 * rad(l0)) -
                0.5 * y * y * sin(4 * rad(l0)) - 1.25 * e * e * sin(2 * rad(m)),
        )
        // True solar time (minutes) and the hour angle.
        val utcMinutes = (instant.epochSecond.mod(86_400L)) / 60.0
        val solarMinutes = (utcMinutes + eqTime + 4 * lon).mod(1440.0)
        val ha = solarMinutes / 4 - 180
        val cosZenith = (sin(rad(lat)) * sin(decl) + cos(rad(lat)) * cos(decl) * cos(rad(ha))).coerceIn(-1.0, 1.0)
        val zenith = acos(cosZenith)
        val elevation = 90 - Math.toDegrees(zenith)
        val azimuth = run {
            val denominator = cos(rad(lat)) * sin(zenith)
            if (kotlin.math.abs(denominator) < 1e-9) 180.0
            else {
                val cosAz = ((sin(rad(lat)) * cos(zenith) - sin(decl)) / denominator).coerceIn(-1.0, 1.0)
                val a = Math.toDegrees(acos(cosAz))
                if (ha > 0) (a + 180).mod(360.0) else (540 - a).mod(360.0)
            }
        }
        return SunPosition(elevation + refraction(elevation), azimuth)
    }

    /** Atmospheric refraction (degrees) lifting the sun near the horizon (NOAA's approximation). */
    private fun refraction(elevation: Double): Double {
        if (elevation > 85) return 0.0
        val te = tan(rad(elevation))
        val arcSeconds = when {
            elevation > 5 -> 58.1 / te - 0.07 / (te * te * te) + 0.000086 / Math.pow(te, 5.0)
            elevation > -0.575 -> 1735 + elevation * (-518.2 + elevation * (103.4 + elevation * (-12.79 + elevation * 0.711)))
            else -> -20.772 / te
        }
        return arcSeconds / 3600
    }

    private fun rad(deg: Double) = Math.toRadians(deg)

    companion object {
        /** The sun is low enough for the warm light of the golden hour. */
        const val GOLDEN_HOUR_DEG = 6.0
        /** The sun's upper edge on the horizon, refraction included. */
        const val SUNSET_DEG = -0.833
        /** Civil twilight ends: too dark to walk without a lamp. */
        const val CIVIL_DUSK_DEG = -6.0
    }
}

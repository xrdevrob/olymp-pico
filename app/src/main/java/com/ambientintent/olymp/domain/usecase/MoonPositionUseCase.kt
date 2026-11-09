package com.ambientintent.olymp.domain.usecase

import java.time.Instant
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Where the moon is in the sky at a place and instant, and how much of it is lit: the main terms of
 * the lunar theory (Meeus, Astronomical Algorithms ch. 47), good to about half a degree, with the
 * moon's parallax, which lowers it by up to a degree near the horizon.
 */
class MoonPositionUseCase {

    /** [elevationDeg] above the horizon, [azimuthDeg] clockwise from north, [illuminated] 0 (new) to 1 (full). */
    data class MoonPosition(val elevationDeg: Double, val azimuthDeg: Double, val illuminated: Double, val waxing: Boolean)

    operator fun invoke(lat: Double, lon: Double, instant: Instant): MoonPosition {
        val d = instant.toEpochMilli() / 86_400_000.0 + 2440587.5 - 2451545.0
        val t = d / 36525.0
        val lp = 218.3164477 + 481267.88123421 * t // mean longitude
        val dd = 297.8501921 + 445267.1114034 * t // mean elongation
        val m = 357.5291092 + 35999.0502909 * t // sun's mean anomaly
        val mp = 134.9633964 + 477198.8675055 * t // moon's mean anomaly
        val f = 93.2720950 + 483202.0175233 * t // argument of latitude
        val lonMoon = lp + 6.289 * s(mp) + 1.274 * s(2 * dd - mp) + 0.658 * s(2 * dd) + 0.214 * s(2 * mp) -
            0.186 * s(m) - 0.114 * s(2 * f) + 0.059 * s(2 * dd - 2 * mp) + 0.057 * s(2 * dd - m - mp) +
            0.053 * s(2 * dd + mp) + 0.046 * s(2 * dd - m) - 0.041 * s(m - mp) - 0.035 * s(dd) - 0.030 * s(m + mp)
        val latMoon = 5.128 * s(f) + 0.281 * s(mp + f) + 0.278 * s(mp - f) + 0.173 * s(2 * dd - f) +
            0.055 * s(2 * dd - mp + f) + 0.046 * s(2 * dd - mp - f) + 0.033 * s(2 * dd + f) + 0.017 * s(2 * mp + f)
        val eps = 23.4393 - 0.0130 * t
        val ra = Math.toDegrees(atan2(s(lonMoon) * c(eps) - tan(rad(latMoon)) * s(eps), c(lonMoon)))
        val dec = Math.toDegrees(asin(s(latMoon) * c(eps) + c(latMoon) * s(eps) * s(lonMoon)))
        // Local hour angle from Greenwich mean sidereal time.
        val gmst = 280.46061837 + 360.98564736629 * d
        val h = (gmst + lon - ra).mod(360.0)
        val alt = Math.toDegrees(asin((s(lat) * s(dec) + c(lat) * c(dec) * c(h)).coerceIn(-1.0, 1.0)))
        val az = (Math.toDegrees(atan2(s(h), c(h) * s(lat) - tan(rad(dec)) * c(lat))) + 180).mod(360.0)
        // Seen from the earth's surface, the near moon sits lower than from its centre.
        val topocentric = alt - 0.95 * c(alt)
        // Phase from the moon's elongation from the sun (the sun's apparent ecliptic longitude).
        val g = 357.529 + 0.98560028 * d
        val lonSun = 280.459 + 0.98564736 * d + 1.915 * s(g) + 0.020 * s(2 * g)
        val elongation = Math.toDegrees(acos((c(latMoon) * c(lonMoon - lonSun)).coerceIn(-1.0, 1.0)))
        val illuminated = (1 - c(elongation)) / 2
        val waxing = (lonMoon - lonSun).mod(360.0) < 180
        return MoonPosition(topocentric, az, illuminated, waxing)
    }

    private fun rad(deg: Double) = Math.toRadians(deg)
    private fun s(deg: Double) = sin(rad(deg))
    private fun c(deg: Double) = cos(rad(deg))
}

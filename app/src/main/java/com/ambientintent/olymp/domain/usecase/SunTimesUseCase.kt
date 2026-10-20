package com.ambientintent.olymp.domain.usecase

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Sunrise and sunset at a place and date, using NOAA's solar calculator method (within a
 * minute or two away from the poles). Terrain is ignored: in deep valleys the sun goes behind
 * the ridges earlier, so the planner treats this as an upper bound.
 */
class SunTimesUseCase {

    data class SunTimes(val sunrise: LocalTime?, val sunset: LocalTime?)

    operator fun invoke(lat: Double, lon: Double, date: LocalDate, zone: ZoneId): SunTimes =
        SunTimes(sunrise = event(lat, lon, date, zone, rising = true), sunset = event(lat, lon, date, zone, rising = false))

    private fun event(lat: Double, lon: Double, date: LocalDate, zone: ZoneId, rising: Boolean): LocalTime? {
        val offsetHours = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        var localHours = if (rising) 7.0 else 17.0
        // Refine on the event time itself (the sun's position changes during the day).
        repeat(3) {
            val minutes = eventMinutes(lat, lon, date, offsetHours, localHours, rising) ?: return null
            localHours = minutes / 60.0
        }
        val minutes = Math.round(localHours * 60).toInt().coerceIn(0, 24 * 60 - 1)
        return LocalTime.of(minutes / 60, minutes % 60)
    }

    private fun eventMinutes(lat: Double, lon: Double, date: LocalDate, offsetHours: Double, localHours: Double, rising: Boolean): Double? {
        val jd = date.toEpochDay() + 2440587.5 + (localHours - offsetHours) / 24.0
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
        val cosHa = cos(rad(90.833)) / (cos(rad(lat)) * cos(decl)) - tan(rad(lat)) * tan(decl)
        if (cosHa !in -1.0..1.0) return null // polar day or night
        val ha = Math.toDegrees(acos(cosHa))
        val noon = 720 - 4 * lon - eqTime + offsetHours * 60
        return noon + (if (rising) -ha else ha) * 4
    }

    private fun rad(deg: Double) = Math.toRadians(deg)

    companion object {
        fun today(zone: ZoneId): LocalDate = ZonedDateTime.now(zone).toLocalDate()
    }
}

package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.Hike
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Start-time planning: when you arrive, and how much daylight is left. */
class HikePlanUseCase(
    private val progress: HikeProgressUseCase = HikeProgressUseCase(),
    private val sun: SunTimesUseCase = SunTimesUseCase(),
) {

    enum class Daylight { Comfortable, Tight, AfterDark }

    data class Plan(
        val date: LocalDate,
        val departure: LocalTime,
        val arrival: LocalTime,
        val walkingMinutes: Int,
        val sunset: LocalTime?,
        /** Minutes between arrival and sunset; negative when you would arrive after dark. */
        val daylightMarginMinutes: Int?,
        val daylight: Daylight,
        /** Whether [date] falls in the route's usual season. */
        val inSeason: Boolean,
    )

    operator fun invoke(hike: Hike, departureMinutes: Int, date: LocalDate = SunTimesUseCase.today(zone(hike))): Plan {
        val walking = progress(hike, 0f).totalMinutes
        val departure = LocalTime.MIDNIGHT.plusMinutes(departureMinutes.toLong())
        val arrivalMinutes = departureMinutes + walking
        val arrival = LocalTime.MIDNIGHT.plusMinutes(arrivalMinutes.toLong())
        val sunset = sun(hike.startLat, hike.startLon, date, zone(hike)).sunset
        val margin = sunset?.let { ChronoUnit.MINUTES.between(LocalTime.MIDNIGHT, it).toInt() - arrivalMinutes }
        return Plan(
            date = date,
            departure = departure,
            arrival = arrival,
            walkingMinutes = walking,
            sunset = sunset,
            daylightMarginMinutes = margin,
            daylight = when {
                margin == null -> Daylight.Comfortable
                margin >= COMFORT_MARGIN_MIN -> Daylight.Comfortable
                margin >= 0 -> Daylight.Tight
                else -> Daylight.AfterDark
            },
            inSeason = hike.facts?.bestMonths?.contains(date.monthValue) ?: true,
        )
    }

    private fun zone(hike: Hike): ZoneId = runCatching { ZoneId.of(hike.timeZone) }.getOrDefault(ZoneId.of("UTC"))

    companion object {
        const val COMFORT_MARGIN_MIN = 60
        const val DEFAULT_DEPARTURE_MIN = 8 * 60
        const val DEPARTURE_STEP_MIN = 30
        val DEPARTURE_RANGE_MIN = 4 * 60..16 * 60
    }
}

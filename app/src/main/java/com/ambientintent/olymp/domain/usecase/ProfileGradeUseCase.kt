package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.Hike
import kotlin.math.abs

/** Steepness along a hike's elevation profile, for colouring the profile chart. */
class ProfileGradeUseCase {

    enum class Steepness { Gentle, Moderate, Steep }

    data class Segment(val fromKm: Double, val toKm: Double, val gradePercent: Double, val steepness: Steepness)

    /**
     * One segment per profile interval. Grades are averaged over [windowKm] around each
     * segment so single-sample noise does not paint the chart red; thresholds follow Olymp
     * (green below 10%, yellow to 20%, red from 20%, for either climbs or descents).
     */
    operator fun invoke(hike: Hike, windowKm: Double = 0.15): List<Segment> {
        val p = hike.profile
        if (p.size < 2) return emptyList()
        return (1 until p.size).map { i ->
            val from = p[i - 1].distanceKm
            val to = p[i].distanceKm
            val mid = (from + to) / 2
            val a = p.lastOrNull { it.distanceKm <= mid - windowKm / 2 } ?: p.first()
            val b = p.firstOrNull { it.distanceKm >= mid + windowKm / 2 } ?: p.last()
            val run = (b.distanceKm - a.distanceKm) * 1000.0
            val grade = if (run > 0) (b.elevationM - a.elevationM) / run * 100.0 else 0.0
            Segment(from, to, grade, steepness(grade))
        }
    }

    companion object {
        fun steepness(gradePercent: Double): Steepness = when {
            abs(gradePercent) < 10.0 -> Steepness.Gentle
            abs(gradePercent) < 20.0 -> Steepness.Moderate
            else -> Steepness.Steep
        }
    }
}

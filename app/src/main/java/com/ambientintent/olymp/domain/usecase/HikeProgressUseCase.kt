package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.Milestone
import com.ambientintent.olymp.domain.model.ModelPoint
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Position along a hike and walking-time estimates for the remaining part. */
class HikeProgressUseCase {

    data class Progress(
        val fraction: Float,
        val distanceKm: Double,
        val elevationM: Int,
        val remainingKm: Double,
        val totalMinutes: Int,
        val remainingMinutes: Int,
        /** The last milestone at or before the current position. */
        val lastMilestone: Milestone?,
        /** Hiker position inside the landscape model; null without route samples. */
        val position: ModelPoint?,
    )

    operator fun invoke(hike: Hike, fraction: Float): Progress {
        val f = fraction.coerceIn(0f, 1f)
        val distance = hike.distanceKm * f
        val total = totalMinutes(hike)
        // Share the published total over the route by effort, so climbs weigh more than descents.
        val effortTotal = segmentEffort(hike, 0.0, hike.distanceKm)
        val effortAhead = segmentEffort(hike, distance, hike.distanceKm)
        val remaining = if (effortTotal > 0.0) (total * effortAhead / effortTotal).roundToInt() else 0
        return Progress(
            fraction = f,
            distanceKm = distance,
            elevationM = elevationAt(hike, distance),
            remainingKm = hike.distanceKm - distance,
            totalMinutes = total,
            remainingMinutes = remaining,
            lastMilestone = hike.milestones.lastOrNull { it.distanceKm <= distance + 1e-6 },
            position = positionAt(hike.route, f),
        )
    }

    /** Fraction of the route at which [milestone] sits. */
    fun fractionOf(hike: Hike, milestone: Milestone): Float =
        if (hike.distanceKm <= 0.0) 0f else (milestone.distanceKm / hike.distanceKm).toFloat().coerceIn(0f, 1f)

    /** Route samples are evenly spaced by distance, so a fraction maps linearly onto them. */
    internal fun positionAt(route: List<ModelPoint>, fraction: Float): ModelPoint? = routePositionAt(route, fraction)

    internal fun elevationAt(hike: Hike, distanceKm: Double): Int {
        val p = hike.profile
        if (p.isEmpty()) return 0
        if (distanceKm <= p.first().distanceKm) return p.first().elevationM
        if (distanceKm >= p.last().distanceKm) return p.last().elevationM
        val i = p.indexOfFirst { it.distanceKm >= distanceKm }
        val a = p[i - 1]
        val b = p[i]
        val t = (distanceKm - a.distanceKm) / (b.distanceKm - a.distanceKm)
        return (a.elevationM + (b.elevationM - a.elevationM) * t).roundToInt()
    }

    /**
     * Swiss Alpine Club hiking-time rule: 4 km/h on the level, 400 m/h up, 800 m/h down;
     * total = larger of the horizontal and vertical times + half the smaller. Applied to
     * the hike's published distance, ascent and descent, which are free of profile noise.
     */
    internal fun totalMinutes(hike: Hike): Int =
        sacMinutes(hike.distanceKm, hike.ascentM.toDouble(), hike.descentM.toDouble()).roundToInt()

    /** The same rule summed per profile segment; only used as relative effort along the route. */
    internal fun segmentEffort(hike: Hike, fromKm: Double, toKm: Double): Double {
        val p = hike.profile
        if (p.size < 2 || toKm <= fromKm) return 0.0
        var minutes = 0.0
        for (i in 1 until p.size) {
            val start = max(p[i - 1].distanceKm, fromKm)
            val end = min(p[i].distanceKm, toKm)
            if (end <= start) continue
            val segment = p[i].distanceKm - p[i - 1].distanceKm
            val share = if (segment > 0) (end - start) / segment else 0.0
            val climb = (p[i].elevationM - p[i - 1].elevationM) * share
            minutes += sacMinutes(end - start, max(climb, 0.0), max(-climb, 0.0))
        }
        return minutes
    }

    private fun sacMinutes(km: Double, ascentM: Double, descentM: Double): Double {
        val horizontal = km / 4.0 * 60.0
        val vertical = ascentM / 400.0 * 60.0 + descentM / 800.0 * 60.0
        return max(horizontal, vertical) + min(horizontal, vertical) / 2.0
    }
}

/** Position [fraction] (0..1) of the way along [route], whose samples are evenly spaced by distance. */
internal fun routePositionAt(route: List<ModelPoint>, fraction: Float): ModelPoint? {
    if (route.isEmpty()) return null
    if (route.size == 1) return route[0]
    val t = fraction.coerceIn(0f, 1f) * (route.size - 1)
    val i = t.toInt().coerceIn(0, route.size - 2)
    val a = route[i]
    val b = route[i + 1]
    val k = t - i
    return ModelPoint(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k, a.z + (b.z - a.z) * k)
}

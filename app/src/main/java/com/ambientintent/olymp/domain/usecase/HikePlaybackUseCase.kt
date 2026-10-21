package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.ModelPoint
import kotlin.math.atan2
import kotlin.math.hypot

/** "Play the hike": how long playback lasts and how the map turns to keep the hiker in view. */
class HikePlaybackUseCase {

    /** About six seconds per hour of walking, kept between 10 and 30 seconds. */
    fun durationMs(walkingMinutes: Int): Long =
        (walkingMinutes * MS_PER_WALKING_MINUTE).toLong().coerceIn(MIN_MS, MAX_MS)

    /**
     * Map rotation (degrees, clockwise seen from above; 0 = north away from the viewer) that
     * puts [position] on the side of the map facing the viewer, unwrapped to the turn closest
     * to [currentDeg] so the map never spins the long way round. Null near the centre, where
     * the direction is meaningless.
     */
    fun followRotationDeg(position: ModelPoint, northX: Float, northZ: Float, currentDeg: Float): Float? {
        val dx = position.x - 0.5f
        val dz = position.z - 0.5f
        if (hypot(dx, dz) < CENTRE_DEAD_ZONE) return null
        val northUp = 180f - Math.toDegrees(atan2(northX.toDouble(), northZ.toDouble())).toFloat()
        val target = northUp + Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        return currentDeg + wrap180(target - currentDeg)
    }

    /**
     * The map's rotation when a hike opens: the middle of the route faces the viewer, so the trail
     * is in front and the summit and ridges behind it (a trail on the far side of a ridge would
     * otherwise be hidden). North-up when the route is centred on the map.
     */
    fun openingRotationDeg(route: List<ModelPoint>, northX: Float, northZ: Float): Float {
        if (route.isEmpty()) return 0f
        val centre = ModelPoint(route.map { it.x }.average().toFloat(), 0f, route.map { it.z }.average().toFloat())
        return followRotationDeg(centre, northX, northZ, 0f) ?: 0f
    }

    companion object {
        private const val MS_PER_WALKING_MINUTE = 100.0
        private const val MIN_MS = 10_000L
        private const val MAX_MS = 30_000L
        private const val CENTRE_DEAD_ZONE = 0.12f

        fun wrap180(deg: Float): Float = ((deg % 360f) + 540f) % 360f - 180f
    }
}

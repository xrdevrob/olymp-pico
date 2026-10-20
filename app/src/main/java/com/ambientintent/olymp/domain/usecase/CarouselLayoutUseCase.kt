package com.ambientintent.olymp.domain.usecase

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Radial carousel geometry, as in Apple's Canyon Crosser: items sit on a horizontal
 * ring, fade with depth (opacity = 1 − normalized depth) and shrink towards the back.
 */
class CarouselLayoutUseCase(private val minOpacity: Float = 0.25f, private val minScale: Float = 1f) {

    data class Slot(
        val index: Int,
        /** −1 (left) … 1 (right), as a fraction of the ring radius. */
        val x: Float,
        /** −1 (back) … 1 (front), as a fraction of the ring radius. */
        val z: Float,
        /** 0 at the front, 1 at the back. */
        val depth: Float,
        val opacity: Float,
        /** 1 at the front, [minScale] at the back. */
        val scale: Float = 1f,
    )

    /**
     * [rotation] is measured in items and may be fractional while animating; item `i`
     * is at the front when `rotation == i` (mod [count]).
     */
    operator fun invoke(count: Int, rotation: Float): List<Slot> = List(count) { i ->
        val angle = 2.0 * PI * (i - rotation) / count
        val x = sin(angle).toFloat()
        val z = cos(angle).toFloat()
        val depth = (1f - z) / 2f
        Slot(
            index = i,
            x = x,
            z = z,
            depth = depth,
            opacity = 1f - depth * (1f - minOpacity),
            scale = 1f - depth * (1f - minScale),
        )
    }

    companion object {
        /** Index of the item at the front for an integral [rotation]. */
        fun frontIndex(rotation: Int, count: Int): Int = Math.floorMod(rotation, count)

        /** The rotation closest to [current] that brings [target] to the front. */
        fun rotationToFront(current: Int, target: Int, count: Int): Int {
            val delta = Math.floorMod(target - current, count)
            val shortest = if (delta > count / 2) delta - count else delta
            return current + shortest
        }

        /** Snap a fractional drag position to the nearest item. */
        fun snap(rotation: Float): Int = rotation.roundToInt()
    }
}

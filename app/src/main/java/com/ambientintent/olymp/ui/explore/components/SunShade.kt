package com.ambientintent.olymp.ui.explore.components

import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import kotlin.math.sqrt

/**
 * The sun's shade on the terrain: how far a point is out of the sun (0 in full sun, 1 in shadow). A
 * slope turned from the sun is shaded by its angle to it; a point with ground between it and the sun
 * (a ray marched towards the sun over the terrain's heights) is in shadow. Low sun, long shadows.
 *
 * [toSun] is the unit vector towards the sun in the map's frame, [ground] the terrain's height as
 * shown at (x, z), [peak] its highest point and [radius] the disc's.
 */
internal class SunShade(private val toSun: Vector3, private val ground: (Float, Float) -> Float, private val peak: Float, private val radius: Float) {
    private val flat = sqrt(toSun.x * toSun.x + toSun.z * toSun.z).coerceAtLeast(1e-4f)
    private val dx = toSun.x / flat
    private val dz = toSun.z / flat
    private val climb = toSun.y / flat

    fun darkness(x: Float, y: Float, z: Float): Float {
        val gx = (ground(x + E, z) - ground(x - E, z)) / (2 * E)
        val gz = (ground(x, z + E) - ground(x, z - E)) / (2 * E)
        val facing = ((-gx * toSun.x + toSun.y - gz * toSun.z) / sqrt(gx * gx + 1 + gz * gz)).coerceIn(0f, 1f)
        if (facing <= 0f || castShadow(x, y, z)) return 1f
        val t = (facing / FULL_SUN).coerceIn(0f, 1f)
        return 1f - t * t * (3f - 2f * t)
    }

    private fun castShadow(x: Float, y: Float, z: Float): Boolean {
        var t = STEP
        while (t < REACH) {
            val px = x + dx * t
            val pz = z + dz * t
            if (px * px + pz * pz > radius * radius) return false
            val rayY = y + climb * t
            if (rayY > peak) return false
            if (ground(px, pz) > rayY + 0.0005f) return true
            t += STEP * (1f + t * 6f)
        }
        return false
    }

    companion object {
        private const val E = 0.002f
        private const val STEP = 0.003f
        private const val REACH = 0.5f
        /** Ground facing the sun this squarely (cosine) or more is in full sun. */
        private const val FULL_SUN = 0.55f
        /** Full shade multiplies the ground's colour by this: darker, and a little blue, like shadow under a clear sky. */
        private val SHADOW = Color4(0.42f, 0.45f, 0.56f, 1f)

        /** The colour that multiplies the ground at [darkness]. */
        fun tint(darkness: Float): Color4 = Color4(
            1f + (SHADOW.red - 1f) * darkness,
            1f + (SHADOW.green - 1f) * darkness,
            1f + (SHADOW.blue - 1f) * darkness,
            1f,
        )
    }
}

package com.ambientintent.olymp.ui.explore.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class HitColumnsTest {
    private val radius = 0.25f
    // A peak at the centre (0.2 m) falling to 0.02 m at the rim: the shape of most of the hikes.
    private val peak: (Float, Float) -> Float = { x, z -> 0.02f + 0.18f * exp(-(x * x + z * z) / (2f * 0.06f * 0.06f)) }
    private val stem = 0.03f

    private fun columns(pins: List<PinSpot>, ground: (Float, Float) -> Float = peak) =
        hitColumns(radius, 14, ground, pins, clear = 0.03f, minTop = 0.008f)

    private fun spot(x: Float, z: Float, ground: (Float, Float) -> Float = peak) = PinSpot(x, z, ground(x, z))

    /** Distance along the ray from [o] towards [d] to where it enters the box, or null if it misses. */
    private fun enter(o: FloatArray, d: FloatArray, lo: FloatArray, hi: FloatArray): Float? {
        var t0 = 0f
        var t1 = Float.MAX_VALUE
        for (k in 0..2) {
            if (abs(d[k]) < 1e-9f) {
                if (o[k] < lo[k] || o[k] > hi[k]) return null
                continue
            }
            val a = (lo[k] - o[k]) / d[k]
            val b = (hi[k] - o[k]) / d[k]
            t0 = max(t0, min(a, b))
            t1 = min(t1, max(a, b))
        }
        return if (t0 <= t1) t0 else null
    }

    private fun columnBox(c: HitColumn) =
        floatArrayOf(c.x - c.size / 2, 0f, c.z - c.size / 2) to floatArrayOf(c.x + c.size / 2, c.top, c.z + c.size / 2)

    /** Whether the ray from [eye] to the middle of [pin]'s badge meets a column before it gets there. */
    private fun blocked(eye: FloatArray, pin: PinSpot, boxes: List<Pair<FloatArray, FloatArray>>): Boolean {
        val target = floatArrayOf(pin.x, pin.ground + stem + 0.02f, pin.z)
        val d = FloatArray(3) { target[it] - eye[it] }
        return boxes.any { (lo, hi) -> enter(eye, d, lo, hi)?.let { it < 1f } == true }
    }

    // A viewer standing in front of the volume, eyes above it, looking down at the map.
    private val eye = floatArrayOf(0f, 0.55f, 0.75f)

    @Test
    fun `one tall box hides a pin on the slope, the columns don't`() {
        val pin = spot(0.05f, 0.12f)
        val tallBox = listOf(floatArrayOf(-radius, 0f, -radius) to floatArrayOf(radius, 0.33f, radius))
        assertTrue("the old box takes the ray first", blocked(eye, pin, tallBox))
        assertFalse("the columns let it through", blocked(eye, pin, columns(listOf(pin)).map(::columnBox)))
    }

    @Test
    fun `pins all around the peak, seen from their own side, are reachable`() {
        for (side in 0 until 4) {
            val a = side * Math.PI.toFloat() / 2f
            // The viewer walks round the volume (the map turns to any side); the pin is on the near slope.
            val view = floatArrayOf(0.75f * sin(a), 0.55f, 0.75f * cos(a))
            val pin = spot(0.13f * sin(a), 0.13f * cos(a))
            assertFalse("side $side", blocked(view, pin, columns(listOf(pin)).map(::columnBox)))
        }
    }

    @Test
    fun `a pin behind the peak stays behind it, like the terrain`() {
        val pin = spot(0f, -0.08f)
        assertTrue(blocked(floatArrayOf(0f, 0.25f, 0.75f), pin, columns(listOf(pin)).map(::columnBox)))
    }

    @Test
    fun `the terrain is covered away from the pins, so grabs anywhere on it land`() {
        val pins = listOf(spot(0.1f, 0.1f), spot(-0.15f, 0.02f))
        val cols = columns(pins)
        var points = 0
        for (i in -40..40) for (j in -40..40) {
            val x = i * radius / 40f
            val z = j * radius / 40f
            if (hypot(x, z) > radius) continue
            if (pins.any { hypot(it.x - x, it.z - z) < 0.03f + 0.04f }) continue
            val col = cols.firstOrNull { abs(it.x - x) <= it.size / 2 && abs(it.z - z) <= it.size / 2 }
            assertTrue("no column at ($x, $z)", col != null)
            assertTrue("column under the ground at ($x, $z)", col!!.top >= peak(x, z) - 1e-6f)
            points++
        }
        assertTrue(points > 3000)
    }

    @Test
    fun `columns near a pin are cut to its ground, and no lower than the floor`() {
        val pin = spot(0.1f, 0.1f)
        val near = columns(listOf(pin)).filter { rectDistance(pin.x, pin.z, it.x - it.size / 2, it.z - it.size / 2, it.x + it.size / 2, it.z + it.size / 2) < 0.03f }
        assertTrue(near.isNotEmpty())
        near.forEach { assertTrue(it.top <= pin.ground + 1e-6f) }
        val flat = hitColumns(radius, 14, { _, _ -> 0f }, emptyList(), 0.03f, 0.008f)
        flat.forEach { assertEquals(0.008f, it.top, 1e-6f) }
    }

    @Test
    fun `only cells reaching into the disc get a column, and they cover the whole disc`() {
        val cols = columns(emptyList())
        val step = 2 * radius / 14
        assertTrue(cols.size < 14 * 14)
        assertTrue(cols.size >= (Math.PI * radius * radius / (step * step)).toInt())
        cols.forEach { assertTrue(rectDistance(0f, 0f, it.x - step / 2, it.z - step / 2, it.x + step / 2, it.z + step / 2) < radius) }
        // A point just inside the rim still has a column.
        val x = radius * 0.99f * cos(0.7f)
        val z = radius * 0.99f * sin(0.7f)
        assertTrue(cols.any { abs(it.x - x) <= step / 2 && abs(it.z - z) <= step / 2 })
    }

    @Test
    fun `a cell cut by the rim is sampled on the rim, not outside the terrain`() {
        // Terrain that is high only beyond the rim must not raise the rim's cells.
        val ground: (Float, Float) -> Float = { x, z -> if (hypot(x, z) > radius + 1e-4f) 1f else 0.05f }
        hitColumns(radius, 14, ground, emptyList(), 0.03f, 0.008f).forEach { assertEquals(0.05f, it.top, 1e-6f) }
    }

    @Test
    fun `nothing to shape gives nothing`() {
        assertTrue(hitColumns(0f, 14, peak, emptyList(), 0.03f, 0.008f).isEmpty())
        assertTrue(hitColumns(radius, 0, peak, emptyList(), 0.03f, 0.008f).isEmpty())
    }
}

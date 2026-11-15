package com.ambientintent.olymp.ui.explore.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/** The map's springs and glide, and the hand's speed, stepped at different frame rates. */
class MotionTest {
    private fun spring(stiffness: Float, from: Float, target: Float, seconds: Float, dt: Float): List<Float> {
        var x = from
        var v = 0f
        val out = ArrayList<Float>()
        var t = 0f
        while (t < seconds - 1e-6f) {
            val (nx, nv) = criticallyDamped(x, v, target, stiffness, dt)
            x = nx
            v = nv
            t += dt
            out += x
        }
        return out
    }

    /** The old step: `v += a dt; x += v dt`. */
    private fun eulerSpring(stiffness: Float, from: Float, target: Float, seconds: Float, dt: Float): List<Float> {
        var x = from
        var v = 0f
        val out = ArrayList<Float>()
        repeat((seconds / dt).toInt()) {
            v += (-stiffness * (x - target) - 2f * sqrt(stiffness) * v) * dt
            x += v * dt
            out += x
        }
        return out
    }

    @Test
    fun `the hand's turn spring lands the same at any frame rate`() {
        // The map under the hand: stiffness 1600. Position after 0.2 s, stepped at 120, 90, 60, 30 and 20 Hz.
        val ends = listOf(1f / 120, 1f / 90, 1f / 60, 1f / 30, 0.05f).map { dt -> spring(1600f, 0f, 90f, 0.2f, dt).last() }
        ends.forEach { assertEquals(ends.first(), it, 1e-2f) }
    }

    @Test
    fun `a stiff spring never overshoots, even on long frames, where the old step did`() {
        for (dt in listOf(1f / 90, 1f / 30, 0.05f)) {
            spring(1600f, 0f, 90f, 1f, dt).forEach { assertTrue("dt $dt: $it", it <= 90f + 1e-3f) }
            spring(900f, 1f, 4f, 1f, dt).forEach { assertTrue("zoom dt $dt: $it", it <= 4f + 1e-4f) }
        }
        assertTrue("the old step shook at 20 Hz", eulerSpring(1600f, 0f, 90f, 1f, 0.05f).any { it > 95f })
    }

    @Test
    fun `a spring at rest on its target stays there`() {
        val (x, v) = criticallyDamped(3f, 0f, 3f, 200f, 0.016f)
        assertEquals(3f, x, 0f)
        assertEquals(0f, v, 0f)
    }

    @Test
    fun `a glide carries as far and slows the same however the time is cut`() {
        fun run(dt: Float): Pair<Float, Float> {
            var speed = 300f
            var went = 0f
            repeat((0.6f / dt).toInt()) {
                val (d, s) = glideStep(speed, 0.35f, dt)
                went += d
                speed = s
            }
            return went to speed
        }
        val ref = run(1f / 120)
        for (dt in listOf(1f / 90, 1f / 60, 1f / 30, 0.05f)) {
            val (went, speed) = run(dt)
            assertEquals(ref.first, went, 0.05f)
            assertEquals(ref.second, speed, 0.05f)
        }
        // Released at 300°/s with a 0.35 s decay it carries at most 300 × 0.35 = 105°.
        assertTrue(ref.first < 105f)
    }

    @Test
    fun `a flick's speed reads the same from a 60 Hz and a 90 Hz hand`() {
        // The same hand: 600 dp/s easing to 300 dp/s over 0.15 s, then let go.
        fun flick(hz: Int, tau: Float): Float {
            val tracker = GestureTracker(rateTauS = tau)
            var now = 1_000_000_000L
            tracker.dragStart(Hit.Own, now)
            val dt = 1f / hz
            repeat((0.15f * hz).toInt()) { i ->
                // The distance covered over this event's interval, at the speed at its middle.
                val speed = 600f - 2000f * (i + 0.5f) * dt
                now += (dt * 1e9f).toLong()
                tracker.dragMove(speed * dt, Hit.Own, now)
            }
            return tracker.dragEnd(now)
        }
        val at60 = flick(60, GestureTracker.RATE_TAU_S)
        val at90 = flick(90, GestureTracker.RATE_TAU_S)
        val at120 = flick(120, GestureTracker.RATE_TAU_S)
        assertTrue("60 Hz $at60 vs 90 Hz $at90", abs(at60 - at90) / at60 < 0.03f)
        assertTrue("60 Hz $at60 vs 120 Hz $at120", abs(at60 - at120) / at60 < 0.05f)
    }

    @Test
    fun `a 60 Hz hand weighs its events as it always did`() {
        assertEquals(0.4f, smoothingWeight(1f / 60, GestureTracker.RATE_TAU_S), 0.01f)
        assertEquals(0.3f, smoothingWeight(1f / 60, RING_RATE_TAU_S), 0.01f)
    }
}

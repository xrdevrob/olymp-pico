package com.ambientintent.olymp.ui.explore.components

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WindFlowTest {
    private val radius = 0.25f
    private val disc = radius * 0.94f
    // A cone of a peak in the middle of the disc, 0.15 m high.
    private val peak: (Float, Float) -> Float = { x, z -> 0.15f * exp(-(x * x + z * z) / (2f * 0.06f * 0.06f)) }

    private fun trace(x0: Float, z0: Float, ground: (Float, Float) -> Float, lift: Float = 0.01f): List<Triple<Float, Float, Float>> {
        val xs = FloatArray(30)
        val ys = FloatArray(30)
        val zs = FloatArray(30)
        val along = FloatArray(30)
        val n = WindFlow.trace(x0, z0, lift, 1f, 0f, radius * 0.05f, disc, 0.3f, ground, xs, ys, zs, along)
        for (i in 1 until n) assertTrue("distance along the path grows", along[i] > along[i - 1])
        return (0 until n).map { Triple(xs[it], ys[it], zs[it]) }
    }

    @Test
    fun `over flat ground the air runs straight down the wind at its lift`() {
        val path = trace(-0.2f, 0.05f, { _, _ -> 0f })
        assertTrue(path.size > 10)
        path.forEach { (_, y, z) ->
            assertEquals(0.01f, y, 1e-4f)
            assertEquals(0.05f, z, 1e-4f)
        }
    }

    @Test
    fun `air parts round a peak rather than running into it, and stays above the ground and in the disc`() {
        val path = trace(-0.2f, 0.03f, peak)
        // It is pushed further off the peak's axis (z grows) as it passes the peak.
        val passing = path.minByOrNull { abs(it.first) }!!
        assertTrue("turned away from the peak: z=${passing.third}", passing.third > 0.045f)
        path.forEach { (x, y, z) ->
            assertTrue("above the ground", y >= peak(x, z) + 0.004f)
            assertTrue("inside the disc", hypot(x, z) <= disc + 1e-4f)
        }
    }

    @Test
    fun `past a crest the air sinks back slowly`() {
        // A ridge across the wind at x = 0.
        val ridge: (Float, Float) -> Float = { x, _ -> 0.08f * exp(-(x * x) / (2f * 0.02f * 0.02f)) }
        val path = trace(-0.2f, 0f, ridge)
        val lee = path.first { it.first > 0.06f }
        assertTrue("still well above the lee slope: y=${lee.second}", lee.second > ridge(lee.first, 0f) + 0.02f)
    }

    @Test
    fun `air meeting a steep needle square on slips round it rather than climbing its face`() {
        // A Matterhorn-like needle: 0.18 m high, 0.025 m wide, straight ahead on the air's line.
        val needle: (Float, Float) -> Float = { x, z -> 0.18f * exp(-(x * x + z * z) / (2f * 0.025f * 0.025f)) }
        val path = trace(-0.2f, 0f, needle)
        val highest = path.maxOf { it.second }
        assertTrue("stayed low on the flank: y=$highest", highest < 0.09f)
        assertTrue("got past the needle", path.last().first > 0.05f)
    }

    @Test
    fun `rotation turns +x onto the heading`() {
        val q = FloatArray(4)
        for ((dx, dy, dz) in listOf(Triple(1f, 0f, 0f), Triple(0f, 0f, -1f), Triple(0.6f, 0.8f, 0f), Triple(-0.6f, 0f, 0.8f))) {
            WindFlow.rotationTo(dx, dy, dz, q)
            val (x, y, z, w) = q.toList()
            // q (1, 0, 0) q*: the first column of the rotation matrix.
            val rx = 1f - 2f * (y * y + z * z)
            val ry = 2f * (x * y + w * z)
            val rz = 2f * (x * z - w * y)
            assertEquals(dx, rx, 1e-4f)
            assertEquals(dy, ry, 1e-4f)
            assertEquals(dz, rz, 1e-4f)
        }
    }

    @Test
    fun `ribbons are fine at both ends and fullest towards the head, and gusts stay in 0 to 1`() {
        assertEquals(0f, WindFlow.taper(0f), 1e-4f)
        assertEquals(0f, WindFlow.taper(1f), 1e-4f)
        assertTrue(WindFlow.taper(0.6f) > WindFlow.taper(0.3f))
        for (i in 0..100) {
            val g = WindFlow.gust(i * 0.13f, i * 0.01f, 0f, 1f, 0f, 0.3f)
            assertTrue(g in 0f..1f)
        }
    }

    @Test
    fun `the summit is the first crest`() {
        val twoPeaks: (Float, Float) -> Float = { x, z ->
            peak(x - 0.03f, z + 0.02f) + 0.6f * peak(x + 0.12f, z - 0.1f)
        }
        val crests = WindFlow.crests(twoPeaks, radius, disc, 4)
        assertTrue(crests.isNotEmpty())
        val (x, z) = crests.first()
        assertTrue("near the summit: ($x, $z)", hypot(x - 0.03f, z + 0.02f) < 0.02f)
    }
}

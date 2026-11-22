package com.ambientintent.olymp.ui.explore.components

import com.pico.spatial.core.math.Vector3
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The map's marker placement writes only what changed and only for what is shown, yet every shown
 * marker ends each frame where the old code (which wrote everything) put it.
 */
class MarkerPlacementTest {
    private val heights = TerrainHeights.parse(File("src/main/assets/models/matterhorn-hoernliweg-heights.bin").readBytes())
    private val radius = 0.25f

    /** What the scene ends up with for each slot, and how many writes reached it. */
    private class Recorder : MarkerPlacement.Sink {
        val position = HashMap<Int, Vector3>()
        val enabled = HashMap<Int, Boolean>()
        val scale = HashMap<Int, Pair<Float, Float>>()
        val yaw = HashMap<Int, Float>()
        var writes = 0

        override fun move(slot: Int, position: Vector3) { writes++; this.position[slot] = position }
        override fun enable(slot: Int, on: Boolean) { writes++; enabled[slot] = on }
        override fun scale(slot: Int, x: Float, y: Float) { writes++; scale[slot] = x to y }
        override fun face(slot: Int, yawDeg: Float) { writes++; yaw[slot] = yawDeg }
    }

    /** The old placement: model position through the view, outside the disc when zoomed. */
    private fun oldPosition(m: Vector3, v: ZoomView) = if (v.k > 1f) v.position(heights, m.x, m.z) else m
    private fun oldOutside(m: Vector3, v: ZoomView) = v.k > 1f && !v.inside(m.x, m.z, radius)

    private fun points(n: Int, seed: Int): List<Vector3> {
        val r = Random(seed)
        return List(n) { Vector3((r.nextFloat() - 0.5f) * 2 * radius, r.nextFloat() * 0.15f, (r.nextFloat() - 0.5f) * 2 * radius) }
    }

    private fun placement(sink: Recorder) = MarkerPlacement(sink).also {
        it.heights = heights
        it.radius = radius
    }

    @Test
    fun shownSlotsMatchTheOldPlacementThroughZoomsTurnsAndChapters() {
        val rec = Recorder()
        val marks = placement(rec)
        val pts = points(120, 1).toMutableList()
        pts.forEach { marks.add(it) }
        val r = Random(7)
        var view = ZoomView.Unzoomed
        for (frame in 0 until 400) {
            // A zoom step, a turn, the rise, a chapter (which dots are wanted) and the hiker moving.
            if (r.nextInt(3) == 0) {
                val k = if (r.nextInt(5) == 0) 1f else 1f + r.nextFloat() * 4f
                view = if (k <= 1f) ZoomView.Unzoomed else ZoomView.of(heights, k, (r.nextFloat() - 0.5f) * 0.2f, (r.nextFloat() - 0.5f) * 0.2f, radius, heights.lowest)
                marks.show(view)
            }
            if (r.nextInt(10) == 0) {
                val i = r.nextInt(pts.size)
                pts[i] = points(1, frame + 100)[0]
                marks.move(i, pts[i])
            }
            val yaw = r.nextInt(4) * 30f
            val show = if (r.nextInt(4) == 0) r.nextFloat() else 1f
            val chapter = r.nextInt(4)
            for (i in pts.indices) {
                val want = show > 0.1f && (i % 4 <= chapter) && !marks.isOutside(i)
                marks.apply(i, want, show / 2f, show / 3f, if (i < 20) yaw else Float.NaN)
                assertEquals(oldOutside(pts[i], view), marks.isOutside(i))
                assertEquals(want, rec.enabled[i])
                if (want) {
                    assertEquals(oldPosition(pts[i], view), rec.position[i])
                    assertEquals(show / 2f to show / 3f, rec.scale[i])
                    if (i < 20) assertEquals(yaw, rec.yaw[i])
                }
            }
        }
    }

    @Test
    fun aZoomStepMovesOnlyTheShownSlots() {
        val rec = Recorder()
        val marks = placement(rec)
        points(226, 2).forEach { marks.add(it) }
        // The trail view: 20 markers shown, 206 story dots hidden.
        for (i in 0 until marks.size) marks.apply(i, i < 20, 1f, 1f, if (i < 20) 0f else Float.NaN)
        rec.writes = 0
        marks.show(ZoomView.Unzoomed) // nothing moved, but the old code still wrote every slot
        assertEquals(20, rec.writes)
        rec.writes = 0
        marks.show(ZoomView.of(heights, 1.2f, 0f, 0f, radius, heights.lowest))
        assertTrue("moves ${rec.writes}", rec.writes <= 20)
    }

    @Test
    fun aTurnStepRewritesOnlyTheShownMarkersFacing() {
        val rec = Recorder()
        val marks = placement(rec)
        points(226, 3).forEach { marks.add(it) }
        for (i in 0 until marks.size) marks.apply(i, i < 20, 1f, 1f, if (i < 20) 0f else Float.NaN)
        rec.writes = 0
        for (i in 0 until marks.size) marks.apply(i, i < 20, 1f, 1f, if (i < 20) 15f else Float.NaN)
        // The old code wrote 226 enables, 226 scales and 20 facings.
        assertEquals(20, rec.writes)
    }

    @Test
    fun aHiddenSlotCatchesUpWhenShown() {
        val rec = Recorder()
        val marks = placement(rec)
        val m = Vector3(0.05f, 0.1f, -0.04f)
        val i = marks.add(m)
        marks.apply(i, false, 1f, 1f)
        val view = ZoomView.of(heights, 2.5f, 0.04f, -0.03f, radius, heights.lowest)
        marks.show(view)
        assertFalse(rec.position.containsKey(i))
        marks.apply(i, true, 0.5f, 0.5f)
        assertEquals(view.position(heights, m.x, m.z), rec.position[i])
        assertEquals(0.5f to 0.5f, rec.scale[i])
    }

    @Test
    fun aToggleBudgetSpreadsShowingAndHidingOverFrames() {
        val rec = Recorder()
        val marks = placement(rec)
        points(10, 3).forEach { marks.add(it) }
        for (i in 0 until marks.size) marks.apply(i, false, 1f, 1f)
        fun frame(want: Boolean): Int {
            marks.toggleBudget = 3
            marks.deferred = false
            for (i in 0 until marks.size) marks.apply(i, want, 1f, 1f)
            marks.toggleBudget = Int.MAX_VALUE
            return rec.enabled.values.count { it }
        }
        assertEquals(3, frame(true))
        assertTrue(marks.deferred)
        assertEquals(6, frame(true))
        assertEquals(9, frame(true))
        assertEquals(10, frame(true))
        assertFalse(marks.deferred)
        // Not yet hidden, a slot is still scaled and placed as shown.
        assertEquals(7, frame(false))
        assertTrue(marks.deferred)
        assertEquals(10, rec.scale.size)
        repeat(3) { frame(false) }
        assertEquals(0, rec.enabled.values.count { it })
        frame(false)
        assertFalse(marks.deferred)
    }
}


/** The weather's height lookup, without a vector, gives what the vector's y gave. */
class ZoomHeightTest {
    private val heights = TerrainHeights.parse(File("src/main/assets/models/matterhorn-hoernliweg-heights.bin").readBytes())

    @Test
    fun heightAtIsThePositionsY() {
        val r = Random(5)
        repeat(50) {
            val v = ZoomView.of(heights, 1f + r.nextFloat() * 4f, (r.nextFloat() - 0.5f) * 0.2f, (r.nextFloat() - 0.5f) * 0.2f, 0.25f, heights.lowest)
            repeat(40) {
                val x = (r.nextFloat() - 0.5f) * 0.5f
                val z = (r.nextFloat() - 0.5f) * 0.5f
                assertEquals(v.position(heights, x, z).y, v.heightAt(heights, x, z), 0f)
            }
        }
    }
}

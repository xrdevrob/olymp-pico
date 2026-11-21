package com.ambientintent.olymp.ui.explore.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Replays synthetic gesture sequences, as the SDK's unfiltered drag and pinch detectors deliver them,
 * through [GestureTracker]: what turns, what zooms, what glides, and what is left alone.
 */
class GestureTrackerTest {
    private val ms = 1_000_000L
    private var now = 1_000 * ms

    /** A surface fed by one tracker, adding up what it was told to do. */
    private inner class Surface(val tracker: GestureTracker = GestureTracker()) {
        var turned = 0f
        var zoom = 1f
        var glide = 0f

        fun press(hit: Hit = Hit.Own) = tracker.dragStart(hit, now)
        fun move(dp: Float, hit: Hit = Hit.Own, stepMs: Long = 10) {
            now += stepMs * ms
            turned += tracker.dragMove(dp, hit, now)
        }
        fun moves(count: Int, dp: Float, hit: (Int) -> Hit = { Hit.Own }, stepMs: Long = 10) =
            repeat(count) { move(dp, hit(it), stepMs) }
        fun release(afterMs: Long = 0) {
            now += afterMs * ms
            glide = tracker.dragEnd(now)
        }
        fun pinchStart(hit: Hit = Hit.Own) = tracker.pinchStart(hit, now)
        fun pinch(factor: Float, hit: Hit = Hit.Own) {
            now += 10 * ms
            zoom *= tracker.pinch(factor, hit, now)
        }
        fun pinchEnd() = tracker.pinchEnd(now)
    }

    @Test
    fun `a drag that starts on a pin turns the map`() {
        val map = Surface()
        map.press(Hit.Own) // a pin's panel counts as the map
        map.moves(20, 3f)
        map.release()
        assertEquals(60f, map.turned, 1e-3f)
        assertTrue("a flick glides", map.glide > 0f)
    }

    @Test
    fun `a tap on a pin, moving less than the slop, turns nothing and stays a tap`() {
        val map = Surface()
        map.press(Hit.Own)
        map.move(2f)
        map.move(-1.5f)
        assertTrue(map.tracker.tapAllowed())
        map.release()
        assertEquals(0f, map.turned, 0f)
        assertEquals(0f, map.glide, 0f)
    }

    @Test
    fun `a drag from the side of the volume turns the map with the hand's sideways movement`() {
        val map = Surface()
        // A viewer at the right side moves their hand to their right, -z in the volume's frame.
        map.press(Hit.Own)
        repeat(10) { map.move(sidewaysDrag(0f, -4f, 1)) }
        map.release()
        assertEquals(40f, map.turned, 1e-3f)
    }

    @Test
    fun `events split between the map and other targets still turn the whole way`() {
        val map = Surface()
        map.press(Hit.Own)
        // Every other event reported on another entity, some on none at all.
        map.moves(30, 2f, hit = { if (it % 2 == 0) Hit.Foreign else if (it % 3 == 0) Hit.None else Hit.Own })
        map.release()
        assertEquals(60f, map.turned, 1e-3f)
    }

    @Test
    fun `a gesture that starts elsewhere never turns the map, whatever it crosses later`() {
        val map = Surface()
        map.press(Hit.Foreign)
        map.moves(20, 5f, hit = { Hit.Own })
        map.release()
        assertEquals(0f, map.turned, 0f)
        assertEquals(0f, map.glide, 0f)
        assertFalse(map.tracker.holding)
    }

    @Test
    fun `a gesture that reports no target at first is decided by the first one it reports, losing nothing`() {
        val map = Surface()
        map.press(Hit.None)
        map.moves(5, 3f, hit = { Hit.None })
        assertEquals(0f, map.turned, 0f)
        map.moves(5, 3f, hit = { Hit.Own })
        assertEquals(30f, map.turned, 1e-3f)
    }

    @Test
    fun `a quick pinch released before its slop zooms nothing and leaves the next gesture clean`() {
        val map = Surface()
        map.pinchStart(Hit.Own)
        map.pinch(1.01f)
        map.pinch(1.01f)
        map.pinchEnd()
        assertEquals(1f, map.zoom, 0f)
        assertTrue(map.tracker.tapAllowed())
        assertFalse(map.tracker.pinching)
        // The next drag starts from scratch.
        map.press(Hit.Own)
        map.moves(10, 2f)
        map.release()
        assertEquals(20f, map.turned, 1e-3f)
    }

    @Test
    fun `a pinch past its slop zooms by the whole amount, held part included`() {
        val map = Surface()
        map.pinchStart(Hit.Own)
        repeat(10) { map.pinch(1.02f, if (it % 2 == 0) Hit.Foreign else Hit.Own) }
        map.pinchEnd()
        assertEquals(Math.pow(1.02, 10.0).toFloat(), map.zoom, 1e-4f)
    }

    @Test
    fun `cancel mid-drag stops the map where it is, without a glide`() {
        val map = Surface()
        map.press(Hit.Own)
        map.moves(10, 5f)
        val turned = map.turned
        map.tracker.dragCancel()
        assertFalse(map.tracker.holding)
        assertFalse(map.tracker.manipulating)
        // Late events of the cancelled drag do nothing; its end returns no glide.
        map.move(5f)
        map.release()
        assertEquals(turned, map.turned, 0f)
        assertEquals(0f, map.glide, 0f)
    }

    @Test
    fun `a hand lost with no end at all is forgotten by the next gesture`() {
        val map = Surface()
        map.press(Hit.Own)
        map.moves(10, 5f)
        // No end or cancel ever arrives; seconds later a gesture starts on something else.
        now += 3_000 * ms
        map.press(Hit.Foreign)
        map.moves(10, 5f, hit = { Hit.Own })
        assertEquals(50f, map.turned, 1e-3f)
    }

    @Test
    fun `pinch-to-zoom during a turn hands over without a jump and the turn picks up after`() {
        val map = Surface()
        map.press(Hit.Own)
        map.moves(10, 4f)
        assertEquals(40f, map.turned, 1e-3f)
        // A second hand joins (its target is ignored: the gesture is already the map's).
        map.pinchStart(Hit.Foreign)
        repeat(10) {
            map.move(6f) // the first hand drifts while the hands pinch
            map.pinch(1.05f)
        }
        assertEquals("no turn while zooming", 40f, map.turned, 1e-3f)
        assertEquals(Math.pow(1.05, 10.0).toFloat(), map.zoom, 1e-4f)
        assertFalse(map.tracker.tapAllowed())
        map.pinchEnd()
        // The drag goes on from where the hand is, with no slop and no held movement.
        map.move(3f)
        assertEquals(43f, map.turned, 1e-3f)
        map.moves(5, 3f)
        map.release()
        assertEquals(58f, map.turned, 1e-3f)
    }

    @Test
    fun `releasing the drag while still pinching neither glides nor ends the pinch`() {
        val map = Surface()
        map.press(Hit.Own)
        map.moves(10, 8f)
        map.pinchStart(Hit.Own)
        map.release()
        assertEquals(0f, map.glide, 0f)
        assertTrue(map.tracker.pinching)
        map.pinch(1.2f)
        assertEquals(1.2f, map.zoom, 1e-4f)
        map.pinchEnd()
        assertFalse(map.tracker.manipulating)
    }

    @Test
    fun `a drag that came to rest before release stops, a flick glides`() {
        val map = Surface()
        map.press(Hit.Own)
        map.moves(10, 5f)
        map.release(afterMs = 200)
        assertEquals(0f, map.glide, 0f)

        map.press(Hit.Own)
        map.moves(10, 5f)
        map.release(afterMs = 20)
        assertEquals(500f, map.glide, 60f) // about 5 dp per 10 ms
    }

    @Test
    fun `rapid gestures in a row each start clean`() {
        val map = Surface()
        val hits = listOf(Hit.Own, Hit.Foreign, Hit.Own, Hit.None, Hit.Own)
        val expected = listOf(20f, 0f, 20f, 0f, 20f)
        hits.forEachIndexed { i, hit ->
            val before = map.turned
            map.press(hit)
            map.moves(4, 5f, hit = { hit })
            map.release()
            now += 30 * ms
            assertEquals("gesture $i", expected[i], map.turned - before, 1e-3f)
            assertFalse("gesture $i", map.tracker.holding)
        }
        // A start while the last one is still open (its end lost) closes it and starts afresh.
        map.press(Hit.Own)
        map.moves(4, 5f)
        map.press(Hit.Foreign)
        val before = map.turned
        map.moves(4, 5f)
        assertEquals(before, map.turned, 0f)
    }

    @Test
    fun `the ring's settings flick even after a rest, as the ring always did`() {
        val ring = Surface(GestureTracker(rateTauS = RING_RATE_TAU_S, minDtS = 0.001f, maxDtS = Float.MAX_VALUE, restNs = Long.MAX_VALUE))
        ring.press(Hit.Own)
        ring.moves(10, 5f)
        ring.release(afterMs = 200)
        assertEquals(50f, ring.turned, 1e-3f)
        assertTrue(ring.glide > 0f)
    }

    @Test
    fun `nonsense from the runtime is ignored`() {
        val map = Surface()
        map.press(Hit.Own)
        map.move(Float.NaN)
        map.moves(5, 3f)
        map.pinchStart(Hit.Own)
        map.pinch(0f)
        map.pinch(Float.POSITIVE_INFINITY)
        assertEquals(15f, map.turned, 1e-3f)
        assertEquals(1f, map.zoom, 0f)
    }

    @Test
    fun `a turn that ends over a pin doesn't open it, a tap a moment later does`() {
        val map = Surface()
        map.press(Hit.Own)
        map.moves(10, 4f)
        assertFalse("mid-turn", map.tracker.tapAllowed(now))
        map.release()
        // The runtime may report the release as a tap on the pin under the hand.
        assertFalse("at release", map.tracker.tapAllowed(now))
        assertFalse("just after", map.tracker.tapAllowed(now + 200 * ms))
        assertTrue("a new tap", map.tracker.tapAllowed(now + 300 * ms))
    }

    @Test
    fun `a pinch that ends over a pin doesn't open it either`() {
        val map = Surface()
        map.pinchStart(Hit.Own)
        repeat(5) { map.pinch(1.05f) }
        map.pinchEnd()
        assertFalse(map.tracker.tapAllowed(now + 100 * ms))
        assertTrue(map.tracker.tapAllowed(now + 300 * ms))
    }

    @Test
    fun `a tap that moved under the slop, or a gesture elsewhere, leaves taps alone`() {
        val map = Surface()
        map.press(Hit.Own)
        map.move(2f)
        map.release()
        assertTrue("a tap is a tap", map.tracker.tapAllowed(now))
        map.press(Hit.Foreign)
        map.moves(10, 5f)
        map.release()
        assertTrue("another surface's turn", map.tracker.tapAllowed(now))
    }

    @Test
    fun `a cancelled turn guards taps like a release`() {
        val map = Surface()
        map.press(Hit.Own)
        map.moves(10, 4f)
        map.tracker.dragCancel(now)
        assertFalse(map.tracker.tapAllowed(now + 50 * ms))
    }

    @Test
    fun `a pinch, like a grab, catches the map while it glides`() {
        val map = Surface()
        map.press(Hit.Own)
        map.moves(10, 6f)
        map.release()
        assertTrue("it glides", map.glide > 0f)
        assertFalse(map.tracker.touching)
        map.pinchStart(Hit.Own)
        assertTrue("two hands on the map", map.tracker.touching)
        map.pinchEnd()
        assertFalse(map.tracker.touching)
        // A pinch on something else doesn't.
        map.pinchStart(Hit.Foreign)
        assertFalse(map.tracker.touching)
    }

    @Test
    fun `the controller pulses once when a turn takes hold, not for a tap or another surface`() {
        val map = Surface()
        val edge = GrabEdge()
        val edges = mutableListOf<GrabEdge.Edge>()
        fun watch() { edge.update(map.tracker.manipulating)?.let { edges += it } }
        // A tap: under the slop, no pulse.
        map.press(Hit.Own); watch()
        map.move(2f); watch()
        map.release(); watch()
        assertTrue(edges.isEmpty())
        // A turn: one pulse as it passes the slop, one release when it lets go, however many events.
        map.press(Hit.Own); watch()
        repeat(20) { map.move(3f); watch() }
        map.release(); watch()
        assertEquals(listOf(GrabEdge.Edge.Took, GrabEdge.Edge.LetGo), edges)
        // A pinch joining the turn and leaving keeps one hold: no second pulse.
        edges.clear()
        map.press(Hit.Own); watch()
        repeat(5) { map.move(3f); watch() }
        map.pinchStart(Hit.Own); watch()
        repeat(5) { map.pinch(1.05f); watch() }
        map.pinchEnd(); watch()
        repeat(5) { map.move(3f); watch() }
        map.release(); watch()
        assertEquals(listOf(GrabEdge.Edge.Took, GrabEdge.Edge.LetGo), edges)
        // A gesture on something else.
        edges.clear()
        map.press(Hit.Foreign); watch()
        repeat(10) { map.move(5f); watch() }
        map.release(); watch()
        assertTrue(edges.isEmpty())
    }

    @Test
    fun `a turn begun over a pin's panel turns the map, even with no target reported`() {
        val t = GestureTracker()
        t.dragStart(Hit.Own, now, MapSource.Pin)
        var turned = 0f
        repeat(20) { now += 10 * ms; turned += t.dragMove(3f, Hit.Own, now, MapSource.Pin) }
        assertEquals(60f, turned, 1e-3f)
        assertTrue(t.manipulating)
        assertTrue("a flick glides", t.dragEnd(now, MapSource.Pin) > 0f)
        assertFalse(t.manipulating)
    }

    @Test
    fun `the same drag seen by the map and the pin counts once`() {
        val t = GestureTracker()
        t.dragStart(Hit.Own, now, MapSource.Pin)
        t.dragStart(Hit.Own, now, MapSource.Map) // the map's detector hears the same hand
        var turned = 0f
        repeat(20) {
            now += 10 * ms
            turned += t.dragMove(3f, Hit.Own, now, MapSource.Pin)
            turned += t.dragMove(3f, Hit.Own, now, MapSource.Map)
        }
        assertEquals(60f, turned, 1e-3f)
        // The echo's end leaves the drag alone; the owner's ends it.
        assertEquals(0f, t.dragEnd(now, MapSource.Map), 0f)
        assertTrue(t.dragFrom(MapSource.Pin))
        assertTrue(t.dragEnd(now, MapSource.Pin) > 0f)
        assertFalse(t.holding)
    }

    @Test
    fun `the same pinch seen twice zooms once`() {
        val t = GestureTracker()
        t.pinchStart(Hit.Own, now, MapSource.Map)
        t.pinchStart(Hit.None, now, MapSource.Pin)
        var zoom = 1f
        repeat(10) {
            now += 10 * ms
            zoom *= t.pinch(1.05f, Hit.Own, now, MapSource.Map)
            zoom *= t.pinch(1.05f, Hit.Own, now, MapSource.Pin)
        }
        assertEquals(Math.pow(1.05, 10.0).toFloat(), zoom, 1e-3f)
        t.pinchEnd(now, MapSource.Pin)
        assertTrue("the echo's end leaves the pinch", t.pinching)
        t.pinchEnd(now, MapSource.Map)
        assertFalse(t.pinching)
    }

    @Test
    fun `a drag left open by one detector gives way to another after silence`() {
        val t = GestureTracker()
        t.dragStart(Hit.Own, now, MapSource.Map) // its end never comes
        now += GestureTracker.STALE_NS + ms
        t.dragStart(Hit.Own, now, MapSource.Pin)
        assertTrue(t.dragFrom(MapSource.Pin))
        var turned = 0f
        repeat(5) { now += 10 * ms; turned += t.dragMove(3f, Hit.Own, now, MapSource.Pin) }
        assertEquals(15f, turned, 1e-3f)
    }
}

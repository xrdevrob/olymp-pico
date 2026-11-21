package com.ambientintent.olymp.ui.explore.components

import kotlin.math.abs
import kotlin.math.ln

/** What the runtime reported one event of a gesture as aimed at, from the surface's point of view. */
internal enum class Hit {
    /** Part of this surface (the map's hit box or a pin on it; a puck or the pad of the ring). */
    Own,
    /** Something else. */
    Foreign,
    /** No target reported. */
    None,
}

/**
 * Decides what a hand's gesture does to one surface (the map, or the carousel ring), with no Compose
 * or SDK types so it can be replayed in unit tests.
 *
 * The SDK's spatial detectors, given a target filter, check it on every event until the system
 * declares a drag (and on every pinch event): one event reported on another entity and the whole
 * gesture turns nothing. So the detectors are installed unfiltered and this tracker owns the decision:
 *
 * - The first target reported in a gesture decides whether it is this surface's; every later event
 *   is accepted whatever target it reports. A gesture that reports no target yet stays undecided
 *   (nothing moves, nothing is lost) until one does.
 * - A drag turns nothing until the hand has moved more than [slop] sideways (so a tap on a pin stays
 *   the pin's); then the held movement is handed over at once and the rest follows 1:1.
 * - A pinch zooms nothing until it has scaled by more than [pinchSlop] (as |ln scale|), the same way.
 * - A second hand starting a pinch mid-drag takes over: the turn stops (no glide, no jump) while it
 *   zooms, and the drag picks up again from where the hand is once the pinch ends.
 * - A tap the runtime reports while a hand turns or zooms the surface, or within [tapGuardNs] after
 *   it let go, is not a tap: a turn that ends over a pin must not open it ([tapAllowed]).
 * - Cancel, a lost hand, or an end that never came (a start while a gesture is still open, or after
 *   [staleNs] of silence) reset everything.
 * - Events may come from more than one detector ([source]: the map's own, and one on each pin's panel,
 *   which takes the hand's input while it points at the pin). A drag or pinch is the source's that
 *   started it: the same gesture seen by another detector is ignored, start to end, so it never
 *   counts twice; a start from another source after [staleNs] of silence takes over.
 *
 * Amounts are sideways movement in dp ([dragMove]) and scale factors ([pinch]); times in nanoseconds.
 */
internal class GestureTracker(
    private val slop: Float = DRAG_SLOP_DP,
    private val pinchSlop: Float = PINCH_SLOP,
    /** A drag released after resting this long doesn't glide. */
    private val restNs: Long = REST_NS,
    private val staleNs: Long = STALE_NS,
    private val tapGuardNs: Long = TAP_GUARD_NS,
    /**
     * Time constant (seconds) of the smoothing of the hand's speed: each movement weighs by the time it
     * covers, so a 90 Hz hand and a 60 Hz one flick the same (0.033 s weighs a 60 Hz event 0.4).
     */
    private val rateTauS: Float = RATE_TAU_S,
    private val minDtS: Float = 0.004f,
    private val maxDtS: Float = 0.1f,
) {
    private enum class Owner { Undecided, Mine, NotMine }

    private var owner = Owner.Undecided
    private var dragDown = false
    private var pinchDown = false
    /** This gesture has moved past a slop: it turns or zooms (and is no longer a tap). */
    private var manipulated = false
    private var turnStarted = false
    private var zoomStarted = false
    private var heldTurn = 0f
    private var heldZoom = 1f
    private var rate = 0f
    private var lastMoveNs = 0L
    private var lastEventNs = 0L
    /** The detector whose drag, and whose pinch, is open (see the class doc). */
    private var dragSource = 0
    private var pinchSource = 0
    /** When the last gesture that turned or zoomed let go (null: none yet). */
    private var manipulationEndNs: Long? = null

    /** A hand holds this surface: a drag is down on it (or not yet known to be elsewhere). */
    val holding get() = dragDown && owner != Owner.NotMine

    /** A hand is on this surface, dragging or pinching (or not yet known to be elsewhere): it catches a glide. */
    val touching get() = (dragDown || pinchDown) && owner != Owner.NotMine

    /** A drag is open and [source]'s (its end, there, is the drag's end). */
    fun dragFrom(source: Int): Boolean = dragDown && dragSource == source

    /** A pinch is down on this surface. */
    val pinching get() = pinchDown && owner == Owner.Mine

    /** The gesture under way belongs to this surface and has turned or zoomed it. */
    val manipulating get() = owner == Owner.Mine && manipulated && (dragDown || pinchDown)

    /**
     * Whether a tap the runtime reports at [nowNs] should act: not while a hand turns or zooms this
     * surface, nor just after one did (the runtime may report the release as a tap on what is under it).
     */
    fun tapAllowed(nowNs: Long = System.nanoTime()): Boolean {
        if (manipulating) return false
        val end = manipulationEndNs ?: return true
        return nowNs - end > tapGuardNs
    }

    fun dragStart(hit: Hit, nowNs: Long, source: Int = 0) {
        // Another detector already has this drag: the same hand, seen twice.
        if (dragDown && source != dragSource && nowNs - lastEventNs <= staleNs) return
        // A drag still open means its end never came: that gesture is over.
        if (dragDown) dragDown = false
        begin(nowNs)
        dragDown = true
        dragSource = source
        rate = 0f
        lastMoveNs = nowNs
        claim(hit)
    }

    /** One event of the drag: [sideways] dp to the viewer's right. Returns the dp to turn the surface by. */
    fun dragMove(sideways: Float, hit: Hit, nowNs: Long, source: Int = 0): Float {
        if (!dragDown || source != dragSource || !sideways.isFinite()) return 0f
        lastEventNs = nowNs
        claim(hit)
        if (owner == Owner.NotMine) return 0f
        if (pinchDown) {
            // The pinch has the hands: the turn waits, and picks up from here afterwards.
            lastMoveNs = nowNs
            rate = 0f
            return 0f
        }
        val dt = ((nowNs - lastMoveNs) / 1e9f).coerceIn(minDtS, maxDtS)
        val w = smoothingWeight(dt, rateTauS)
        rate = (1f - w) * rate + w * (sideways / dt)
        lastMoveNs = nowNs
        if (turnStarted) return sideways
        heldTurn += sideways
        if (owner == Owner.Mine && abs(heldTurn) > slop) {
            turnStarted = true
            manipulated = true
            return heldTurn.also { heldTurn = 0f }
        }
        return 0f
    }

    /** The drag's hand let go. Returns the speed (dp/s) to glide on with; 0 when it should stop. */
    fun dragEnd(nowNs: Long, source: Int = 0): Float {
        if (!dragDown || source != dragSource) return 0f
        noteRelease(nowNs)
        dragDown = false
        val flick = owner == Owner.Mine && turnStarted && !pinchDown && nowNs - lastMoveNs <= restNs
        val speed = if (flick) rate else 0f
        if (!pinchDown) reset()
        return speed
    }

    /** The drag was cancelled or its hand lost: it stops where it is. */
    fun dragCancel(nowNs: Long = System.nanoTime(), source: Int = 0) {
        if (!dragDown || source != dragSource) return
        noteRelease(nowNs)
        dragDown = false
        if (!pinchDown) reset()
    }

    fun pinchStart(hit: Hit, nowNs: Long, source: Int = 0) {
        if (pinchDown && source != pinchSource && nowNs - lastEventNs <= staleNs) return
        if (pinchDown) pinchDown = false
        begin(nowNs)
        pinchDown = true
        pinchSource = source
        zoomStarted = false
        heldZoom = 1f
        // Hand-over: movement the drag held below its slop is dropped, and so is its speed.
        heldTurn = 0f
        rate = 0f
        claim(hit)
    }

    /** One event of the pinch, scaling by [factor] since the last. Returns the factor to zoom the surface by. */
    fun pinch(factor: Float, hit: Hit, nowNs: Long, source: Int = 0): Float {
        if (!pinchDown || source != pinchSource || !factor.isFinite() || factor <= 0f) return 1f
        lastEventNs = nowNs
        claim(hit)
        if (owner == Owner.NotMine) return 1f
        if (zoomStarted) return factor
        heldZoom *= factor
        if (owner == Owner.Mine && abs(ln(heldZoom)) > pinchSlop) {
            zoomStarted = true
            manipulated = true
            return heldZoom.also { heldZoom = 1f }
        }
        return 1f
    }

    /** The pinch ended (or was cancelled): a drag still down turns on from where its hand is now. */
    fun pinchEnd(nowNs: Long, source: Int = 0) {
        if (!pinchDown || source != pinchSource) return
        noteRelease(nowNs)
        pinchDown = false
        zoomStarted = false
        heldZoom = 1f
        if (dragDown) {
            lastMoveNs = nowNs
            lastEventNs = nowNs
            rate = 0f
        } else {
            reset()
        }
    }

    /** Opens a new gesture unless one is under way (a second hand joins it); a stale one is dropped. */
    private fun begin(nowNs: Long) {
        val open = dragDown || pinchDown
        if (!open || nowNs - lastEventNs > staleNs) reset()
        lastEventNs = nowNs
    }

    /** A hand of a gesture that turned or zoomed this surface let go: taps wait [tapGuardNs]. */
    private fun noteRelease(nowNs: Long) {
        if (owner == Owner.Mine && manipulated) manipulationEndNs = nowNs
    }

    private fun claim(hit: Hit) {
        if (owner != Owner.Undecided) return
        owner = when (hit) {
            Hit.Own -> Owner.Mine
            Hit.Foreign -> Owner.NotMine
            Hit.None -> Owner.Undecided
        }
    }

    private fun reset() {
        owner = Owner.Undecided
        dragDown = false
        pinchDown = false
        manipulated = false
        turnStarted = false
        zoomStarted = false
        heldTurn = 0f
        heldZoom = 1f
        rate = 0f
    }

    companion object {
        const val DRAG_SLOP_DP = 6f
        const val PINCH_SLOP = 0.03f
        const val REST_NS = 80_000_000L
        const val STALE_NS = 1_500_000_000L
        const val RATE_TAU_S = 0.033f
        const val TAP_GUARD_NS = 250_000_000L
    }
}

/**
 * Turns a surface's [GestureTracker.manipulating] into one press when a grab or pinch takes hold (past
 * its slop) and one release when it lets go, for the controller's pulse (a press interaction on the
 * surface's haptic feedback): the hand feels the map catch, once, however many events the gesture has.
 */
internal class GrabEdge {
    enum class Edge { Took, LetGo }

    private var held = false

    /** The tracker's state after an event; returns the edge it crossed, if any. */
    fun update(manipulating: Boolean): Edge? {
        if (manipulating == held) return null
        held = manipulating
        return if (manipulating) Edge.Took else Edge.LetGo
    }
}

package com.ambientintent.olymp.ui.explore.components

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3

/**
 * The map's markers and story dots (slots), placed at model points through the zoom shown, with only
 * the scene writes that change something.
 *
 * Every write is a call into the scene, and a map has up to about 230 of these (a timeline's 200 dots,
 * its pins and the hiker). Before, each zoom step moved all of them and each turn step re-scaled and
 * re-enabled all of them, though most are hidden: all the dots in the trail view, and whatever lies
 * outside the disc when zoomed. Now:
 * - a slot that is hidden is not moved; it is marked stale and moved when it is next shown;
 * - enabling, scale and facing are written only when they differ from what was last written, and
 *   only for a shown slot (a hidden one catches up when it is shown);
 * - each slot's terrain height under it is looked up once, not on every zoom step.
 * What is shown, and where, is unchanged: a shown slot always has the current view's position, scale
 * and facing by the end of [apply].
 */
internal class MarkerPlacement(private val sink: Sink) {
    /** Where the writes go (the scene's entities in the app; counted in tests). */
    interface Sink {
        fun move(slot: Int, position: Vector3)
        fun enable(slot: Int, on: Boolean)
        /** Scale ([x], [y], [x]). */
        fun scale(slot: Int, x: Float, y: Float)
        /** Turns the slot to face the viewer of a map turned by [yawDeg]. */
        fun face(slot: Int, yawDeg: Float)
    }

    /** The landscape's heights (null until loaded: then nothing is zoomed) and the disc's radius, model metres. */
    var heights: TerrainHeights? = null
        set(value) {
            field = value
            ground.fill(Float.NaN)
        }
    var radius = 0f

    /** The view the slots are placed for. */
    var view = ZoomView.Unzoomed
        private set

    /** Counts changes of which slots lie outside the zoomed disc (they are hidden). */
    var outsideVersion = 0
        private set

    var size = 0
        private set

    private var x = FloatArray(0)
    private var y = FloatArray(0)
    private var z = FloatArray(0)
    private var ground = FloatArray(0)
    private var stale = BooleanArray(0)
    private var outside = BooleanArray(0)
    private var shown = ByteArray(0)
    private var sx = FloatArray(0)
    private var sy = FloatArray(0)
    private var yaw = FloatArray(0)

    /** A new slot at model-local [m] (metres, unzoomed), placed for the current view; returns its index. */
    fun add(m: Vector3): Int {
        if (size == x.size) grow(maxOf(16, size * 2))
        val i = size++
        shown[i] = UNKNOWN
        outside[i] = false
        sx[i] = Float.NaN
        sy[i] = Float.NaN
        yaw[i] = Float.NaN
        set(i, m)
        return i
    }

    /** Moves slot [i] to model-local [m]. */
    fun move(i: Int, m: Vector3) = set(i, m)

    /** Places every slot for [v] (each zoom step). */
    fun show(v: ZoomView) {
        view = v
        for (i in 0 until size) place(i)
    }

    fun isOutside(i: Int) = outside[i]

    /**
     * How many more slots [apply] may show or hide until it is reset (unlimited by default). A pin is
     * its own window, and each one shown or hidden is a window change: a dozen in one frame, as the map
     * sinks or rises, was one long main-thread stall. Past the budget a slot keeps its state (a shown
     * one is still scaled and placed) and changes in a later frame.
     */
    var toggleBudget = Int.MAX_VALUE

    /** A slot's change waited for a later frame since this was last cleared (place again then). */
    var deferred = false

    /**
     * Shows slot [i] if [want] (and hides it otherwise), with scale ([sx], [sy], [sx]) and, unless
     * [yawDeg] is NaN, facing the viewer of a map turned by [yawDeg]. Writes only what changed.
     */
    fun apply(i: Int, want: Boolean, sx: Float, sy: Float, yawDeg: Float = Float.NaN) {
        val state = if (want) ON else OFF
        // A new slot is set at once: until then its entity has whatever state it was made with.
        if (shown[i] != state && (toggleBudget > 0 || shown[i] == UNKNOWN)) {
            if (toggleBudget != Int.MAX_VALUE && shown[i] != UNKNOWN) toggleBudget--
            shown[i] = state
            sink.enable(i, want)
        } else if (shown[i] != state) {
            deferred = true
        }
        if (shown[i] != ON) return
        if (stale[i]) write(i)
        if (sx != this.sx[i] || sy != this.sy[i]) {
            this.sx[i] = sx
            this.sy[i] = sy
            sink.scale(i, sx, sy)
        }
        if (!yawDeg.isNaN() && yawDeg != yaw[i]) {
            yaw[i] = yawDeg
            sink.face(i, yawDeg)
        }
    }

    private fun set(i: Int, m: Vector3) {
        x[i] = m.x
        y[i] = m.y
        z[i] = m.z
        ground[i] = Float.NaN
        place(i)
    }

    private fun place(i: Int) {
        val zoomed = heights != null && view.k > 1f
        val inDisc = !zoomed || view.inside(x[i], z[i], radius)
        if (outside[i] == inDisc) {
            outside[i] = !inDisc
            outsideVersion++
        }
        // Shown slots move now; a hidden one (or one leaving the disc, hidden by the next apply) waits.
        if (shown[i] == ON && inDisc) write(i) else stale[i] = true
    }

    private fun write(i: Int) {
        stale[i] = false
        val h = heights
        if (h == null || view.k <= 1f) {
            sink.move(i, Vector3(x[i], y[i], z[i]))
            return
        }
        var g = ground[i]
        if (g.isNaN()) {
            g = h.at(x[i], z[i])
            ground[i] = g
        }
        sink.move(i, view.positionOver(x[i], z[i], g))
    }

    private fun grow(n: Int) {
        x = x.copyOf(n)
        y = y.copyOf(n)
        z = z.copyOf(n)
        ground = ground.copyOf(n)
        stale = stale.copyOf(n)
        outside = outside.copyOf(n)
        shown = shown.copyOf(n)
        sx = sx.copyOf(n)
        sy = sy.copyOf(n)
        yaw = yaw.copyOf(n)
    }

    private companion object {
        const val UNKNOWN: Byte = 0
        const val OFF: Byte = 1
        const val ON: Byte = 2
    }
}

/** [MarkerPlacement.Sink] onto the scene's entities, each with its transform looked up once. */
internal class EntitySlots(private val tiltDeg: Float) : MarkerPlacement.Sink {
    private val entities = ArrayList<Entity>()
    private val transforms = ArrayList<TransformComponent?>()

    fun add(entity: Entity) {
        entities += entity
        transforms += entity.components[TransformComponent::class.java]
    }

    override fun move(slot: Int, position: Vector3) {
        transforms[slot]?.setPosition(position)
    }

    override fun enable(slot: Int, on: Boolean) {
        entities[slot].enabled = on
    }

    override fun scale(slot: Int, x: Float, y: Float) {
        transforms[slot]?.setScaleVector(Vector3(x, y, x))
    }

    override fun face(slot: Int, yawDeg: Float) {
        transforms[slot]?.setEulerAngles(EulerAngles(-tiltDeg, -yawDeg, 0f))
    }
}

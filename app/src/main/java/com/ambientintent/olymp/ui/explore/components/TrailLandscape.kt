package com.ambientintent.olymp.ui.explore.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.MilestoneKind
import com.ambientintent.olymp.domain.model.ModelPoint
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.model.mostlyDownhill
import com.ambientintent.olymp.domain.model.StoryPinKind
import com.ambientintent.olymp.domain.model.WeatherKind
import com.ambientintent.olymp.domain.usecase.StoryPlaybackUseCase
import com.pico.spatial.ui.design.Button
import androidx.compose.foundation.layout.Row
import com.ambientintent.olymp.ui.theme.OlympColors
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.ambientintent.olymp.ui.explore.Arrival
import com.ambientintent.olymp.ui.explore.HANDOVER_HOLD_MS
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.SpatialPopup
import com.pico.spatial.ui.design.windows.popup.VerticalPlacement
import com.pico.spatial.ui.design.windows.rememberSpatialPopupPositionProvider
import com.pico.spatial.ui.foundation.content.SpatialView
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.atan2
import kotlin.math.min
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.foundation.haptic.controllerHapticFeedback
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialScaleGesture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.CollisionComponent
import androidx.compose.ui.platform.LocalContext
import kotlin.math.exp
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.PI
import androidx.compose.animation.core.AnimationVector1D
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import androidx.compose.runtime.rememberUpdatedState
import com.pico.spatial.ui.platform.LocalVolumeViewPointManager

// From design-spec.json `trail-landscape.props`, at the 960 dp default volume width.
private const val BADGE_DP = 32f
private const val HIT_TARGET_DP = 56f
private const val CAMERA_CHIP_DP = 22f
private const val STEM_DP = 40f
// Story pins near each other: extra stem per tier, and how near counts (model fractions).
private const val STORY_TIER_DP = 44f
private const val STORY_PIN_NEAR = 0.08f
// Waypoints near each other (a loop's start and finish, two pins by a summit): a badge is round and
// wider than a story label is tall, so they count as near a little further apart.
private const val WAYPOINT_PIN_NEAR = 0.1f
// Hiker ball (world metres): diameter, gap between terrain and ball, bob and pulse.
private const val HIKER_DIAMETER_M = 0.018f
private const val HIKER_HOVER_M = 0.01f
private const val HIKER_BOB_M = 0.0015f
private const val HIKER_BOB_MS = 2400L
private const val HIKER_PULSE_MS = 1600L
private const val HIKER_HALO_GROWTH = 1.6f
private const val HIKER_HALO_OPACITY = 0.55f
// Degrees about X. 0 keeps the map level, resting flat in the volume like a table model.
private const val LANDSCAPE_TILT_DEG = 0f
// The block spans the volume's base plate; a hair under full size avoids clipping at its edges.
private const val PLATE_FILL = 0.98f
// Lift above the plate so the block's base does not z-fight with it (metres, before scaling).
private const val PLATE_CLEARANCE_M = 0.002f

// The terrain rises out of the base plate (height 0 -> full) on enter and sinks back on exit.
private const val RISE_MS = 1600
internal const val SINK_MS = 700
// Height the terrain waits at, flat on the plate, before it rises.
private const val FLAT = 0.01f
// Shares of the rise over which the map fades in, and of the sink over which it fades out.
private const val ENTER_FADE_SHARE = 0.05f
private const val EXIT_FADE_SHARE = 0.4f
// Markers grow in over the last part of the rise, once the terrain under them has risen.
private const val MARKERS_FROM = 0.7f
private const val MIN_MARKER_SCALE = 0.001f
private const val TICK_MS = 16L
// Critically damped turn spring (per second squared), like Compose's StiffnessLow without bounce.
private const val TURN_STIFFNESS = 200f
// Fixed so the header row (kind label + close) can't stretch the popover across the volume.
// Popovers keep to the cards' widths: 320 (a pin), 380 (a pin with trail facts, a history card), 600 (a picture).
private val POPOVER_WIDTH = 320.dp
private val POPOVER_FACTS_WIDTH = 380.dp
private const val STYLE_FADE_MS = 400

private const val MAP_DRAG_DEG_PER_DP = 0.35f
// Zoom inside the diorama: up to MAX_ZOOM on a critically damped spring (it starts gently), the disc rebuilt off the main thread as
// often as a build finishes (coarser while it moves); the map's hit box is this tall to cover the
// zoomed relief.
internal const val MAX_ZOOM = 4f
private const val ZOOM_STIFFNESS = 30f
// While the hands pinch, the zoom follows them closely (time constant about 1 / sqrt(stiffness) s).
private const val PINCH_ZOOM_STIFFNESS = 900f
private const val PINCH_ACTIVE_NS = 150_000_000L
// While a hand turns the map it follows almost 1:1; a flick glides on, slowing over GLIDE_DECAY_S.
private const val HAND_TURN_STIFFNESS = 1600f
private const val GLIDE_DECAY_S = 0.35f
private const val GLIDE_MIN_DEG_S = 30f
private const val GLIDE_MAX_DEG_S = 540f
private const val GLIDE_STOP_DEG_S = 3f
// How often the hand's turn and zoom are handed to the view model while the hand moves.
private const val FLUSH_MS = 120L
private const val ZOOM_EASE = 0.12f
private const val ZOOMED_HIT_HEIGHT_M = 0.33f
// The map's hit volume follows the terrain shown (see hitColumns): this many columns across the disc,
// cut down to the ground within PIN_CLEAR_M of a shown pin (a badge is 56 dp across), and rebuilt once
// the view has held still this long after a zoom.
private const val HIT_CELLS = 14
private const val PIN_CLEAR_M = 0.03f
private const val HIT_MIN_TOP_M = 0.008f
private const val HIT_SETTLE_NS = 150_000_000L
// The map's accessibility actions: a zoom step, and a turn (clockwise seen from above for "right").
private const val ACTION_ZOOM_STEP = 1.5f
private const val ACTION_TURN_DEG = 45f
// Levels between the map's root and anything that can be hit in it (a pin's panel is a direct child).
private const val MAP_ENTITY_DEPTH = 6


private fun waypointId(index: Int) = "waypoint-$index"
private fun storyPinId(index: Int) = "story-pin-$index"
private fun timelinePlaceId(index: Int) = "timeline-place-$index"

// Story mode: a dot every few route samples traces where the party has been; dots in world metres.
private const val STORY_DOT_EVERY = 2
private const val STORY_DOT_DIAMETER_M = 0.0045f
private const val STORY_DOT_LIFT_M = 0.002f
private const val DOTS_PER_FRAME = 24
// The shaded disc fades over the model (or off it) this long when the sun's shading comes or goes at 1x.
private const val DISC_FADE_S = 0.8f
private const val DISC_FADE_LIFT_M = 0.0008f
// A chapter's lines draw themselves: one more dot this often, from the chapter's start.
private const val LINE_DOT_MS = 22L
// Gap between pins coming in once the map has risen far enough to show them (see pinsRevealed).
private const val PIN_REVEAL_MS = 45L
private const val PIN_HIDE_MS = 16L
private const val PIN_TOGGLES_PER_FRAME = 3
private const val PIN_FADE_MS = 220

/** Everything [applyTransform] places the map's root, markers and dots from. */
private data class MapPose(
    val appear: Float,
    val fit: Float,
    val yawDeg: Float,
    val entering: Boolean,
    val storyAt: Pair<Int, Float>?,
    val outsideVersion: Int,
    val markers: Int,
    val dots: Int,
    /** While a chapter's lines draw themselves: how many of their dots are due (-1 once drawn). */
    val drawn: Int,
)

/**
 * A dot of the story's path: shown once the party has passed [at], or from [fromChapter] on; a line's
 * dots come in along it, [order] after its first, as the chapter that brings it is reached.
 */
private class StoryDot(val slot: Int, val at: Float?, val fromChapter: Int, val order: Int = 0)

/** Entities created in `SpatialView.initial`; kept so animations and progress can update them. */
private class LandscapeScene {
    var root: Entity? = null
    var model: Entity? = null
    var modelAsset: String? = null
    var hiker: Entity? = null
    var hikerAt: ModelPoint? = null
    var hikerCore: Entity? = null
    var hikerHalo: Entity? = null
    /** Map rotation as shown (degrees), springing towards the compass rotation. */
    var turned = 0f
    var turnVelocity = 0f
    var hitBox: Entity? = null
    /** What was last written to the hit box's and the model's enabled (so a still frame writes neither). */
    var hitBoxOn: Boolean? = null
    var modelOn: Boolean? = null
    var modelOnFor: Entity? = null
    /** The disc's opacity over the model at 1x (see updateZoom), the sun it was last shaded by, and what was last written. */
    var discFade = 0f
    var lastSun: Vector3? = null
    /** The view and shown pins the hit volume was last shaped for, and the view waiting to settle. */
    var hitView: ZoomView? = null
    var hitOutside = -1
    var hitPending: ZoomView? = null
    var hitPendingNs = 0L
    val markers = mutableListOf<Entity>()
    val storyDots = mutableListOf<StoryDot>()
    /** The last dot order of each chapter's lines, and the chapter last shown and when (for drawing them). */
    val lineDotsMax = HashMap<Int, Int>()
    var drawnChapter: Int? = null
    var chapterShownAt = 0L
    /** Story mode: chapter told and the party's place on the story route; null in the trail view. */
    var storyAt: Pair<Int, Float>? = null
    var fit = 1f
    var appear = 0f
    /** Entering: fully opaque from the first (flat) frame; exiting fades out at the end of the sink. */
    var entering = false
    /** Markers are shown (the terrain under them has risen); see [applyTransform]. */
    var markersOn = false
    /** Markers are at full size: the rise has finished. */
    var markersRisen = false
    /** Root yaw in degrees (right-handed about +y): north-up angle minus the user's rotation. */
    var yawDeg = 0f
    /** Half the view's height in metres: the base plate sits at y = -floorY. */
    var floorY = 0f
    var size: Vector3 = Vector3.ZERO
        set(value) {
            field = value
            marks.radius = value.x / 2f
        }

    // Zoom: the diorama keeps its size and shows less of the landscape, enlarged and cut at its edge
    // (see TerrainZoom.kt). Model points of the markers and dots, placed through the current view.
    var heights: TerrainHeights? = null
        set(value) {
            field = value
            marks.heights = value
        }
    var zoomed: ZoomedLandscape? = null
    var view = ZoomView.Unzoomed
    /** Zoom (and its spring's velocity) and centre (model metres) as shown, moving towards the requested zoom and the hiker. */
    var zoomShown = 1f
    var zoomVelocity = 0f
    /** The view's rendered frames, which step the map's motion. */
    val frames = ViewFrames()
    /**
     * Hand input not yet handed to the view model: turning (degrees) and zoom (a factor). The map
     * follows these at once; the view model hears of them a few times a second, so a drag or a pinch
     * doesn't recompose the screen on every event.
     */
    var pendingTurn = 0f
    var pendingZoom = 1f
    /** Decides which hand gestures are the map's, and what they turn and zoom (see [GestureTracker]). */
    val gestures = GestureTracker()
    /** Turning speed (degrees a second) a released flick glides on with. */
    var glide = 0f
    var lastPinchNs = 0L
    /** The side of the volume the viewer stands at ([ViewPoint.value]: 0 front, 1 right, 2 back, 3 left). */
    var viewSide = 0
    var lastFlushMs = 0L
    var perf = PerfMeter("map")
    var centreX = 0f
    var centreZ = 0f
    /** The view the landscape model was last moved to (it stands in for the disc until one is built). */
    var modelView: ZoomView? = null
    var modelShown: Entity? = null
    /** The markers and dots, placed through the view and written only where something changed (see [MarkerPlacement]). */
    val slots = EntitySlots(LANDSCAPE_TILT_DEG)
    val marks = MarkerPlacement(slots)
    val slotOf = HashMap<Entity, Int>()
    /** What [applyTransform] last placed, so a frame that changes nothing writes nothing. */
    val poseGate = ChangeGate<MapPose>()
    /** Some story dots show once the party has passed them (not only from a chapter on). */
    var dotsByFraction = false

    val isZoomed get() = view.k > 1f

    /**
     * Whether [entity] is part of the map: its hit box, or anything hung in its frame (pins, labels,
     * event cards). A drag or pinch that starts on a pin then turns or zooms the map, instead of
     * being dropped because the hand was aimed a little off the terrain.
     */
    fun isMapEntity(entity: Entity): Boolean {
        if (entity == hitBox) return true
        val root = root ?: return false
        var e: Entity? = entity
        repeat(MAP_ENTITY_DEPTH) {
            if (e == null) return false
            if (e == root) return true
            e = e?.getParent()
        }
        return false
    }

    /** The pins shown on the terrain (not the hiker, nor a pin outside the zoomed disc), where they meet it. */
    fun pinSpots(): List<PinSpot> = markers.mapNotNull { e ->
        if (e === hiker || slotOf[e]?.let(marks::isOutside) == true) return@mapNotNull null
        e.components[TransformComponent::class.java]?.position?.let { PinSpot(it.x, it.z, it.y) }
    }

    /** The hit volume's rebuild under way, off the main thread (see [shapeHits]). */
    private var hitJob: Job? = null

    /**
     * Shapes the hit box to the terrain shown and its pins ([hitColumns]) once the view has held still
     * for [HIT_SETTLE_NS] after a change (at once the first time). A pinch moves on with the old shape:
     * the gesture is already the map's. The ~150 columns are worked out and their shapes made off the
     * main thread (on it, that took 30-50 ms a rebuild in the emulator: a dropped frame each time a map
     * was staged under the carousel and each time a zoom settled); only the swap happens here.
     */
    fun shapeHits(nowNs: Long, scope: CoroutineScope) {
        val box = hitBox ?: return
        val h = heights ?: return
        val v = view
        if (v == hitView && marks.outsideVersion == hitOutside) return
        if (hitJob != null) return
        if (v != hitPending) {
            hitPending = v
            hitPendingNs = nowNs
            if (hitView != null) return
        }
        if (hitView != null && nowNs - hitPendingNs < HIT_SETTLE_NS) return
        // Read on the main thread (the pins are entities); the rest works on this snapshot.
        val pins = pinSpots()
        val outside = marks.outsideVersion
        val radius = size.x / 2f
        hitJob = scope.launch {
            try {
                val (columns, offMain) = withContext(Dispatchers.Default) {
                    val columns = hitColumns(radius, HIT_CELLS, { x, z -> groundOf(h, v, x, z) }, pins, PIN_CLEAR_M, HIT_MIN_TOP_M)
                    columns to runCatching { columns.map(::columnShape) }.getOrNull()
                }
                // Should a shape need the main thread after all, only their creation happens here.
                val shapes = offMain ?: runCatching { columns.map(::columnShape) }.getOrNull() ?: return@launch
                if (shapes.isEmpty()) return@launch
                box.components.set(CollisionComponent(shapes, PhysicsMaterialResource()))
                box.components[TransformComponent::class.java]?.setPosition(Vector3.ZERO)
                hitView = v
                hitOutside = outside
                PerfMarks.mark("hit volume ${shapes.size} columns${if (offMain == null) " (made on main)" else ""}")
            } finally {
                hitJob = null
            }
        }
    }

    /** What a gesture's event was aimed at, for [gestures]: the map ([isMapEntity]), something else, or nothing reported. */
    fun hitOf(entity: Entity?): Hit = when {
        entity == null -> Hit.None
        isMapEntity(entity) -> Hit.Own
        else -> Hit.Foreign
    }

    /** The light at the trailhead now, tinting the terrain and the weather. */
    var daylight: DaylightTint? = null

    /** The miniature sun and moon, where they are in the trailhead's sky at the time shown. */
    var sky: SkyLayer? = null

    /** Height of the volume's ceiling above the plate, in the map's frame (the weather and sky reach it). */
    var ceiling = 1f

    /** Weather over the terrain, and the highest point of the terrain as shown (for [peakView]). */
    var weather: WeatherLayer? = null
    var peak = 0f
    var peakView: ZoomView? = null

    /** Height of the terrain as shown at (x, z), model metres in the map's frame. */
    fun groundAt(x: Float, z: Float): Float {
        val h = heights ?: return 0f
        val v = view
        return if (v.k <= 1f) h.at(x, z) else v.heightAt(h, v.cx + x / v.k, v.cz + z / v.k)
    }

    /** [groundAt] for the weather and sky, made once (a bound reference each frame was two more objects). */
    val ground = Ground { x, z -> groundAt(x, z) }

    /** The highest point of the terrain as shown, sampled again whenever the view changes. */
    fun shownPeak(): Float {
        if (peakView == view) return peak
        peakView = view
        val r = size.x / 2f
        var hi = 0f
        for (ring in 0..8) for (seg in 0 until 24) {
            val a = seg * 2 * PI.toFloat() / 24
            hi = maxOf(hi, groundAt(r * ring / 8 * kotlin.math.cos(a), r * ring / 8 * sin(a)))
        }
        peak = if (heights == null) size.y else hi
        return peak
    }

    /** The way to the sun while it lights the terrain (up, and not behind rain or snow cloud); null otherwise. */
    var sunDir: Vector3? = null
    /** The disc is shown in the model's place: zoomed, or shaded by the sun. */
    var discShown = false

    /** Shows the terrain at [v] from now on: the markers move to it (the terrain follows in updateZoom). */
    fun showView(v: ZoomView) {
        view = v
        marks.show(v)
    }

    /**
     * Pins (panel id and model point) not attached yet because their panel does not exist yet: a
     * timeline's places are composed only once the story is first opened (see storyOpened), and are
     * attached as soon as their panels appear ([attachPins], each frame until none is left).
     */
    val pendingPins = ArrayList<Pair<String, ModelPoint>>()
    var pinPanel: ((String) -> Entity?)? = null
    /** Pins attached to the map; a late pin draws nothing before, or it would show at the view's default spot. */
    val attachedPins = mutableStateSetOf<String>()

    /** Attaches the [pendingPins] whose panels exist now. */
    fun attachPins() {
        val find = pinPanel ?: return
        val root = root ?: return
        val pending = pendingPins.iterator()
        while (pending.hasNext()) {
            val (id, p) = pending.next()
            val e = find(id) ?: continue
            root.addChild(pin(e, p))
            markers += e
            attachedPins += id
            pending.remove()
            // The hit volume takes in the new pin's spot at its next rebuild.
            hitView = null
        }
    }

    /** Places [entity] at model point [p] for the current zoom and remembers it, for later zooms. */
    fun pin(entity: Entity, p: ModelPoint): Entity {
        val m = modelPosition(p, size)
        val slot = slotOf[entity]
        if (slot != null) marks.move(slot, m)
        else {
            slots.add(entity)
            slotOf[entity] = marks.add(m)
        }
        return entity
    }
}

/**
 * `trail-landscape`: the hike's terrain block (an ECS entity in a [SpatialView]) with
 * waypoint and hiker markers attached as child panels at model-local positions, the
 * pattern Canyon Crosser uses for its trailhead labels.
 *
 * The block rises out of the plate while [visible] (staged hidden and flat before), sinks while it is
 * false (the exit transition), and crossfades between map styles.
 */
@Composable
internal fun TrailLandscape(
    mountain: Mountain,
    hike: Hike,
    landscapeAsset: String,
    preloader: LandscapePreloader,
    /** Raised (rising out of the plate) or staged/sunk; read on the map's timer. */
    visible: () -> Boolean,
    /** Map rotation (clockwise seen from above, degrees; 0 keeps north away from the viewer) and
     *  hiker position, read on every tick of the map's own timer. */
    rotationDeg: () -> Float,
    position: () -> ModelPoint?,
    /** Story mode (chapter, 0..1 along the story route), or null for the trail view; read per tick. */
    storyAt: () -> Pair<Int, Float>?,
    selectedWaypoint: Int?,
    onSelectWaypoint: (Int) -> Unit,
    onDismissWaypoint: () -> Unit,
    onLoadFailed: () -> Unit,
    onRotateMap: (Float) -> Unit,
    /** The landscape model is loaded and placed (it rises once shown). */
    onReady: () -> Unit = {},
    /** Opens a milestone's place scene (immersive, see PlaceStage). */
    onShowPlace: (Int) -> Unit,
    /** The summit moment: the finish's popover celebrates and counts down to its scene. */
    arrival: Arrival? = null,
    walkingMinutes: Int = 0,
    /** Timelines: move to an event, show its picture large in its card, or leave for the trail. */
    onStoryGoTo: (Int) -> Unit = {},
    pictureOpen: Boolean = false,
    onPicture: (Boolean) -> Unit = {},
    onExitStory: () -> Unit = {},
    /** Requested zoom (1 = the whole landscape), read on every tick; the view eases towards it. */
    zoom: () -> Float = { 1f },
    /** Two-handed pinch on the map scales the zoom by this factor. */
    onZoomBy: (Float) -> Unit = {},
    /** Difficulty grades outside Switzerland are estimated (no official SAC grade). */
    estimatedGrade: Boolean = false,
    /** Weather over the terrain, read on every tick. */
    weather: () -> WeatherKind = { WeatherKind.Clear },
    /** Where the wind comes from now (degrees clockwise from north), or null for the prevailing west wind. */
    windFromDeg: () -> Double? = { null },
    /** The time the light is drawn for (the time slider's, or now). */
    time: () -> java.time.Instant = { SunClock.now() },
    /** The miniature sun and moon are shown (the trail and weather views; not over a timeline). */
    showSky: () -> Boolean = { false },
    /** The sun's and moon's day paths over the sky (the Weather tab). */
    showSkyPaths: () -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.landscape_accessibility, mountain.name.text(), hike.name.text())
    // Zooming takes two hands (and turning one): the same as actions, for one hand, one controller or
    // an accessibility service.
    val zoomInLabel = stringResource(R.string.map_action_zoom_in)
    val zoomOutLabel = stringResource(R.string.map_action_zoom_out)
    val turnLeftLabel = stringResource(R.string.map_action_turn_left)
    val turnRightLabel = stringResource(R.string.map_action_turn_right)
    val zoomBy by rememberUpdatedState(onZoomBy)
    val rotateBy by rememberUpdatedState(onRotateMap)
    val mapActions = remember(zoomInLabel, zoomOutLabel, turnLeftLabel, turnRightLabel) {
        listOf(
            CustomAccessibilityAction(zoomInLabel) { zoomBy(ACTION_ZOOM_STEP); true },
            CustomAccessibilityAction(zoomOutLabel) { zoomBy(1f / ACTION_ZOOM_STEP); true },
            CustomAccessibilityAction(turnLeftLabel) { rotateBy(-ACTION_TURN_DEG); true },
            CustomAccessibilityAction(turnRightLabel) { rotateBy(ACTION_TURN_DEG); true },
        )
    }
    val context = LocalContext.current
    val scene = remember(hike.id) { LandscapeScene().also { it.perf = PerfMeter("map-${hike.id}") } }
    androidx.compose.runtime.SideEffect { PerfMarks.recomposed("map") }
    // The side the viewer looks from, so a sideways hand turns the map whichever side they stand at.
    val viewpoint by LocalVolumeViewPointManager.current.viewpoint
    scene.viewSide = viewpoint.value
    val size = Vector3(hike.landscapeSizeM[0], hike.landscapeSizeM[1], hike.landscapeSizeM[2])
    val appear = remember(hike.id) { Animatable(0f) }
    var ready by remember(hike.id) { mutableStateOf(false) }
    // Pin panels draw nothing until shown: before the landscape has loaded they are not yet attached
    // to the map and would float, full size, at the view's default spot.
    var markersShown by remember(hike.id) { mutableStateOf(false) }
    // Once shown, the pins come in one after another (each is its own panel to compose): all at once
    // was one 90-100 ms main-thread stall as the map rose (emulator), and a cascade reads as gradual.
    var pinsRevealed by remember(hike.id) { mutableIntStateOf(0) }
    // The map is raised, so it takes hand gestures (a staged one must not catch the carousel's).
    var handsOn by remember(hike.id) { mutableStateOf(false) }
    // Event cards wait for the rise to finish: pins grow in over its last part, and a card shown
    // then would ride up with its pin.
    var markersRisen by remember(hike.id) { mutableStateOf(false) }
    var readyAt by remember(hike.id) { mutableLongStateOf(0L) }
    // Chapter told in story mode (null: trail view), for the pins and waypoints shown.
    var storyChapter by remember(hike.id) { mutableStateOf<Int?>(null) }
    // The story has been opened on this map: its timeline's place pins exist from then on.
    var storyOpened by remember(hike.id) { mutableStateOf(false) }
    LaunchedEffect(storyChapter) { if (storyChapter != null) storyOpened = true }
    // A timeline's places, each a pin with its events' years (in place of a story's named pins).
    val timeline = hike.story?.takeIf { it.timeline }
    val places = remember(hike.id) { timeline?.let { StoryPlaybackUseCase().places(it) }.orEmpty() }
    LaunchedEffect(markersShown) {
        if (!markersShown) {
            // Hidden (scaled to nothing, their entities off): their content goes a panel a frame too,
            // not all in the frame the map starts to sink.
            while (pinsRevealed > 0) {
                pinsRevealed--
                delay(PIN_HIDE_MS)
            }
            return@LaunchedEffect
        }
        val total = hike.milestones.size + places.size + (hike.story?.pins?.size ?: 0)
        while (pinsRevealed < total) {
            pinsRevealed++
            delay(PIN_REVEAL_MS)
        }
    }

    // A controller pulse when a grab or pinch takes hold of the map (see GrabEdge).
    val grab = rememberGrabFeedback()
    // A pin's panel keeps the hand's input from the map while it points at the pin, so a turn or
    // pinch begun there is heard on the pin and turns or zooms the map all the same.
    val pinHands = Modifier.mapHands(context, hike.id, handsOn, scene, grab, MapSource.Pin)
    Box(
        modifier
            .fillMaxSize()
            .semantics {
                contentDescription = description
                customActions = mapActions
            }
            .controllerHapticFeedback(interactionSource = grab.source)
            // Drag sideways on the map to turn it (the compass follows the same rotation), pinch to
            // zoom, tap it to close an open popover. 3D content only receives input through spatial
            // gestures aimed at an interactable entity with a collision shape: the map's hit box, or a
            // pin's panel (a drag or pinch may start on either; a tap on a pin is the pin's own). A pin's
            // panel takes the hand's input while it points at the pin, so each pin listens too (mapHands).
            // Drag and pinch are detected with no target filter: given one, the SDK checks it on every
            // event until the system declares a drag, and one event reported on another entity loses
            // the whole gesture. scene.gestures decides instead, from the first target reported.
            // Only a raised map listens; a staged one must not take the carousel's gestures.
            .mapHands(context, hike.id, handsOn, scene, grab, MapSource.Map)
            .pointerInput(hike.id, handsOn) {
                if (!handsOn) return@pointerInput
                detectSpatialTapGesture(context, targetedToEntity = TargetEntity.any { it == scene.hitBox }) {
                    if (scene.gestures.tapAllowed()) onDismissWaypoint()
                }
            }
    ) {
        // The view fills the whole volume, so its bottom face is the volume's base plate.
        SpatialView(
            modifier = Modifier.fillMaxSize(),
            initial = { content, attachments ->
                PerfMarks.mark("landscape ${hike.id} building")
                val model = runCatching { preloader.take(landscapeAsset) }.getOrElse {
                    onLoadFailed()
                    return@SpatialView
                }
                PerfMarks.mark("landscape ${hike.id} model")
                // The view's local spatial origin is its centre, so its top-left-back corner gives the half-extents.
                val corner = content.convertPosition(Vector3.ZERO, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)
                val fit = PLATE_FILL * min(2f * abs(corner.x) / size.x, 2f * abs(corner.z) / size.z)

                // root: scaled and positioned; model and markers share its frame (model base centred at the origin).
                val root = Entity()
                root.components.set(OpacityControllerComponent(0f))
                content.addEntity(root)
                root.addChild(model)
                // Hit box over the terrain, so drags and taps on the map reach the gestures above.
                val hitBox = Entity().apply {
                    components.set(InteractableComponent())
                    // Until the heights are loaded: tall enough for the zoomed terrain too (its relief is
                    // capped, see TerrainZoom.kt). Then shaped to the terrain and its pins (shapeHits).
                    val box = Vector3(size.x, maxOf(size.y, ZOOMED_HIT_HEIGHT_M), size.z)
                    components.set(CollisionComponent(listOf(ShapeResource.createBox(box)), PhysicsMaterialResource()))
                    components[TransformComponent::class.java]?.setPosition(Vector3(0f, box.y / 2f, 0f))
                }
                root.addChild(hitBox)
                scene.hitBox = hitBox
                scene.size = size
                scene.frames.attach(content)
                // Zoom: the landscape's heights, and a rebuilt disc shown in the model's place when zoomed.
                scene.heights = withContext(Dispatchers.IO) { TerrainHeights.load(context.assets, "models/${hike.id}-heights.bin") }
                scene.heights?.let { heights ->
                    val zoomed = ZoomedLandscape(heights, size.x / 2f)
                    zoomed.useMaterialsOf(model)
                    zoomed.entity.enabled = false
                    root.addChild(zoomed.entity)
                    scene.zoomed = zoomed
                }
                PerfMarks.mark("landscape ${hike.id} heights")
                // Daylight: the light at the trailhead now, on the terrain and (below) the weather.
                val daylight = DaylightTint(hike).also { it.update(AnimClock.now(), time(), force = true) }
                daylight.track(model)
                scene.daylight = daylight
                // The weather and the sky show once the terrain has risen, so they are added after it is
                // ready (see below), up to the volume's ceiling in the map's frame.
                scene.ceiling = 2f * abs(corner.y) / fit
                hike.milestones.forEachIndexed { index, milestone ->
                    attachments.entity(waypointId(index))?.let {
                        root.addChild(scene.pin(it, milestone.model))
                        scene.markers += it
                    }
                }
                // A timeline's places only once their panels exist (the story opened, see storyOpened).
                places.forEachIndexed { index, place -> scene.pendingPins += timelinePlaceId(index) to place.model }
                scene.pinPanel = { id -> attachments.entity(id) }
                if (timeline == null) hike.story?.pins?.forEachIndexed { index, pin ->
                    attachments.entity(storyPinId(index))?.let {
                        root.addChild(scene.pin(it, pin.model))
                        scene.markers += it
                    }
                }
                PerfMarks.mark("landscape ${hike.id} pins")
                // The hiker: a glossy blue ball hovering over the trail, pulsing, with a soft shadow below.
                val hiker = Entity()
                root.addChild(scene.pin(hiker, position() ?: hike.route.first()))
                buildHiker(hiker, scene)
                scene.markers += hiker
                scene.hiker = hiker
                scene.root = root
                scene.attachPins()
                scene.model = model
                scene.modelAsset = landscapeAsset
                scene.fit = fit
                scene.floorY = abs(corner.y)
                scene.size = size
                scene.yawDeg = northUpYawDeg(hike) - rotationDeg()
                scene.turned = rotationDeg()
                applyTransform(scene)
                readyAt = AnimClock.now()
                ready = true
                onReady()
                PerfMarks.mark("landscape ${hike.id} ready")
            },
            attachments = {
                var waypointNumber = 0
                val waypointTiers = storyPinTiers(hike.milestones.map { it.model }, WAYPOINT_PIN_NEAR)
                hike.milestones.forEachIndexed { index, milestone ->
                    val badge = when (milestone.kind) {
                        MilestoneKind.Start -> "A"
                        MilestoneKind.Finish -> "B"
                        MilestoneKind.Waypoint -> (++waypointNumber).toString()
                    }
                    val number = waypointNumber
                    AttachmentPanel(id = waypointId(index)) { Box(pinHands) {
                        val kindLabel = when (milestone.kind) {
                            MilestoneKind.Start -> stringResource(R.string.waypoint_start)
                            MilestoneKind.Finish -> stringResource(R.string.waypoint_finish)
                            MilestoneKind.Waypoint -> stringResource(R.string.waypoint_n, number)
                        }
                        val waypointLabel = stringResource(R.string.waypoint_pin, kindLabel, milestone.name.text())
                        val pinLabel = if (milestone.splat != null) stringResource(R.string.pin_has_scene, waypointLabel) else waypointLabel
                        val shown = index < pinsRevealed && storyChapter == null
                        PinFade(shown) { WaypointMarker(badge = badge, tier = waypointTiers.getOrElse(index) { 0 }, label = pinLabel, hasScene = milestone.splat != null, onClick = { if (shown && scene.gestures.tapAllowed()) onSelectWaypoint(index) }) {
                            if (shown && selectedWaypoint == index) {
                                val arrived = arrival?.takeIf { it.finish == index }
                                WaypointPopover(
                                    kindLabel = if (arrived != null) stringResource(R.string.arrival_label) else kindLabel,
                                    name = milestone.name.text(),
                                    elevationM = milestone.elevationM,
                                    distanceKm = milestone.distanceKm,
                                    onDismiss = onDismissWaypoint,
                                    onViewPlace = if (milestone.splat != null) ({ onShowPlace(index) }) else null,
                                    arrivalSummary = arrived?.let {
                                        if (hike.mostlyDownhill) stringResource(R.string.arrival_summary_downhill, km(hike.distanceKm), meters(hike.descentM), duration(walkingMinutes))
                                        else stringResource(R.string.arrival_summary, km(hike.distanceKm), meters(hike.ascentM), duration(walkingMinutes))
                                    },
                                    arrivalStamp = arrived?.takeIf { it.total > 0 }?.let {
                                        stringResource(if (it.newStamp) R.string.arrival_new_stamp else R.string.arrival_old_stamp, it.stamped, it.total)
                                    },
                                    // Trail facts: what to know before setting out at the start, what waits at the finish.
                                    facts = when (milestone.kind) {
                                        MilestoneKind.Start -> ({ StartFacts(hike, estimatedGrade = estimatedGrade) })
                                        MilestoneKind.Finish -> if (arrived == null) ({ FinishFacts(hike) }) else null
                                        MilestoneKind.Waypoint -> null
                                    },
                                )
                            }
                        } }
                    } }
                }
                val placeTiers = storyPinTiers(places.map { it.model })
                // Each pin is its own system window (slow to add, and resized as the map rises and sinks):
                // a timeline's places, 4-10 a hike and shown only in the story, are made once it opens.
                if (timeline != null && storyOpened) places.forEachIndexed { index, place ->
                    AttachmentPanel(id = timelinePlaceId(index)) { Box(pinHands) {
                        val chapter = storyChapter
                        if (index < pinsRevealed && chapter != null && timelinePlaceId(index) in scene.attachedPins) {
                            TimelinePlaceMarker(
                                story = timeline,
                                place = place,
                                chapter = chapter,
                                tier = placeTiers.getOrElse(index) { 0 },
                                pictureOpen = pictureOpen,
                                cardShown = markersRisen,
                                onGoTo = onStoryGoTo,
                                onPicture = onPicture,
                                onShowPlace = onShowPlace,
                                onWalk = onExitStory,
                                // A turn or pinch that ends over the pill is not a click on it.
                                tapAllowed = { scene.gestures.tapAllowed() },
                            )
                        }
                    } }
                }
                val pinTiers = hike.story?.pins?.let { storyPinTiers(it.map { p -> p.model }) }.orEmpty()
                if (timeline == null) hike.story?.pins?.forEachIndexed { index, pin ->
                    AttachmentPanel(id = storyPinId(index)) { Box(pinHands) {
                        val chapter = storyChapter
                        PinFade(index < pinsRevealed && chapter != null && chapter >= pin.fromChapter) {
                            StoryPinMarker(name = pin.name.text(), loss = pin.kind == StoryPinKind.Loss, tier = pinTiers.getOrElse(index) { 0 })
                        }
                    } }
                }
            },
        )
    }

    // Weather over the terrain and the sun and moon over it, added once the map is up: they show only
    // once it has risen, and their models (shared by every hike, see SharedModels) need not hold up
    // the rise. The wind blows from the west, as it mostly does over all three countries' mountains.
    LaunchedEffect(ready) {
        val root = scene.root
        val daylight = scene.daylight
        if (!ready || root == null || daylight == null) return@LaunchedEffect
        SharedModels.weather()?.let { templates ->
            templates.all.forEach { daylight.track(it, DaylightTint.WEATHER_LIFT) }
            val layer = WeatherLayer(templates, scene.size.x / 2f, scene.ceiling, -hike.northZ, hike.northX, onCreated = { daylight.track(it, DaylightTint.WEATHER_LIFT) }, onDestroying = daylight::forget)
            root.addChild(layer.entity)
            scene.weather = layer
        }
        PerfMarks.mark("landscape ${hike.id} weather")
        SharedModels.sky()?.let { templates ->
            val sky = SkyLayer(templates, hike, scene.size.x / 2f, scene.ceiling)
            root.addChild(sky.entity)
            scene.sky = sky
        }
        PerfMarks.mark("landscape ${hike.id} sky")
    }

    // Story mode's path dots, made once the map is up (only hikes with a story have them).
    LaunchedEffect(ready) {
        val story = hike.story
        val root = scene.root
        if (!ready || story == null || root == null) return@LaunchedEffect
        suspend fun template(name: String) = SharedModels.template("models/$name.glb").await()
        SharedModels.warm("models/story-dot.glb", "models/story-dot-loss.glb", "models/story-dot-route.glb")
        val path = template("story-dot") ?: return@LaunchedEffect
        val loss = template("story-dot-loss") ?: path
        val climb = template("story-dot-route") ?: path
        fun dot(model: Entity, p: ModelPoint, at: Float?, fromChapter: Int, order: Int = 0) {
            val sphere = model.clone(Entity.CloneOptions()) ?: return
            val d = STORY_DOT_DIAMETER_M
            sphere.components[TransformComponent::class.java]?.apply {
                setScaleVector(Vector3(d, d, d))
                setPosition(Vector3(0f, STORY_DOT_LIFT_M + d / 2f, 0f))
            }
            val holder = Entity()
            holder.addChild(sphere)
            holder.enabled = false
            root.addChild(scene.pin(holder, p))
            scene.storyDots += StoryDot(scene.slotOf.getValue(holder), at, fromChapter, order)
            if (at == null) scene.lineDotsMax[fromChapter] = maxOf(scene.lineDotsMax[fromChapter] ?: 0, order)
        }
        // A timeline has up to 200 dots: made a few a frame (all at once stalled the main thread for
        // up to 650 ms in the emulator, as the map rose).
        var made = 0
        suspend fun paced() {
            if (++made % DOTS_PER_FRAME == 0) scene.frames.next()
        }
        // A timeline's party only moves the view from place to place: no path behind it, only its routes.
        val last = story.route.lastIndex.coerceAtLeast(1)
        if (!story.timeline) story.route.forEachIndexed { i, p ->
            if (i % STORY_DOT_EVERY == 0) {
                dot(path, p, i / last.toFloat(), 0)
                paced()
            }
        }
        story.lines.forEach { line ->
            val template = if (line.loss) loss else climb
            line.model.forEachIndexed { i, p ->
                if (i % STORY_DOT_EVERY == 0) {
                    dot(template, p, null, line.fromChapter, i / STORY_DOT_EVERY)
                    paced()
                }
            }
        }
        scene.dotsByFraction = scene.storyDots.any { it.at != null }
        applyTransform(scene)
        PerfMarks.mark("landscape ${hike.id} ${scene.storyDots.size} story dots")
    }

    // Rise while [visible], sink when it turns false. It is polled on a timer, not taken from
    // recomposition: the frame clock in a volume can take a second to deliver the change.
    val currentVisible by rememberUpdatedState(visible)
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        var shown: Boolean? = null
        var motion: Job? = null
        while (true) {
            val v = currentVisible()
            if (v != shown) {
                shown = v
                motion?.cancel()
                motion = launch { riseOrSink(v, scene, appear, readyAt) }
            }
            delay(TICK_MS)
        }
    }

    // Every rendered frame (see ViewFrames): turn the map towards the rotation (close behind a hand, a
    // soft spring otherwise), move the hiker, and place everything. Not the Compose frame clock, which
    // slows to about 1 Hz in a volume; the latest state is read directly, not via recomposition.
    val currentRotation by rememberUpdatedState(rotationDeg)
    val currentPosition by rememberUpdatedState(position)
    val currentStoryAt by rememberUpdatedState(storyAt)
    val currentZoom by rememberUpdatedState(zoom)
    val currentWeather by rememberUpdatedState(weather)
    val currentWindFrom by rememberUpdatedState(windFromDeg)
    val currentTime by rememberUpdatedState(time)
    val currentShowSky by rememberUpdatedState(showSky)
    val currentShowSkyPaths by rememberUpdatedState(showSkyPaths)
    val currentOnRotate by rememberUpdatedState(onRotateMap)
    val currentOnZoom by rememberUpdatedState(onZoomBy)
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        var last = AnimClock.now()
        while (true) {
            scene.frames.next()
            scene.perf.frame {
            val now = AnimClock.now()
            val dt = ((now - last) / 1000f).coerceAtMost(0.05f)
            last = now
            // A released flick glides on, slowing.
            // A hand on the map catches a glide, whether it grabs or pinches (no zooming a spinning map).
            if (scene.gestures.touching) scene.glide = 0f
            if (scene.glide != 0f) {
                val (carried, left) = glideStep(scene.glide, GLIDE_DECAY_S, dt)
                scene.pendingTurn += carried
                scene.glide = if (abs(left) < GLIDE_STOP_DEG_S) 0f else left
            }
            val handOn = scene.gestures.holding || scene.glide != 0f
            // The hand's turn and zoom, not yet handed to the view model, are already shown.
            val zoomNow = currentZoom()
            scene.pendingZoom = (zoomNow * scene.pendingZoom).coerceIn(1f, MAX_ZOOM) / zoomNow
            val target = currentRotation() + scene.pendingTurn
            // Close behind the hand while it turns the map (a light spring smooths the input), softer otherwise.
            val stiffness = if (handOn) HAND_TURN_STIFFNESS else TURN_STIFFNESS
            val (turned, turnVelocity) = criticallyDamped(scene.turned, scene.turnVelocity, target, stiffness, dt)
            scene.turned = turned
            scene.turnVelocity = turnVelocity
            if (now - scene.lastFlushMs >= FLUSH_MS || !handOn) {
                scene.lastFlushMs = now
                if (scene.pendingTurn != 0f) {
                    val turn = scene.pendingTurn
                    scene.pendingTurn = 0f
                    currentOnRotate(turn)
                }
                if (scene.pendingZoom != 1f) {
                    val factor = scene.pendingZoom
                    scene.pendingZoom = 1f
                    currentOnZoom(factor)
                }
            }
            scene.yawDeg = northUpYawDeg(hike) - scene.turned
            val p = currentPosition()
            if (p != null && p != scene.hikerAt) {
                scene.hikerAt = p
                scene.hiker?.let { scene.pin(it, p) }
            }
            val pinching = System.nanoTime() - scene.lastPinchNs < PINCH_ACTIVE_NS
            scene.perf.time("zoom") { updateZoom(this, scene, currentZoom() * scene.pendingZoom, p ?: scene.hikerAt, dt, pinching) }
            animateHiker(scene, now)
            scene.storyAt = currentStoryAt()
            scene.storyAt?.first.let { chapter ->
                if (chapter != scene.drawnChapter) {
                    scene.drawnChapter = chapter
                    scene.chapterShownAt = now
                }
            }
            if (scene.storyAt?.first != storyChapter) storyChapter = scene.storyAt?.first
            // Only a raised map takes drags and taps; a staged one must not catch the carousel's.
            val raised = scene.entering && scene.appear > FLAT
            if (raised != scene.hitBoxOn) { scene.hitBoxOn = raised; scene.hitBox?.enabled = raised }
            scene.perf.time("hits") { scene.shapeHits(System.nanoTime(), this) }
            if (raised != handsOn) handsOn = raised
            if (storyOpened && scene.pendingPins.isNotEmpty()) scene.attachPins()
            scene.perf.time("place") { applyTransform(scene) }
            if (scene.markersOn != markersShown) markersShown = scene.markersOn
            if (scene.markersRisen != markersRisen) markersRisen = scene.markersRisen
            // Weather once the terrain has risen; it fades out as the map sinks.
            scene.perf.time("daylight") { scene.daylight?.update(now, currentTime()) }
            scene.perf.time("sky") { scene.sky?.update(this, currentTime(), currentWeather(), currentShowSky() && scene.entering && scene.markersRisen, scene.ground, scene.shownPeak(), scene.view, currentShowSkyPaths()) }
            // The terrain is shaded by the sun the sky stands in (rebuilt by the zoom update when it moves).
            scene.sunDir = scene.sky?.sunForShade
            scene.weather?.let { layer ->
                val (wx, wz) = windToward(hike, currentWindFrom() ?: WEST_WIND_FROM_DEG)
                layer.setWind(wx, wz)
            }
            scene.weather?.update(this, now, dt, currentWeather(), scene.entering && scene.markersRisen, scene.ground, scene.shownPeak(), scene.view)
            }
        }
    }

    // The zoomed disc's meshes, created once in the background (see ZoomedLandscape.prepare).
    LaunchedEffect(ready) {
        if (ready) scene.zoomed?.prepare()
    }

    // Crossfade to another map style: load the new model, fade it in over the old one, then drop the old one.
    LaunchedEffect(ready, landscapeAsset) {
        val root = scene.root ?: return@LaunchedEffect
        val old = scene.model ?: return@LaunchedEffect
        if (scene.modelAsset == landscapeAsset) return@LaunchedEffect
        val next = runCatching { preloader.take(landscapeAsset) }.getOrNull() ?: return@LaunchedEffect
        scene.model = next
        scene.modelAsset = landscapeAsset
        // Zoomed, the new style shows on the rebuilt disc at once (the model stays hidden).
        scene.zoomed?.useMaterialsOf(next)
        next.enabled = !scene.discShown // placed for the view shown by the next update
        scene.daylight?.track(next)
        val fadeIn = OpacityControllerComponent(0f).also { next.components.set(it) }
        val fadeOut = OpacityControllerComponent(1f).also { old.components.set(it) }
        root.addChild(next)
        Animatable(0f).tweenOnTimer(1f, STYLE_FADE_MS) { value ->
            fadeIn.opacity = value
            fadeOut.opacity = 1f - value
        }
        // Faded in: no controller left on it (as the root's, it is there only while fading).
        next.components.remove(OpacityControllerComponent::class.java)
        root.removeChild(old)
        scene.daylight?.forget(old) // its materials close with it
        old.destroy(true)
    }

    DisposableEffect(scene) {
        onDispose {
            scene.frames.close()
            // Hidden now, destroyed over the next frames; the disc's meshes go once their entities have.
            val zoomed = scene.zoomed
            scene.root?.let { SceneJanitor.destroyGradually(it) { zoomed?.close() } } ?: zoomed?.close()
        }
    }
}

/**
 * Entering lies flat on the plate until the view has had time to be drawn, then rises; a new entity
 * can take a moment to appear, and the rise should not be spent before it does. A view staged ahead
 * (hidden under the carousel) is long past that and rises at once. Leaving sinks it into the plate.
 */
private suspend fun riseOrSink(visible: Boolean, scene: LandscapeScene, appear: Animatable<Float, AnimationVector1D>, readyAt: Long) {
    scene.entering = visible
    if (visible && appear.value == 0f) {
        appear.snapTo(FLAT)
        scene.appear = FLAT
        animDelay((readyAt + HANDOVER_HOLD_MS - AnimClock.now()).coerceAtLeast(0L))
    }
    PerfMarks.mark(if (visible) "rise start" else "sink start")
    appear.tweenOnTimer(
        target = if (visible) 1f else 0f,
        durationMs = if (visible) RISE_MS else SINK_MS,
        // The sink eases out too, so the terrain settles into the plate as it fades.
        easing = EaseInOutCubic,
    ) { scene.appear = it }
    PerfMarks.mark(if (visible) "rise end" else "sink end")
}

/**
 * Rise ([LandscapeScene.appear] 0..1), opacity and yaw of the map. The terrain's height grows from
 * flat to full while its footprint stays the plate, so it emerges from the base plate; markers
 * ride up with it, keep their size, and grow in once the terrain under them has risen.
 */
private fun applyTransform(scene: LandscapeScene) {
    val root = scene.root ?: return
    val a = scene.appear
    val s = scene.fit
    // Every write is a call into the scene (a timeline's map has up to 200 dots): skip the frame when
    // nothing it places has changed, as most frames at rest.
    val story = scene.storyAt
    // A timeline's dots show by chapter: the party moving along within one changes nothing here.
    val storyKey = if (scene.dotsByFraction) story else story?.let { it.first to 0f }
    // A chapter just reached draws its lines dot by dot: placing runs each step until they are all in.
    val chapterNow = story?.first
    val due = ((AnimClock.now() - scene.chapterShownAt) / LINE_DOT_MS).toInt()
    val drawing = chapterNow != null && due <= (scene.lineDotsMax[chapterNow] ?: -1)
    if (!scene.poseGate.changed(MapPose(a, s, scene.yawDeg, scene.entering, storyKey, scene.marks.outsideVersion, scene.markers.size, scene.storyDots.size, if (drawing) due else -1))) return
    val sy = s * a.coerceAtLeast(MIN_MARKER_SCALE)
    root.components[TransformComponent::class.java]?.apply {
        setScaleVector(Vector3(s, sy, s))
        setEulerAngles(EulerAngles(LANDSCAPE_TILT_DEG, scene.yawDeg, 0f))
        setPosition(Vector3(0f, -scene.floorY + PLATE_CLEARANCE_M, 0f))
    }
    // The opacity controller is on the root only while the map fades: an opaque map has no reason
    // to carry one, which the renderer may treat as translucent content (sorted, not depth-tested).
    // Entering fades in over the rise's first moments (a flat disc popping in whole read as a jump);
    // leaving fades out over the last part of the sink, not its final frame.
    val opacity = (a / if (scene.entering) ENTER_FADE_SHARE else EXIT_FADE_SHARE).coerceIn(0f, 1f)
    val fader = root.components[OpacityControllerComponent::class.java]
    if (opacity >= 1f) {
        if (fader != null) root.components.remove(OpacityControllerComponent::class.java)
    } else if (fader != null) {
        fader.opacity = opacity
    } else {
        root.components.set(OpacityControllerComponent(opacity))
    }
    // Undo the parent's scale per axis so markers stay upright and unsquashed; attachment panels
    // don't follow the map's opacity, so they are scaled in and out instead.
    val show = ((a - MARKERS_FROM) / (1f - MARKERS_FROM)).coerceIn(0f, 1f).coerceAtLeast(MIN_MARKER_SCALE)
    // Off entirely until shown: on flat terrain the height compensation (1 / sy) is huge, which
    // turned "scaled to nothing" pins back into visible slivers floating over a staged map.
    val markersOn = show > MIN_MARKER_SCALE && scene.root?.components?.get(OpacityControllerComponent::class.java)?.let { it.opacity > 0f } != false
    scene.markersOn = markersOn
    scene.markersRisen = markersOn && show >= 1f
    // Only what changed is written, and only for what is shown ([MarkerPlacement.apply]).
    val marks = scene.marks
    // Pins (each its own window) show and hide a few a frame, not a dozen at once (see toggleBudget).
    marks.toggleBudget = PIN_TOGGLES_PER_FRAME
    marks.deferred = false
    for (marker in scene.markers) {
        val slot = scene.slotOf.getValue(marker)
        marks.apply(slot, markersOn && !marks.isOutside(slot), show / s, show / sy, scene.yawDeg)
    }
    marks.toggleBudget = Int.MAX_VALUE
    // Pins still to show or hide: place again next frame, even if nothing else has changed.
    if (marks.deferred) scene.poseGate.reset()
    // Story dots: the path behind the party, and lines from their chapter on; none in the trail view.
    for (dot in scene.storyDots) {
        val passed = story != null && (dot.at?.let { it <= story.second + 1e-4f }
            ?: (story.first > dot.fromChapter || (story.first == dot.fromChapter && dot.order <= due)))
        marks.apply(dot.slot, markersOn && passed && !marks.isOutside(dot.slot), show / s, show / sy)
    }
}

/**
 * Yaw that turns the hike's north vector to point away from the viewer (-z). With a
 * right-handed rotation about +y, (x, z) maps to (x cos t + z sin t, -x sin t + z cos t).
 */
/** Height of the terrain shown in [v] at (x, z) in the map's frame (as [LandscapeScene.groundAt], for a given view). */
private fun groundOf(h: TerrainHeights, v: ZoomView, x: Float, z: Float): Float =
    if (v.k <= 1f) h.at(x, z) else v.heightAt(h, v.cx + x / v.k, v.cz + z / v.k)

/** One hit column as a collision shape: a box standing on the base, centred on its cell. */
private fun columnShape(c: HitColumn): ShapeResource =
    ShapeResource.createBox(Vector3(c.size, c.top, c.size)).offsetByTranslation(Vector3(c.x, c.top / 2f, c.z))

/**
 * The disc's fade over the model: [opacity] while it fades (lifted a hair so it doesn't fight the
 * model's surface), or whole and in place (null).
 */
private fun applyDiscFade(zoomed: ZoomedLandscape, opacity: Float?) {
    val e = zoomed.entity
    val fader = e.components[OpacityControllerComponent::class.java]
    if (opacity == null) {
        if (fader != null) {
            e.components.remove(OpacityControllerComponent::class.java)
            e.components[TransformComponent::class.java]?.setPosition(Vector3.ZERO)
        }
        return
    }
    if (fader == null) {
        e.components.set(OpacityControllerComponent(opacity))
        e.components[TransformComponent::class.java]?.setPosition(Vector3(0f, DISC_FADE_LIFT_M, 0f))
    } else if (fader.opacity != opacity) {
        fader.opacity = opacity
    }
}

private fun northUpYawDeg(hike: Hike): Float =
    180f - Math.toDegrees(atan2(hike.northX.toDouble(), hike.northZ.toDouble())).toFloat()

/**
 * Fills [hiker] (kept at world scale by [applyTransform]) with the ball, its halo and its shadow.
 * The parts are 1-unit spheres (tools/build_stage.py) sized here.
 */
private suspend fun buildHiker(hiker: Entity, scene: LandscapeScene) {
    suspend fun part(name: String): Entity? = SharedModels.copy("models/$name.glb")
    SharedModels.warm("models/hiker-shadow.glb", "models/hiker-halo.glb", "models/hiker-core.glb")
    val d = HIKER_DIAMETER_M
    part("hiker-shadow")?.let { shadow ->
        shadow.components[TransformComponent::class.java]?.apply {
            setScaleVector(Vector3(d * 1.1f, d * 0.06f, d * 1.1f))
            setPosition(Vector3(0f, d * 0.03f, 0f))
        }
        hiker.addChild(shadow)
    }
    part("hiker-halo")?.let { halo ->
        halo.components.set(OpacityControllerComponent(0f))
        hiker.addChild(halo)
        scene.hikerHalo = halo
    }
    part("hiker-core")?.let { core ->
        core.components[TransformComponent::class.java]?.setScaleVector(Vector3(d, d, d))
        hiker.addChild(core)
        scene.hikerCore = core
    }
    animateHiker(scene, AnimClock.now())
}

/** The ball bobs gently over its shadow; a halo swells out of it and fades, like a location pulse. */
private fun animateHiker(scene: LandscapeScene, now: Long) {
    val d = HIKER_DIAMETER_M
    val bob = sin((now % HIKER_BOB_MS) / HIKER_BOB_MS.toFloat() * 2f * PI.toFloat()) * HIKER_BOB_M
    val centre = Vector3(0f, HIKER_HOVER_M + d / 2f + bob, 0f)
    scene.hikerCore?.components[TransformComponent::class.java]?.setPosition(centre)
    scene.hikerHalo?.let { halo ->
        val t = (now % HIKER_PULSE_MS) / HIKER_PULSE_MS.toFloat()
        val grow = d * (1f + HIKER_HALO_GROWTH * (1f - (1f - t) * (1f - t)))
        halo.components[TransformComponent::class.java]?.apply {
            setScaleVector(Vector3(grow, grow, grow))
            setPosition(centre)
        }
        halo.components[OpacityControllerComponent::class.java]?.opacity = HIKER_HALO_OPACITY * (1f - t) * (1f - t)
    }
}

/**
 * Moves the shown zoom towards [target] on a spring (close behind the hands while they pinch) and the
 * centre towards the hiker ([at]), every frame. The terrain follows at once: the zoomed disc's layer
 * shown, or the landscape model until a disc is up, is moved and scaled from the view it was built for
 * to the one shown now, while the disc is rebuilt for the view (see [ZoomedLandscape.update]).
 */
private fun updateZoom(scope: CoroutineScope, scene: LandscapeScene, target: Float, at: ModelPoint?, dt: Float, pinching: Boolean = false) {
    val heights = scene.heights ?: return
    val zoomed = scene.zoomed ?: return
    val goal = target.coerceIn(1f, MAX_ZOOM)
    // Close behind the hands while they pinch; a gentle spring for the reset and scripted zooms.
    val stiffness = if (pinching) PINCH_ZOOM_STIFFNESS else ZOOM_STIFFNESS
    val (zoomShown, zoomVelocity) = criticallyDamped(scene.zoomShown, scene.zoomVelocity, goal, stiffness, dt)
    scene.zoomVelocity = zoomVelocity
    scene.zoomShown = zoomShown.coerceIn(1f, MAX_ZOOM)
    if (abs(scene.zoomShown - goal) < 0.002f && abs(scene.zoomVelocity) < 0.01f) {
        scene.zoomShown = goal
        scene.zoomVelocity = 0f
    }
    var settled = scene.zoomShown == goal
    val hikerModel = at?.let { modelPosition(it, scene.size) }
    hikerModel?.let { m ->
        scene.centreX += (m.x - scene.centreX) * ZOOM_EASE
        scene.centreZ += (m.z - scene.centreZ) * ZOOM_EASE
        settled = settled && abs(m.x - scene.centreX) < 0.0004f && abs(m.z - scene.centreZ) < 0.0004f
    }
    val radius = scene.size.x / 2f
    val view = if (scene.zoomShown <= 1.001f) ZoomView.Unzoomed
    else ZoomView.of(heights, scene.zoomShown, scene.centreX, scene.centreZ, radius, heights.lowest)
    if (view != scene.view) scene.showView(view)

    // The rebuilt disc is shown when zoomed, and at 1x while the sun shades it (the model cannot be shaded).
    // At 1x the shading comes and goes with the sun (rain, snow, dusk): the disc fades over the model
    // instead of swapping in one frame, and while it fades out it keeps the sun it was shaded by.
    val sunNow = scene.sunDir
    if (sunNow != null) scene.lastSun = sunNow
    val wantNow = view.k > 1f || sunNow != null
    val wantDisc = wantNow || (view.k <= 1f && scene.discFade > 0f)
    val sun = sunNow ?: if (wantDisc && view.k <= 1f) scene.lastSun else null
    // Where the spring and the centre's ease will have taken the view [secs] from now: a moving layer
    // is built for the view at the moment it will be on screen (see ZoomedLandscape.update).
    val zoomNow = scene.zoomShown
    val velocityNow = scene.zoomVelocity
    val cxNow = scene.centreX
    val czNow = scene.centreZ
    val frameDt = dt.coerceAtLeast(1f / 120f)
    val ahead = { secs: Float ->
        val k = criticallyDamped(zoomNow, velocityNow, goal, stiffness, secs).first.coerceIn(1f, MAX_ZOOM)
        val keep = (1f - ZOOM_EASE).pow(secs / frameDt)
        val (cx, cz) = hikerModel?.let { m -> (m.x + (cxNow - m.x) * keep) to (m.z + (czNow - m.z) * keep) } ?: (cxNow to czNow)
        if (k <= 1.001f) ZoomView.Unzoomed else ZoomView.of(heights, k, cx, cz, radius, heights.lowest)
    }
    val disc = zoomed.update(scope, view, settled, sun, wantDisc, scene.perf, frameDt, ahead)
    if (disc != scene.discShown) {
        scene.discShown = disc
        zoomed.entity.enabled = disc
    }
    // The fade moves only once the disc is up (it is built off the main thread first); zoomed, it is whole.
    scene.discFade = when {
        view.k > 1f -> 1f
        !disc -> 0f
        wantNow -> (scene.discFade + dt / DISC_FADE_S).coerceAtMost(1f)
        else -> (scene.discFade - dt / DISC_FADE_S).coerceAtLeast(0f)
    }
    val partial = disc && scene.discFade < 1f
    applyDiscFade(zoomed, if (partial) scene.discFade else null)
    val modelShownNow = !disc || partial
    val model = scene.model
    if (model != null) {
        // A model swapped in (another map style) starts enabled: it is written whatever was sent before.
        if (scene.modelOn != modelShownNow || model !== scene.modelOnFor) {
            scene.modelOn = modelShownNow
            scene.modelOnFor = model
            model.enabled = modelShownNow
        }
        if (modelShownNow && (model !== scene.modelShown || view != scene.modelView)) {
            // The model is the landscape unzoomed: until a disc is up it is moved to the view instead.
            val t = ZoomView.Unzoomed.toward(view).keptInside(radius)
            model.components[TransformComponent::class.java]?.apply {
                setScaleVector(Vector3(t.sx, t.sy, t.sx))
                setPosition(Vector3(t.tx, t.ty, t.tz))
            }
            scene.modelShown = model
            scene.modelView = view
        }
    }
}

/** The prevailing wind over all three countries' mountains blows from the west. */
private const val WEST_WIND_FROM_DEG = 270.0

/**
 * The way a wind from [fromDeg] (clockwise from north) blows, as a unit vector in the landscape's x/z
 * plane: towards the opposite bearing, made of the hike's north and east (east is north turned a
 * quarter clockwise seen from above).
 */
private fun windToward(hike: Hike, fromDeg: Double): Pair<Float, Float> {
    val b = Math.toRadians(fromDeg + 180.0)
    val (nx, nz) = hike.northX to hike.northZ
    val (ex, ez) = -nz to nx
    return (kotlin.math.cos(b) * nx + sin(b) * ex).toFloat() to (kotlin.math.cos(b) * nz + sin(b) * ez).toFloat()
}

/** Model-local metres: the landscape GLB is centred on x/z with its bottom face at y = 0. */
private fun modelPosition(p: ModelPoint, size: Vector3) =
    Vector3((p.x - 0.5f) * size.x, p.y * size.y, (p.z - 0.5f) * size.z)


/**
 * Stem tier per pin: a pin within [near] (model fractions, across the map) of a pin on a lower tier
 * goes one tier up, so neighbouring pins stack apart instead of overlapping.
 */
private fun storyPinTiers(points: List<ModelPoint>, near: Float = STORY_PIN_NEAR): List<Int> {
    val tiers = IntArray(points.size)
    points.indices.sortedBy { points[it].y }.forEachIndexed { done, i ->
        val taken = points.indices.sortedBy { points[it].y }.take(done)
            .filter { j -> hypot(points[i].x - points[j].x, points[i].z - points[j].z) < near }
            .map { tiers[it] }.toSet()
        tiers[i] = generateSequence(0) { it + 1 }.first { it !in taken }
    }
    return tiers.toList()
}

/**
 * A pin's content, always composed and shown or hidden by fading ([PIN_FADE_MS]) rather than added
 * and removed: each pin is its own system window, and content coming and going resized it, a Binder
 * round trip per pin (about ten in one frame, 18-34 ms, as a map was staged, rose or sank).
 */
@Composable
private fun PinFade(shown: Boolean, content: @Composable () -> Unit) {
    val alpha = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(shown) { alpha.tweenOnTimer(if (shown) 1f else 0f, PIN_FADE_MS) }
    Box(Modifier.graphicsLayer { this.alpha = alpha.value }) { content() }
}

/**
 * A story place: a glass label on a stem, with a peach dot (a red one where the party was lost).
 * Laid out like [WaypointMarker], with the stem's foot at the centre on the terrain point.
 */
@Composable
private fun StoryPinMarker(name: String, loss: Boolean, tier: Int) {
    val stem = STEM_DP + tier * STORY_TIER_DP
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // A dark pill with light text reads against any room; drawn like the waypoint badge,
        // behind its content (no app-authored surface).
        val pill = PicoTheme.colorScheme.fillPrimary
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) { drawRoundRect(color = pill, cornerRadius = CornerRadius(size.height / 2)) }
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Canvas(Modifier.size(10.dp)) { drawCircle(color = if (loss) OlympColors.gradeSteep else OlympColors.waypointPeach) }
                Text(name, style = PicoTheme.typography.labelLarge, color = PicoTheme.colorScheme.labelPrimaryLight, maxLines = 1)
            }
        }
        Canvas(Modifier.size(width = 2.dp, height = stem.dp)) {
            drawRect(color = OlympColors.trailOutline, alpha = 0.85f)
        }
        Spacer(Modifier.size(32.dp + stem.dp))
    }
}

/**
 * A peach badge on a stem. The panel is centred on its entity, so the content is laid out
 * symmetrically with the stem's foot at the centre, on the terrain point. A waypoint with a place
 * scene ([hasScene]) carries a small camera on the badge's shoulder.
 */
@Composable
private fun WaypointMarker(badge: String, tier: Int, label: String, hasScene: Boolean, onClick: () -> Unit, popover: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(HIT_TARGET_DP.dp).pressable(onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(BADGE_DP.dp)) { drawCircle(color = OlympColors.waypointPeach) }
            Text(text = badge, style = PicoTheme.typography.labelLarge, color = OlympColors.waypointInk)
            if (hasScene) {
                val chip = PicoTheme.colorScheme.fillPrimary
                Box(Modifier.align(Alignment.TopEnd).size(CAMERA_CHIP_DP.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.matchParentSize()) { drawCircle(color = chip) }
                    Icon(
                        painter = painterResource(R.drawable.ic_camera),
                        contentDescription = null,
                        tint = PicoTheme.colorScheme.labelPrimaryLight,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            popover()
        }
        val stem = STEM_DP + tier * STORY_TIER_DP
        Canvas(Modifier.size(width = 2.dp, height = stem.dp)) {
            drawRect(color = OlympColors.trailOutline, alpha = 0.85f)
        }
        Spacer(Modifier.size(HIT_TARGET_DP.dp + stem.dp))
    }
}

@Composable
private fun WaypointPopover(
    kindLabel: String,
    name: String,
    elevationM: Int?,
    distanceKm: Double,
    onDismiss: () -> Unit,
    onViewPlace: (() -> Unit)?,
    /** Arrival only: what the hike took. */
    arrivalSummary: String? = null,
    /** Arrival only: the summit passport line ("Stamp 3 of 10"). */
    arrivalStamp: String? = null,
    /** The trail's facts for this pin (start or finish), under its name. */
    facts: (@Composable () -> Unit)? = null,
) {
    SpatialPopup(
        onDismissRequest = onDismiss,
        popupPositionProvider = rememberSpatialPopupPositionProvider(
            verticalPlacement = VerticalPlacement.above(offset = (-8).dp),
        ),
        defaultMinWidth = 220.dp,
        // Wraps its lines, as the history cards do (the preset minimum left a short card half empty).
        defaultMinHeight = Dp.Unspecified,
    ) {
        Column(
            Modifier.width(if (facts != null) POPOVER_FACTS_WIDTH else POPOVER_WIDTH).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // On arrival the label is the moment's headline.
                Text(
                    kindLabel,
                    // The pin's kind leads the card in peach, as an event's date leads a history card.
                    style = if (arrivalSummary != null) PicoTheme.typography.titleSmall else PicoTheme.typography.labelLarge,
                    color = if (arrivalSummary != null) PicoTheme.colorScheme.labelPrimary else OlympColors.peachText,
                    modifier = Modifier.weight(1f),
                )
                SheetCloseButton(onClose = onDismiss)
            }
            Text(name, style = PicoTheme.typography.titleMedium, color = PicoTheme.colorScheme.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // One line: its elevation and how far along the trail it is (not "0.0 km" at the start;
            // the arrival card has the whole hike's summary instead).
            val place = listOfNotNull(
                elevationM?.let { meters(it) },
                if (arrivalSummary == null && distanceKm >= 0.05) stringResource(R.string.waypoint_distance, km(distanceKm)) else null,
            )
            if (place.isNotEmpty()) {
                Text(place.joinToString(" · "), style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary)
            }
            if (arrivalSummary != null) {
                Text(arrivalSummary, style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary)
                arrivalStamp?.let {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check_circle_fill),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = OlympColors.summitGold,
                        )
                        Text(it, style = PicoTheme.typography.titleSmall, color = PicoTheme.colorScheme.labelPrimary)
                    }
                }
            }
            facts?.let {
                Box(Modifier.padding(top = 6.dp, end = 8.dp)) { it() }
            }
            onViewPlace?.let { view ->
                Column(Modifier.padding(top = 4.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(colors = OlympButtons.colors(), onClick = view) {
                        Text(stringResource(R.string.place_view))
                    }
                }
            }
        }
    }
}

/** Which detector a map gesture's events came from ([GestureTracker]'s source). */
internal object MapSource {
    /** The map's own detectors (its hit box, and anything the runtime reports through the volume). */
    const val Map = 0
    /** A pin's panel: it takes the hand's input while it points at the pin. */
    const val Pin = 1
}

/**
 * Drag sideways to turn the map, pinch to zoom it, through [scene]'s [GestureTracker]. On the map
 * itself ([MapSource.Map]) the first target reported decides whether the gesture is the map's; on a
 * pin's panel ([MapSource.Pin]) it is, whatever the runtime reports (often no entity at all), since
 * the panel is hung in the map's frame. Without the pins listening, a turn begun with the hand over a
 * milestone turned nothing: the panel kept the input from the map's detectors.
 */
private fun Modifier.mapHands(
    context: android.content.Context,
    key: Any,
    handsOn: Boolean,
    scene: LandscapeScene,
    grab: GrabFeedback,
    source: Int,
): Modifier {
    fun hit(entity: Entity?): Hit = if (source == MapSource.Pin) Hit.Own else scene.hitOf(entity)
    return this
        .pointerInput(key, handsOn, source) {
            if (!handsOn) return@pointerInput
            detectSpatialDragGesture(
                context,
                targetedToEntity = null,
                onDragStart = { _, drag -> scene.gestures.dragStart(hit(drag.targetEntity), System.nanoTime(), source) },
                onDragEnd = {
                    // A flick carries on as a glide; a drag that came to rest doesn't. Another
                    // detector's drag ends there, not here: this one must not stop its glide.
                    val ends = scene.gestures.dragFrom(source)
                    val rate = -scene.gestures.dragEnd(System.nanoTime(), source) * MAP_DRAG_DEG_PER_DP
                    grab.update(scene.gestures.manipulating)
                    if (ends) {
                        scene.glide = if (abs(rate) < GLIDE_MIN_DEG_S) 0f else rate.coerceIn(-GLIDE_MAX_DEG_S, GLIDE_MAX_DEG_S)
                    }
                },
                onDragCancel = {
                    scene.gestures.dragCancel(source = source)
                    grab.update(scene.gestures.manipulating)
                },
            ) { drag ->
                // The map follows the hand. A pin faces the volume's front, as the map's own frame does.
                val sideways = sidewaysDrag(drag.dragAmount.x, drag.dragAmount.z, scene.viewSide).toDp().value
                val turn = scene.gestures.dragMove(sideways, hit(drag.targetEntity), System.nanoTime(), source)
                scene.pendingTurn -= turn * MAP_DRAG_DEG_PER_DP
                grab.update(scene.gestures.manipulating)
            }
        }
        .pointerInput(key, handsOn, source) {
            if (!handsOn) return@pointerInput
            detectSpatialScaleGesture(
                context,
                targetedToEntity = null,
                onScaleStart = { pinch -> scene.gestures.pinchStart(hit(pinch.targetEntity), System.nanoTime(), source) },
                onScaleEnd = {
                    scene.gestures.pinchEnd(System.nanoTime(), source)
                    grab.update(scene.gestures.manipulating)
                },
                onScaleCancel = {
                    scene.gestures.pinchEnd(System.nanoTime(), source)
                    grab.update(scene.gestures.manipulating)
                },
            ) { pinch ->
                val now = System.nanoTime()
                val factor = scene.gestures.pinch(pinch.scaleValue, hit(pinch.targetEntity), now, source)
                if (factor != 1f) {
                    scene.pendingZoom *= factor
                    scene.lastPinchNs = now
                }
                grab.update(scene.gestures.manipulating)
            }
        }
}

/**
 * The part of a hand's movement ([dx], [dz]: view pixels, x to the right of the front face, z out of
 * it) that runs to the right as seen by a viewer at [side] of the volume (0 front, 1 right, 2 back,
 * 3 left, as [ViewPoint.value]). From the front that is x; from the right side, where the viewer
 * faces -x, their right is -z; and so on round the volume.
 */
internal fun sidewaysDrag(dx: Float, dz: Float, side: Int): Float = when (Math.floorMod(side, 4)) {
    1 -> -dz
    2 -> -dx
    3 -> dz
    else -> dx
}

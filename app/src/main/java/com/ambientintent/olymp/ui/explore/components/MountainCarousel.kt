package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.async
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.model.style
import com.ambientintent.olymp.domain.usecase.CarouselLayoutUseCase
import com.ambientintent.olymp.ui.theme.OlympColors
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.foundation.haptic.controllerHapticFeedback
import com.pico.spatial.ui.platform.LocalVolumeViewPointManager
import com.pico.spatial.ui.foundation.layout.zOffset
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

// Fractions of the volume's base plate (the volume width; volumes resize uniformly).
private const val PLATE_FILL = 0.98f
private const val PUCK_FRACTION = 0.27f
// Canyon Crosser floor: each mountain stands on a glass pedestal centred on a hollow ring band.
private const val PEDESTAL_FRACTION = 1.22f // of the puck
private const val BAND_FRACTION = 0.55f // ring band width, of the pedestal
// Stage meshes from tools/build_stage.py (1 unit across); keep these ratios in sync with it.
private const val RING_ASSET = "models/stage-ring.glb"
private const val PEDESTAL_ASSET = "models/stage-pedestal.glb"
// Summit passport: a mountain whose hike was walked to the finish stands on a gold pedestal.
private const val PEDESTAL_SUMMITED_ASSET = "models/stage-pedestal-summited.glb"
private const val RING_HEIGHT_RATIO = 0.006f
private const val PEDESTAL_HEIGHT_RATIO = 0.035f
private const val MIN_SCALE = 0.72f
private const val MIN_OPACITY = 1f
private const val HIDDEN_BELOW = 0.001f
// Explore: the dioramas shrink over the first ITEMS_SHARE (staggered by depth over SINK_STAGGER of
// that), then the ring closes over the rest.
private const val ITEMS_SHARE = 0.6f
private const val SINK_STAGGER = 0.35f
private const val MIN_STAY = 0.001f
private const val DRAG_DP_PER_ITEM = 220f
private const val PAD_HEIGHT_M = 0.02f
// How far a flick carries: seconds of release velocity added to the drag.
private const val FLING_SECONDS = 0.18f
internal const val RING_RATE_TAU_S = 0.047f
// Rotation spring (items, per second): Compose's StiffnessLow with a little overshoot.
private const val SPRING_STIFFNESS = 200f
private const val SPRING_DAMPING_RATIO = 0.82f

/** The ring's fractional rotation, following its target with a damped spring (or the hand while dragged). */
private class RingMotion(var position: Float) {
    var velocity = 0f
    var dragging = false

    fun step(target: Float, dt: Float) {
        if (dragging) return
        val damping = 2f * SPRING_DAMPING_RATIO * sqrt(SPRING_STIFFNESS)
        velocity += (-SPRING_STIFFNESS * (position - target) - damping * velocity) * dt
        position += velocity * dt
        if (abs(position - target) < 0.0005f && abs(velocity) < 0.001f) {
            position = target
            velocity = 0f
        }
    }
}

/** What a carousel frame places its entities from; [Hidden] for any switched-off frame. */
private data class CarouselPose(val visual: Float, val fade: Float, val explore: Float, val items: Int) {
    companion object {
        val Hidden = CarouselPose(0f, 0f, 1f, -1)
    }
}

/** One mountain on the ring: the item carries position and opacity, its children the pedestal and puck. */
private class Item(val item: Entity, val pedestal: Entity, val puckHolder: Entity) {
    /** The pedestal's two looks; one is switched on (see [MountainCarousel]'s summited). */
    var glass: Entity? = null
    var gold: Entity? = null
    var puck: Entity? = null
    var puckAsset: String? = null
    var puckDiameterM = 0.16f
}

private class CarouselScene {
    var group: Entity? = null
    var ring: Entity? = null
    /** A thin drag target over the whole plate, so a pinch between the pucks still turns the ring. */
    var pad: Entity? = null
    var items: List<Item> = emptyList()
    var floorY = 0f
    var plate = 0f
    var puck = 0f
    var radius = 0f
    var ringHeight = 0f
    var ringOuter = 0f
    var pedestal = 0f
}

/**
 * Canyon Crosser–style carousel standing on the volume's base plate. All of it is one
 * [SpatialView]: pucks, pedestals and the ring band are entities, and a per-frame loop moves them
 * (rotation spring, depth scale, country fade, Explore morph) by transform and opacity only. Nothing is laid out or recomposed per frame, which keeps rotation smooth.
 *
 * [explore] (0..1) sinks the mountains into the plate and closes the ring, so the hike's landscape
 * can rise out of the same plate.
 */
@Composable
internal fun MountainCarousel(
    mountains: List<Mountain>,
    rotation: Int,
    mapStyle: MapStyleId?,
    /** 0..1 visibility for enter/exit and country-switch fades; read on every tick. */
    fade: () -> Float,
    /** 0..1 Explore morph; read on every tick. */
    explore: () -> Float,
    /** False while hidden (another country, or under the hike view): no drags or taps. */
    interactive: Boolean,
    onTapItem: (Int) -> Unit,
    onRotateBy: (Int) -> Unit,
    /** Ids of summited mountains (the summit passport): their pedestals are gold. */
    summited: Set<String> = emptySet(),
    /** Called once its models are loaded and placed. */
    onReady: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val layout = remember { CarouselLayoutUseCase(minOpacity = MIN_OPACITY, minScale = MIN_SCALE) }
    val scene = remember { CarouselScene() }
    val motion = remember { RingMotion(rotation.toFloat()) }
    val perf = remember { PerfMeter("carousel") }
    androidx.compose.runtime.SideEffect { PerfMarks.recomposed("carousel") }
    val frames = remember { ViewFrames() }
    val loads = rememberCoroutineScope()
    DisposableEffect(frames) { onDispose { frames.close() } }
    var ready by remember { mutableStateOf(false) }
    val description = stringResource(R.string.carousel_accessibility)
    val fadeNow by rememberUpdatedState(fade)
    val exploreNow by rememberUpdatedState(explore)
    val currentRotation by rememberUpdatedState(rotation)
    val currentOnTap by rememberUpdatedState(onTapItem)
    val currentOnRotate by rememberUpdatedState(onRotateBy)

    // Every rendered frame (see ViewFrames): step the rotation spring towards the selected item and place the entities.
    // Not the Compose frame clock: in a volume that clock slows to about 1 Hz when no 2D content changes.
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        var last = AnimClock.now()
        var firstShown = false
        val posed = ChangeGate<CarouselPose>()
        while (true) {
            frames.next()
            perf.frame {
                val now = AnimClock.now()
                motion.step(currentRotation.toFloat(), ((now - last) / 1000f).coerceAtMost(0.05f))
                last = now
                // Three carousels (one per country) stay composed and step every frame, under the hike
                // view too; one at rest, or hidden, writes nothing.
                val fade = fadeNow()
                val explore = exploreNow()
                val hidden = fade <= HIDDEN_BELOW || explore >= 1f
                val pose = if (hidden) CarouselPose.Hidden else CarouselPose(motion.position, fade, explore, scene.items.size)
                if (posed.changed(pose)) apply(scene, layout, motion.position, currentRotation, fade, explore)
                if (!firstShown && fadeNow() > 0.01f) {
                    firstShown = true
                    PerfMarks.mark("carousel ${mountains.firstOrNull()?.id} first frame shown")
                }
            }
        }
    }

    // Summit passport: gold pedestals for summited mountains.
    LaunchedEffect(ready, summited, mountains) {
        if (!ready) return@LaunchedEffect
        scene.items.forEachIndexed { i, item ->
            val gold = mountains.getOrNull(i)?.id in summited && item.gold != null
            item.gold?.enabled = gold
            item.glass?.enabled = !gold
        }
    }

    // Pucks follow the chosen map style.
    LaunchedEffect(ready, mapStyle, mountains) {
        if (!ready) return@LaunchedEffect
        scene.items.forEachIndexed { i, item ->
            val asset = mountains.getOrNull(i)?.hike?.style(mapStyle)?.puckAsset
            if (asset != null && asset != item.puckAsset) setPuck(item, asset)
        }
    }

    // The ring's gestures: as the map's, but its speed is smoothed as it always was and a hand that
    // rested still flicks (the spring then settles on the nearest mountain).
    // (0.047 s weighs a 60 Hz event 0.3, the ring's old per-event weight.)
    val ringGestures = remember { GestureTracker(rateTauS = RING_RATE_TAU_S, minDtS = 0.001f, maxDtS = Float.MAX_VALUE, restNs = Long.MAX_VALUE) }
    val hits: (Entity) -> Boolean = { e -> scene.items.any { it.item == e || it.puck == e } }
    val dragHits: (Entity) -> Boolean = { e -> e == scene.pad || hits(e) }
    // The side the viewer looks from, so a sideways hand spins the ring whichever side they stand at.
    val viewSide by rememberUpdatedState(LocalVolumeViewPointManager.current.viewpoint.value.value)
    // A controller pulse when a grab takes hold of the ring (see GrabEdge).
    val grab = rememberGrabFeedback()
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = description }
            .controllerHapticFeedback(interactionSource = grab.source)
            .pointerInput(interactive) {
                if (!interactive) return@pointerInput
                // No target filter (see GestureTracker): the first target reported decides whether the
                // drag is the ring's, and no later event can lose it.
                fun hitOf(e: Entity?) = when {
                    e == null -> Hit.None
                    dragHits(e) -> Hit.Own
                    else -> Hit.Foreign
                }
                detectSpatialDragGesture(
                    context,
                    targetedToEntity = null,
                    onDragStart = { _, drag ->
                        ringGestures.dragStart(hitOf(drag.targetEntity), System.nanoTime())
                    },
                    onDragEnd = {
                        val velocity = -ringGestures.dragEnd(System.nanoTime()) / DRAG_DP_PER_ITEM // items per second
                        grab.update(ringGestures.manipulating)
                        if (motion.dragging) {
                            motion.dragging = false
                            motion.velocity = velocity // the spring carries the flick's momentum
                            val target = (motion.position + velocity * FLING_SECONDS).roundToInt()
                            if (target != currentRotation) currentOnRotate(target - currentRotation)
                        }
                    },
                    onDragCancel = {
                        ringGestures.dragCancel()
                        grab.update(ringGestures.manipulating)
                        if (motion.dragging) {
                            motion.dragging = false
                            motion.velocity = 0f
                            val target = motion.position.roundToInt()
                            if (target != currentRotation) currentOnRotate(target - currentRotation)
                        }
                    },
                ) { drag ->
                    val sideways = sidewaysDrag(drag.dragAmount.x, drag.dragAmount.z, viewSide).toDp().value
                    val items = -ringGestures.dragMove(sideways, hitOf(drag.targetEntity), System.nanoTime()) / DRAG_DP_PER_ITEM
                    grab.update(ringGestures.manipulating)
                    if (items != 0f) {
                        motion.dragging = true
                        motion.position += items
                    }
                }
            }
            .pointerInput(interactive) {
                if (!interactive) return@pointerInput
                detectSpatialTapGesture(context, targetedToEntity = TargetEntity.any(hits)) { tap ->
                    val index = scene.items.indexOfFirst { it.item == tap.targetEntity || it.puck == tap.targetEntity }
                    if (index >= 0 && exploreNow() == 0f && ringGestures.tapAllowed()) currentOnTap(index)
                }
            },
    ) {
        SpatialView(
            modifier = Modifier.fillMaxSize(),
            initial = { content, _ ->
                PerfMarks.mark("carousel ${mountains.firstOrNull()?.id} building")
                frames.attach(content)
                // Every model starts loading at once: one after another, the five pucks alone took
                // about five seconds in the emulator before the first carousel showed.
                SharedModels.warm(RING_ASSET, PEDESTAL_ASSET, PEDESTAL_SUMMITED_ASSET)
                val puckLoads = mountains.map { m ->
                    m.hike?.style(mapStyle)?.puckAsset?.let { asset -> loads.async { asset to loadModel(asset) } }
                }
                // The view's local origin is its centre; its corner gives the half-extents.
                val corner = content.convertPosition(Vector3.ZERO, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)
                scene.plate = PLATE_FILL * 2f * min(abs(corner.x), abs(corner.z))
                scene.floorY = -abs(corner.y)
                scene.puck = scene.plate * PUCK_FRACTION
                scene.pedestal = scene.puck * PEDESTAL_FRACTION
                scene.radius = scene.plate / 2 - scene.pedestal / 2
                val ringOuter = scene.radius + scene.pedestal * BAND_FRACTION / 2
                scene.ringOuter = ringOuter
                scene.ringHeight = 2 * ringOuter * RING_HEIGHT_RATIO

                val group = Entity().apply { components.set(OpacityControllerComponent(0f)) }
                content.addEntity(group)
                val ring = (SharedModels.copy(RING_ASSET) ?: return@SpatialView).apply {
                    components.set(OpacityControllerComponent(1f))
                    components[TransformComponent::class.java]?.apply {
                        setScaleVector(Vector3(2 * ringOuter, 2 * ringOuter, 2 * ringOuter))
                        setPosition(Vector3(0f, scene.floorY, 0f))
                    }
                }
                group.addChild(ring)
                PerfMarks.mark("carousel ${mountains.firstOrNull()?.id} ring")
                // Flat, at the floor, so the items' own boxes above it still take taps first.
                val pad = Entity().apply {
                    components.set(InteractableComponent())
                    components.set(
                        CollisionComponent(listOf(ShapeResource.createBox(Vector3(scene.plate, PAD_HEIGHT_M, scene.plate))), PhysicsMaterialResource()),
                    )
                    components[TransformComponent::class.java]?.setPosition(Vector3(0f, scene.floorY + PAD_HEIGHT_M / 2, 0f))
                }
                group.addChild(pad)
                scene.pad = pad
                // Shared templates (every country's carousel clones the same two).
                val pedestalModel = SharedModels.template(PEDESTAL_ASSET).await()
                val goldModel = SharedModels.template(PEDESTAL_SUMMITED_ASSET).await()
                scene.items = mountains.map {
                    val item = Entity().apply {
                        components.set(OpacityControllerComponent(1f))
                        components.set(InteractableComponent())
                        components.set(HoverEffectComponent())
                    }
                    // The pedestal holds both looks, so a new stamp turns it gold without reloading.
                    val pedestal = Entity().apply { components.set(OpacityControllerComponent(1f)) }
                    val glass = pedestalModel?.clone(Entity.CloneOptions())?.also { pedestal.addChild(it) }
                    val gold = goldModel?.clone(Entity.CloneOptions())?.also { it.enabled = false; pedestal.addChild(it) }
                    val holder = Entity()
                    item.addChild(pedestal)
                    item.addChild(holder)
                    group.addChild(item)
                    Item(item, pedestal, holder).also { it.glass = glass; it.gold = gold }
                }
                PerfMarks.mark("carousel ${mountains.firstOrNull()?.id} pedestals")
                scene.items.forEachIndexed { i, item ->
                    mountains[i].hike?.let { hike ->
                        item.puckDiameterM = hike.puckSizeM[0]
                        puckLoads[i]?.await()?.let { (asset, model) -> model?.let { setPuck(item, asset, it) } }
                        // Tap and drag target: a box around pedestal and puck, in item units (metres).
                        val h = scene.pedestal * PEDESTAL_HEIGHT_RATIO + scene.puck * hike.puckSizeM[1] / hike.puckSizeM[0]
                        item.item.components.set(
                            CollisionComponent(listOf(ShapeResource.createBox(Vector3(scene.pedestal, 2 * h, scene.pedestal))), PhysicsMaterialResource()),
                        )
                    }
                }
                scene.group = group
                scene.ring = ring
                apply(scene, layout, motion.position, currentRotation, fadeNow(), exploreNow())
                ready = true
                onReady()
                PerfMarks.mark("carousel ${mountains.firstOrNull()?.id} ready")
            },
        )

        // A mountain without terrain yet (fallback data) shows a placeholder at the front.
        val frontMountain = mountains.getOrNull(Math.floorMod(rotation, mountains.size.coerceAtLeast(1)))
        if (frontMountain != null && frontMountain.hike == null) {
            val puck = maxWidth * PLATE_FILL * PUCK_FRACTION
            PlaceholderPuck(
                mountain = frontMountain,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = maxHeight / 2 - puck * 0.21f)
                    .zOffset { (maxWidth * PLATE_FILL / 2 - puck * PEDESTAL_FRACTION / 2).toPx() }
                    // Read at draw time, so the fade and the explore morph don't recompose it each frame.
                    .graphicsLayer { alpha = fade() * (1f - explore()) }
                    .size(width = puck, height = puck * 0.42f),
            )
        }
    }
}

private suspend fun loadModel(asset: String): Entity? = runCatching { Entity.loadSuspend("asset://$asset") }.getOrNull()

private suspend fun setPuck(item: Item, asset: String) {
    setPuck(item, asset, loadModel(asset) ?: return)
}

private fun setPuck(item: Item, asset: String, model: Entity) {
    item.puck?.let { item.puckHolder.removeChild(it); it.destroy(true) }
    item.puckHolder.addChild(model)
    item.puck = model
    item.puckAsset = asset
}

/**
 * Places every entity for rotation [visual] (fractional while animating), [fade] and [explore].
 * Explore (0..1) first shrinks the mountains into the plate, back ones first and the front one last,
 * then, once they are gone, closes the ring band into the centre; going back runs it in reverse.
 */
private fun apply(scene: CarouselScene, layout: CarouselLayoutUseCase, visual: Float, rotation: Int, fade: Float, explore: Float) {
    val items = scene.items
    if (items.isEmpty()) return
    // A hidden carousel (other country, or under the hike) is switched off, not just transparent:
    // invisible entities still take part in transparency sorting and can flash through.
    scene.group?.let { group ->
        group.enabled = fade > HIDDEN_BELOW && explore < 1f
        group.components[OpacityControllerComponent::class.java]?.opacity = fade
    }
    val ringOpen = (1f - smoothstep((explore - ITEMS_SHARE) / (1f - ITEMS_SHARE))).coerceAtLeast(MIN_STAY)
    val ring = 2 * scene.ringOuter * ringOpen
    scene.ring?.components[TransformComponent::class.java]?.setScaleVector(Vector3(ring, 2 * scene.ringOuter, ring))
    val pedestalHeight = scene.pedestal * PEDESTAL_HEIGHT_RATIO
    val base = scene.floorY + scene.ringHeight
    for (slot in layout(items.size, visual)) {
        val item = items[slot.index]
        // Staggered by depth: the back mountains sink first, the front one last.
        val start = slot.depth * SINK_STAGGER
        // Never exactly zero: a degenerate scale can leave a mesh undrawn after it grows back.
        val stay = (1f - smoothstep((explore / ITEMS_SHARE - start) / (1f - SINK_STAGGER))).coerceAtLeast(MIN_STAY)
        item.item.components[TransformComponent::class.java]?.setPosition(
            Vector3(slot.x * scene.radius, base, slot.z * scene.radius),
        )
        val p = scene.pedestal * slot.scale
        item.pedestal.components[TransformComponent::class.java]?.setScaleVector(Vector3(p * stay, p * stay, p * stay))
        // The puck model is puckDiameterM across with its base at y = 0; it stands on the pedestal.
        val s = scene.puck / item.puckDiameterM * slot.scale * stay
        item.puckHolder.components[TransformComponent::class.java]?.apply {
            setScaleVector(Vector3(s, s, s))
            setPosition(Vector3(0f, pedestalHeight * slot.scale * stay, 0f))
        }
    }
}

private fun smoothstep(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

/** Mountains without terrain yet: a flat disc with a dashed rim carrying the mountain's name. */
@Composable
private fun PlaceholderPuck(mountain: Mountain, modifier: Modifier) {
    val label = stringResource(R.string.carousel_placeholder_puck)
    Box(modifier.semantics { contentDescription = label }, contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val discSize = Size(size.width * 0.92f, size.width * 0.92f * 0.42f)
            val topLeft = Offset((size.width - discSize.width) / 2f, size.height - discSize.height)
            drawOval(color = OlympColors.placeholderStone, topLeft = topLeft, size = discSize)
            drawOval(
                color = OlympColors.trailOutline,
                topLeft = topLeft,
                size = discSize,
                style = Stroke(width = 3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                alpha = 0.7f,
            )
        }
        Text(
            text = mountain.name.text(),
            style = PicoTheme.typography.titleMedium,
            color = PicoTheme.colorScheme.labelPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

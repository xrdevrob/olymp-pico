package com.ambientintent.olymp.ui.explore.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.foundation.layout.zOffset
import kotlinx.coroutines.delay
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
private const val RING_HEIGHT_RATIO = 0.006f
private const val PEDESTAL_HEIGHT_RATIO = 0.035f
private const val MIN_SCALE = 0.72f
private const val MIN_OPACITY = 1f
private const val HIDDEN_BELOW = 0.001f
private const val DRAG_DP_PER_ITEM = 220f
// How far a flick carries: seconds of release velocity added to the drag.
private const val FLING_SECONDS = 0.18f
// Rotation spring (items, per second): Compose's StiffnessLow with a little overshoot.
private const val SPRING_STIFFNESS = 200f
private const val SPRING_DAMPING_RATIO = 0.82f
private const val FRAME_MS = 16L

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

/** One mountain on the ring: the item carries position and opacity, its children the pedestal and puck. */
private class Item(val item: Entity, val pedestal: Entity, val puckHolder: Entity) {
    var puck: Entity? = null
    var puckAsset: String? = null
    var puckDiameterM = 0.16f
    /** Landscape height/width over puck height/width: the morph flattens the puck by this, so it
     *  ends at the landscape's true proportions (pucks are exaggerated for the carousel). */
    var landscapeFlatten = 1f
    /** The landscape's north-up yaw, wrapped to ±180°: the morph turns the puck to it. */
    var landscapeYaw = 0f
}

private class CarouselScene {
    var group: Entity? = null
    var ring: Entity? = null
    var items: List<Item> = emptyList()
    var floorY = 0f
    var plate = 0f
    var puck = 0f
    var radius = 0f
    var ringHeight = 0f
    var pedestal = 0f
}

/**
 * Canyon Crosser–style carousel standing on the volume's base plate. All of it is one
 * [SpatialView]: pucks, pedestals and the ring band are entities, and a per-frame loop moves them
 * (rotation spring, depth scale, country fade, Explore morph) by transform and opacity only. Nothing is laid out or recomposed per frame, which keeps rotation smooth.
 *
 * [explore] (0..1) morphs the front puck into the landscape: it glides to the centre and grows to
 * plate size while the rest fade, so the hike view can take over seamlessly.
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
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val layout = remember { CarouselLayoutUseCase(minOpacity = MIN_OPACITY, minScale = MIN_SCALE) }
    val scene = remember { CarouselScene() }
    val motion = remember { RingMotion(rotation.toFloat()) }
    var ready by remember { mutableStateOf(false) }
    val description = stringResource(R.string.carousel_accessibility)
    val fadeNow by rememberUpdatedState(fade)
    val exploreNow by rememberUpdatedState(explore)
    val currentRotation by rememberUpdatedState(rotation)
    val currentOnTap by rememberUpdatedState(onTapItem)
    val currentOnRotate by rememberUpdatedState(onRotateBy)

    // Every ~16 ms: step the rotation spring towards the selected item and place the entities.
    // A timer, not the Compose frame clock: in a volume that clock slows to about 1 Hz when no 2D
    // content changes, which would make the 3D motion stutter.
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        var last = SystemClock.uptimeMillis()
        while (true) {
            delay(FRAME_MS)
            val now = SystemClock.uptimeMillis()
            motion.step(currentRotation.toFloat(), ((now - last) / 1000f).coerceAtMost(0.05f))
            last = now
            apply(scene, layout, motion.position, currentRotation, fadeNow(), exploreNow())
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

    val hits: (Entity) -> Boolean = { e -> scene.items.any { it.item == e || it.puck == e } }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = description }
            .pointerInput(interactive) {
                if (!interactive) return@pointerInput
                var lastTime = 0L
                var velocity = 0f // items per second
                detectSpatialDragGesture(
                    context,
                    targetedToEntity = TargetEntity.any(hits),
                    onDragStart = { _, _ ->
                        lastTime = SystemClock.uptimeMillis()
                        velocity = 0f
                        motion.dragging = true
                    },
                    onDragEnd = {
                        motion.dragging = false
                        motion.velocity = velocity // the spring carries the flick's momentum
                        val target = (motion.position + velocity * FLING_SECONDS).roundToInt()
                        if (target != currentRotation) currentOnRotate(target - currentRotation)
                    },
                ) { drag ->
                    val now = SystemClock.uptimeMillis()
                    val items = -drag.dragAmount.x.toDp().value / DRAG_DP_PER_ITEM
                    val dt = (now - lastTime).coerceAtLeast(1) / 1000f
                    velocity = 0.7f * velocity + 0.3f * (items / dt)
                    lastTime = now
                    motion.position += items
                }
            }
            .pointerInput(interactive) {
                if (!interactive) return@pointerInput
                detectSpatialTapGesture(context, targetedToEntity = TargetEntity.any(hits)) { tap ->
                    val index = scene.items.indexOfFirst { it.item == tap.targetEntity || it.puck == tap.targetEntity }
                    if (index >= 0 && exploreNow() == 0f) currentOnTap(index)
                }
            },
    ) {
        SpatialView(
            modifier = Modifier.fillMaxSize(),
            initial = { content, _ ->
                // The view's local origin is its centre; its corner gives the half-extents.
                val corner = content.convertPosition(Vector3.ZERO, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)
                scene.plate = PLATE_FILL * 2f * min(abs(corner.x), abs(corner.z))
                scene.floorY = -abs(corner.y)
                scene.puck = scene.plate * PUCK_FRACTION
                scene.pedestal = scene.puck * PEDESTAL_FRACTION
                scene.radius = scene.plate / 2 - scene.pedestal / 2
                val ringOuter = scene.radius + scene.pedestal * BAND_FRACTION / 2
                scene.ringHeight = 2 * ringOuter * RING_HEIGHT_RATIO

                val group = Entity().apply { components.set(OpacityControllerComponent(0f)) }
                content.addEntity(group)
                val ring = Entity.loadSuspend("asset://$RING_ASSET").apply {
                    components.set(OpacityControllerComponent(1f))
                    components[TransformComponent::class.java]?.apply {
                        setScaleVector(Vector3(2 * ringOuter, 2 * ringOuter, 2 * ringOuter))
                        setPosition(Vector3(0f, scene.floorY, 0f))
                    }
                }
                group.addChild(ring)
                val pedestalModel = Entity.loadSuspend("asset://$PEDESTAL_ASSET")
                scene.items = mountains.map {
                    val item = Entity().apply {
                        components.set(OpacityControllerComponent(1f))
                        components.set(InteractableComponent())
                        components.set(HoverEffectComponent())
                    }
                    val pedestal = (pedestalModel.clone(Entity.CloneOptions()) ?: Entity()).apply {
                        components.set(OpacityControllerComponent(1f))
                    }
                    val holder = Entity()
                    item.addChild(pedestal)
                    item.addChild(holder)
                    group.addChild(item)
                    Item(item, pedestal, holder)
                }
                scene.items.forEachIndexed { i, item ->
                    mountains[i].hike?.let { hike ->
                        item.puckDiameterM = hike.puckSizeM[0]
                        item.landscapeFlatten = (hike.landscapeSizeM[1] / hike.landscapeSizeM[0]) /
                            (hike.puckSizeM[1] / hike.puckSizeM[0])
                        item.landscapeYaw = ((northUpYawDeg(hike) % 360f) + 540f) % 360f - 180f
                        setPuck(item, hike.style(mapStyle).puckAsset)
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
                    .alpha(fade() * (1f - explore()))
                    .size(width = puck, height = puck * 0.42f),
            )
        }
    }
}

private suspend fun setPuck(item: Item, asset: String) {
    val model: Entity = runCatching { Entity.loadSuspend("asset://$asset") }.getOrNull() ?: return
    item.puck?.let { item.puckHolder.removeChild(it); it.destroy(true) }
    item.puckHolder.addChild(model)
    item.puck = model
    item.puckAsset = asset
}

/** Places every entity for rotation [visual] (fractional while animating), [fade] and [explore]. */
private fun apply(scene: CarouselScene, layout: CarouselLayoutUseCase, visual: Float, rotation: Int, fade: Float, explore: Float) {
    val items = scene.items
    if (items.isEmpty()) return
    // A hidden carousel (other country, or under the hike) is switched off, not just transparent:
    // invisible entities still take part in transparency sorting and can flash through.
    scene.group?.let { group ->
        group.enabled = fade > HIDDEN_BELOW
        group.components[OpacityControllerComponent::class.java]?.opacity = fade
    }
    scene.ring?.components[OpacityControllerComponent::class.java]?.opacity = 1f - explore
    val front = Math.floorMod(rotation, items.size)
    val pedestalHeight = scene.pedestal * PEDESTAL_HEIGHT_RATIO
    val base = scene.floorY + scene.ringHeight
    for (slot in layout(items.size, visual)) {
        val item = items[slot.index]
        val isFront = slot.index == front
        // The front puck glides to the centre and grows to plate size; the others fade out.
        val glide = if (isFront) 1f - explore else 1f
        val grow = if (isFront) (scene.plate / scene.puck - 1f) * explore else 0f
        item.item.components[TransformComponent::class.java]?.setPosition(
            Vector3(slot.x * glide * scene.radius, base, slot.z * glide * scene.radius),
        )
        // Opaque while rotating (depth reads from scale): moving semi-transparent pucks re-sort every
        // frame and flicker against each other. They only fade for the Explore morph.
        item.item.components[OpacityControllerComponent::class.java]?.opacity = if (isFront) 1f else 1f - explore
        val p = scene.pedestal * slot.scale
        item.pedestal.components[TransformComponent::class.java]?.setScaleVector(Vector3(p, p, p))
        item.pedestal.components[OpacityControllerComponent::class.java]?.opacity = 1f - explore
        // The puck model is puckDiameterM across with its base at y = 0; it stands on the pedestal.
        val s = scene.puck / item.puckDiameterM * (slot.scale + grow)
        val flatten = if (isFront) 1f + (item.landscapeFlatten - 1f) * explore else 1f
        item.puckHolder.components[TransformComponent::class.java]?.apply {
            setScaleVector(Vector3(s, s * flatten, s))
            // The morph turns the puck to the landscape's orientation, so the map takes over in place.
            setEulerAngles(EulerAngles(0f, if (isFront) item.landscapeYaw * explore else 0f, 0f))
            setPosition(Vector3(0f, pedestalHeight * slot.scale * (1f - explore), 0f))
        }
    }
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

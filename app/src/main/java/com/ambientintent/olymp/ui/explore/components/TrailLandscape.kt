package com.ambientintent.olymp.ui.explore.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.MilestoneKind
import com.ambientintent.olymp.domain.model.ModelPoint
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.model.Milestone
import com.ambientintent.olymp.domain.model.PhotoCredit
import com.pico.spatial.core.ecs.GaussianSplattingComponent
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.resource.GaussianSplattingResource
import com.pico.spatial.ui.design.Button
import androidx.compose.foundation.layout.Row
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.ambientintent.olymp.ui.theme.OlympColors
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.SpatialPopup
import com.pico.spatial.ui.design.windows.popup.VerticalPlacement
import com.pico.spatial.ui.design.windows.rememberSpatialPopupPositionProvider
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min

// From design-spec.json `trail-landscape.props`, at the 960 dp default volume width.
private const val BADGE_DP = 32f
private const val HIT_TARGET_DP = 56f
private const val STEM_DP = 40f
private const val HIKER_DP = 20f
// Degrees about X. 0 keeps the map level, resting flat in the volume like a table model.
private const val LANDSCAPE_TILT_DEG = 0f
// The block spans the volume's base plate; a hair under full size avoids clipping at its edges.
private const val PLATE_FILL = 0.98f
// Lift above the plate so the block's base does not z-fight with it (metres, before scaling).
private const val PLATE_CLEARANCE_M = 0.002f

private const val ENTER_MS = 420
private const val ENTER_FROM_SCALE = 0.94f
private const val EXIT_TO_SCALE = 0.6f
private const val EXIT_MS = 320
private const val MIN_MARKER_SCALE = 0.001f
private const val SPLAT_FLIP_X_DEG = 180f
private const val STYLE_FADE_MS = 400

private const val MAP_DRAG_DEG_PER_DP = 0.35f

private const val PLACE_IN_MS = 700
private const val PLACE_OUT_MS = 380
// Place view: about 38 cm tall, standing 8 cm above the plate, slightly towards the viewer.
private const val PLACE_HEIGHT_M = 0.38f
private const val PLACE_BASE_M = 0.08f
private const val PLACE_GAP_M = 0.02f
private const val PLACE_FORWARD_M = 0.06f
private const val MAP_DIM = 0.3f

private const val HIKER_ID = "hiker"
private const val PLACE_CREDIT_ID = "place-credit"
private fun waypointId(index: Int) = "waypoint-$index"

/** Entities created in `SpatialView.initial`; kept so animations and progress can update them. */
private class LandscapeScene {
    var root: Entity? = null
    var model: Entity? = null
    var modelAsset: String? = null
    var hiker: Entity? = null
    val markers = mutableListOf<Entity>()
    /** Holds the place splat; a child of the view, so it does not turn with the map. */
    var placeHolder: Entity? = null
    var placeCredit: Entity? = null
    var place: Entity? = null
    var placeAsset: String? = null
    /** 1 = map fully visible; dimmed while a place view is shown. */
    var mapDim = 1f
    var fit = 1f
    var appear = 0f
    /** Scale at appear = 0: near full size when entering (the carousel puck has grown into it), smaller on exit. */
    var fromScale = ENTER_FROM_SCALE
    /** Root yaw in degrees (right-handed about +y): north-up angle minus the user's rotation. */
    var yawDeg = 0f
    /** Half the view's height in metres: the base plate sits at y = -floorY. */
    var floorY = 0f
    var size: Vector3 = Vector3.ZERO
}

/**
 * `trail-landscape`: the hike's terrain block (an ECS entity in a [SpatialView]) with
 * waypoint and hiker markers attached as child panels at model-local positions, the
 * pattern Canyon Crosser uses for its trailhead labels.
 *
 * The block grows and fades in once its model is ready, shrinks away while [visible] is
 * false (the exit transition), and crossfades between map styles.
 */
@Composable
internal fun TrailLandscape(
    mountain: Mountain,
    hike: Hike,
    landscapeAsset: String,
    preloader: LandscapePreloader,
    visible: Boolean,
    /** Clockwise rotation seen from above, degrees; 0 keeps north away from the viewer. */
    rotationDeg: Float,
    position: ModelPoint?,
    selectedWaypoint: Int?,
    onSelectWaypoint: (Int) -> Unit,
    onDismissWaypoint: () -> Unit,
    /** The landscape model is loaded and starting to appear. */
    onReady: () -> Unit,
    onLoadFailed: () -> Unit,
    onRotateMap: (Float) -> Unit,
    /** Photoreal view of a place to reveal above the map, or null. */
    revealedPlace: Milestone?,
    onShowPlace: (Int) -> Unit,
    onHidePlace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.landscape_accessibility, mountain.name.text(), hike.name.text())
    val scene = remember(hike.id) { LandscapeScene() }
    val size = Vector3(hike.landscapeSizeM[0], hike.landscapeSizeM[1], hike.landscapeSizeM[2])
    val appear = remember(hike.id) { Animatable(0f) }
    var ready by remember(hike.id) { mutableStateOf(false) }

    Box(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = description }
            // Drag sideways across the map to turn it (the compass does the same at finer resolution).
            .pointerInput(hike.id) {
                detectHorizontalDragGestures { _, amount -> onRotateMap(amount.toDp().value * MAP_DRAG_DEG_PER_DP) }
            },
    ) {
        // The view fills the whole volume, so its bottom face is the volume's base plate.
        SpatialView(
            modifier = Modifier.fillMaxSize(),
            initial = { content, attachments ->
                val model = runCatching { preloader.take(landscapeAsset) }.getOrElse {
                    onLoadFailed()
                    return@SpatialView
                }
                // The view's local spatial origin is its centre, so its top-left-back corner gives the half-extents.
                val corner = content.convertPosition(Vector3.ZERO, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)
                val fit = PLATE_FILL * min(2f * abs(corner.x) / size.x, 2f * abs(corner.z) / size.z)

                // root: scaled and positioned; model and markers share its frame (model base centred at the origin).
                val root = Entity()
                root.components.set(OpacityControllerComponent(0f))
                content.addEntity(root)
                root.addChild(model)
                hike.milestones.forEachIndexed { index, milestone ->
                    attachments.entity(waypointId(index))?.let {
                        root.addChild(placeMarker(it, milestone.model, size))
                        scene.markers += it
                    }
                }
                attachments.entity(HIKER_ID)?.let { hiker ->
                    root.addChild(placeMarker(hiker, position ?: hike.route.first(), size))
                    scene.markers += hiker
                    scene.hiker = hiker
                }
                val holder = Entity().apply { components.set(OpacityControllerComponent(0f)) }
                content.addEntity(holder)
                scene.placeHolder = holder
                attachments.entity(PLACE_CREDIT_ID)?.let { credit ->
                    holder.addChild(credit)
                    scene.placeCredit = credit
                }
                scene.root = root
                scene.model = model
                scene.modelAsset = landscapeAsset
                scene.fit = fit
                scene.floorY = abs(corner.y)
                scene.size = size
                scene.yawDeg = northUpYawDeg(hike) - rotationDeg
                applyTransform(scene)
                ready = true
                onReady()
            },
            attachments = {
                var waypointNumber = 0
                hike.milestones.forEachIndexed { index, milestone ->
                    val badge = when (milestone.kind) {
                        MilestoneKind.Start -> "A"
                        MilestoneKind.Finish -> "B"
                        MilestoneKind.Waypoint -> (++waypointNumber).toString()
                    }
                    val number = waypointNumber
                    AttachmentPanel(id = waypointId(index)) {
                        val kindLabel = when (milestone.kind) {
                            MilestoneKind.Start -> stringResource(R.string.waypoint_start)
                            MilestoneKind.Finish -> stringResource(R.string.waypoint_finish)
                            MilestoneKind.Waypoint -> stringResource(R.string.waypoint_n, number)
                        }
                        WaypointMarker(badge = badge, onClick = { onSelectWaypoint(index) }) {
                            if (selectedWaypoint == index) {
                                WaypointPopover(
                                    kindLabel = kindLabel,
                                    name = milestone.name,
                                    elevationM = milestone.elevationM,
                                    distanceKm = milestone.distanceKm,
                                    onDismiss = onDismissWaypoint,
                                    onViewPlace = if (milestone.splat != null) ({ onShowPlace(index) }) else null,
                                )
                            }
                        }
                    }
                }
                AttachmentPanel(id = HIKER_ID) { HikerMarker() }
                AttachmentPanel(id = PLACE_CREDIT_ID) {
                    revealedPlace?.splat?.let { PlaceCredit(name = revealedPlace.name, credit = it.credit, onClose = onHidePlace) }
                }
            },
        )
    }

    // Grow in when ready; shrink away during the exit transition.
    LaunchedEffect(ready, visible) {
        if (!ready) return@LaunchedEffect
        scene.fromScale = if (visible) ENTER_FROM_SCALE else EXIT_TO_SCALE
        appear.animateTo(
            targetValue = if (visible) 1f else 0f,
            animationSpec = if (visible) tween(ENTER_MS, easing = EaseOutCubic) else tween(EXIT_MS, easing = EaseInCubic),
        )
    }
    LaunchedEffect(ready) {
        if (ready) snapshotFlow { appear.value }.collect {
            scene.appear = it
            applyTransform(scene)
        }
    }

    // Turn the map with the compass; a soft spring keeps drags fluid and resets gradual.
    val turned by animateFloatAsState(
        targetValue = rotationDeg,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "map-rotation",
    )
    LaunchedEffect(ready, turned) {
        if (!ready) return@LaunchedEffect
        scene.yawDeg = northUpYawDeg(hike) - turned
        applyTransform(scene)
    }

    // Crossfade to another map style: load the new model, fade it in over the old one, then drop the old one.
    LaunchedEffect(ready, landscapeAsset) {
        val root = scene.root ?: return@LaunchedEffect
        val old = scene.model ?: return@LaunchedEffect
        if (scene.modelAsset == landscapeAsset) return@LaunchedEffect
        val next = runCatching { preloader.take(landscapeAsset) }.getOrNull() ?: return@LaunchedEffect
        scene.model = next
        scene.modelAsset = landscapeAsset
        val fadeIn = OpacityControllerComponent(0f).also { next.components.set(it) }
        val fadeOut = OpacityControllerComponent(1f).also { old.components.set(it) }
        root.addChild(next)
        animate(0f, 1f, animationSpec = tween(STYLE_FADE_MS)) { value, _ ->
            fadeIn.opacity = value
            fadeOut.opacity = 1f - value
        }
        root.removeChild(old)
        old.destroy(true)
    }

    // Preload the finish scene once the map is up, so arriving there reveals it without a wait.
    val finishSplat = hike.milestones.lastOrNull()?.splat?.asset
    LaunchedEffect(ready, finishSplat) {
        val holder = scene.placeHolder
        if (ready && holder != null && finishSplat != null && revealedPlace == null) loadPlace(scene, holder, finishSplat)
    }

    // Place view: load the splat off the main thread, then rise and fade it in while the map dims.
    val placeReveal = remember(hike.id) { Animatable(0f) }
    LaunchedEffect(ready, revealedPlace?.splat?.asset) {
        if (!ready) return@LaunchedEffect
        val holder = scene.placeHolder ?: return@LaunchedEffect
        val asset = revealedPlace?.splat?.asset
        if (asset == null) {
            // Fade out but keep it loaded: it is usually the preloaded finish, shown again on the next arrival.
            placeReveal.animateTo(0f, tween(PLACE_OUT_MS, easing = EaseInCubic)) { applyPlace(scene, value) }
            return@LaunchedEffect
        }
        if (!loadPlace(scene, holder, asset)) return@LaunchedEffect
        placeReveal.snapTo(0f)
        placeReveal.animateTo(1f, tween(PLACE_IN_MS, easing = EaseOutCubic)) { applyPlace(scene, value) }
    }

    // Move the hiker along the trail as the slider changes.
    LaunchedEffect(ready, position) {
        val hiker = scene.hiker ?: return@LaunchedEffect
        val p = position ?: return@LaunchedEffect
        hiker.components[TransformComponent::class.java]?.setPosition(modelPosition(p, scene.size))
    }
    DisposableEffect(scene) {
        onDispose { scene.root?.destroy(true) }
    }
}

/**
 * Loads [asset] off the main thread into the (hidden) place holder unless it is already there.
 * Returns false when the splat cannot be loaded.
 */
private suspend fun loadPlace(scene: LandscapeScene, holder: Entity, asset: String): Boolean {
    if (scene.placeAsset == asset) return true
    val resource = runCatching {
        withContext(Dispatchers.IO) { GaussianSplattingResource.load(asset, LoadType.FROM_ASSETS) }
    }.getOrNull() ?: return false
    if (scene.placeAsset == asset) return true // loaded meanwhile by the other caller
    scene.place?.let { holder.removeChild(it); it.destroy(true) }
    val entity = Entity().apply {
        components.set(GaussianSplattingComponent().apply { gaussianSplattingResource = resource })
        // The SDK reads SPZ with y down and z forward (measured in the emulator); the
        // files are y up, so turn them half a turn about X to stand upright and face the viewer.
        components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(SPLAT_FLIP_X_DEG, 0f, 0f))
    }
    holder.addChild(entity)
    scene.place = entity
    scene.placeAsset = asset
    return true
}

/** Scale (growing from [LandscapeScene.fromScale]), opacity and yaw of the map; markers counter-rotate to keep facing the viewer. */
private fun applyTransform(scene: LandscapeScene) {
    val root = scene.root ?: return
    val a = scene.appear
    val s = scene.fit * (scene.fromScale + (1f - scene.fromScale) * a)
    root.components[TransformComponent::class.java]?.apply {
        setScaleVector(Vector3(s, s, s))
        setEulerAngles(EulerAngles(LANDSCAPE_TILT_DEG, scene.yawDeg, 0f))
        setPosition(Vector3(0f, -scene.floorY + PLATE_CLEARANCE_M, 0f))
    }
    root.components[OpacityControllerComponent::class.java]?.opacity = a * scene.mapDim
    // Markers keep a constant size on the map, but grow in and shrink away with it: attachment
    // panels don't follow the map's opacity, so on exit they would otherwise linger.
    val inverse = a.coerceAtLeast(MIN_MARKER_SCALE) / s
    scene.markers.forEach { marker ->
        marker.components[TransformComponent::class.java]?.apply {
            setScaleVector(Vector3(inverse, inverse, inverse))
            setEulerAngles(EulerAngles(-LANDSCAPE_TILT_DEG, -scene.yawDeg, 0f))
        }
    }
}

/**
 * Place view at [t] (0..1): the splat rises 4 cm and grows from 85% while fading in, standing
 * just above the map's highest point and facing the viewer; the map dims behind it.
 */
private fun applyPlace(scene: LandscapeScene, t: Float) {
    val holder = scene.placeHolder ?: return
    val s = PLACE_HEIGHT_M * (0.85f + 0.15f * t)
    holder.components[TransformComponent::class.java]?.apply {
        setScaleVector(Vector3(s, s, s))
        // Stand clear of the terrain: a 3D view inside the dimmed map would be hidden by its peaks.
        val base = maxOf(PLACE_BASE_M, scene.size.y * scene.fit + PLACE_GAP_M)
        setPosition(Vector3(0f, -scene.floorY + base + 0.04f * t + PLACE_HEIGHT_M / 2, PLACE_FORWARD_M))
    }
    holder.components[OpacityControllerComponent::class.java]?.opacity = t
    // The credit panel sits under the view at normal size.
    scene.placeCredit?.components[TransformComponent::class.java]?.apply {
        setPosition(Vector3(0f, -0.62f, 0.05f))
        setScaleVector(Vector3(1f / s, 1f / s, 1f / s))
    }
    scene.mapDim = 1f - (1f - MAP_DIM) * t
    applyTransform(scene)
}

/**
 * Yaw that turns the hike's north vector to point away from the viewer (-z). With a
 * right-handed rotation about +y, (x, z) maps to (x cos t + z sin t, -x sin t + z cos t).
 */
private fun northUpYawDeg(hike: Hike): Float =
    180f - Math.toDegrees(atan2(hike.northX.toDouble(), hike.northZ.toDouble())).toFloat()

/** Model-local metres: the landscape GLB is centred on x/z with its bottom face at y = 0. */
private fun modelPosition(p: ModelPoint, size: Vector3) =
    Vector3((p.x - 0.5f) * size.x, p.y * size.y, (p.z - 0.5f) * size.z)

/** Positions a panel on the terrain; [applyTransform] keeps it upright, unscaled and facing the viewer. */
private fun placeMarker(panel: Entity, p: ModelPoint, size: Vector3): Entity {
    panel.components[TransformComponent::class.java]?.setPosition(modelPosition(p, size))
    return panel
}

/**
 * A peach badge on a stem. The panel is centred on its entity, so the content is laid out
 * symmetrically with the stem's foot at the centre, on the terrain point.
 */
@Composable
private fun WaypointMarker(badge: String, onClick: () -> Unit, popover: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(HIT_TARGET_DP.dp).spatialHoverEffect().clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(BADGE_DP.dp)) { drawCircle(color = OlympColors.waypointPeach) }
            Text(text = badge, style = PicoTheme.typography.labelLarge, color = OlympColors.waypointInk)
            popover()
        }
        Canvas(Modifier.size(width = 2.dp, height = STEM_DP.dp)) {
            drawRect(color = OlympColors.trailOutline, alpha = 0.85f)
        }
        Spacer(Modifier.size(HIT_TARGET_DP.dp + STEM_DP.dp))
    }
}

@Composable
private fun HikerMarker() {
    Canvas(Modifier.size(HIKER_DP.dp)) {
        drawCircle(color = OlympColors.trailOutline)
        drawCircle(color = OlympColors.trailBlue, radius = size.minDimension / 2 * 0.72f)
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
) {
    SpatialPopup(
        onDismissRequest = onDismiss,
        popupPositionProvider = rememberSpatialPopupPositionProvider(
            verticalPlacement = VerticalPlacement.above(offset = (-8).dp),
        ),
        defaultMinWidth = 220.dp,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(kindLabel, style = PicoTheme.typography.labelSmall, color = PicoTheme.colorScheme.labelTertiary)
            Text(name, style = PicoTheme.typography.titleMedium, color = PicoTheme.colorScheme.labelPrimary, maxLines = 1)
            elevationM?.let {
                Text(
                    stringResource(R.string.waypoint_elevation, meters(it)),
                    style = PicoTheme.typography.bodyLarge,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
            }
            Text(
                stringResource(R.string.waypoint_distance, km(distanceKm)),
                style = PicoTheme.typography.bodyLarge,
                color = PicoTheme.colorScheme.labelSecondary,
            )
            onViewPlace?.let { Button(onClick = it) { Text(stringResource(R.string.place_view)) } }
        }
    }
}

/** Under the place view: what it shows, the photo credit, and a way out. */
@Composable
private fun PlaceCredit(name: String, credit: PhotoCredit, onClose: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(name, style = PicoTheme.typography.titleSmall, color = PicoTheme.colorScheme.labelPrimary, maxLines = 1)
            Text(
                stringResource(R.string.place_credit, credit.author, credit.license),
                style = PicoTheme.typography.labelSmall,
                color = PicoTheme.colorScheme.labelSecondary,
                maxLines = 1,
            )
        }
        Button(onClick = onClose) { Text(stringResource(R.string.place_back_to_map)) }
    }
}

package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.MilestoneKind
import com.ambientintent.olymp.domain.model.ModelPoint
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.ui.theme.OlympColors
import com.pico.spatial.core.ecs.Entity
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
import kotlin.math.min

// From design-spec.json `trail-landscape.props`, at the 960 dp default volume width.
private const val DESIGN_WIDTH_DP = 960f
private const val FOOTPRINT_DP = 800f
private const val BADGE_DP = 32f
private const val HIT_TARGET_DP = 56f
private const val STEM_DP = 40f
private const val HIKER_DP = 20f
// Degrees about X. 0 keeps the map level, resting flat in the volume like a table model.
private const val LANDSCAPE_TILT_DEG = 0f
// Leave a margin inside the view for the tilted block and the marker stems.
private const val FIT_MARGIN = 0.85f

private const val HIKER_ID = "hiker"
private fun waypointId(index: Int) = "waypoint-$index"

/** Entities created in `SpatialView.initial`; kept so progress changes can move the hiker. */
private class LandscapeScene {
    var root: Entity? = null
    var hiker: Entity? = null
    var size: Vector3 = Vector3.ZERO
}

/**
 * `trail-landscape`: the hike's terrain block (an ECS entity in a [SpatialView]) with
 * waypoint and hiker markers attached as child panels at model-local positions, the
 * pattern Canyon Crosser uses for its trailhead labels.
 */
@Composable
internal fun TrailLandscape(
    mountain: Mountain,
    hike: Hike,
    position: ModelPoint?,
    selectedWaypoint: Int?,
    onSelectWaypoint: (Int) -> Unit,
    onDismissWaypoint: () -> Unit,
    onLoadFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.landscape_accessibility, mountain.name.text(), hike.name.text())
    val scene = remember(hike.id) { LandscapeScene() }
    val size = Vector3(hike.landscapeSizeM[0], hike.landscapeSizeM[1], hike.landscapeSizeM[2])

    BoxWithConstraints(modifier.fillMaxSize().semantics { contentDescription = description }) {
        val scale = maxWidth.value / DESIGN_WIDTH_DP
        SpatialView(
            modifier = Modifier.align(Alignment.Center).size((FOOTPRINT_DP * scale).dp),
            initial = { content, attachments ->
                val model = runCatching { Entity.loadSuspend(uriString = "asset://${hike.landscapeAsset}") }
                    .getOrElse {
                        onLoadFailed()
                        return@SpatialView
                    }
                // The view's local spatial origin is its centre, so its top-left-back corner gives the half-extents.
                val corner = content.convertPosition(Vector3.ZERO, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)
                val fit = FIT_MARGIN * min(2f * abs(corner.x) / size.x, 2f * abs(corner.z) / size.z)

                // root: scaled and tilted; model and markers share its frame (model base centred at the origin).
                val root = Entity()
                root.components[TransformComponent::class.java]?.apply {
                    setScaleVector(Vector3(fit, fit, fit))
                    setEulerAngles(EulerAngles(LANDSCAPE_TILT_DEG, 0f, 0f))
                    setPosition(Vector3(0f, -size.y * fit / 2f, 0f))
                }
                content.addEntity(root)
                root.addChild(model)

                hike.milestones.forEachIndexed { index, milestone ->
                    attachments.entity(waypointId(index))?.let { root.addChild(placeMarker(it, milestone.model, size, fit)) }
                }
                attachments.entity(HIKER_ID)?.let { hiker ->
                    root.addChild(placeMarker(hiker, position ?: hike.route.first(), size, fit))
                    scene.hiker = hiker
                }
                scene.root = root
                scene.size = size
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
                                )
                            }
                        }
                    }
                }
                AttachmentPanel(id = HIKER_ID) { HikerMarker() }
            },
        )
    }

    // Move the hiker along the trail as the slider changes.
    LaunchedEffect(position) {
        val hiker = scene.hiker ?: return@LaunchedEffect
        val p = position ?: return@LaunchedEffect
        hiker.components[TransformComponent::class.java]?.setPosition(modelPosition(p, scene.size))
    }
    DisposableEffect(scene) {
        onDispose { scene.root?.destroy(true) }
    }
}

/** Model-local metres: the landscape GLB is centred on x/z with its bottom face at y = 0. */
private fun modelPosition(p: ModelPoint, size: Vector3) =
    Vector3((p.x - 0.5f) * size.x, p.y * size.y, (p.z - 0.5f) * size.z)

/** Positions a panel on the terrain, undoing the root's scale and tilt so it stays upright and legible. */
private fun placeMarker(panel: Entity, p: ModelPoint, size: Vector3, fit: Float): Entity {
    panel.components[TransformComponent::class.java]?.apply {
        setPosition(modelPosition(p, size))
        setScaleVector(Vector3(1f / fit, 1f / fit, 1f / fit))
        setEulerAngles(EulerAngles(-LANDSCAPE_TILT_DEG, 0f, 0f))
    }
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
        }
    }
}

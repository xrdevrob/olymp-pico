package com.ambientintent.olymp.ui.explore.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.model.style
import com.ambientintent.olymp.domain.usecase.CarouselLayoutUseCase
import com.ambientintent.olymp.ui.theme.OlympColors
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.Resizability
import com.pico.spatial.ui.foundation.content.SpatialModelView
import com.pico.spatial.ui.foundation.content.Source
import com.pico.spatial.ui.foundation.effect3d.scale3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.layout.zOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Fractions of the volume's base plate (the volume width; volumes resize uniformly).
private const val PLATE_FILL = 0.98f
private const val PUCK_FRACTION = 0.27f
// Canyon Crosser floor: each mountain stands on a glass pedestal centred on a hollow ring band.
private const val PEDESTAL_FRACTION = 1.22f // of the puck
private const val BAND_FRACTION = 0.55f // ring band width, of the pedestal
// Stage meshes from tools/build_stage.py (1 unit across); keep these ratios in sync with it.
private const val RING_ASSET = "models/stage-ring.glb"
private const val PEDESTAL_ASSET = "models/stage-pedestal.glb"
private const val RING_INNER_RATIO = 0.518f
private const val RING_HEIGHT_RATIO = 0.006f
private const val PEDESTAL_HEIGHT_RATIO = 0.035f
private const val MIN_SCALE = 0.72f
private const val DRAG_DP_PER_ITEM = 220f
// How far a flick carries: seconds of release velocity added to the drag.
private const val FLING_SECONDS = 0.18f
private const val MIN_OPACITY = 0.8f
// A 3D view at alpha 0 is dropped and reloads when shown again; hidden models sit just above it.
private const val KEEP_ALIVE_ALPHA = 0.02f

private fun Modifier.keepAliveAlpha(alpha: Float) = alpha(alpha.coerceAtLeast(KEEP_ALIVE_ALPHA))

private val SettleSpring = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow)

/**
 * Canyon Crosser–style carousel standing on the volume's base plate: one [SpatialModelView]
 * per mountain, each on a glass pedestal along a hollow ring band sized to the plate. The
 * front item is opaque and full size; the others fade and shrink with depth. Rotation follows a spring that carries drag momentum and settles on the nearest item.
 *
 * [explore] (0..1) morphs the front puck into the landscape: it glides to the centre and grows
 * to plate size while the rest fade, so the hike view can take over seamlessly.
 */
@Composable
internal fun MountainCarousel(
    mountains: List<Mountain>,
    rotation: Int,
    mapStyle: MapStyleId?,
    /** 0..1 visibility for enter/exit and country-switch fades (3D views ignore parent alpha). */
    fade: Float,
    explore: Float,
    /** False while hidden (another country, or under the hike view): no drags or taps. */
    interactive: Boolean,
    onTapItem: (Int) -> Unit,
    onRotateBy: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = remember { CarouselLayoutUseCase(minOpacity = MIN_OPACITY, minScale = MIN_SCALE) }
    val visual = remember { Animatable(rotation.toFloat()) }
    var releaseVelocity by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val description = stringResource(R.string.carousel_accessibility)

    // Settle on the target with the momentum the drag left behind.
    LaunchedEffect(rotation) {
        visual.animateTo(rotation.toFloat(), SettleSpring, initialVelocity = releaseVelocity)
        releaseVelocity = 0f
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = description }
            .pointerInput(rotation, interactive) {
                if (!interactive) return@pointerInput
                val tracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragEnd = {
                        val itemsPerSecond = -tracker.calculateVelocity().x.toDp().value / DRAG_DP_PER_ITEM
                        val target = (visual.value + itemsPerSecond * FLING_SECONDS).roundToInt()
                        releaseVelocity = itemsPerSecond
                        if (target != rotation) {
                            onRotateBy(target - rotation)
                        } else {
                            scope.launch { visual.animateTo(rotation.toFloat(), SettleSpring, itemsPerSecond) }
                        }
                    },
                ) { change, amount ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    scope.launch { visual.snapTo(visual.value - amount.toDp().value / DRAG_DP_PER_ITEM) }
                }
            },
    ) {
        val plate = maxWidth * PLATE_FILL
        val puck = plate * PUCK_FRACTION
        val pedestal = puck * PEDESTAL_FRACTION
        val ring = plate / 2 - pedestal / 2
        val floor = maxHeight / 2 // children are centre-aligned, so +floor reaches the base plate
        // The band is centred on the ring; its mesh's inner radius is RING_INNER_RATIO of the outer.
        val ringOuter = ring + pedestal * BAND_FRACTION / 2
        val ringHeight = ringOuter * 2 * RING_HEIGHT_RATIO

        SpatialModelView(
            Source.assets(RING_ASSET),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = floor - ringHeight / 2)
                .keepAliveAlpha(fade * (1f - explore))
                .size(width = ringOuter * 2, height = ringHeight),
            resizability = Resizability.FitInside,
        )

        val slots = layout(mountains.size, visual.value)
        val front = Math.floorMod(rotation, mountains.size.coerceAtLeast(1))
        // Drawn back to front; keyed so a rotation moves each model instead of reloading it.
        slots.sortedBy { it.z }.forEach { slot -> key(mountains[slot.index].id) {
            val mountain = mountains[slot.index]
            val isFront = slot.index == front
            // The front puck glides to the centre and grows to plate size; the others fade out.
            val glide = if (isFront) 1f - explore else 1f
            val grow = if (isFront) 1f + (plate / puck - 1f) * explore else 1f
            val alpha = slot.opacity * fade * (if (isFront) 1f else 1f - explore)
            // At rest the front sits at full size; while exploring it grows from there to plate size.
            val scale = slot.scale + (grow - 1f)
            val hike = mountain.hike
            val aspect = hike?.let { it.puckSizeM[1] / it.puckSizeM[0] } ?: 0.42f
            val boxHeight = puck * aspect

            // Each mountain stands on its pedestal, which stands on the band.
            val pedestalSize = pedestal * slot.scale
            val pedestalHeight = pedestalSize * PEDESTAL_HEIGHT_RATIO
            val pedestalBase = floor - ringHeight
            SpatialModelView(
                Source.assets(PEDESTAL_ASSET),
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset((slot.x * glide * ring.toPx()).roundToInt(), (pedestalBase - pedestalHeight / 2).roundToPx()) }
                    .zOffset { slot.z * glide * ring.toPx() }
                    .keepAliveAlpha(slot.opacity * fade * (1f - explore))
                    .size(width = pedestalSize, height = pedestalHeight),
                resizability = Resizability.FitInside,
            )
            val standOn = pedestalBase - pedestalHeight * (1f - explore)

            val itemModifier = Modifier
                .align(Alignment.Center)
                .offset { IntOffset((slot.x * glide * ring.toPx()).roundToInt(), (standOn - boxHeight / 2).roundToPx()) }
                .zOffset { slot.z * glide * ring.toPx() }
                .keepAliveAlpha(alpha)
                .size(width = puck, height = boxHeight)
            if (hike != null) {
                SpatialModelView(
                    Source.assets(hike.style(mapStyle).puckAsset),
                    modifier = itemModifier
                        .scale3D(scale, NormalizedPoint3D.Bottom)
                        .spatialHoverEffect()
                        .clickable(enabled = interactive && explore == 0f) { onTapItem(slot.index) },
                    resizability = Resizability.FitInside,
                )
            } else {
                PlaceholderPuck(
                    mountain = mountain,
                    modifier = itemModifier
                        .scale3D(slot.scale, NormalizedPoint3D.Bottom)
                        .spatialHoverEffect()
                        .clickable(enabled = interactive && explore == 0f) { onTapItem(slot.index) },
                )
            }
        } }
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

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
import com.pico.spatial.ui.foundation.effect3d.rotate3D
import com.pico.spatial.ui.foundation.effect3d.scale3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.layout.zOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Fractions of the volume's base plate (the volume width; volumes resize uniformly).
private const val PLATE_FILL = 0.98f
private const val PUCK_FRACTION = 0.32f
private const val RIM_MARGIN_DP = 8f
private const val DRAG_DP_PER_ITEM = 220f
// How far a flick carries: seconds of release velocity added to the drag.
private const val FLING_SECONDS = 0.18f
private const val MIN_OPACITY = 0.35f
private val SettleSpring = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow)

/**
 * Canyon Crosser–style carousel standing on the volume's base plate: one [SpatialModelView]
 * per mountain on a ring sized to the plate. The front item is opaque; the others fade with
 * depth. Rotation follows a spring that carries drag momentum and settles on the nearest item.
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
    onTapItem: (Int) -> Unit,
    onRotateBy: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = remember { CarouselLayoutUseCase(minOpacity = MIN_OPACITY) }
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
            .pointerInput(rotation) {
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
        val ring = plate / 2 - puck / 2 - RIM_MARGIN_DP.dp
        val floor = maxHeight / 2 // children are centre-aligned, so +floor reaches the base plate

        Platter(
            Modifier
                .align(Alignment.Center)
                .offset(y = floor)
                .size(plate)
                .alpha(fade * (1f - explore)),
        )

        val slots = layout(mountains.size, visual.value)
        val front = Math.floorMod(rotation, mountains.size.coerceAtLeast(1))
        slots.sortedBy { it.z }.forEach { slot ->
            val mountain = mountains[slot.index]
            val isFront = slot.index == front
            // The front puck glides to the centre and grows to plate size; the others fade out.
            val glide = if (isFront) 1f - explore else 1f
            val grow = if (isFront) 1f + (plate / puck - 1f) * explore else 1f
            val alpha = slot.opacity * fade * (if (isFront) 1f else 1f - explore)
            val hike = mountain.hike
            val aspect = hike?.let { it.puckSizeM[1] / it.puckSizeM[0] } ?: 0.42f
            val boxHeight = puck * aspect
            val itemModifier = Modifier
                .align(Alignment.Center)
                .offset { IntOffset((slot.x * glide * ring.toPx()).roundToInt(), (floor - boxHeight / 2).roundToPx()) }
                .zOffset { slot.z * glide * ring.toPx() }
                .alpha(alpha)
                .size(width = puck, height = boxHeight)
            if (hike != null) {
                SpatialModelView(
                    Source.assets(hike.style(mapStyle).puckAsset),
                    modifier = itemModifier
                        .scale3D(grow, NormalizedPoint3D.Bottom)
                        .spatialHoverEffect()
                        .clickable(enabled = explore == 0f) { onTapItem(slot.index) },
                    resizability = Resizability.FitInside,
                )
            } else {
                PlaceholderPuck(
                    mountain = mountain,
                    modifier = itemModifier
                        .spatialHoverEffect()
                        .clickable(enabled = explore == 0f) { onTapItem(slot.index) },
                )
            }
        }
    }
}

/** The ring's footprint on the base plate: a soft disc with a fine rim. */
@Composable
private fun Platter(modifier: Modifier) {
    Canvas(modifier.rotate3D(90f, RotationAxis3D.X)) {
        drawCircle(color = OlympColors.platterSlate)
        drawCircle(color = OlympColors.trailOutline, alpha = 0.25f, style = Stroke(width = 1.5.dp.toPx()))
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

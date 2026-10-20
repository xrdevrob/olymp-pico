package com.ambientintent.olymp.ui.explore.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.layout.zOffset
import kotlin.math.roundToInt

// Dimensions from design-spec.json `mountain-carousel.props`, at the 960 dp default volume width.
private const val DESIGN_WIDTH_DP = 960f
private const val RING_RADIUS_DP = 300f
private const val ITEM_SIZE_DP = 220f
// Negative about X tips the top edge toward the viewer (verified in the PICO Emulator).
private const val ITEM_TILT_DEG = -24f
private const val PLATTER_DIAMETER_DP = 820f
private const val PLATTER_CENTER_Y_FRACTION = 0.52f
private const val DRAG_DP_PER_ITEM = 200f
private val SnapEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/**
 * Canyon Crosser–style carousel: one [SpatialModelView] per mountain on a horizontal ring
 * resting on a round platter. The front item is opaque; the others fade with depth.
 */
@Composable
internal fun MountainCarousel(
    mountains: List<Mountain>,
    rotation: Int,
    mapStyle: MapStyleId?,
    /** 0..1 visibility for enter/exit and country-switch fades (3D views ignore parent alpha). */
    fade: Float,
    onTapItem: (Int) -> Unit,
    onRotateBy: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = remember { CarouselLayoutUseCase() }
    var dragDp by remember { mutableFloatStateOf(0f) }
    val animated by animateFloatAsState(
        targetValue = rotation.toFloat(),
        animationSpec = tween(durationMillis = 450, easing = SnapEasing),
        label = "carousel-rotation",
    )
    val description = stringResource(R.string.carousel_accessibility)

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val steps = CarouselLayoutUseCase.snap(-dragDp / DRAG_DP_PER_ITEM)
                        dragDp = 0f
                        if (steps != 0) onRotateBy(steps)
                    },
                    onDragCancel = { dragDp = 0f },
                ) { _, amount -> dragDp += amount.toDp().value }
            },
    ) {
        // Volumes resize uniformly, so every dimension scales with the surface width.
        val scale = maxWidth.value / DESIGN_WIDTH_DP
        fun d(v: Float): Dp = (v * scale).dp
        val platterCenterY = maxHeight * PLATTER_CENTER_Y_FRACTION - maxHeight / 2

        Platter(
            Modifier
                .align(Alignment.Center)
                .alpha(fade)
                .offset(y = platterCenterY)
                .size(d(PLATTER_DIAMETER_DP)),
        )

        val slots = layout(mountains.size, animated - dragDp / DRAG_DP_PER_ITEM)
        slots.sortedBy { it.z }.forEach { slot ->
            val mountain = mountains[slot.index]
            val itemModifier = Modifier
                .align(Alignment.Center)
                // Puck bases rest on the platter plane.
                .offset { IntOffset((slot.x * d(RING_RADIUS_DP).toPx()).roundToInt(), (platterCenterY - d(ITEM_SIZE_DP) / 2).roundToPx()) }
                .zOffset { slot.z * d(RING_RADIUS_DP).toPx() }
                .alpha(slot.opacity * fade)
                .size(d(ITEM_SIZE_DP))
            val hike = mountain.hike
            if (hike != null) {
                SpatialModelView(
                    Source.assets(hike.style(mapStyle).puckAsset),
                    modifier = itemModifier
                        .rotate3D(ITEM_TILT_DEG, RotationAxis3D.X)
                        .spatialHoverEffect()
                        .clickable { onTapItem(slot.index) },
                    resizability = Resizability.FitInside,
                )
            } else {
                PlaceholderPuck(
                    mountain = mountain,
                    modifier = itemModifier
                        .spatialHoverEffect()
                        .clickable { onTapItem(slot.index) },
                )
            }
        }
    }
}

@Composable
private fun Platter(modifier: Modifier) {
    // A flat disc lying in the ring plane.
    Canvas(modifier.rotate3D(90f, RotationAxis3D.X)) {
        drawCircle(color = OlympColors.platterSlate)
    }
}

/** Mountains without terrain yet: a flat disc with a dashed rim carrying the mountain's name. */
@Composable
private fun PlaceholderPuck(mountain: Mountain, modifier: Modifier) {
    val label = stringResource(R.string.carousel_placeholder_puck)
    Box(modifier.semantics { contentDescription = label }, contentAlignment = Alignment.BottomCenter) {
        // A disc seen from above at the puck tilt, drawn as an ellipse in the item's plane.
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

package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clip
import com.pico.spatial.ui.foundation.haptic.controllerHapticFeedback
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.MilestoneKind
import com.ambientintent.olymp.domain.usecase.ProfileGradeUseCase
import com.ambientintent.olymp.domain.usecase.ProfileGradeUseCase.Steepness
import com.ambientintent.olymp.ui.theme.OlympColors
import com.pico.spatial.ui.design.PicoTheme

/**
 * Elevation profile of the hike, coloured by steepness, with waypoint ticks and the current
 * position. Tapping or dragging scrubs the hiker along the trail.
 */
@Composable
internal fun ElevationProfile(
    hike: Hike,
    fraction: Float,
    onScrub: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val segments = remember(hike.id) { ProfileGradeUseCase()(hike) }
    val minElevation = remember(hike.id) { hike.profile.minOf { it.elevationM } }
    val maxElevation = remember(hike.id) { hike.profile.maxOf { it.elevationM } }
    val label = stringResource(R.string.profile_accessibility)
    val baseline = PicoTheme.colorScheme.dividerLine
    val marker = PicoTheme.colorScheme.labelPrimary
    val total = hike.distanceKm.toFloat().coerceAtLeast(0.001f)

    val position = stringResource(R.string.profile_position, km(fraction.toDouble() * hike.distanceKm), km(hike.distanceKm))
    // The ends are inset so the start dot and the hiker at the finish are drawn whole, not cut by the
    // surface's rounded clip; a touch maps onto the same inset line.
    val insetPx = with(LocalDensity.current) { PROFILE_INSET_DP.dp.toPx() }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .semantics {
                contentDescription = label
                stateDescription = position
            }
            .scrubSurface(hike.id) { x, width -> onScrub(((x - insetPx) / (width - 2 * insetPx)).coerceIn(0f, 1f)) },
    ) {
        val top = 6.dp.toPx()
        val bottom = size.height - 2.dp.toPx()
        val range = (maxElevation - minElevation).coerceAtLeast(1)
        val left = insetPx
        val span = size.width - 2 * insetPx
        fun x(km: Double) = left + (km / total * span).toFloat()
        fun y(m: Int) = bottom - (m - minElevation).toFloat() / range * (bottom - top)
        fun y(km: Double): Float {
            val p = hike.profile
            // The hike's distance can run a hair past the last sample: beyond it, use the last segment.
            val i = p.indexOfFirst { it.distanceKm >= km }.let { if (it < 0) p.lastIndex else it.coerceAtLeast(1) }
            val a = p[i - 1]
            val b = p[i]
            val t = if (b.distanceKm > a.distanceKm) ((km - a.distanceKm) / (b.distanceKm - a.distanceKm)).toFloat() else 0f
            return y(a.elevationM) + (y(b.elevationM) - y(a.elevationM)) * t.coerceIn(0f, 1f)
        }

        drawLine(baseline, Offset(left, bottom), Offset(left + span, bottom), strokeWidth = 1.dp.toPx())
        // Filled area, one coloured slice per segment, then the line on top.
        segments.forEach { s ->
            val color = s.steepness.color()
            val area = Path().apply {
                moveTo(x(s.fromKm), bottom)
                lineTo(x(s.fromKm), y(s.fromKm))
                lineTo(x(s.toKm), y(s.toKm))
                lineTo(x(s.toKm), bottom)
                close()
            }
            drawPath(area, color.copy(alpha = 0.16f))
            drawLine(color, Offset(x(s.fromKm), y(s.fromKm)), Offset(x(s.toKm), y(s.toKm)), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        }
        // Waypoints: small ticks above the line.
        hike.milestones.forEach { m ->
            val mx = x(m.distanceKm)
            val my = y(m.distanceKm)
            val r = if (m.kind == MilestoneKind.Waypoint) 3.dp.toPx() else 4.dp.toPx()
            drawCircle(OlympColors.waypointPeach, radius = r, center = Offset(mx, my - 7.dp.toPx()))
            // A thin darker rim, so the pale peach holds against the light glass.
            drawCircle(OlympColors.peachText, radius = r, center = Offset(mx, my - 7.dp.toPx()), style = Stroke(1.dp.toPx()))
        }
        // Current position.
        val px = left + fraction * span
        val pkm = (fraction * total).toDouble()
        drawLine(marker.copy(alpha = 0.5f), Offset(px, top), Offset(px, bottom), strokeWidth = 1.dp.toPx())
        drawCircle(OlympColors.trailOutline, radius = 6.dp.toPx(), center = Offset(px, y(pkm)))
        drawCircle(OlympColors.trailBlue, radius = 4.dp.toPx(), center = Offset(px, y(pkm)))
    }
}

/**
 * A canvas that is tapped or dragged along to pick a point (the elevation profile, the daylight
 * curve): it highlights under the gaze or ray like the bar's buttons, and a press gives the built-in
 * press feedback and a controller pulse. [onPosition] gets the x of the touch and the surface width,
 * and is always the latest one passed, so a changed callback is never missed.
 */
@Composable
internal fun Modifier.scrubSurface(key: Any, onPosition: (x: Float, width: Float) -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val currentOnPosition by rememberUpdatedState(onPosition)
    return this
        .clip(RoundedCornerShape(12.dp))
        .spatialHoverEffect()
        .indication(interaction, LocalIndication.current)
        .controllerHapticFeedback(interactionSource = interaction)
        .pointerInput(key) {
            detectTapGestures(
                onPress = { offset ->
                    val press = PressInteraction.Press(offset)
                    interaction.emit(press)
                    interaction.emit(if (tryAwaitRelease()) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                },
                onTap = { currentOnPosition(it.x, size.width.toFloat()) },
            )
        }
        .pointerInput(key) {
            detectHorizontalDragGestures { change, _ -> currentOnPosition(change.position.x, size.width.toFloat()) }
        }
}

private const val PROFILE_INSET_DP = 10f

private fun Steepness.color(): Color = when (this) {
    Steepness.Gentle -> OlympColors.gradeGentle
    Steepness.Moderate -> OlympColors.gradeModerate
    Steepness.Steep -> OlympColors.gradeSteep
}

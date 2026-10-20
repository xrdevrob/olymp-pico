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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

    Canvas(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .semantics { contentDescription = label }
            .pointerInput(hike.id) { detectTapGestures { onScrub((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(hike.id) {
                detectHorizontalDragGestures { change, _ -> onScrub((change.position.x / size.width).coerceIn(0f, 1f)) }
            },
    ) {
        val top = 6.dp.toPx()
        val bottom = size.height - 2.dp.toPx()
        val range = (maxElevation - minElevation).coerceAtLeast(1)
        fun x(km: Double) = (km / total * size.width).toFloat()
        fun y(m: Int) = bottom - (m - minElevation).toFloat() / range * (bottom - top)
        fun y(km: Double): Float {
            val p = hike.profile
            val i = p.indexOfFirst { it.distanceKm >= km }.let { if (it <= 0) 1 else it }
            val a = p[i - 1]
            val b = p[i]
            val t = if (b.distanceKm > a.distanceKm) ((km - a.distanceKm) / (b.distanceKm - a.distanceKm)).toFloat() else 0f
            return y(a.elevationM) + (y(b.elevationM) - y(a.elevationM)) * t.coerceIn(0f, 1f)
        }

        drawLine(baseline, Offset(0f, bottom), Offset(size.width, bottom), strokeWidth = 1.dp.toPx())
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
            drawPath(area, color.copy(alpha = 0.28f))
            drawLine(color, Offset(x(s.fromKm), y(s.fromKm)), Offset(x(s.toKm), y(s.toKm)), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        }
        // Waypoints: small ticks above the line.
        hike.milestones.forEach { m ->
            val mx = x(m.distanceKm)
            val my = y(m.distanceKm)
            val r = if (m.kind == MilestoneKind.Waypoint) 3.dp.toPx() else 4.dp.toPx()
            drawCircle(OlympColors.waypointPeach, radius = r, center = Offset(mx, my - 7.dp.toPx()))
        }
        // Current position.
        val px = fraction * size.width
        val pkm = (fraction * total).toDouble()
        drawLine(marker.copy(alpha = 0.5f), Offset(px, top), Offset(px, bottom), strokeWidth = 1.dp.toPx())
        drawCircle(OlympColors.trailOutline, radius = 6.dp.toPx(), center = Offset(px, y(pkm)))
        drawCircle(OlympColors.trailBlue, radius = 4.dp.toPx(), center = Offset(px, y(pkm)))
        drawCircle(marker.copy(alpha = 0f), radius = 1f, center = Offset(px, y(pkm)), style = Stroke(1f))
    }
}

private fun Steepness.color(): Color = when (this) {
    Steepness.Gentle -> OlympColors.gradeGentle
    Steepness.Moderate -> OlympColors.gradeModerate
    Steepness.Steep -> OlympColors.gradeSteep
}

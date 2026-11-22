package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.usecase.MoonPositionUseCase
import com.ambientintent.olymp.domain.usecase.SunPositionUseCase
import com.ambientintent.olymp.ui.explore.VIEW_HOURS_MAX
import com.ambientintent.olymp.ui.theme.OlympColors
import com.pico.spatial.ui.design.PicoTheme
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private const val SAMPLE_MIN = 20L
private const val CURVE_PAD_DP = 14f // clear of the sun's glow at either end
private val SUN = OlympColors.daylightSun
private val MOON = OlympColors.daylightMoon

/**
 * The sun's height at the trailhead from now to [VIEW_HOURS_MAX] hours ahead, as a curve over the
 * horizon (bright by day, faint below the horizon), with the days marked and sunrise and sunset where
 * it crosses. The hour shown ([hoursAhead]) carries a small sun, or after dark the moon in its phase.
 * Tap or drag along it to show another hour.
 */
@Composable
internal fun DaylightCurve(
    hike: Hike,
    nowMs: Long,
    hoursAhead: Int,
    label: String,
    /** What the hour shown is, read out to accessibility services ("Now", "Sat 07:00"). */
    shownLabel: String,
    onHours: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = remember(hike.id) { runCatching { ZoneId.of(hike.timeZone) }.getOrDefault(ZoneId.of("UTC")) }
    // Recomputed each quarter hour at most: the curve moves slowly.
    val start = nowMs / (15 * 60_000L) * (15 * 60_000L)
    val samples = remember(hike.id, start) {
        val sun = SunPositionUseCase()
        (0..VIEW_HOURS_MAX * 60 / SAMPLE_MIN).map { i ->
            sun(hike.startLat, hike.startLon, Instant.ofEpochMilli(start + i * SAMPLE_MIN * 60_000L)).elevationDeg.toFloat()
        }
    }
    val locale = uiLocale()
    val density = LocalDensity.current.density
    val measurer = rememberTextMeasurer()
    val strong = PicoTheme.colorScheme.labelPrimary
    val faint = PicoTheme.colorScheme.labelTertiary
    val line = PicoTheme.colorScheme.dividerLine
    val small = PicoTheme.typography.labelSmall.copy(color = faint)
    val hours = VIEW_HOURS_MAX.toFloat()
    Canvas(
        modifier
            .fillMaxWidth()
            .height(84.dp)
            .semantics {
                contentDescription = label
                stateDescription = shownLabel
            }
            // The curve is drawn inset by its padding: a touch maps to the hour drawn under it.
            .scrubSurface(hike.id) { x, width ->
                val inset = CURVE_PAD_DP * density
                onHours(((x - inset) / (width - 2 * inset) * hours).roundToInt().coerceIn(0, VIEW_HOURS_MAX))
            },
    ) {
        val pad = CURVE_PAD_DP.dp.toPx()
        val top = pad
        val labels = 18.dp.toPx()
        val bottom = size.height - labels
        // Day above the horizon and night below it are each scaled to their own depth, so the whole
        // curve stays smooth: the day gets more room than the night.
        val maxEl = (samples.maxOrNull() ?: 30f).coerceAtLeast(20f)
        val minEl = (samples.minOrNull() ?: -30f).coerceAtMost(-20f)
        val w = size.width - 2 * pad
        val horizon = top + 0.62f * (bottom - top)
        fun x(h: Float) = pad + h / hours * w
        fun y(el: Float) = if (el >= 0f) horizon - el / maxEl * (horizon - top) else horizon + el / minEl * (bottom - horizon)

        val curve = Path()
        samples.forEachIndexed { i, el ->
            val px = x(i * SAMPLE_MIN / 60f)
            if (i == 0) curve.moveTo(px, y(el)) else curve.lineTo(px, y(el))
        }
        // Day: the curve bright with a soft fill under it; night: the same curve, faint.
        clipRect(bottom = horizon) {
            val fill = Path().apply { addPath(curve); lineTo(x(hours), horizon); lineTo(x(0f), horizon); close() }
            drawPath(fill, strong.copy(alpha = 0.08f))
            drawPath(curve, strong.copy(alpha = 0.9f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        }
        clipRect(top = horizon) {
            drawPath(curve, faint.copy(alpha = 0.6f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
        }
        drawLine(line, Offset(x(0f), horizon), Offset(x(hours), horizon), strokeWidth = 1.dp.toPx())

        // Days: a tick at each midnight, the weekday after it.
        val startTime = ZonedDateTime.ofInstant(Instant.ofEpochMilli(start), zone)
        var midnight = startTime.truncatedTo(ChronoUnit.DAYS).plusDays(1)
        val dayFormat = DateTimeFormatter.ofPattern("EEE", locale)
        while (true) {
            val h = (midnight.toInstant().toEpochMilli() - start) / 3_600_000f
            if (h > hours) break
            drawLine(line, Offset(x(h), top), Offset(x(h), bottom), strokeWidth = 1.dp.toPx())
            drawText(measurer, midnight.format(dayFormat), Offset(x(h) + 4.dp.toPx(), bottom + 2.dp.toPx()), small)
            midnight = midnight.plusDays(1)
        }
        // Sunrise and sunset, where the curve crosses the horizon.
        val clock = DateTimeFormatter.ofPattern("HH:mm", locale)
        for (i in 1 until samples.size) {
            val a = samples[i - 1]
            val b = samples[i]
            if ((a < 0f) == (b < 0f)) continue
            val f = a / (a - b)
            val h = (i - 1 + f) * SAMPLE_MIN / 60f
            val time = ZonedDateTime.ofInstant(Instant.ofEpochMilli(start + (h * 3_600_000).toLong()), zone).format(clock)
            val text = measurer.measure(time, small)
            // Under the horizon on the side the curve leaves empty: after sunrise (rising to the right)
            // and before sunset (falling to the right), so the label never sits on the night stroke.
            val gap = 4.dp.toPx()
            val rising = b > a
            val tx = (if (rising) x(h) + gap else x(h) - gap - text.size.width).coerceIn(0f, size.width - text.size.width)
            drawText(text, topLeft = Offset(tx, horizon + 3.dp.toPx()))
            drawCircle(faint, radius = 2.dp.toPx(), center = Offset(x(h), horizon))
        }

        // The hour shown: a small sun on the curve, or the moon in its phase.
        val sel = hoursAhead.toFloat()
        val index = (sel * 60 / SAMPLE_MIN).roundToInt().coerceIn(0, samples.lastIndex)
        val el = samples[index]
        val center = Offset(x(sel), y(el))
        drawLine(faint.copy(alpha = 0.5f), Offset(center.x, top), Offset(center.x, bottom), strokeWidth = 1.dp.toPx())
        if (el >= 0f) {
            drawCircle(SUN.copy(alpha = 0.25f), radius = 13.dp.toPx(), center = center)
            drawCircle(SUN, radius = 7.dp.toPx(), center = center)
        } else {
            val m = MoonPositionUseCase()(hike.startLat, hike.startLon, Instant.ofEpochMilli(start + (sel * 3_600_000).toLong()))
            val r = 7.dp.toPx()
            val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, r)) }
            // The dark part, as a disc shifted towards the unlit side (lit on the right while waxing, from the north).
            val shift = 2 * r * m.illuminated.toFloat() * if (m.waxing) -1f else 1f
            val shadow = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(center.x + shift, center.y), r)) }
            val lit = if (m.illuminated > 0.97) disc else Path().apply { op(disc, shadow, PathOperation.Difference) }
            drawCircle(MOON.copy(alpha = 0.18f), radius = r, center = center)
            drawPath(lit, MOON)
        }
    }
}

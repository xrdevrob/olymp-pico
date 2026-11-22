package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Forecast
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.model.WeatherKind
import com.ambientintent.olymp.domain.usecase.MoonPositionUseCase
import com.ambientintent.olymp.domain.usecase.SunPositionUseCase.Daylight
import com.ambientintent.olymp.ui.explore.VIEW_HOURS_MAX
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private const val WHEN_MIN_DP = 128f

internal fun WeatherKind.icon() = when (this) {
    WeatherKind.Clear -> R.drawable.ic_weather_clear
    WeatherKind.Clouds -> R.drawable.ic_weather_clouds
    WeatherKind.Rain -> R.drawable.ic_weather_rain
    WeatherKind.Snow -> R.drawable.ic_weather_snow
    WeatherKind.Wind -> R.drawable.ic_weather_wind
}

private fun WeatherKind.label() = when (this) {
    WeatherKind.Clear -> R.string.weather_clear
    WeatherKind.Clouds -> R.string.weather_clouds
    WeatherKind.Rain -> R.string.weather_rain
    WeatherKind.Snow -> R.string.weather_snow
    WeatherKind.Wind -> R.string.weather_wind
}

private fun Daylight.label() = when (this) {
    Daylight.Day -> R.string.daylight_day
    Daylight.GoldenHour -> R.string.daylight_golden
    Daylight.Twilight -> R.string.daylight_twilight
    Daylight.Night -> R.string.daylight_night
}

/**
 * The weather ornament (the hike's Weather tab): the conditions at the trailhead for the hour shown,
 * a slider from now to [VIEW_HOURS_MAX] hours ahead, and what they mean on the trail. Moving the slider
 * shows that hour on the map: its daylight, and the weather forecast for it. Nothing here is made up.
 */
@Composable
internal fun WeatherStrip(
    mountain: Mountain,
    hike: Hike,
    forecast: Forecast?,
    viewTimeMs: Long?,
    compact: Boolean,
    onBack: () -> Unit,
    onViewHours: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val time = viewTimeMs?.let(Instant::ofEpochMilli) ?: SunClock.now()
    val reading = forecast?.let { f -> viewTimeMs?.let(f::at) ?: f.current }
    val zone = runCatching { ZoneId.of(hike.timeZone) }.getOrDefault(ZoneId.of("UTC"))
    val daylight = hike.sunAt(time).daylight
    val dark = daylight == Daylight.Night || daylight == Daylight.Twilight
    val shown = whenLabel(time, zone, now = viewTimeMs == null)
    Column(
        modifier.width(if (compact) BAR_COMPACT_DP.dp else BAR_DP.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            IconButton(colors = OlympButtons.iconColors(), onClick = onBack) {
                Icon(painter = painterResource(R.drawable.ic_arrow_left), contentDescription = stringResource(R.string.back_to_mountains))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.strip_hike_name, mountain.name.text(), hike.name.text()),
                    style = PicoTheme.typography.titleMedium,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.weather_title),
                    style = PicoTheme.typography.labelSmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                )
            }
            // The hour shown, large and quiet: the sky's icon, the temperature, the weather and when, held
            // together as one group at the right. Offline there is no reading: no sky icon either (a cloud
            // read as cloudy weather).
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            reading?.kind?.let { kind ->
                val icon = if (kind == WeatherKind.Clear && dark) R.drawable.ic_weather_night else kind.icon()
                Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(30.dp), tint = PicoTheme.colorScheme.labelPrimary)
            }
            reading?.let {
                Text(
                    stringResource(R.string.weather_degrees, Math.round(it.temperatureC).toInt()),
                    style = PicoTheme.typography.headlineSmall,
                    color = PicoTheme.colorScheme.labelPrimary,
                )
            }
            // Wide enough for "Sat 18:00 · Twilight", so scrubbing the hour does not shift the temperature.
            Column(Modifier.widthIn(min = WHEN_MIN_DP.dp), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    reading?.let { stringResource(it.kind.label()) } ?: stringResource(R.string.time_no_weather),
                    style = PicoTheme.typography.titleSmall,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                )
                Text(
                    stringResource(R.string.weather_when, shown, stringResource(daylight.label())),
                    style = PicoTheme.typography.labelSmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                )
            }
            }
        }
        // The next two days: the sun's curve over the horizon, scrubbed to show another hour.
        val nowMs = System.currentTimeMillis()
        val hoursAhead = viewTimeMs?.let { ((it - nowMs) / 3_600_000.0).roundToInt().coerceIn(0, VIEW_HOURS_MAX) } ?: 0
        DaylightCurve(
            hike = hike,
            nowMs = nowMs,
            hoursAhead = hoursAhead,
            label = stringResource(R.string.time_slider),
            shownLabel = shown,
            onHours = { if (it != hoursAhead) onViewHours(it) },
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        // What the weather means for the walk, on a line of its own so it is never cut; then, quieter,
        // the wind and the moon, and the source.
        Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                reading?.let { conditionNote(hike, it.kind, dark) } ?: stringResource(R.string.weather_unavailable),
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val moon = MoonPositionUseCase()(hike.startLat, hike.startLon, time)
                val parts = listOfNotNull(
                    reading?.let { stringResource(R.string.weather_wind_line, stringResource(R.string.weather_wind_speed, Math.round(it.windKmh).toInt()), stringResource(compassPoint(it.windFromDeg))) },
                    stringResource(R.string.weather_moon, Math.round(moon.illuminated * 100).toInt()),
                )
                Text(
                    parts.joinToString("  ·  "),
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (reading != null) {
                    Text(stringResource(R.string.weather_source), style = PicoTheme.typography.labelSmall, color = PicoTheme.colorScheme.labelTertiary, maxLines = 1)
                }
            }
        }
    }
}

/** "Now", or the hour shown in the trailhead's time ("Sun 07:00"). */
@Composable
private fun whenLabel(time: Instant, zone: ZoneId, now: Boolean): String {
    val locale = uiLocale()
    return if (now) stringResource(R.string.time_now) else ZonedDateTime.ofInstant(time, zone).format(DateTimeFormatter.ofPattern("EEE HH:mm", locale))
}

/** What [kind] of weather means on [hike] ([dark]: after sunset): snow names its season, wind its lifts. */
@Composable
private fun conditionNote(hike: Hike, kind: WeatherKind, dark: Boolean): String = when (kind) {
    WeatherKind.Clear -> stringResource(if (dark) R.string.weather_note_clear_night else R.string.weather_note_clear)
    WeatherKind.Clouds -> stringResource(R.string.weather_note_clouds)
    WeatherKind.Rain -> stringResource(R.string.weather_note_rain)
    WeatherKind.Snow -> hike.facts?.bestMonths?.takeIf { it.isNotEmpty() && it.size < 12 }
        ?.let { stringResource(R.string.weather_note_snow, months(it)) }
        ?: stringResource(R.string.weather_note_snow_any)
    WeatherKind.Wind -> stringResource(if (hike.facts?.lift != null) R.string.weather_note_wind_lift else R.string.weather_note_wind)
}

/** The nearest of the eight compass points to [deg] (clockwise from north). */
private fun compassPoint(deg: Double): Int {
    val points = listOf(
        R.string.compass_n, R.string.compass_ne, R.string.compass_e, R.string.compass_se,
        R.string.compass_s, R.string.compass_sw, R.string.compass_w, R.string.compass_nw,
    )
    return points[Math.floorMod(Math.round(deg / 45.0).toInt(), 8)]
}

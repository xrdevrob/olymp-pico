package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.MapStyle
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.model.WeatherKind
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text

/**
 * `control-strip` content: back, hike title, stats, and the elevation profile (the progress control).
 * Hosted in the volume's bar by the screen. The Terrain | Satellite toggle only
 * appears for hikes that have both styles (design-spec `style-toggle.bindings.hidden`).
 */
@Composable
internal fun ControlStrip(
    mountain: Mountain,
    hike: Hike,
    style: MapStyle,
    progress: HikeProgressUseCase.Progress,
    compact: Boolean,
    onBack: () -> Unit,
    onProgress: (Float) -> Unit,
    onSelectStyle: (MapStyleId) -> Unit,
    mapRotationDeg: Float,
    onRotateMap: (Float) -> Unit,
    onResetNorth: () -> Unit,
    playing: Boolean,
    onTogglePlay: () -> Unit,
    onOpenPlan: () -> Unit,
    /** Opens the hike's story; null for hikes without one. */
    onOpenStory: (() -> Unit)?,
    /** The diorama's zoom, and a step of it (see [ZoomButtons]). */
    mapZoom: Float = 1f,
    onZoomBy: (Float) -> Unit = {},
    /** Weather over the map, and picking another (see [WeatherButton]). */
    weather: WeatherKind = WeatherKind.Clear,
    onSelectWeather: (WeatherKind) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.width(if (compact) 760.dp else 880.dp).padding(start = 8.dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val backLabel = stringResource(R.string.back_to_mountains)
            IconButton(colors = OlympButtons.iconColors(), onClick = onBack) {
                Icon(painter = painterResource(R.drawable.ic_arrow_left), contentDescription = backLabel)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.strip_hike_name, mountain.name.text(), hike.name.text()),
                    style = PicoTheme.typography.titleMedium,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.strip_region_attribution, mountain.region.text(), style.attribution),
                    style = PicoTheme.typography.labelSmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onOpenStory != null && hike.story != null) {
                Button(colors = OlympButtons.colors(), onClick = onOpenStory) { Text(hike.story.title.text(), maxLines = 1) }
            }
            val planLabel = stringResource(R.string.plan_open)
            IconButton(colors = OlympButtons.iconColors(), onClick = onOpenPlan) {
                Icon(painter = painterResource(R.drawable.ic_rectangle_list), contentDescription = planLabel)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 20.dp)) {
                StripStat(R.drawable.ic_route, km(hike.distanceKm), R.string.strip_stat_distance_caption, compact)
                StripStat(R.drawable.ic_clock, duration(progress.totalMinutes), R.string.strip_stat_time_caption, compact)
                StripStat(R.drawable.ic_arrow_long_up, meters(hike.ascentM), R.string.strip_stat_ascent_caption, compact)
                StripStat(R.drawable.ic_arrow_long_down, meters(hike.descentM), R.string.strip_stat_descent_caption, compact)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Compass(rotationDeg = mapRotationDeg, onRotate = onRotateMap, onResetNorth = onResetNorth)
            ZoomButtons(zoom = mapZoom, onZoomBy = onZoomBy)
            WeatherButton(hike = hike, shown = weather, onSelect = onSelectWeather)
            val playLabel = stringResource(if (playing) R.string.pause_hike else R.string.play_hike)
            IconButton(colors = OlympButtons.iconColors(), onClick = onTogglePlay) {
                Icon(
                    painter = painterResource(if (playing) R.drawable.ic_player_pause else R.drawable.ic_player_play),
                    contentDescription = playLabel,
                )
            }
            // The profile is the progress control: tap or drag along it to move the hiker.
            ElevationProfile(hike = hike, fraction = progress.fraction, onScrub = onProgress, modifier = Modifier.weight(1f))
            Text(
                text = stringResource(R.string.strip_position, km(progress.distanceKm), meters(progress.elevationM)),
                style = PicoTheme.typography.labelLarge,
                color = PicoTheme.colorScheme.labelSecondary,
                maxLines = 1,
            )
            if (hike.styles.size > 1) {
                StyleToggle(selected = style.id, available = hike.styles.map { it.id }, onSelect = onSelectStyle)
            }
        }
    }
}

/** `style-toggle`: Terrain | Satellite, in the design's order. */
@Composable
private fun StyleToggle(selected: MapStyleId, available: List<MapStyleId>, onSelect: (MapStyleId) -> Unit) {
    // A fixed width keeps the toggle compact so the elevation profile keeps the rest of the row.
    SegmentControl(modifier = Modifier.width(200.dp)) {
        listOf(MapStyleId.Terrain to R.string.style_terrain, MapStyleId.Aerial to R.string.style_aerial)
            .filter { it.first in available }
            .forEach { (id, label) ->
                SegmentItem(
                    selected = selected == id,
                    onClick = { onSelect(id) },
                    title = { Text(stringResource(label)) },
                )
            }
    }
}

@Composable
private fun StripStat(icon: Int, value: String, caption: Int, compact: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                painter = painterResource(icon),
                contentDescription = if (compact) stringResource(caption) else null,
                modifier = Modifier.size(STAT_ICON_DP.dp),
                tint = PicoTheme.colorScheme.labelSecondary,
            )
            Text(value, style = PicoTheme.typography.labelLarge, color = PicoTheme.colorScheme.labelPrimary, maxLines = 1)
        }
        if (!compact) {
            Text(
                stringResource(caption),
                style = PicoTheme.typography.labelSmall,
                color = PicoTheme.colorScheme.labelTertiary,
                maxLines = 1,
            )
        }
    }
}

/** Stat icons in both bars (carousel and hike strip). */
internal const val STAT_ICON_DP = 16f

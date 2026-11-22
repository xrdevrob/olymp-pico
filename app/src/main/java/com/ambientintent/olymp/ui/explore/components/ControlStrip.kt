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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.MapStyle
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text

/**
 * `control-strip` content: back, hike title, stats, and the elevation profile (the progress control).
 * Hosted in the volume's bar by the screen.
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
    /** Read as the compass draws. */
    mapRotationDeg: () -> Float,
    onRotateMap: (Float) -> Unit,
    onResetNorth: () -> Unit,
    /** The hiker walks up the trail on its own; the control beside the compass starts and pauses it. */
    walking: Boolean = false,
    onToggleWalk: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.width(if (compact) BAR_COMPACT_DP.dp else BAR_DP.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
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
                    text = mountain.region.text(),
                    style = PicoTheme.typography.labelSmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else STAT_GAP_DP.dp)) {
                StripStat(R.drawable.ic_route, km(hike.distanceKm), R.string.strip_stat_distance_caption, compact)
                StripStat(R.drawable.ic_clock, duration(progress.totalMinutes), R.string.strip_stat_time_caption, compact)
                StripStat(R.drawable.ic_arrow_long_up, meters(hike.ascentM), R.string.strip_stat_ascent_caption, compact)
                StripStat(R.drawable.ic_arrow_long_down, meters(hike.descentM), R.string.strip_stat_descent_caption, compact)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Compass(rotationDeg = mapRotationDeg, onRotate = onRotateMap, onResetNorth = onResetNorth)
            IconButton(colors = OlympButtons.iconColors(), onClick = onToggleWalk) {
                Icon(
                    painter = painterResource(if (walking) R.drawable.ic_player_pause else R.drawable.ic_player_play),
                    contentDescription = stringResource(if (walking) R.string.walk_pause else R.string.walk_start),
                )
            }
            // The profile is the progress control: tap or drag along it to move the hiker (or press play).
            ElevationProfile(hike = hike, fraction = progress.fraction, onScrub = onProgress, modifier = Modifier.weight(1f))
            // The hiker's place, in a fixed-width column with tabular digits so the profile beside it
            // keeps its width while scrubbing; the map's data credit sits quietly under it.
            Column(Modifier.widthIn(min = POSITION_MIN_DP.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.strip_position, km(progress.distanceKm), meters(progress.elevationM)),
                    style = PicoTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = PicoTheme.colorScheme.labelSecondary,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
                Text(
                    text = style.attribution,
                    style = PicoTheme.typography.labelSmall,
                    color = PicoTheme.colorScheme.labelTertiary,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = ATTRIBUTION_MAX_DP.dp),
                )
            }
        }
    }
}

/** A value over its caption, in the hike strip and the carousel bar; [icon] may be left out (difficulty). */
@Composable
internal fun StripStat(icon: Int?, value: String, caption: Int, compact: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (icon != null) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = if (compact) stringResource(caption) else null,
                    modifier = Modifier.size(STAT_ICON_DP.dp),
                    tint = PicoTheme.colorScheme.labelSecondary,
                )
            }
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

/** Gap between stat columns in both bars (carousel and hike strip). */
internal const val STAT_GAP_DP = 16f
private const val POSITION_MIN_DP = 132f
private const val ATTRIBUTION_MAX_DP = 200f

/** Stat icons in both bars (carousel and hike strip). */
internal const val STAT_ICON_DP = 16f

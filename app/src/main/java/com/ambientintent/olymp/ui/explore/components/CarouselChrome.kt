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
import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text

/** `country-toggle`: Switzerland | China | Japan. */
@Composable
internal fun CountryToggle(country: Country, onSelect: (Country) -> Unit, modifier: Modifier = Modifier) {
    SegmentControl(modifier = modifier) {
        SegmentItem(
            selected = country == Country.Switzerland,
            onClick = { onSelect(Country.Switzerland) },
            title = { Text(stringResource(R.string.country_switzerland)) },
        )
        SegmentItem(
            selected = country == Country.China,
            onClick = { onSelect(Country.China) },
            title = { Text(stringResource(R.string.country_china)) },
        )
        SegmentItem(
            selected = country == Country.Japan,
            onClick = { onSelect(Country.Japan) },
            title = { Text(stringResource(R.string.country_japan)) },
        )
    }
}

/**
 * `carousel-caption`, hosted in the window `Toolbar` at the front of the volume so it reads on
 * glass: country, the front mountain and its featured hike. Tapping the front mountain explores it
 * and tapping another brings it to the front, so the bar carries no Explore button or pager.
 */
@Composable
internal fun CarouselBar(
    country: Country,
    onSelectCountry: (Country) -> Unit,
    mountain: Mountain,
    onOpenSettings: () -> Unit,
    /** Summit passport: this mountain's hike was walked to the finish. */
    summited: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.width(960.dp).padding(start = 12.dp, end = 24.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Settings: the language, the tour again, and the credits.
        val settingsLabel = stringResource(R.string.settings_open)
        IconButton(colors = OlympButtons.iconColors(), onClick = onOpenSettings) {
            Icon(painter = painterResource(R.drawable.ic_settings), contentDescription = settingsLabel)
        }
        CountryToggle(country = country, onSelect = onSelectCountry, modifier = Modifier.width(300.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = mountain.name.text(),
                    style = PicoTheme.typography.headlineSmall,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (summited) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check_circle_fill),
                        contentDescription = stringResource(R.string.passport_stamped),
                        modifier = Modifier.size(20.dp),
                        tint = PicoTheme.colorScheme.passable,
                    )
                }
            }
            Text(
                // A mountain with a story says so: it is the way into what the place means.
                text = stringResource(R.string.carousel_mountain_meta, mountain.region.text(), meters(mountain.summitM)) +
                    (mountain.hike?.story?.let { stringResource(R.string.carousel_story, it.title.text()) } ?: ""),
                style = PicoTheme.typography.bodyMedium,
                color = PicoTheme.colorScheme.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val hike = mountain.hike
            if (hike != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = hike.name.text(),
                        style = PicoTheme.typography.titleSmall,
                        color = PicoTheme.colorScheme.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Stat(R.drawable.ic_route, km(hike.distanceKm), R.string.strip_stat_distance_caption)
                    Stat(R.drawable.ic_arrow_long_up, meters(hike.ascentM), R.string.strip_stat_ascent_caption)
                    Stat(R.drawable.ic_arrow_long_down, meters(hike.descentM), R.string.strip_stat_descent_caption)
                    hike.facts?.let {
                        Text(it.difficulty, style = PicoTheme.typography.labelLarge, color = PicoTheme.colorScheme.labelPrimary, maxLines = 1)
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.carousel_terrain_pending),
                    style = PicoTheme.typography.labelLarge,
                    color = PicoTheme.colorScheme.labelTertiary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun Stat(icon: Int, value: String, caption: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(caption),
            modifier = Modifier.size(STAT_ICON_DP.dp),
            tint = PicoTheme.colorScheme.labelSecondary,
        )
        Text(text = value, style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary, maxLines = 1)
    }
}

package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
 * glass: settings and country on the left; the front mountain and its featured hike on the right,
 * laid out like the hike strip (a two-line title, then captioned stats). Tapping the front mountain
 * explores it and tapping another brings it to the front, so the bar carries no Explore button or pager.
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
        modifier.width(1000.dp).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Settings: the language, the tour again, and the credits.
        val settingsLabel = stringResource(R.string.settings_open)
        IconButton(colors = OlympButtons.iconColors(), onClick = onOpenSettings) {
            Icon(painter = painterResource(R.drawable.ic_settings), contentDescription = settingsLabel)
        }
        CountryToggle(country = country, onSelect = onSelectCountry, modifier = Modifier.width(300.dp))
        Spacer(Modifier.width(8.dp))
        val hike = mountain.hike
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = mountain.name.text(),
                    style = PicoTheme.typography.titleMedium,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (summited) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check_circle_fill),
                        contentDescription = stringResource(R.string.passport_stamped),
                        modifier = Modifier.size(STAT_ICON_DP.dp),
                        tint = PicoTheme.colorScheme.passable,
                    )
                }
            }
            Text(
                text = if (hike != null) {
                    stringResource(R.string.carousel_hike_meta, hike.name.text(), mountain.region.text(), meters(mountain.summitM))
                } else {
                    stringResource(R.string.carousel_mountain_meta, mountain.region.text(), meters(mountain.summitM))
                },
                style = PicoTheme.typography.labelSmall,
                color = PicoTheme.colorScheme.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (hike != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StripStat(R.drawable.ic_route, km(hike.distanceKm), R.string.strip_stat_distance_caption, compact = false)
                StripStat(R.drawable.ic_arrow_long_up, meters(hike.ascentM), R.string.strip_stat_ascent_caption, compact = false)
                StripStat(R.drawable.ic_arrow_long_down, meters(hike.descentM), R.string.strip_stat_descent_caption, compact = false)
                hike.facts?.let { StripStat(null, it.difficulty, R.string.plan_grade, compact = false) }
            }
        } else {
            Text(
                text = stringResource(R.string.carousel_placeholder_puck),
                style = PicoTheme.typography.labelLarge,
                color = PicoTheme.colorScheme.labelTertiary,
                maxLines = 1,
            )
        }
    }
}

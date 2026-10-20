package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.Mountain
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PageControl
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text

/** `country-toggle`: Switzerland | China. */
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
    }
}

/** `carousel-caption`: the front mountain, its featured hike, the pager and Explore. */
@Composable
internal fun CarouselCaption(
    mountain: Mountain,
    index: Int,
    count: Int,
    onSelectIndex: (Int) -> Unit,
    onExplore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = mountain.name.text(),
            style = PicoTheme.typography.displaySmall,
            color = PicoTheme.colorScheme.labelPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            text = stringResource(R.string.carousel_mountain_meta, mountain.region.text(), meters(mountain.summitM)),
            style = PicoTheme.typography.bodyLarge,
            color = PicoTheme.colorScheme.labelSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        val hike = mountain.hike
        if (hike != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = hike.name.text(),
                    style = PicoTheme.typography.titleMedium,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Stat(R.drawable.ic_route, km(hike.distanceKm))
                Stat(R.drawable.ic_arrow_long_up, meters(hike.ascentM))
            }
        } else {
            mountain.plannedHike?.let {
                Text(
                    text = stringResource(R.string.carousel_featured_hike, it.text()),
                    style = PicoTheme.typography.bodyLarge,
                    color = PicoTheme.colorScheme.labelSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
            Text(
                text = stringResource(R.string.carousel_terrain_pending),
                style = PicoTheme.typography.labelLarge,
                color = PicoTheme.colorScheme.labelTertiary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        PageControl(currentIndex = index, onClickAction = onSelectIndex, totalDots = count)
        Button(onClick = onExplore, enabled = hike != null) {
            Text(stringResource(R.string.carousel_explore_hike))
        }
    }
}

@Composable
private fun Stat(icon: Int, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = PicoTheme.colorScheme.labelSecondary,
        )
        Text(
            text = value,
            style = PicoTheme.typography.bodyLarge,
            color = PicoTheme.colorScheme.labelSecondary,
            maxLines = 1,
        )
    }
}

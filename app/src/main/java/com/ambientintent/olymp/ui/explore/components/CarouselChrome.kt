package com.ambientintent.olymp.ui.explore.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.ambientintent.olymp.ui.theme.OlympColors
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text

private const val DETAILS_FADE_MS = 150

/** `country-toggle`: Switzerland | China | Japan. */
@Composable
internal fun CountryToggle(country: Country, onSelect: (Country) -> Unit, modifier: Modifier = Modifier) {
    SegmentControl(modifier = modifier) {
        SegmentItem(
            selected = country == Country.Switzerland,
            onClick = { onSelect(Country.Switzerland) },
            title = { Text(stringResource(R.string.country_switzerland), maxLines = 1) },
        )
        SegmentItem(
            selected = country == Country.China,
            onClick = { onSelect(Country.China) },
            title = { Text(stringResource(R.string.country_china), maxLines = 1) },
        )
        SegmentItem(
            selected = country == Country.Japan,
            onClick = { onSelect(Country.Japan) },
            title = { Text(stringResource(R.string.country_japan), maxLines = 1) },
        )
    }
}

/**
 * `carousel-bar` content, in the glass bar below the volume: settings and country on the left; the
 * front mountain and its featured hike on the right, laid out like the hike strip (a two-line title,
 * then captioned stats). Tapping the front mountain explores it and tapping another brings it to the
 * front, so the bar carries no Explore button or pager. It fits inside the volume's default 960 dp
 * width (the bar is cut at the volume's sides); in a [compact] volume the stats give way to the title.
 */
@Composable
internal fun CarouselBar(
    country: Country,
    onSelectCountry: (Country) -> Unit,
    mountain: Mountain,
    onOpenSettings: () -> Unit,
    /** Summit passport: this mountain's hike was walked to the finish. */
    summited: Boolean = false,
    /** A hike has been opened before; until then the front mountain's line says how to open one. */
    explored: Boolean = true,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.width(if (compact) BAR_COMPACT_DP.dp else CAROUSEL_BAR_DP.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Settings: the language, the tour again, and the credits.
        val settingsLabel = stringResource(R.string.settings_open)
        IconButton(colors = OlympButtons.iconColors(), onClick = onOpenSettings) {
            Icon(painter = painterResource(R.drawable.ic_settings), contentDescription = settingsLabel)
        }
        // "Switzerland" needs the full 300 dp; narrower, it wraps. Two-character Chinese names need far less.
        CountryToggle(country = country, onSelect = onSelectCountry, modifier = Modifier.width(if (isChinese()) 228.dp else 300.dp))
        // Turning the ring crossfades the front mountain's name, hike and stats.
        AnimatedContent(
            targetState = mountain to summited,
            transitionSpec = { fadeIn(tween(DETAILS_FADE_MS)) togetherWith fadeOut(tween(DETAILS_FADE_MS)) using SizeTransform(clip = false) { _, _ -> snap() } },
            contentKey = { it.first.id },
            modifier = Modifier.weight(1f),
            label = "carousel-details",
        ) { (shown, summited) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val hike = shown.hike
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = shown.name.text(),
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
                                tint = OlympColors.summitGold,
                            )
                        }
                    }
                    // Opening a hike is a pinch on the front mountain, with no button for it: until the
                    // first hike is opened, this line says so.
                    val hint = hike != null && !explored
                    Text(
                        text = when {
                            hint -> stringResource(R.string.carousel_explore_hint)
                            hike != null -> stringResource(R.string.carousel_hike_meta, hike.name.text(), shown.region.text(), meters(shown.summitM))
                            else -> stringResource(R.string.carousel_mountain_meta, shown.region.text(), meters(shown.summitM))
                        },
                        style = if (hint) PicoTheme.typography.labelMedium else PicoTheme.typography.labelSmall,
                        color = if (hint) OlympColors.peachText else PicoTheme.colorScheme.labelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // The carousel previews the hike (its length, climb and grade); the hike strip has the rest.
                if (hike != null) {
                    if (!compact) {
                        Row(horizontalArrangement = Arrangement.spacedBy(STAT_GAP_DP.dp), verticalAlignment = Alignment.CenterVertically) {
                            StripStat(R.drawable.ic_route, km(hike.distanceKm), R.string.strip_stat_distance_caption)
                            StripStat(R.drawable.ic_arrow_long_up, meters(hike.ascentM), R.string.strip_stat_ascent_caption)
                            hike.facts?.let { GradeChip(it.difficulty) }
                        }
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
    }
}

/** The hike's grade (SAC scale, "T1" to "T6") as a small outlined chip, read out as "Grade T4". */
@Composable
private fun GradeChip(grade: String) {
    val outline = PicoTheme.colorScheme.labelTertiary
    val spoken = stringResource(R.string.grade_spoken, grade)
    Box(
        Modifier
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .border(1.dp, outline, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(grade, style = PicoTheme.typography.labelMedium, color = PicoTheme.colorScheme.labelPrimary, maxLines = 1)
    }
}

/** The carousel bar's width: the same as the hike bars', so the glass doesn't jump on entering a hike. */
internal const val CAROUSEL_BAR_DP = BAR_DP

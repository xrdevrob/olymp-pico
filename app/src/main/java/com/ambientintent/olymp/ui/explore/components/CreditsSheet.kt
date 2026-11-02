package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.HistoryImage
import com.ambientintent.olymp.domain.model.Milestone
import com.ambientintent.olymp.domain.model.SoundCredit
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Sheet

/** Data sources and their required attributions (see docs/DATA.md). */
@Composable
internal fun CreditsSheet(
    versionName: String,
    places: List<Milestone>,
    sounds: List<SoundCredit> = emptyList(),
    pictures: List<HistoryImage> = emptyList(),
    onDismiss: () -> Unit,
) {
    Sheet(
        leadingAction = null,
        trailingAction = { SheetCloseButton(onClose = onDismiss) },
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.credits_title)) },
    ) {
        Column(
            Modifier.width(560.dp).heightIn(max = 640.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Credit(R.string.credits_swiss_heading, R.string.credits_swiss_body)
            Credit(R.string.credits_copernicus_heading, R.string.credits_copernicus_body)
            Credit(R.string.credits_osm_heading, R.string.credits_osm_body)
            if (places.isNotEmpty()) PlaceCredits(places)
            if (sounds.isNotEmpty()) SoundCredits(sounds)
            if (pictures.isNotEmpty()) PictureCredits(pictures)
            Text(
                text = stringResource(R.string.credits_version, versionName),
                style = PicoTheme.typography.labelSmall,
                color = PicoTheme.colorScheme.labelTertiary,
            )
        }
    }
}

@Composable
private fun Credit(heading: Int, body: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(heading), style = PicoTheme.typography.titleSmall, color = PicoTheme.colorScheme.labelPrimary)
        Text(stringResource(body), style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary)
    }
}

/** Artists and photographers of the timelines' pictures. */
@Composable
private fun PictureCredits(pictures: List<HistoryImage>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.credits_pictures_heading), style = PicoTheme.typography.titleSmall, color = PicoTheme.colorScheme.labelPrimary)
        Text(stringResource(R.string.credits_pictures_body), style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary)
        pictures.forEach { picture ->
            Text(
                text = stringResource(R.string.credits_place_line, picture.caption.text(), picture.author, picture.license),
                style = PicoTheme.typography.bodyMedium,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }
    }
}

/** Recordists of the field recordings the soundscapes are made from. */
@Composable
private fun SoundCredits(sounds: List<SoundCredit>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.credits_sounds_heading), style = PicoTheme.typography.titleSmall, color = PicoTheme.colorScheme.labelPrimary)
        Text(stringResource(R.string.credits_sounds_body), style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary)
        sounds.forEach { sound ->
            Text(
                text = stringResource(R.string.credits_place_line, sound.what, sound.author, sound.license),
                style = PicoTheme.typography.bodyMedium,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }
    }
}

/** Photographers of the photos and panoramas the place scenes were made from. */
@Composable
private fun PlaceCredits(places: List<Milestone>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.credits_places_heading), style = PicoTheme.typography.titleSmall, color = PicoTheme.colorScheme.labelPrimary)
        Text(stringResource(R.string.credits_places_body), style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary)
        places.forEach { place ->
            val credit = place.splat?.credit ?: return@forEach
            Text(
                text = stringResource(R.string.credits_place_line, place.name.text(), credit.author, credit.license),
                style = PicoTheme.typography.bodyMedium,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }
    }
}

package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text

/**
 * `unavailable-root`: the landscape model failed to load. The message takes the bar's place, on the
 * same glass below the volume (the bar is hidden meanwhile): drawn in the empty volume itself it had
 * no surface, and read as dark text on the room.
 */
@Composable
internal fun LandscapeUnavailable(mountain: Mountain, onBack: () -> Unit, modifier: Modifier = Modifier) = VolumeBar {
    Column(
        modifier.widthIn(max = 560.dp).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_exclamation_mark_fill),
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = PicoTheme.colorScheme.alert,
        )
        Text(
            text = stringResource(R.string.unavailable_title),
            style = PicoTheme.typography.headlineSmall,
            color = PicoTheme.colorScheme.labelPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(
                R.string.unavailable_body,
                mountain.name.text(),
                mountain.hike?.name?.text() ?: mountain.plannedHike?.text().orEmpty(),
            ),
            style = PicoTheme.typography.bodyLargeMultiline,
            color = PicoTheme.colorScheme.labelSecondary,
            textAlign = TextAlign.Center,
        )
        Button(colors = OlympButtons.colors(), onClick = onBack) { Text(stringResource(R.string.back_to_mountains)) }
    }
}

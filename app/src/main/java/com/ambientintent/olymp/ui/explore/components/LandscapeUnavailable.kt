package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material

/** `unavailable-root`: the landscape model failed to load. */
@Composable
internal fun LandscapeUnavailable(mountain: Mountain, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        // On glass like the bars: it stands in the middle of the volume, in front of the room.
        modifier
            .widthIn(max = 560.dp)
            .background(Color.Transparent, RoundedCornerShape(32.dp))
            .backgroundMaterial(style = Material.Regular)
            .padding(32.dp),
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

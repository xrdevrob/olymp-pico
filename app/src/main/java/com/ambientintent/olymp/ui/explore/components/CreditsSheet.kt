package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Sheet

/** Data sources and their required attributions (see docs/DATA.md). */
@Composable
internal fun CreditsSheet(versionName: String, onDismiss: () -> Unit) {
    Sheet(
        leadingAction = null,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.credits_title)) },
    ) {
        Column(Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Credit(R.string.credits_swiss_heading, R.string.credits_swiss_body)
            Credit(R.string.credits_copernicus_heading, R.string.credits_copernicus_body)
            Credit(R.string.credits_osm_heading, R.string.credits_osm_body)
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

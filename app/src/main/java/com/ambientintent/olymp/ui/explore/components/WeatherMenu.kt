package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.WeatherKind
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.SpatialPopup
import com.pico.spatial.ui.design.windows.popup.VerticalPlacement
import com.pico.spatial.ui.design.windows.rememberSpatialPopupPositionProvider

private val MENU_WIDTH = 420.dp

internal fun WeatherKind.icon() = when (this) {
    WeatherKind.Clear -> R.drawable.ic_weather_clear
    WeatherKind.Clouds -> R.drawable.ic_weather_clouds
    WeatherKind.Rain -> R.drawable.ic_weather_rain
    WeatherKind.Snow -> R.drawable.ic_weather_snow
    WeatherKind.Wind -> R.drawable.ic_weather_wind
}

private fun WeatherKind.label() = when (this) {
    WeatherKind.Clear -> R.string.weather_clear
    WeatherKind.Clouds -> R.string.weather_clouds
    WeatherKind.Rain -> R.string.weather_rain
    WeatherKind.Snow -> R.string.weather_snow
    WeatherKind.Wind -> R.string.weather_wind
}

/**
 * The weather over the map: a button showing the condition drawn now, opening a popover to pick
 * another, with what it means on this trail and what the trail's weather usually is.
 */
@Composable
internal fun WeatherButton(hike: Hike, shown: WeatherKind, onSelect: (WeatherKind) -> Unit) {
    var open by remember(hike.id) { mutableStateOf(false) }
    Box {
        val label = stringResource(R.string.weather_open, stringResource(shown.label()))
        IconButton(colors = OlympButtons.iconColors(), onClick = { open = !open }) {
            Icon(painter = painterResource(shown.icon()), contentDescription = label)
        }
        if (open) {
            SpatialPopup(
                onDismissRequest = { open = false },
                popupPositionProvider = rememberSpatialPopupPositionProvider(verticalPlacement = VerticalPlacement.above(offset = (-8).dp)),
                defaultMinWidth = 260.dp,
            ) {
                Column(
                    Modifier.width(MENU_WIDTH).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.weather_title),
                            style = PicoTheme.typography.titleSmall,
                            color = PicoTheme.colorScheme.labelPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        SheetCloseButton(onClose = { open = false })
                    }
                    SegmentControl(modifier = Modifier.padding(end = 8.dp).fillMaxWidth()) {
                        WeatherKind.entries.forEach { kind ->
                            SegmentItem(selected = kind == shown, onClick = { onSelect(kind) }, title = { Text(stringResource(kind.label())) })
                        }
                    }
                    Text(
                        conditionNote(hike, shown),
                        style = PicoTheme.typography.bodyLarge,
                        color = PicoTheme.colorScheme.labelPrimary,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    hike.weather?.let { usual ->
                        Text(
                            stringResource(R.string.weather_usual, stringResource(usual.typical.label()).lowercase()) + " · " + usual.note.text(),
                            style = PicoTheme.typography.bodyMedium,
                            color = PicoTheme.colorScheme.labelSecondary,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** What [kind] of weather means on [hike]: snow names its season, wind its lifts. */
@Composable
private fun conditionNote(hike: Hike, kind: WeatherKind): String = when (kind) {
    WeatherKind.Clear -> stringResource(R.string.weather_note_clear)
    WeatherKind.Clouds -> stringResource(R.string.weather_note_clouds)
    WeatherKind.Rain -> stringResource(R.string.weather_note_rain)
    WeatherKind.Snow -> hike.facts?.bestMonths?.takeIf { it.isNotEmpty() && it.size < 12 }
        ?.let { stringResource(R.string.weather_note_snow, months(it)) }
        ?: stringResource(R.string.weather_note_snow_any)
    WeatherKind.Wind -> stringResource(if (hike.facts?.lift != null) R.string.weather_note_wind_lift else R.string.weather_note_wind)
}

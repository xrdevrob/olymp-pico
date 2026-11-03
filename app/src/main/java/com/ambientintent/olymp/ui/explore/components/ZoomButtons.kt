package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.ui.explore.MAP_ZOOM_MAX
import com.ambientintent.olymp.ui.explore.MAP_ZOOM_STEP
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton

/** Zoom the diorama out and in, a step at a time (pinching the map with both hands zooms too). */
@Composable
internal fun ZoomButtons(zoom: Float, onZoomBy: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(colors = OlympButtons.iconColors(), onClick = { onZoomBy(1f / MAP_ZOOM_STEP) }, enabled = zoom > 1f) {
            Icon(painter = painterResource(R.drawable.ic_minus), contentDescription = stringResource(R.string.zoom_out))
        }
        IconButton(colors = OlympButtons.iconColors(), onClick = { onZoomBy(MAP_ZOOM_STEP) }, enabled = zoom < MAP_ZOOM_MAX) {
            Icon(painter = painterResource(R.drawable.ic_plus), contentDescription = stringResource(R.string.zoom_in))
        }
    }
}

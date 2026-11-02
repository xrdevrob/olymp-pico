package com.ambientintent.olymp.ui.explore.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.ambientintent.olymp.R
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton

/** Opens the hike's map in full space (zoomable, around the viewer), or, from there, returns it to the volume. */
@Composable
internal fun FullSpaceButton(fullSpace: Boolean, onToggle: () -> Unit) {
    IconButton(colors = OlympButtons.iconColors(), onClick = onToggle) {
        Icon(
            painter = painterResource(if (fullSpace) R.drawable.ic_collapse else R.drawable.ic_expand),
            contentDescription = stringResource(if (fullSpace) R.string.full_space_close else R.string.full_space_open),
        )
    }
}

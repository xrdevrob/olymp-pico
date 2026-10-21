package com.ambientintent.olymp.ui.explore.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.ambientintent.olymp.R
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults

/** A visible close button for a sheet's trailing action or a popover's header. */
@Composable
internal fun SheetCloseButton(onClose: () -> Unit) {
    val label = stringResource(R.string.sheet_close)
    IconButton(colors = OlympButtons.iconColors(), onClick = onClose, size = IconButtonDefaults.Small) {
        Icon(painter = painterResource(R.drawable.ic_cross), contentDescription = label)
    }
}

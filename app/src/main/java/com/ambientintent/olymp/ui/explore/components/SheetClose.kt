package com.ambientintent.olymp.ui.explore.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.ambientintent.olymp.R
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton

/** A visible close button for a [com.pico.spatial.ui.design.windows.Sheet]'s trailing action. */
@Composable
internal fun SheetCloseButton(onClose: () -> Unit) {
    val label = stringResource(R.string.sheet_close)
    IconButton(onClick = onClose) {
        Icon(painter = painterResource(R.drawable.ic_cross), contentDescription = label)
    }
}

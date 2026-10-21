package com.ambientintent.olymp.ui.theme

import androidx.compose.runtime.Composable
import com.pico.spatial.ui.design.ButtonColors
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme

/**
 * One button look for the whole app: light glass, like the segmented controls, instead of the
 * SDK's dark default. Every Button and IconButton passes these colours.
 */
object OlympButtons {
    @Composable
    fun colors(): ButtonColors = ButtonDefaults.buttonColors(
        containerColor = PicoTheme.colorScheme.fillSecondary,
        contentColor = PicoTheme.colorScheme.labelPrimary,
    )

    @Composable
    fun iconColors(): ButtonColors = IconButtonDefaults.iconButtonColors(
        containerColor = PicoTheme.colorScheme.fillSecondary,
        contentColor = PicoTheme.colorScheme.labelPrimary,
    )
}

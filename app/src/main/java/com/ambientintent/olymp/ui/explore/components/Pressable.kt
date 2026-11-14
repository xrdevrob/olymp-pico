package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pico.spatial.ui.foundation.haptic.controllerHapticFeedback
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect

/**
 * A custom control's click, as SpatialUI's own buttons have it: the hover highlight, then the click
 * with the theme's press feedback, then a controller pulse on the same [interactionSource]. Put the
 * shape's `clip` before it, so the highlight follows the shape. [pressFeedback] false leaves out the
 * press indication (a pill that draws its own fill under the text).
 */
@Composable
internal fun Modifier.pressable(
    interactionSource: MutableInteractionSource? = null,
    pressFeedback: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    return this
        .spatialHoverEffect()
        .clickable(interactionSource = source, indication = if (pressFeedback) LocalIndication.current else null, onClick = onClick)
        .controllerHapticFeedback(interactionSource = source)
}

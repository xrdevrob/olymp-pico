package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.pico.spatial.ui.foundation.haptic.controllerHapticFeedback
import com.pico.spatial.ui.foundation.hover.SpatialHoverEffectGroup
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.hover.spatialHoverEffectGroup

/**
 * A custom control's click, as SpatialUI's own buttons have it: the hover highlight, then the click
 * with the theme's press feedback, then a controller pulse on the same [interactionSource]. Put the
 * shape's `clip` before it, so the highlight follows the shape. Read out as a button. [pressFeedback] false leaves out the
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
        .clickable(interactionSource = source, indication = if (pressFeedback) LocalIndication.current else null, role = Role.Button, onClick = onClick)
        .controllerHapticFeedback(interactionSource = source)
}

/**
 * A target larger than what it draws (a small pill given the 56 dp hotspot): this node takes the click,
 * with a controller pulse, but shows no highlight of its own; hovering it lights up the node marked
 * [hoverShape] with the same [group] instead, so the highlight keeps the drawn shape. No press
 * indication: the drawn shape is inside, not this node.
 */
@Composable
internal fun Modifier.pressableArea(
    group: SpatialHoverEffectGroup,
    interactionSource: MutableInteractionSource? = null,
    onClick: () -> Unit,
): Modifier {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    return this
        .spatialHoverEffectGroup(group.behavior(SpatialHoverEffectGroup.Behavior.Trigger))
        // Hovered, but nothing changes here: the group carries it to the drawn shape.
        .spatialHoverEffect { alpha(1f) }
        .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
        .controllerHapticFeedback(interactionSource = source)
}

/** The drawn shape of a [pressableArea]: highlighted while the area is hovered. Put its `clip` before it. */
internal fun Modifier.hoverShape(group: SpatialHoverEffectGroup): Modifier = this
    .spatialHoverEffectGroup(group.behavior(SpatialHoverEffectGroup.Behavior.Responder))
    .spatialHoverEffect()

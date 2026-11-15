package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.LocalContentColor
import com.pico.spatial.ui.design.PicoTheme

// Degrees of map rotation per dp dragged across the dial.
private const val DEG_PER_DP = 0.75f

/**
 * Map compass: the needle points to geographic north as the map turns. Dragging sideways
 * across the dial rotates the map; a tap turns it back to north-up.
 */
@Composable
internal fun Compass(
    /** Read as the needle is drawn, so a turn redraws it without recomposing anything. */
    rotationDeg: () -> Float,
    onRotate: (Float) -> Unit,
    onResetNorth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.compass_accessibility)
    val north = PicoTheme.colorScheme.error
    // Same container, size and hover as the strip's other icon buttons; drawn in their content colour.
    IconButton(
        colors = OlympButtons.iconColors(),
        onClick = onResetNorth,
        modifier = modifier
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, amount -> onRotate(amount.toDp().value * DEG_PER_DP) }
            },
    ) {
        val ink = LocalContentColor.current
        Canvas(Modifier.size(26.dp)) {
            val r = size.minDimension / 2
            drawCircle(color = ink, radius = r - 1.dp.toPx(), style = Stroke(width = 1.5.dp.toPx()), alpha = 0.6f)
            rotate(rotationDeg()) {
                val c = center
                val w = r * 0.3f
                val tip = r * 0.78f
                drawPath(
                    Path().apply {
                        moveTo(c.x, c.y - tip)
                        lineTo(c.x + w, c.y)
                        lineTo(c.x - w, c.y)
                        close()
                    },
                    color = north,
                )
                drawPath(
                    Path().apply {
                        moveTo(c.x, c.y + tip)
                        lineTo(c.x + w, c.y)
                        lineTo(c.x - w, c.y)
                        close()
                    },
                    color = ink,
                    alpha = 0.7f,
                )
            }
        }
    }
}

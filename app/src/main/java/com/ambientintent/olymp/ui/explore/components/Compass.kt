package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect

// Degrees of map rotation per dp dragged across the dial.
private const val DEG_PER_DP = 0.75f

/**
 * Map compass: the needle points to geographic north as the map turns. Dragging sideways
 * across the dial rotates the map; a tap turns it back to north-up.
 */
@Composable
internal fun Compass(
    rotationDeg: Float,
    onRotate: (Float) -> Unit,
    onResetNorth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.compass_accessibility)
    val ring = PicoTheme.colorScheme.labelSecondary
    val north = PicoTheme.colorScheme.error
    val south = PicoTheme.colorScheme.labelTertiary
    Box(
        modifier
            .size(56.dp)
            .clip(CircleShape)
            .spatialHoverEffect()
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, amount -> onRotate(amount.toDp().value * DEG_PER_DP) }
            }
            .clickable(onClick = onResetNorth),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(40.dp)) {
            val r = size.minDimension / 2
            drawCircle(color = ring, radius = r - 1.dp.toPx(), style = Stroke(width = 1.5.dp.toPx()))
            rotate(rotationDeg) {
                val c = center
                val w = r * 0.28f
                val tip = r * 0.8f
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
                    color = south,
                )
                drawCircle(color = ring, radius = 1.5.dp.toPx(), center = Offset(c.x, c.y))
            }
        }
    }
}

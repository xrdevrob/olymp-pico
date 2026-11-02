package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.model.Story
import com.ambientintent.olymp.ui.explore.Arrival
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.ambientintent.olymp.ui.theme.OlympColors
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text

private const val EVENT_DOT_DP = 10f

/**
 * Where each event sits on the scrubber (0..1): half by its year, half by its order, so the decades
 * read as time while the four events of 1865 still get room of their own.
 */
internal fun timelinePositions(years: List<Int>): List<Float> {
    if (years.size < 2) return List(years.size) { 0f }
    val first = years.first()
    val span = (years.last() - first).coerceAtLeast(1)
    return years.mapIndexed { i, y -> 0.5f * i / years.lastIndex + 0.5f * (y - first) / span }
}

/** The event nearest to [x] (0..1) on the scrubber. */
internal fun nearestEvent(positions: List<Float>, x: Float): Int =
    positions.indices.minByOrNull { kotlin.math.abs(positions[it] - x) } ?: 0

/**
 * The timeline's bar, in place of the hike's control strip, kept small so the map stays the view:
 * the event's date and title and a scrubber across the years (drag it, and the map adds each
 * event's places and routes). What happened is told in a card above its place on the map.
 */
@Composable
internal fun TimelineBar(
    mountain: Mountain,
    story: Story,
    chapter: Int,
    playing: Boolean,
    stamp: Arrival?,
    compact: Boolean,
    onExit: () -> Unit,
    onStep: (Int) -> Unit,
    onGoTo: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    /** In full space the map's own bar returns it to the volume (see [FullSpaceButton]). */
    fullSpace: Boolean = false,
    onFullSpace: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val current = story.chapters[chapter]
    Column(
        modifier.width(if (compact) 760.dp else 880.dp).padding(start = 8.dp, end = 24.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            IconButton(colors = OlympButtons.iconColors(), onClick = onExit) {
                Icon(painter = painterResource(R.drawable.ic_arrow_left), contentDescription = stringResource(R.string.timeline_exit))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.story_heading, mountain.name.text(), story.title.text()),
                    style = PicoTheme.typography.labelSmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(current.time.text(), style = PicoTheme.typography.titleMedium, color = OlympColors.waypointPeach, maxLines = 1)
                    Text(
                        current.title.text(),
                        style = PicoTheme.typography.titleMedium,
                        color = PicoTheme.colorScheme.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            FullSpaceButton(fullSpace = fullSpace, onToggle = onFullSpace)
            IconButton(colors = OlympButtons.iconColors(), onClick = { onStep(-1) }, enabled = chapter > 0) {
                Icon(painter = painterResource(R.drawable.ic_arrow_left), contentDescription = stringResource(R.string.timeline_previous))
            }
            IconButton(colors = OlympButtons.iconColors(), onClick = onTogglePlay) {
                Icon(
                    painter = painterResource(if (playing) R.drawable.ic_player_pause else R.drawable.ic_player_play),
                    contentDescription = stringResource(if (playing) R.string.story_pause else R.string.timeline_play),
                )
            }
            IconButton(colors = OlympButtons.iconColors(), onClick = { onStep(1) }, enabled = chapter < story.chapters.lastIndex) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_left),
                    contentDescription = stringResource(R.string.timeline_next),
                    modifier = Modifier.rotate(180f),
                )
            }
        }
        Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TimelineScrubber(story = story, chapter = chapter, onGoTo = onGoTo)
            stamp?.let {
                Text(
                    stringResource(if (it.newStamp) R.string.arrival_new_stamp else R.string.arrival_old_stamp, it.stamped, it.total),
                    style = PicoTheme.typography.labelMedium,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * The years as a line with a dot per event: tap or drag to jump to the nearest event; told events
 * are filled, the current one ringed, with the first and last years at the ends.
 */
@Composable
private fun TimelineScrubber(story: Story, chapter: Int, onGoTo: (Int) -> Unit) {
    val years = remember(story.id) { story.chapters.map { it.year ?: 0 } }
    val positions = remember(story.id) { timelinePositions(years) }
    val label = stringResource(R.string.timeline_scrubber)
    val line = PicoTheme.colorScheme.dividerLine
    val untold = OlympColors.placeholderStone
    val told = OlympColors.waypointPeach
    val ring = OlympColors.trailOutline
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(32.dp)
                .semantics { contentDescription = label }
                .pointerInput(story.id) { detectTapGestures { onGoTo(nearestEvent(positions, (it.x / size.width).coerceIn(0f, 1f))) } }
                .pointerInput(story.id) {
                    detectHorizontalDragGestures { change, _ ->
                        val i = nearestEvent(positions, (change.position.x / size.width).coerceIn(0f, 1f))
                        if (i != chapter) onGoTo(i)
                    }
                },
        ) {
            val inset = 8.dp.toPx()
            val y = size.height / 2f
            fun x(p: Float) = inset + p * (size.width - 2 * inset)
            drawLine(line, Offset(x(0f), y), Offset(x(1f), y), strokeWidth = 2.dp.toPx())
            drawLine(told, Offset(x(0f), y), Offset(x(positions[chapter]), y), strokeWidth = 3.dp.toPx())
            positions.forEachIndexed { i, p ->
                drawCircle(if (i <= chapter) told else untold, radius = EVENT_DOT_DP.dp.toPx() / 2f, center = Offset(x(p), y))
            }
            drawCircle(ring, radius = EVENT_DOT_DP.dp.toPx() / 2f + 4.dp.toPx(), center = Offset(x(positions[chapter]), y), style = Stroke(2.dp.toPx()))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text(story.chapters.first().time.text(), style = PicoTheme.typography.labelSmall, color = PicoTheme.colorScheme.labelTertiary)
            Box(Modifier.weight(1f))
            Text(story.chapters.last().time.text(), style = PicoTheme.typography.labelSmall, color = PicoTheme.colorScheme.labelTertiary)
        }
    }
}

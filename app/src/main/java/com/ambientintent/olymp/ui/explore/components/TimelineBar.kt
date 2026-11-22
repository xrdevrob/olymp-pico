package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.Canvas
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.platform.LocalDensity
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
private const val SCRUB_HEIGHT_DP = 56f
private const val SCRUB_INSET_DP = 12f
private const val CHAPTER_FADE_MS = 140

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
    stamp: Arrival?,
    compact: Boolean,
    /** Back to the mountains (the side tabs switch to the trail or weather). */
    onBack: () -> Unit,
    onGoTo: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** The chapter shown has a narration clip (the play control shows only then), and it is playing. */
    narrated: Boolean = false,
    narrating: Boolean = false,
    onToggleNarration: () -> Unit = {},
) {
    Column(
        modifier.width(if (compact) BAR_COMPACT_DP.dp else BAR_DP.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            IconButton(colors = OlympButtons.iconColors(), onClick = onBack) {
                Icon(painter = painterResource(R.drawable.ic_arrow_left), contentDescription = stringResource(R.string.back_to_mountains))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // The story's title, with the mountain's name only where the title doesn't already say it
                // ("Matterhorn · The Matterhorn's story" read twice).
                val mountainName = mountain.name.text()
                val storyTitle = story.title.text()
                Text(
                    text = if (storyTitle.contains(mountainName, ignoreCase = true)) storyTitle else stringResource(R.string.story_heading, mountainName, storyTitle),
                    style = PicoTheme.typography.labelMedium,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // The event's date and title crossfade as the scrubber moves from one event to the next.
                AnimatedContent(
                    targetState = chapter,
                    transitionSpec = { fadeIn(tween(CHAPTER_FADE_MS)) togetherWith fadeOut(tween(CHAPTER_FADE_MS)) using SizeTransform(clip = false) { _, _ -> snap() } },
                    label = "timeline-event",
                ) { shown ->
                    val event = story.chapters[shown]
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(event.time.text(), style = PicoTheme.typography.titleMedium, color = OlympColors.peachText, maxLines = 1)
                        Text(
                            event.title.text(),
                            style = PicoTheme.typography.titleMedium,
                            color = PicoTheme.colorScheme.labelPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            // Only an event with a narration clip has the play control: it grows in and out rather than
            // pushing the title across in one frame.
            AnimatedVisibility(visible = narrated, enter = fadeIn(tween(CHAPTER_FADE_MS)) + expandHorizontally(tween(CHAPTER_FADE_MS)), exit = fadeOut(tween(CHAPTER_FADE_MS)) + shrinkHorizontally(tween(CHAPTER_FADE_MS))) {
                NarrationButton(narrating, onToggleNarration)
            }
        }
        Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
    val ring = OlympColors.selectionRing
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val insetPx = with(LocalDensity.current) { SCRUB_INSET_DP.dp.toPx() }
        Canvas(
            Modifier
                .fillMaxWidth()
                // The SpatialUI hit-size floor; the line is drawn across its middle.
                .height(SCRUB_HEIGHT_DP.dp)
                .semantics { contentDescription = label }
                // Tap or drag, with the hover highlight, press feedback and pulse of the other scrubbers. The
                // touch maps onto the drawn line, which is inset from the ends.
                .scrubSurface(story.id) { x, width ->
                    val i = nearestEvent(positions, ((x - insetPx) / (width - 2 * insetPx)).coerceIn(0f, 1f))
                    if (i != chapter) onGoTo(i)
                },
        ) {
            val inset = insetPx
            val y = size.height / 2f
            fun x(p: Float) = inset + p * (size.width - 2 * inset)
            drawLine(line, Offset(x(0f), y), Offset(x(1f), y), strokeWidth = 2.dp.toPx())
            drawLine(told, Offset(x(0f), y), Offset(x(positions[chapter]), y), strokeWidth = 3.dp.toPx())
            positions.forEachIndexed { i, p ->
                drawCircle(if (i <= chapter) told else untold, radius = EVENT_DOT_DP.dp.toPx() / 2f, center = Offset(x(p), y))
            }
            drawCircle(ring, radius = EVENT_DOT_DP.dp.toPx() / 2f + 4.dp.toPx(), center = Offset(x(positions[chapter]), y), style = Stroke(2.dp.toPx()))
        }
        // The end years start under the end dots, as the line itself is inset.
        Row(Modifier.fillMaxWidth().padding(horizontal = (SCRUB_INSET_DP - EVENT_DOT_DP / 2f).dp)) {
            Text(story.chapters.first().time.text(), style = PicoTheme.typography.labelSmall, color = PicoTheme.colorScheme.labelTertiary)
            Box(Modifier.weight(1f))
            Text(story.chapters.last().time.text(), style = PicoTheme.typography.labelSmall, color = PicoTheme.colorScheme.labelTertiary)
        }
    }
}

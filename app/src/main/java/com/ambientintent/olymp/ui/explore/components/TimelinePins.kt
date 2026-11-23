package com.ambientintent.olymp.ui.explore.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.pico.spatial.ui.foundation.hover.SpatialHoverEffectGroup
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Story
import com.ambientintent.olymp.domain.model.StoryChapter
import com.ambientintent.olymp.domain.usecase.StoryPlaybackUseCase
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.ambientintent.olymp.ui.theme.OlympColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.windows.SpatialPopup
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.popup.VerticalPlacement
import com.pico.spatial.ui.design.windows.rememberSpatialPopupPositionProvider

private val CARD_WIDTH = 380.dp
private val LARGE_CARD_WIDTH = 600.dp
// Low enough that a large card with its picture stays inside the volume above the map.
private val PICTURE_MAX_HEIGHT = 320.dp
private const val CARD_BODY_LINES = 6
// A new card waits for its pin to settle on the terrain (the pin's panel is placed a few frames
// after it appears), then appears where it belongs, its text fading in with the popup's glass,
// instead of jumping there.
private const val CARD_SETTLE_MS = 300L
// About as long as the popup's own glass takes to appear, so the text arrives with it.
private const val CARD_FADE_MS = 150
private const val THUMB_WIDTH_DP = 132
private const val THUMB_HEIGHT_DP = 88
private const val THUMB_FADE_MS = 150
private const val PIN_STEM_DP = 56f
// A pill is drawn about 32 dp tall; its target is the 56 dp hotspot, over it. A place stacked a
// tier up stands a whole target higher, so neighbouring targets meet without overlapping.
internal const val PIN_HIT_DP = 56f
internal const val PIN_TIER_DP = PIN_HIT_DP
private const val MAX_PIN_YEARS = 3

/**
 * A place on a timeline's map: a small pill with the years of the events told there so far. Looking
 * at it shows what happened; clicking it moves the timeline there. The place of the event being told
 * carries a small card above it with the event, its picture and where to go from it; closing the
 * card leaves just the pill, and clicking the pill brings the card back.
 */
@Composable
internal fun TimelinePlaceMarker(
    story: Story,
    place: StoryPlaybackUseCase.Place,
    chapter: Int,
    tier: Int,
    pictureOpen: Boolean,
    /** False while the map is still rising: the card waits, its pin is still moving. */
    cardShown: Boolean,
    onGoTo: (Int) -> Unit,
    onPicture: (Boolean) -> Unit,
    onShowPlace: (Int) -> Unit,
    onWalk: () -> Unit,
    /** False while (or just after) a hand turns or zooms the map: the click then is not the pill's. */
    tapAllowed: () -> Boolean = { true },
) {
    val told = place.chapters.filter { it <= chapter }
    if (told.isEmpty()) return
    val here = chapter in place.chapters
    val latest = story.chapters[if (here) chapter else told.last()]
    var closed by remember(chapter) { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    // A busy place (a summit with a dozen events) shows its span rather than every year.
    val toldYears = told.mapNotNull { story.chapters[it].year }.distinct().map { yearText(it) }
    val years = if (toldYears.size > MAX_PIN_YEARS) "${toldYears.first()}–${toldYears.last()}" else toldYears.joinToString(" · ")
    // A camera marks a place one of whose told events opens a place scene ("See it today").
    val hasScene = told.any { story.chapters[it].place != null }
    val placeLabel = stringResource(R.string.timeline_place, years, latest.title.text())
    val label = if (hasScene) stringResource(R.string.pin_has_scene, placeLabel) else placeLabel
    val stem = timelinePinStemDp(tier)
    val hoverGroup = remember { SpatialHoverEffectGroup.obtain() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // The target: the 56 dp hotspot over the pill, invisible; hovering it lights up the pill.
        // The click reports hover on [source] too: the peek reads it.
        Box(
            Modifier
                .heightIn(min = PIN_HIT_DP.dp)
                .widthIn(min = PIN_HIT_DP.dp)
                .pressableArea(hoverGroup, interactionSource = source) {
                    if (!tapAllowed()) return@pressableArea
                    if (here) closed = !closed else onGoTo(StoryPlaybackUseCase().nextAt(place, chapter))
                }
                .semantics(mergeDescendants = true) { contentDescription = label },
            // The pill sits on its stem; the rest of the target is above it.
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(contentAlignment = Alignment.Center) {
                // The current place's pill is peach; others are the dark map pill.
                val pill = if (here) OlympColors.waypointPeach else PicoTheme.colorScheme.fillPrimary
                val ink = if (here) OlympColors.waypointInk else PicoTheme.colorScheme.labelPrimaryLight
                Canvas(Modifier.matchParentSize()) { drawRoundRect(color = pill, cornerRadius = CornerRadius(size.height / 2)) }
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .hoverShape(hoverGroup)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hasScene) Icon(painter = painterResource(R.drawable.ic_camera), contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
                    Text(years, style = PicoTheme.typography.labelLarge, color = ink, maxLines = 1)
                    // Looking at a place names what happened there, without opening anything.
                    if (hovered && (!here || closed)) {
                        Text(latest.title.text(), style = PicoTheme.typography.labelLarge, color = ink, maxLines = 1)
                    }
                }
                if (here && !closed && cardShown) {
                    EventCard(
                        event = latest,
                        pictureOpen = pictureOpen,
                        onClose = {
                            closed = true
                            onPicture(false)
                        },
                        onPicture = onPicture,
                        onShowPlace = onShowPlace,
                        onWalk = onWalk,
                    )
                }
            }
        }
        Canvas(Modifier.size(width = 2.dp, height = stem.dp)) { drawRect(color = OlympColors.trailOutline, alpha = 0.85f) }
        // As tall as the target and stem above, so the stem's foot is the panel's centre (on the terrain).
        Spacer(Modifier.size(PIN_HIT_DP.dp + stem.dp))
    }
}

/** Stem under a timeline place's target, by its [tier] (places near each other stack up a tier each). */
internal fun timelinePinStemDp(tier: Int) = PIN_STEM_DP + tier * PIN_TIER_DP

/** The dp above the terrain point a timeline place's target spans, by its [tier]. */
internal fun timelinePinHitBand(tier: Int): ClosedFloatingPointRange<Float> =
    timelinePinStemDp(tier)..timelinePinStemDp(tier) + PIN_HIT_DP

/** A year as a pin shows it: years before the common era as "219 BCE" (negative in the catalogue). */
@Composable
private fun yearText(year: Int): String = if (year < 0) stringResource(R.string.timeline_year_bce, -year) else year.toString()

/**
 * The event being told, above its place: date, title, a few lines, its picture and where to go on.
 * Opening the picture grows the card in place (Then / Now where there is a photo of the same view
 * today), so the picture stays beside the place it shows; it stays large while stepping on.
 */
@Composable
private fun EventCard(
    event: StoryChapter,
    pictureOpen: Boolean,
    onClose: () -> Unit,
    onPicture: (Boolean) -> Unit,
    onShowPlace: (Int) -> Unit,
    onWalk: () -> Unit,
) {
    val large = pictureOpen && event.image != null
    // Decoded with the card, so a card that opens large has its picture (and so its size) from its
    // first frame instead of growing over the terrain once the picture arrives.
    val then by rememberAssetImage(event.image?.asset)
    val now by rememberAssetImage(event.now?.asset)
    val currentLarge by rememberUpdatedState(large)
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(CARD_SETTLE_MS)
        snapshotFlow { !currentLarge || then != null }.first { it }
        settled = true
    }
    val shown by animateFloatAsState(if (settled) 1f else 0f, tween(CARD_FADE_MS), label = "card")
    // No popup until then: its glass would show, empty, where the pin first lands.
    if (!settled) return
    SpatialPopup(
        onDismissRequest = onClose,
        modifier = Modifier.graphicsLayer { alpha = shown },
        popupPositionProvider = rememberSpatialPopupPositionProvider(verticalPlacement = VerticalPlacement.above(offset = (-8).dp)),
        defaultMinWidth = 240.dp,
        // Wrap the card's content; the popup's own minimum height left it far taller than its text.
        defaultMinHeight = Dp.Unspecified,
    ) {
        Column(
            Modifier.width(if (large) largeCardWidth(then, now) else CARD_WIDTH).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    event.time.text(),
                    style = PicoTheme.typography.labelLarge,
                    color = OlympColors.peachText,
                    modifier = Modifier.weight(1f),
                )
                SheetCloseButton(onClose = onClose)
            }
            Text(event.title.text(), style = PicoTheme.typography.titleMedium, color = PicoTheme.colorScheme.labelPrimary, maxLines = 2)
            if (large) {
                LargePicture(event, then = then, now = now, onSmaller = { onPicture(false) })
            } else {
                Text(
                    event.body.text(),
                    style = PicoTheme.typography.bodyMedium,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = CARD_BODY_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            Row(Modifier.padding(top = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                event.image?.takeIf { !large }?.let { picture ->
                    // A thumbnail; the picture itself opens, large, in this card.
                    val thumb by rememberAssetImage(picture.asset, sampleSize = 2)
                    val open = stringResource(R.string.timeline_open_picture)
                    // A quiet tile holds the place while the picture decodes; the picture fades in over it.
                    val tile = PicoTheme.colorScheme.fillSecondary
                    Box(
                        Modifier
                            .size(THUMB_WIDTH_DP.dp, THUMB_HEIGHT_DP.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .drawBehind { drawRect(tile) }
                            .pressable { onPicture(true) }
                            .semantics { contentDescription = open },
                    ) {
                        androidx.compose.animation.AnimatedVisibility(visible = thumb != null, enter = fadeIn(tween(THUMB_FADE_MS)), exit = ExitTransition.None) {
                            thumb?.let { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // The picture opens and closes with a button too, not only by tapping it.
                    if (event.image != null) {
                        Button(colors = OlympButtons.colors(), onClick = { onPicture(!large) }) {
                            Text(stringResource(if (large) R.string.timeline_hide_picture else R.string.timeline_show_picture))
                        }
                    }
                    event.place?.let { place ->
                        Button(colors = OlympButtons.colors(), onClick = { onShowPlace(place) }) { Text(stringResource(R.string.timeline_see_today)) }
                    }
                    if (event.today) {
                        Button(colors = OlympButtons.colors(), onClick = onWalk) { Text(stringResource(R.string.timeline_walk_it)) }
                    }
                }
            }
        }
    }
}

/** The event's picture, large, with its caption and credit; tapping it makes the card small again. */
/**
 * The large card's width: as wide as its pictures need at [PICTURE_MAX_HEIGHT] (the wider of then and
 * now, so switching them doesn't resize the card), between the card's own width and the large one. A
 * portrait print no longer sits in a 600 dp card with wide empty bands beside it.
 */
private fun largeCardWidth(then: ImageBitmap?, now: ImageBitmap?): Dp {
    val aspect = listOfNotNull(then, now).maxOfOrNull { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: return LARGE_CARD_WIDTH
    // The card's padding (16 + 8) and the picture column's end padding (8) around the picture.
    return (PICTURE_MAX_HEIGHT * aspect + 32.dp).coerceIn(CARD_WIDTH, LARGE_CARD_WIDTH)
}

@Composable
private fun LargePicture(event: StoryChapter, then: ImageBitmap?, now: ImageBitmap?, onSmaller: () -> Unit) {
    var showNow by rememberSaveable(event.title.en) { mutableStateOf(false) }
    val picture = (if (showNow) event.now else null) ?: event.image ?: return
    val bitmap = if (showNow && event.now != null) now else then
    val smaller = stringResource(R.string.timeline_close_picture)
    Column(Modifier.padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (event.now != null) {
            SegmentControl(modifier = Modifier.width(240.dp)) {
                SegmentItem(selected = !showNow, onClick = { showNow = false }, title = { Text(stringResource(R.string.timeline_then)) })
                SegmentItem(selected = showNow, onClick = { showNow = true }, title = { Text(stringResource(R.string.timeline_now)) })
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(max = PICTURE_MAX_HEIGHT)
                .clip(RoundedCornerShape(12.dp))
                .pressable(onClick = onSmaller)
                .semantics { contentDescription = smaller },
            contentAlignment = Alignment.Center,
        ) {
            bitmap?.let { Image(bitmap = it, contentDescription = picture.caption.text(), contentScale = ContentScale.Fit, modifier = Modifier.clip(RoundedCornerShape(12.dp))) }
        }
        Text(picture.caption.text(), style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            stringResource(R.string.timeline_picture_credit, picture.author, picture.license),
            style = PicoTheme.typography.labelSmall,
            color = PicoTheme.colorScheme.labelTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

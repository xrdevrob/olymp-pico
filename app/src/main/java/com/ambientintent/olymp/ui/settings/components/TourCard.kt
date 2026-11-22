package com.ambientintent.olymp.ui.settings.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.TourStep
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.platform.ViewPoint

/**
 * One step of the first-run tour, on glass hanging from the volume's top face a quarter of the way
 * back from the front edge, so it sits behind the window's front plane and the mountains below
 * stay in view and can be tried while it is read.
 */
// spatial-ui: intentional-in-page-overlay The tour explains gestures on 3D content (the ring and
// the terrain), which no Compose target exists for a CoachmarkBox to wrap; it is a paged card instead.
private const val STEP_FADE_MS = 200

/** Halfway from the top front edge to the top face's centre: a quarter of the volume's depth back. */
private val TourAnchor = NormalizedPoint3D.TopFront.copy(z = (NormalizedPoint3D.TopFront.z + NormalizedPoint3D.Top.z) / 2f)

@Composable
internal fun TourCard(
    step: TourStep,
    number: Int,
    count: Int,
    last: Boolean,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
) {
    Augment(
        anchor = TourAnchor,
        alignment = AugmentContentAlignment.TopCenter,
        offset = DpOffset3D(0.dp, 40.dp, 0.dp),
        followViewpoints = ViewPoint.All,
        cornerRadius = 32.dp,
        enableMaterialBackground = true,
    ) {
        Column(Modifier.width(560.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Next and Back crossfade the step's text; the buttons below stay put.
            AnimatedContent(
                targetState = step to number,
                transitionSpec = { fadeIn(tween(STEP_FADE_MS, delayMillis = STEP_FADE_MS / 2)) togetherWith fadeOut(tween(STEP_FADE_MS / 2)) using SizeTransform(clip = false) { _, _ -> snap() } },
                contentKey = { it.first },
                label = "tour-step",
            ) { (shown, shownNumber) ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.tour_progress, shownNumber, count),
                        style = PicoTheme.typography.labelSmall,
                        color = PicoTheme.colorScheme.labelTertiary,
                    )
                    // The step's title leads: clearly stronger than the counter above it and the body below.
                    Text(stringResource(shown.title), style = PicoTheme.typography.titleLarge, color = PicoTheme.colorScheme.labelPrimary)
                    // Two lines at least, so the card keeps its height and its buttons stay put from step to step.
                    Text(stringResource(shown.body), style = PicoTheme.typography.bodyMediumMultiline, color = PicoTheme.colorScheme.labelSecondary, minLines = 2)
                }
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!last) Button(colors = OlympButtons.colors(), onClick = onSkip) { Text(stringResource(R.string.tour_skip)) }
                Spacer(Modifier.weight(1f))
                if (number > 1) Button(colors = OlympButtons.colors(), onClick = onBack) { Text(stringResource(R.string.tour_back)) }
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PicoTheme.colorScheme.fillPrimary,
                        contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                    ),
                    onClick = onNext,
                ) { Text(stringResource(if (last) R.string.tour_done else R.string.tour_next)) }
            }
        }
    }
}

private val TourStep.title: Int
    get() = when (this) {
        TourStep.Welcome -> R.string.tour_welcome_title
        TourStep.Countries -> R.string.tour_countries_title
        TourStep.Carousel -> R.string.tour_carousel_title
        TourStep.Terrain -> R.string.tour_terrain_title
        TourStep.Tabs -> R.string.tour_tabs_title
        TourStep.Settings -> R.string.tour_settings_title
    }

private val TourStep.body: Int
    get() = when (this) {
        TourStep.Welcome -> R.string.tour_welcome_body
        TourStep.Countries -> R.string.tour_countries_body
        TourStep.Carousel -> R.string.tour_carousel_body
        TourStep.Terrain -> R.string.tour_terrain_body
        TourStep.Tabs -> R.string.tour_tabs_body
        TourStep.Settings -> R.string.tour_settings_body
    }

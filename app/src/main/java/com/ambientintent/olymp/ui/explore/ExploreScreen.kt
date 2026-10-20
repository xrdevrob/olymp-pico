package com.ambientintent.olymp.ui.explore

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ambientintent.olymp.R
import com.ambientintent.olymp.ui.explore.components.CarouselCaption
import com.ambientintent.olymp.ui.explore.components.ControlStrip
import com.ambientintent.olymp.ui.explore.components.CountryToggle
import com.ambientintent.olymp.ui.explore.components.LandscapeUnavailable
import com.ambientintent.olymp.ui.explore.components.MountainCarousel
import com.ambientintent.olymp.ui.explore.components.TrailLandscape
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Toolbar

// design-spec.json responsiveRules `compact-volume`.
private const val COMPACT_MAX_WIDTH_DP = 880

@Composable
fun ExploreScreen() {
    val context = LocalContext.current
    val vm: ExploreViewModel = viewModel(factory = ExploreViewModelFactory(context))
    val state by vm.state.collectAsStateWithLifecycle()
    ExploreContent(state = state, onEvent = vm::onEvent)
}

@Composable
internal fun ExploreContent(state: ExploreUiState, onEvent: (ExploreEvent) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth.value <= COMPACT_MAX_WIDTH_DP
        when {
            state.loading -> Text(
                stringResource(R.string.carousel_loading),
                style = PicoTheme.typography.bodyLarge,
                color = PicoTheme.colorScheme.labelSecondary,
                modifier = Modifier.align(Alignment.Center),
            )

            state.error != null -> Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.carousel_load_failed),
                    style = PicoTheme.typography.titleMedium,
                    color = PicoTheme.colorScheme.labelPrimary,
                )
                Button(onClick = { onEvent(ExploreEvent.Retry) }) { Text(stringResource(R.string.carousel_retry)) }
            }

            else -> Crossfade(targetState = state.mode, animationSpec = tween(500), label = "explore-mode") { mode ->
                when (mode) {
                    ExploreMode.Carousel -> CarouselState(state, onEvent)
                    is ExploreMode.Hike -> LandscapeState(state, compact, onEvent)
                    is ExploreMode.Unavailable -> state.activeMountain?.let { mountain ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            LandscapeUnavailable(mountain, onBack = { onEvent(ExploreEvent.BackToCarousel) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CarouselState(state: ExploreUiState, onEvent: (ExploreEvent) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        // Keyed by country so the five new pucks fade in together; the platter is redrawn in place.
        key(state.country) {
            MountainCarousel(
                mountains = state.mountains,
                rotation = state.rotation,
                onTapItem = { onEvent(ExploreEvent.TapItem(it)) },
                onRotateBy = { onEvent(ExploreEvent.RotateBy(it)) },
            )
        }
        CountryToggle(
            country = state.country,
            onSelect = { onEvent(ExploreEvent.SelectCountry(it)) },
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 32.dp),
        )
        state.frontMountain?.let { mountain ->
            CarouselCaption(
                mountain = mountain,
                index = state.frontIndex,
                count = state.mountains.size,
                onSelectIndex = { onEvent(ExploreEvent.BringToFront(it)) },
                onExplore = { onEvent(ExploreEvent.ExploreFront) },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
            )
        }
    }
}

@Composable
private fun LandscapeState(state: ExploreUiState, compact: Boolean, onEvent: (ExploreEvent) -> Unit) {
    val mountain = state.activeMountain ?: return
    val hike = mountain.hike ?: return
    val progress = state.progress ?: return
    TrailLandscape(
        mountain = mountain,
        hike = hike,
        position = progress.position,
        selectedWaypoint = state.selectedWaypoint,
        onSelectWaypoint = { onEvent(ExploreEvent.SelectWaypoint(it)) },
        onDismissWaypoint = { onEvent(ExploreEvent.DismissWaypoint) },
        onLoadFailed = { onEvent(ExploreEvent.LandscapeFailed) },
    )
    Toolbar(cornerSize = 32.dp) {
        ControlStrip(
            mountain = mountain,
            hike = hike,
            progress = progress,
            compact = compact,
            onBack = { onEvent(ExploreEvent.BackToCarousel) },
            onProgress = { onEvent(ExploreEvent.SetProgress(it)) },
        )
    }
}

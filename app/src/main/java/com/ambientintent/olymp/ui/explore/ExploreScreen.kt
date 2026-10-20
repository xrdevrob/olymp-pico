package com.ambientintent.olymp.ui.explore

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.style
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase
import com.ambientintent.olymp.ui.explore.components.CarouselCaption
import com.ambientintent.olymp.ui.explore.components.ControlStrip
import com.ambientintent.olymp.ui.explore.components.CountryToggle
import com.ambientintent.olymp.ui.explore.components.LandscapePreloader
import com.ambientintent.olymp.ui.explore.components.LandscapeUnavailable
import com.ambientintent.olymp.ui.explore.components.MountainCarousel
import com.ambientintent.olymp.ui.explore.components.TrailLandscape
import com.ambientintent.olymp.ui.explore.components.rememberLandscapePreloader
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Toolbar
import kotlinx.coroutines.delay

// design-spec.json responsiveRules `compact-volume`.
private const val COMPACT_MAX_WIDTH_DP = 880
private const val MODE_FADE_MS = 450
private const val COUNTRY_OUT_MS = 180
private const val COUNTRY_IN_MS = 320
// Wait for the carousel to settle before preloading the front mountain's landscape.
private const val PRELOAD_DELAY_MS = 350L

@Composable
fun ExploreScreen() {
    val context = LocalContext.current
    val vm: ExploreViewModel = viewModel(factory = ExploreViewModelFactory(context))
    val state by vm.state.collectAsStateWithLifecycle()
    ExploreContent(state = state, onEvent = vm::onEvent)
}

@Composable
internal fun ExploreContent(state: ExploreUiState, onEvent: (ExploreEvent) -> Unit) {
    val preloader = rememberLandscapePreloader()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth.value <= COMPACT_MAX_WIDTH_DP
        when {
            state.loading -> Unit // The catalogue is bundled and parses in milliseconds; show nothing rather than flash a label.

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

            else -> AnimatedContent(
                targetState = state.mode,
                transitionSpec = {
                    fadeIn(tween(MODE_FADE_MS, delayMillis = MODE_FADE_MS / 3, easing = EaseInOutCubic)) togetherWith
                        fadeOut(tween(MODE_FADE_MS, easing = EaseInOutCubic))
                },
                contentKey = { it::class },
                label = "explore-mode",
            ) { mode ->
                // 3D content does not inherit Compose alpha, so each mode drives its own fade from this.
                val shown by transition.animateFloat(
                    transitionSpec = { tween(MODE_FADE_MS, easing = EaseInOutCubic) },
                    label = "mode-visibility",
                ) { if (it == EnterExitState.Visible) 1f else 0f }
                when (mode) {
                    ExploreMode.Carousel -> CarouselState(state, shown, preloader, onEvent)
                    is ExploreMode.Hike -> LandscapeState(state, mode, compact, preloader, onEvent)
                    is ExploreMode.Unavailable -> state.mountains.firstOrNull { it.id == mode.mountainId }?.let { mountain ->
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
private fun CarouselState(
    state: ExploreUiState,
    shown: Float,
    preloader: LandscapePreloader,
    onEvent: (ExploreEvent) -> Unit,
) {
    // Country switch: the current pucks fade out, then the new country's fade in.
    var displayedCountry by remember { mutableStateOf(state.country) }
    var displayedRotation by remember { mutableStateOf(state.rotation) }
    val countryFade = remember { Animatable(1f) }
    LaunchedEffect(state.country) {
        if (state.country != displayedCountry) {
            countryFade.animateTo(0f, tween(COUNTRY_OUT_MS, easing = EaseInOutCubic))
            displayedCountry = state.country
            countryFade.animateTo(1f, tween(COUNTRY_IN_MS, easing = EaseInOutCubic))
        }
    }
    if (state.country == displayedCountry) displayedRotation = state.rotation
    val mountains = state.catalogues.firstOrNull { it.country == displayedCountry }?.mountains.orEmpty()
    if (mountains.isEmpty()) return
    val frontIndex = Math.floorMod(displayedRotation, mountains.size)
    val front = mountains[frontIndex]
    val fade = shown * countryFade.value

    // Preload the front mountain's landscape once the carousel settles, so Explore is instant.
    val frontLandscape = front.hike?.style(state.mapStyle)?.landscapeAsset
    LaunchedEffect(frontLandscape) {
        if (frontLandscape != null) {
            delay(PRELOAD_DELAY_MS)
            preloader.prefetch(frontLandscape)
        }
    }

    Box(Modifier.fillMaxSize()) {
        MountainCarousel(
            mountains = mountains,
            rotation = displayedRotation,
            mapStyle = state.mapStyle,
            fade = fade,
            onTapItem = { onEvent(ExploreEvent.TapItem(it)) },
            onRotateBy = { onEvent(ExploreEvent.RotateBy(it)) },
        )
        CountryToggle(
            country = state.country,
            onSelect = { onEvent(ExploreEvent.SelectCountry(it)) },
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 32.dp).alpha(shown),
        )
        CarouselCaption(
            mountain = front,
            index = frontIndex,
            count = mountains.size,
            onSelectIndex = { onEvent(ExploreEvent.BringToFront(it)) },
            onExplore = { onEvent(ExploreEvent.ExploreFront) },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp).alpha(fade),
        )
    }
}

@Composable
private fun AnimatedContentScope.LandscapeState(
    state: ExploreUiState,
    mode: ExploreMode.Hike,
    compact: Boolean,
    preloader: LandscapePreloader,
    onEvent: (ExploreEvent) -> Unit,
) {
    // While this state animates out, the ViewModel has already moved on; keep showing the last values.
    val mountain = state.mountains.firstOrNull { it.id == mode.mountainId } ?: return
    val hike = mountain.hike ?: return
    var lastProgress by remember { mutableStateOf<HikeProgressUseCase.Progress?>(null) }
    state.progress?.let { lastProgress = it }
    val progress = lastProgress ?: return
    val visible = transition.targetState == EnterExitState.Visible
    val style = hike.style(state.mapStyle)

    TrailLandscape(
        mountain = mountain,
        hike = hike,
        landscapeAsset = style.landscapeAsset,
        preloader = preloader,
        visible = visible,
        rotationDeg = state.mapRotationDeg,
        position = progress.position,
        selectedWaypoint = state.selectedWaypoint.takeIf { visible },
        onSelectWaypoint = { onEvent(ExploreEvent.SelectWaypoint(it)) },
        onDismissWaypoint = { onEvent(ExploreEvent.DismissWaypoint) },
        onLoadFailed = { onEvent(ExploreEvent.LandscapeFailed) },
    )
    if (visible) {
        Toolbar(cornerSize = 32.dp) {
            ControlStrip(
                mountain = mountain,
                hike = hike,
                style = style,
                progress = progress,
                compact = compact,
                onBack = { onEvent(ExploreEvent.BackToCarousel) },
                onProgress = { onEvent(ExploreEvent.SetProgress(it)) },
                onSelectStyle = { onEvent(ExploreEvent.SelectMapStyle(it)) },
                mapRotationDeg = state.mapRotationDeg,
                onRotateMap = { onEvent(ExploreEvent.RotateMap(it)) },
                onResetNorth = { onEvent(ExploreEvent.ResetMapNorth) },
            )
        }
    }
}

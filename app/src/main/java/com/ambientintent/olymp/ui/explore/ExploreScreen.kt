package com.ambientintent.olymp.ui.explore

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ambientintent.olymp.BuildConfig
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.CountryCatalogue
import com.ambientintent.olymp.domain.usecase.PassportUseCase
import com.ambientintent.olymp.ui.settings.components.PassportSummary
import com.ambientintent.olymp.domain.model.style
import com.ambientintent.olymp.domain.usecase.HikePlaybackUseCase
import com.ambientintent.olymp.ui.explore.components.CarouselBar
import com.ambientintent.olymp.ui.explore.components.ControlStrip
import com.ambientintent.olymp.ui.explore.components.CreditsSheet
import com.ambientintent.olymp.ui.explore.components.LandscapeLoading
import com.ambientintent.olymp.ui.explore.components.LandscapePreloader
import com.ambientintent.olymp.ui.explore.components.LandscapeUnavailable
import com.ambientintent.olymp.ui.explore.components.MountainCarousel
import com.ambientintent.olymp.ui.explore.components.PerfMarks
import com.ambientintent.olymp.ui.explore.components.StoryBar
import com.ambientintent.olymp.ui.explore.components.isChinese
import com.ambientintent.olymp.domain.model.NarrationLanguage
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ambientintent.olymp.ui.explore.components.TimelineBar
import com.ambientintent.olymp.ui.explore.components.TrailLandscape
import com.ambientintent.olymp.ui.explore.components.VolumeBar
import com.ambientintent.olymp.ui.explore.components.rememberLandscapePreloader
import com.ambientintent.olymp.ui.explore.components.text
import com.ambientintent.olymp.ui.explore.components.tweenOnTimer
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import kotlinx.coroutines.delay
import com.ambientintent.olymp.ui.explore.components.animDelay
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import androidx.compose.runtime.collectAsState
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.ambientintent.olymp.ui.place.PlaceStageSession
import com.ambientintent.olymp.ui.place.PlaceStageArgs
import com.ambientintent.olymp.ui.place.PLACE_STAGE_ID
import com.ambientintent.olymp.domain.model.Milestone
import com.ambientintent.olymp.domain.model.WeatherKind
import com.ambientintent.olymp.ui.explore.components.SunClock
import com.ambientintent.olymp.ui.explore.components.WeatherStrip
import com.ambientintent.olymp.ui.explore.components.SideAction
import com.ambientintent.olymp.ui.explore.components.SideTab
import com.ambientintent.olymp.ui.explore.components.SideToggle
import com.ambientintent.olymp.ui.explore.components.SideTabs
import com.pico.spatial.ui.design.Icon
import androidx.compose.ui.res.painterResource
import com.ambientintent.olymp.ui.theme.OlympButtons
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import com.ambientintent.olymp.ui.explore.components.SINK_MS
import com.ambientintent.olymp.ui.settings.SettingsEvent
import com.ambientintent.olymp.ui.settings.SettingsLayer
import com.ambientintent.olymp.ui.settings.settingsViewModel

// design-spec.json responsiveRules `compact-volume`.
private const val COMPACT_MAX_WIDTH_DP = 880
private const val MODE_FADE_MS = 450
private const val COUNTRY_OUT_MS = 180
private const val COUNTRY_IN_MS = 320
private const val EXPLORE_MORPH_MS = 1200
// Share of the explore morph after which the hike opens and its terrain starts to rise.
private const val EXPLORE_OPEN_AT = 0.7f
// The bar's content swap (hike opened or closed, tab switched): out, then in; short, so taps land at once.
private const val BAR_FADE_OUT_MS = 90
private const val BAR_FADE_IN_MS = 160
// A zoom button's step: 1, 2, 4 (the most), and back.
private const val ZOOM_BUTTON_STEP = 2f
// Wait for the carousel to settle before preloading the front mountain's landscape.
private const val PRELOAD_DELAY_MS = 350L
// Time for a freshly added landscape to be drawn before it rises out of the plate.
internal const val HANDOVER_HOLD_MS = 1200L

@Composable
fun ExploreScreen(modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext
    val vm: ExploreViewModel = viewModel(viewModelStoreOwner = ExploreViewModelFactory.Shared, factory = ExploreViewModelFactory(app))
    // Composed without the story party's moving place (see forComposition); the 3D views read the
    // full state on their own frames through `live`.
    val composed = remember(vm) { vm.state.map { it.forComposition() }.distinctUntilChanged() }
    // The flows' first values, read once (not on every recomposition) until collection takes over.
    val initial = remember(vm) { vm.state.value }
    val state by composed.collectAsStateWithLifecycle(remember(initial) { initial.forComposition() })
    // Read only where the compass needle is drawn (a turn redraws it, nothing is recomposed).
    val mapRotation = remember(vm) { vm.state.map { it.mapRotationDeg }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initial.mapRotationDeg)
    LaunchedEffect(Unit) {
        com.ambientintent.olymp.ui.explore.components.PerfMarks.mark("explore screen composed")
        com.ambientintent.olymp.ui.explore.components.PerfMarks.watchMainThread()
    }
    // While the place Stage is open this volume is minimised and stops recomposing, so follow the
    // place directly: when it is dismissed (e.g. leaving the hike), the Stage dissolves and closes.
    LaunchedEffect(vm) {
        vm.state.map { it.revealedPlace }.distinctUntilChanged().collect { if (it == null) PlaceStageSession.requestClose() }
    }
    // The 3D views read the latest state on their own ticks, not only when the UI recomposes.
    val settingsVm = settingsViewModel()
    val settings by settingsVm.state.collectAsStateWithLifecycle()
    ExploreContent(
        state = state,
        onEvent = vm::onEvent,
        modifier = modifier,
        live = { vm.state.value },
        mapRotationDeg = { mapRotation.value },
        onOpenSettings = { settingsVm.onEvent(SettingsEvent.OpenSettings) },
        overlay = { openCredits ->
            val passport = remember(state.catalogues, state.summited) { passportSummary(state.catalogues, state.summited) }
            SettingsLayer(settings, settingsVm::onEvent, onOpenCredits = openCredits, passport = passport)
        },
    )
}

/** The passport for Settings: all stamps, then each country's, counting only walkable hikes. */
private fun passportSummary(catalogues: List<CountryCatalogue>, summited: Set<String>): PassportSummary {
    val tally = PassportUseCase()
    val all = tally(catalogues, summited)
    return PassportSummary(
        stamped = all.stamped,
        total = all.total,
        countries = catalogues.map { c ->
            val t = tally(listOf(c), summited)
            val name = when (c.country) {
                Country.Switzerland -> R.string.country_switzerland
                Country.China -> R.string.country_china
                Country.Japan -> R.string.country_japan
            }
            Triple(name, t.stamped, t.total)
        },
    )
}

@Composable
internal fun ExploreContent(
    state: ExploreUiState,
    onEvent: (ExploreEvent) -> Unit,
    modifier: Modifier = Modifier,
    live: () -> ExploreUiState = { state },
    /** The map's rotation for the compass, read as it draws (it is not in [state], see forComposition). */
    mapRotationDeg: () -> Float = { live().mapRotationDeg },
    onOpenSettings: () -> Unit = {},
    /** Settings and the tour, over the volume; given a way to open the credits. */
    overlay: @Composable (openCredits: () -> Unit) -> Unit = {},
) {
    val preloader = rememberLandscapePreloader()
    var creditsOpen by remember { mutableStateOf(false) }
    androidx.compose.runtime.SideEffect { PerfMarks.recomposed("screen") }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val compact = maxWidth.value <= COMPACT_MAX_WIDTH_DP || ExploreViewModelFactory.debugCompact
        when {
            state.loading -> Unit // The catalogue is bundled and parses in milliseconds; show nothing rather than flash a label.

            state.error != null -> Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.carousel_load_failed),
                    style = PicoTheme.typography.titleMedium,
                    color = PicoTheme.colorScheme.labelPrimary,
                    textAlign = TextAlign.Center,
                )
                Button(colors = OlympButtons.colors(), onClick = { onEvent(ExploreEvent.Retry) }) { Text(stringResource(R.string.carousel_retry)) }
            }

            else -> {
                // The carousel stays composed under the hike view, so Back shows it without reloading
                // its models; it fades with the mode like the AnimatedContent below.
                val inCarousel = state.mode == ExploreMode.Carousel
                val carouselShown = remember { Animatable(0f) }
                OnLiveChange({ live().mode == ExploreMode.Carousel }) { carousel ->
                    carouselShown.tweenOnTimer(if (carousel) 1f else 0f, MODE_FADE_MS, delayMs = if (carousel) MODE_FADE_MS / 3 else 0)
                }
                // At launch the shown country's carousel loads first; the other countries' carousels and
                // the front mountain's staged hike wait for it, so their models don't queue ahead of its.
                var carouselReady by remember { mutableStateOf(false) }
                CarouselState(state, live, { carouselShown.value }, active = inCarousel, preloader, onEvent, carouselReady) { carouselReady = true }
                LandscapeLoading(loading = inCarousel && !carouselReady, label = R.string.carousel_loading)
                // The hike whose landscape has loaded: until the explored one has, a note says it is loading.
                var readyHike by remember { mutableStateOf<String?>(null) }
                LandscapeLayer(state, live, preloader, onEvent, staging = carouselReady) { readyHike = it }
                LandscapeLoading(loading = (state.mode as? ExploreMode.Hike)?.let { it.mountainId != readyHike } == true)
                AnimatedContent(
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
                        ExploreMode.Carousel -> Unit // composed above
                        is ExploreMode.Hike -> LandscapeState(state, mode, onEvent)
                        is ExploreMode.Unavailable -> state.mountains.firstOrNull { it.id == mode.mountainId }?.let { mountain ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                LandscapeUnavailable(mountain, onBack = { onEvent(ExploreEvent.BackToCarousel) })
                            }
                        }
                    }
                }
                // One bar window for both views, its content following the mode: each Augment is a
                // system window that takes a moment to appear, so swapping content in the open bar
                // makes Back and Explore change it in the same frame as the mode.
                (state.mode as? ExploreMode.Hike)?.let { mode -> HikeTabs(state, mode, onEvent) }
                if (state.mode !is ExploreMode.Unavailable) MapStyleTabs(state, onEvent)
                if (state.mode !is ExploreMode.Unavailable) {
                    VolumeBar {
                        // Opening or leaving a hike and switching tabs change what the bar shows: the old
                        // content fades out, then the new one fades in (the bar takes the new size at once,
                        // so the system window resizes once, not on every frame). A leaving bar keeps the
                        // state it was last shown with, so it fades out whole.
                        AnimatedContent(
                            targetState = state,
                            transitionSpec = {
                                fadeIn(tween(BAR_FADE_IN_MS, delayMillis = BAR_FADE_OUT_MS)) togetherWith
                                    fadeOut(tween(BAR_FADE_OUT_MS)) using SizeTransform(clip = false) { _, _ -> snap() }
                            },
                            contentKey = { it.barContent() },
                            contentAlignment = Alignment.TopCenter,
                            label = "bar-content",
                        ) { shown ->
                            when (val mode = shown.mode) {
                                ExploreMode.Carousel -> CarouselBarContent(shown, compact, onEvent, onOpenSettings)
                                // One feature at a time, picked in the side tab bar.
                                is ExploreMode.Hike -> when (shown.shownTab) {
                                    HikeTab.Trail -> HikeStrip(shown, mode, compact, onEvent, mapRotationDeg)
                                    HikeTab.Weather -> WeatherStripHost(shown, mode, compact, onEvent)
                                    HikeTab.History -> StoryStrip(shown, mode, compact, onEvent)
                                }
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
    overlay { creditsOpen = true }
    if (creditsOpen) {
        CreditsSheet(
            versionName = BuildConfig.VERSION_NAME,
            places = state.catalogues.flatMap { it.mountains }.flatMap { it.hike?.milestones.orEmpty() }.filter { it.splat != null },
            pictures = state.catalogues.flatMap { it.mountains }.flatMap { it.hike?.story?.chapters.orEmpty() }
                .flatMap { listOfNotNull(it.image, it.now) }.distinctBy { it.asset },
            onDismiss = { creditsOpen = false },
        )
    }
}

@Composable
private fun CarouselBarContent(state: ExploreUiState, compact: Boolean, onEvent: (ExploreEvent) -> Unit, onOpenSettings: () -> Unit) {
    val mountains = state.mountains
    if (mountains.isEmpty()) return
    val index = Math.floorMod(state.rotation, mountains.size)
    CarouselBar(
        country = state.country,
        onSelectCountry = { onEvent(ExploreEvent.SelectCountry(it)) },
        mountain = mountains[index],
        onOpenSettings = onOpenSettings,
        summited = mountains[index].id in state.summited,
        explored = state.explored,
        compact = compact,
    )
}

@Composable
private fun HikeStrip(state: ExploreUiState, mode: ExploreMode.Hike, compact: Boolean, onEvent: (ExploreEvent) -> Unit, mapRotationDeg: () -> Float) {
    val mountain = state.mountains.firstOrNull { it.id == mode.mountainId } ?: return
    val hike = mountain.hike ?: return
    val progress = state.progress ?: return
    ControlStrip(
        mountain = mountain,
        hike = hike,
        style = hike.style(state.mapStyle),
        progress = progress,
        compact = compact,
        onBack = { onEvent(ExploreEvent.BackToCarousel) },
        onProgress = { onEvent(ExploreEvent.SetProgress(it)) },
        mapRotationDeg = mapRotationDeg,
        onRotateMap = { onEvent(ExploreEvent.RotateMap(it)) },
        onResetNorth = { onEvent(ExploreEvent.ResetMapNorth) },
        walking = state.walking,
        onToggleWalk = { onEvent(ExploreEvent.ToggleWalk) },
    )
}

/** The hike's side tabs (on the volume's left): Trail, Weather and, for a hike with one, its History. */
@Composable
private fun HikeTabs(state: ExploreUiState, mode: ExploreMode.Hike, onEvent: (ExploreEvent) -> Unit) {
    val hike = state.mountains.firstOrNull { it.id == mode.mountainId }?.hike ?: return
    val tabs = listOfNotNull(
        Triple(HikeTab.Trail, R.drawable.ic_route, R.string.tab_trail),
        Triple(HikeTab.Weather, R.drawable.ic_weather_clouds, R.string.tab_weather),
        hike.story?.let { Triple(HikeTab.History, R.drawable.ic_clock, R.string.tab_history) },
    )
    SideTabs(
        tabs.map { (tab, icon, label) ->
            SideTab(icon = icon, label = label, selected = state.shownTab == tab, onClick = { onEvent(ExploreEvent.SelectTab(tab)) })
        },
    )
}

/**
 * Terrain or satellite, on the volume's right in every view: the choice holds for the carousel's
 * mountains and every hike (one without satellite imagery shows its terrain).
 */
@Composable
private fun MapStyleTabs(state: ExploreUiState, onEvent: (ExploreEvent) -> Unit) {
    if (state.catalogues.none { c -> c.mountains.any { (it.hike?.styles?.size ?: 0) > 1 } }) return
    // Terrain | satellite as one two-position switch, the style on filled.
    val styles = listOf(MapStyleId.Terrain, MapStyleId.Aerial)
    val toggle = SideToggle(
        options = listOf(R.drawable.ic_map_terrain to R.string.style_terrain, R.drawable.ic_map_satellite to R.string.style_aerial),
        selected = styles.indexOf(state.mapStyle ?: MapStyleId.Terrain).coerceAtLeast(0),
    ) { onEvent(ExploreEvent.SelectMapStyle(styles[it])) }
    SideTabs(
        tabs = emptyList(),
        right = true,
        toggle = toggle,
        // On a hike, zoom in and out under it (pinching with both hands does the same).
        actions = listOf(
            if (state.mode !is ExploreMode.Hike) emptyList() else listOf(
                SideAction(R.drawable.ic_plus, R.string.map_action_zoom_in, enabled = state.mapZoom < MAP_ZOOM_MAX) {
                    onEvent(ExploreEvent.ZoomMap(ZOOM_BUTTON_STEP))
                },
                SideAction(R.drawable.ic_minus, R.string.map_action_zoom_out, enabled = state.mapZoom > 1f) {
                    onEvent(ExploreEvent.ZoomMap(1f / ZOOM_BUTTON_STEP))
                },
            ),
        ),
    )
}

@Composable
private fun WeatherStripHost(state: ExploreUiState, mode: ExploreMode.Hike, compact: Boolean, onEvent: (ExploreEvent) -> Unit) {
    val mountain = state.mountains.firstOrNull { it.id == mode.mountainId } ?: return
    val hike = mountain.hike ?: return
    WeatherStrip(
        mountain = mountain,
        hike = hike,
        forecast = state.activeForecast,
        viewTimeMs = state.viewTimeMs,
        compact = compact,
        onBack = { onEvent(ExploreEvent.BackToCarousel) },
        onViewHours = { onEvent(ExploreEvent.SetViewHours(it)) },
    )
}

@Composable
private fun StoryStrip(state: ExploreUiState, mode: ExploreMode.Hike, compact: Boolean, onEvent: (ExploreEvent) -> Unit) {
    val mountain = state.mountains.firstOrNull { it.id == mode.mountainId } ?: return
    val story = mountain.hike?.story ?: return
    val told = state.story ?: return
    // Narration speaks the language the app shows, and stops when the app goes to the background.
    val chinese = isChinese()
    LaunchedEffect(chinese) { onEvent(ExploreEvent.SetNarrationLanguage(NarrationLanguage.of(chinese))) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { onEvent(ExploreEvent.StopNarration) }
    val toggleNarration = { onEvent(ExploreEvent.ToggleNarration) }
    if (story.timeline) {
        TimelineBar(
            mountain = mountain,
            story = story,
            chapter = told.chapter,
            ended = told.ended,
            compact = compact,
            onBack = { onEvent(ExploreEvent.BackToCarousel) },
            onGoTo = { onEvent(ExploreEvent.StoryGoTo(it)) },
            narrated = told.narrated,
            narrating = told.narrating,
            onToggleNarration = toggleNarration,
        )
        return
    }
    StoryBar(
        mountain = mountain,
        story = story,
        chapter = told.chapter,
        ended = told.ended,
        compact = compact,
            onBack = { onEvent(ExploreEvent.BackToCarousel) },
        onGoTo = { onEvent(ExploreEvent.StoryGoTo(it)) },
        narrated = told.narrated,
        narrating = told.narrating,
        onToggleNarration = toggleNarration,
    )
}

@Composable
private fun CarouselState(
    state: ExploreUiState,
    live: () -> ExploreUiState,
    /** Read on every tick by the carousel's own timer, so the fade is smooth. */
    shown: () -> Float,
    active: Boolean,
    preloader: LandscapePreloader,
    onEvent: (ExploreEvent) -> Unit,
    /** The shown country's carousel is up: the others may load. */
    shownReady: Boolean,
    onShownReady: () -> Unit,
) {
    // Country switch: the current pucks fade out, then the new country's fade in.
    var displayedCountry by remember { mutableStateOf(state.country) }
    var displayedRotation by remember { mutableIntStateOf(state.rotation) }
    val countryFade = remember { Animatable(1f) }
    LaunchedEffect(state.country) {
        if (state.country != displayedCountry) {
            PerfMarks.mark("country ${state.country}")
            countryFade.tweenOnTimer(0f, COUNTRY_OUT_MS)
            displayedCountry = state.country
            countryFade.tweenOnTimer(1f, COUNTRY_IN_MS)
            PerfMarks.mark("country ${state.country} shown")
        }
    }
    if (state.country == displayedCountry) displayedRotation = state.rotation
    val mountains = state.catalogues.firstOrNull { it.country == displayedCountry }?.mountains.orEmpty()
    // Back from a hike: as the terrain finishes sinking into the plate, the ring reopens and the
    // mountains rise back out of it.
    val explore = remember { Animatable(0f) }
    OnLiveChange({ live().mode == ExploreMode.Carousel }) { carousel ->
        if (carousel && explore.value > 0f) {
            animDelay(SINK_MS * 3L / 4)
            explore.tweenOnTimer(0f, EXPLORE_MORPH_MS)
        }
    }
    if (mountains.isEmpty()) return
    val frontIndex = Math.floorMod(displayedRotation, mountains.size)
    val front = mountains[frontIndex]

    // Preload the front mountain's landscape once the carousel settles, so Explore is instant.
    val frontLandscape = front.hike?.style(state.mapStyle)?.landscapeAsset
    LaunchedEffect(frontLandscape, shownReady) {
        if (frontLandscape != null && shownReady) {
            delay(PRELOAD_DELAY_MS)
            preloader.prefetch(frontLandscape)
        }
    }

    // Explore: the mountains sink into the plate, and the hike's landscape (staged under the carousel,
    // so already loaded) rises out of the same plate. The hike opens before the morph ends, so the
    // terrain's slow start overlaps the ring closing: opening at the end left the plate looking empty
    // for about half a second while the rise eased in (emulator recordings). The morph runs in its own
    // scope, since opening the hike restarts this effect.
    val morphScope = rememberCoroutineScope()
    LaunchedEffect(state.exploreRequested) {
        if (active && state.exploreRequested && front.hike != null && explore.value == 0f) {
            PerfMarks.mark("explore requested ${front.id}")
            morphScope.launch { explore.tweenOnTimer(1f, EXPLORE_MORPH_MS) }
            animDelay((EXPLORE_MORPH_MS * EXPLORE_OPEN_AT).toLong())
            PerfMarks.mark("explore front ${front.id}")
            onEvent(ExploreEvent.ExploreFront)
        }
    }
    val startExplore: () -> Unit = { onEvent(ExploreEvent.RequestExplore) }

    // Every country's carousel stays composed (hidden ones invisible and inert), so switching
    // country fades between loaded models instead of loading new ones.
    Box(Modifier.fillMaxSize()) {
        state.catalogues.forEach { catalogue ->
            key(catalogue.country) {
                val displayed = catalogue.country == displayedCountry
                if (displayed || shownReady) MountainCarousel(
                    mountains = catalogue.mountains,
                    rotation = if (displayed) displayedRotation else 0,
                    mapStyle = state.mapStyle,
                    fade = { if (displayed) shown() * countryFade.value else 0f },
                    explore = { if (displayed) explore.value else 0f },
                    interactive = displayed && active,
                    onTapItem = { if (it == frontIndex) startExplore() else onEvent(ExploreEvent.BringToFront(it)) },
                    onRotateBy = { onEvent(ExploreEvent.RotateBy(it)) },
                    summited = state.summited,
                    onReady = { if (displayed) onShownReady() },
                )
            }
        }
    }
}

/**
 * The landscape of the hike being explored, or, on the carousel, of the front mountain: built ahead
 * of time (hidden under the carousel) so Explore only has to raise it, with no wait for the view, its
 * markers and its model to be created and first drawn. One instance per hike, kept across the switch
 * between carousel and hike so the staged view is the one that rises.
 */
@Composable
private fun LandscapeLayer(
    state: ExploreUiState,
    live: () -> ExploreUiState,
    preloader: LandscapePreloader,
    onEvent: (ExploreEvent) -> Unit,
    /** The carousel is up, so the front mountain's hike may be staged under it. */
    staging: Boolean,
    /** A mountain's landscape is loaded and placed. */
    onReady: (mountainId: String) -> Unit = {},
) {
    val hikeMode = state.mode as? ExploreMode.Hike
    val front = state.mountains.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(state.rotation, it.size)] }
    // Stage the front mountain once the carousel settles on it, not on every mountain spun past.
    var staged by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(front?.id, hikeMode, staging) {
        if (hikeMode != null || !staging) return@LaunchedEffect
        delay(PRELOAD_DELAY_MS)
        staged = front?.takeIf { it.hike != null }?.id
        PerfMarks.mark("stage ${staged}")
    }
    val mountainId = hikeMode?.mountainId ?: staged
    val mountain = state.mountains.firstOrNull { it.id == mountainId } ?: return
    val hike = mountain.hike ?: return
    val visible = hikeMode != null
    key(hike.id) {
        val opening = remember { HikePlaybackUseCase().openingRotationDeg(hike.route, hike.northX, hike.northZ) }
        // A staged view that failed to load only reports it once it is explored.
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(failed, visible) { if (failed && visible) onEvent(ExploreEvent.LandscapeFailed) }
        TrailLandscape(
            mountain = mountain,
            hike = hike,
            landscapeAsset = hike.style(state.mapStyle).landscapeAsset,
            preloader = preloader,
            visible = { (live().mode as? ExploreMode.Hike)?.mountainId == mountain.id },
            // Staged at the angle the hike opens at, so it rises without turning.
            rotationDeg = { if (live().mode is ExploreMode.Hike) live().mapRotationDeg else opening },
            position = { live().story?.position ?: live().progress?.position },
            // Story mode: which chapter is told and how far the party has come (null: the trail view).
            storyAt = { live().story?.let { it.chapter to it.fraction } },
            selectedWaypoint = state.selectedWaypoint.takeIf { visible },
            onSelectWaypoint = { onEvent(ExploreEvent.SelectWaypoint(it)) },
            onDismissWaypoint = { onEvent(ExploreEvent.DismissWaypoint) },
            onLoadFailed = { failed = true },
            onReady = { onReady(mountain.id) },
            onRotateMap = { onEvent(ExploreEvent.RotateMap(it)) },
            onShowPlace = { onEvent(ExploreEvent.ShowPlace(it)) },
            arrival = state.arrival.takeIf { visible },
            walkingMinutes = state.progress?.totalMinutes ?: 0,
            onStoryGoTo = { onEvent(ExploreEvent.StoryGoTo(it)) },
            pictureOpen = state.pictureOpen,
            onPicture = { onEvent(ExploreEvent.ShowPicture(it)) },
            onExitStory = { onEvent(ExploreEvent.ExitStory) },
            zoom = { if (live().mode is ExploreMode.Hike) live().mapZoom else 1f },
            onZoomBy = { onEvent(ExploreEvent.ZoomMap(it)) },
            // Weather over the trail view; a story's map stays clear, so its pins and pictures read.
            weather = { live().let { if (it.mode is ExploreMode.Hike && it.story == null) it.shownWeather else WeatherKind.Clear } },
            windFromDeg = { live().takeIf { it.activeMountain?.id == mountain.id }?.shownReading?.windFromDeg },
            // Light for the time the slider shows (now, unless moved ahead).
            time = { live().viewTimeMs?.let(java.time.Instant::ofEpochMilli) ?: SunClock.now() },
            showSky = { live().let { it.mode is ExploreMode.Hike && it.story == null } },
            showSkyPaths = { live().let { it.mode is ExploreMode.Hike && it.shownTab == HikeTab.Weather } },
            estimatedGrade = state.country != Country.Switzerland,
        )
    }
}

@Composable
private fun AnimatedContentScope.LandscapeState(
    state: ExploreUiState,
    mode: ExploreMode.Hike,
    onEvent: (ExploreEvent) -> Unit,
) {
    val mountain = state.mountains.firstOrNull { it.id == mode.mountainId } ?: return
    val hike = mountain.hike ?: return
    val visible = transition.targetState == EnterExitState.Visible

    val placeIndex = state.revealedPlace
    PlaceStageLauncher(
        place = placeIndex?.let { hike.milestones.getOrNull(it) }.takeIf { visible },
        onEvent = onEvent,
    )
}

/**
 * Opens [place]'s scene around the viewer in the place Stage (which minimises this volume); when
 * the Stage closes, the place view ends here too.
 */
@Composable
private fun PlaceStageLauncher(place: Milestone?, onEvent: (ExploreEvent) -> Unit) {
    val navigator = LocalSpatialNavigator.current
    val name = (place?.splat?.name ?: place?.name)?.text()
    LaunchedEffect(place) {
        val args = place?.let { PlaceStageArgs.of(it, name.orEmpty()) } ?: return@LaunchedEffect
        PerfMarks.mark("open place stage")
        val result = navigator.openStage(PLACE_STAGE_ID, StageStyle.Mixed, args.toBundle())
        PerfMarks.mark("place stage opened")
        if (result !is OpenStageResult.Allowed) onEvent(ExploreEvent.HidePlace)
    }
    val stageOpen by PlaceStageSession.isOpen.collectAsState()
    var wasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(stageOpen) {
        if (stageOpen) {
            wasOpen = true
        } else if (wasOpen) {
            wasOpen = false
            onEvent(ExploreEvent.HidePlace)
        }
    }
}

/**
 * Runs [onChange] with [read]'s value whenever it changes (and once at the start), cancelling the
 * previous run. Polled on a timer: in a volume the frame clock can deliver a state change through
 * recomposition a second late, which stalls 3D transitions that start on it.
 */
@Composable
private fun <T> OnLiveChange(read: () -> T, onChange: suspend CoroutineScope.(T) -> Unit) {
    val currentRead by rememberUpdatedState(read)
    val currentOnChange by rememberUpdatedState(onChange)
    LaunchedEffect(Unit) {
        var last: Any? = OnLiveChangeUnset
        var run: Job? = null
        while (true) {
            val value = currentRead()
            if (value != last) {
                last = value
                run?.cancel()
                run = launch { currentOnChange(value) }
            }
            delay(LIVE_POLL_MS)
        }
    }
}

/** What the volume bar shows for [this] state: its content crossfades when this changes. */
private fun ExploreUiState.barContent(): Any = when (val mode = mode) {
    is ExploreMode.Hike -> mode.mountainId to shownTab
    else -> mode::class
}

private object OnLiveChangeUnset
private const val LIVE_POLL_MS = 16L

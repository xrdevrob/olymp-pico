package com.ambientintent.olymp.ui.explore

import com.ambientintent.olymp.domain.model.ModelPoint
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.data.repository.NoWeatherRepository
import com.ambientintent.olymp.data.repository.WeatherRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ambientintent.olymp.domain.usecase.CarouselLayoutUseCase
import com.ambientintent.olymp.domain.usecase.HikePlaybackUseCase
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase
import com.ambientintent.olymp.domain.usecase.PassportUseCase
import com.ambientintent.olymp.data.repository.PassportRepository
import com.ambientintent.olymp.data.repository.InMemoryPassportRepository
import com.ambientintent.olymp.domain.usecase.LoadCatalogueUseCase
import com.ambientintent.olymp.domain.usecase.StoryPlaybackUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import com.ambientintent.olymp.ui.explore.components.AnimClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val FRAME_MS = 16L
// Fraction of the remaining turn applied per frame while following the hiker.
private const val FOLLOW_EASE = 0.035f
// Live weather is fetched again after this long.
private const val LIVE_WEATHER_MAX_AGE_MS = 15 * 60 * 1000L
private const val HOUR_MS = 60 * 60 * 1000L

class ExploreViewModel(
    private val loadCatalogue: LoadCatalogueUseCase,
    private val hikeProgress: HikeProgressUseCase,
    private val playback: HikePlaybackUseCase = HikePlaybackUseCase(),
    private val storyPlayback: StoryPlaybackUseCase = StoryPlaybackUseCase(),
    private val passport: PassportRepository = InMemoryPassportRepository(),
    private val tallyPassport: PassportUseCase = PassportUseCase(),
    /** Events replayed once the catalogue has loaded (debug launch scripts). */
    private val startupEvents: List<ExploreEvent> = emptyList(),
    /** Current weather at the trailheads; [NoWeatherRepository] keeps every hike in its usual weather. */
    private val weatherNow: WeatherRepository = NoWeatherRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _state = MutableStateFlow(ExploreUiState())
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    init {
        load()
    }

    /** Fetches the weather now at [hike]'s trailhead, unless a recent reading is at hand. */
    private fun fetchLiveWeather(hike: Hike) {
        val known = _state.value.liveWeather[hike.id]
        if (known != null && clock() - known.fetchedAtMs < LIVE_WEATHER_MAX_AGE_MS) return
        viewModelScope.launch {
            val forecast = weatherNow.forecast(hike.startLat, hike.startLon) ?: return@launch
            _state.update { it.copy(liveWeather = it.liveWeather + (hike.id to forecast)) }
        }
    }

    private var playJob: Job? = null
    private var followMap = true

    fun onEvent(event: ExploreEvent) {
        // While Explore sinks the carousel (exploreRequested until ExploreFront), the carousel stays
        // put: its bar is still on screen, but switching country or mountain then would explore a
        // different mountain than the one sinking.
        if (_state.value.exploreRequested && event.changesCarousel()) return
        // The arrival countdown only runs while the viewer just watches: anything they do stops it.
        if (_state.value.arrival?.secondsLeft != null && event.keepsArrivalCountdown().not()) stopArrivalCountdown()
        // Leaving the finish (or the hike) ends the arrival altogether.
        when (event) {
            is ExploreEvent.SetProgress, is ExploreEvent.JumpToMilestone, ExploreEvent.BackToCarousel, ExploreEvent.TogglePlay,
            ExploreEvent.LandscapeFailed, is ExploreEvent.SelectCountry, ExploreEvent.StartStory, is ExploreEvent.ShowPlace ->
                if (_state.value.arrival != null) _state.update { it.copy(arrival = null) }
            else -> Unit
        }
        // Anything that takes over the hike view stops playback; the user's own scrub pauses it.
        when (event) {
            is ExploreEvent.SetProgress, is ExploreEvent.JumpToMilestone, ExploreEvent.BackToCarousel,
            ExploreEvent.LandscapeFailed, is ExploreEvent.SelectCountry -> stopPlayback()
            is ExploreEvent.RotateMap, ExploreEvent.ResetMapNorth -> followMap = false
            else -> Unit
        }
        // Leaving the hike view ends its story; the story's own controls take over from hike playback.
        when (event) {
            ExploreEvent.BackToCarousel, ExploreEvent.LandscapeFailed, is ExploreEvent.SelectCountry, ExploreEvent.ExitStory -> stopStory()
            ExploreEvent.StartStory -> stopPlayback()
            else -> Unit
        }
        // Moving on from a place closes its 3D view.
        when (event) {
            is ExploreEvent.SetProgress, is ExploreEvent.JumpToMilestone, ExploreEvent.BackToCarousel,
            ExploreEvent.LandscapeFailed, is ExploreEvent.SelectCountry, ExploreEvent.TogglePlay ->
                if (_state.value.revealedPlace != null) _state.update { it.copy(revealedPlace = null) }
            else -> Unit
        }
        when (event) {
            is ExploreEvent.SelectCountry -> _state.update {
                if (it.country == event.country) it
                else it.copy(
                    country = event.country,
                    rotation = 0,
                    mode = ExploreMode.Carousel,
                    progress = null,
                    selectedWaypoint = null,
                )
            }

            is ExploreEvent.RotateBy -> _state.update {
                if (it.mode != ExploreMode.Carousel) it else it.copy(rotation = it.rotation + event.steps)
            }

            is ExploreEvent.BringToFront -> _state.update {
                val count = it.mountains.size
                if (it.mode != ExploreMode.Carousel || event.index !in 0 until count) it
                else it.copy(rotation = CarouselLayoutUseCase.rotationToFront(it.rotation, event.index, count))
            }

            is ExploreEvent.TapItem -> onEvent(
                if (event.index == _state.value.frontIndex) ExploreEvent.ExploreFront
                else ExploreEvent.BringToFront(event.index),
            )

            ExploreEvent.RequestExplore -> _state.update {
                if (it.mode == ExploreMode.Carousel && it.frontMountain?.hike != null) it.copy(exploreRequested = true) else it
            }

            is ExploreEvent.Wait -> Unit

            ExploreEvent.ExploreFront -> {
                _state.update {
                    val mountain = it.frontMountain
                    val hike = mountain?.hike
                    if (it.mode != ExploreMode.Carousel || hike == null) it
                    else it.copy(
                        exploreRequested = false,
                        mode = ExploreMode.Hike(mountain.id),
                        progress = hikeProgress(hike, 0f),
                        mapRotationDeg = playback.openingRotationDeg(hike.route, hike.northX, hike.northZ),
                        mapZoom = 1f,
                        weather = null,
                        viewTimeMs = null,
                        hikeTab = HikeTab.Trail,
                    )
                }
                _state.value.activeMountain?.hike?.let(::fetchLiveWeather)
                // A mountain with a timeline opens on its history; the trail is its last stop.
                if (_state.value.activeMountain?.hike?.story?.timeline == true) onEvent(ExploreEvent.StartStory)
            }

            ExploreEvent.BackToCarousel -> _state.update {
                it.copy(mode = ExploreMode.Carousel, progress = null, selectedWaypoint = null, pictureOpen = false)
            }

            ExploreEvent.LandscapeFailed -> _state.update {
                val mode = it.mode as? ExploreMode.Hike ?: return@update it
                it.copy(mode = ExploreMode.Unavailable(mode.mountainId), progress = null, selectedWaypoint = null)
            }

            is ExploreEvent.SelectWaypoint -> _state.update {
                val hike = it.activeMountain?.hike
                if (it.mode !is ExploreMode.Hike || hike == null || event.index !in hike.milestones.indices) it
                // Tapping the open waypoint's marker again closes its popover.
                else it.copy(selectedWaypoint = event.index.takeIf { i -> i != it.selectedWaypoint })
            }

            ExploreEvent.DismissWaypoint -> _state.update { it.copy(selectedWaypoint = null) }

            is ExploreEvent.SelectMapStyle -> _state.update { it.copy(mapStyle = event.style) }

            // Unbounded so animations always take the direction the user turned; display code wraps it.
            is ExploreEvent.RotateMap -> _state.update { it.copy(mapRotationDeg = it.mapRotationDeg + event.deltaDeg) }

            is ExploreEvent.ZoomMap -> _state.update {
                if (it.mode !is ExploreMode.Hike) it else it.copy(mapZoom = (it.mapZoom * event.factor).coerceIn(1f, MAP_ZOOM_MAX))
            }

            ExploreEvent.ResetMapZoom -> _state.update { it.copy(mapZoom = 1f) }

            is ExploreEvent.SelectWeather -> _state.update { if (it.mode !is ExploreMode.Hike) it else it.copy(weather = event.kind) }

            // Back to north along the shorter way round.
            ExploreEvent.ResetMapNorth -> _state.update {
                val wrapped = ((it.mapRotationDeg % 360f) + 540f) % 360f - 180f
                it.copy(mapRotationDeg = it.mapRotationDeg - wrapped)
            }

            is ExploreEvent.SetProgress -> _state.update {
                val hike = it.activeMountain?.hike ?: return@update it
                it.copy(progress = hikeProgress(hike, event.fraction))
            }

            is ExploreEvent.JumpToMilestone -> _state.update {
                val hike = it.activeMountain?.hike ?: return@update it
                val milestone = hike.milestones.getOrNull(event.index) ?: return@update it
                it.copy(progress = hikeProgress(hike, hikeProgress.fractionOf(hike, milestone)))
            }

            is ExploreEvent.ShowPlace -> _state.update {
                val milestone = it.activeMountain?.hike?.milestones?.getOrNull(event.index)
                if (it.mode !is ExploreMode.Hike || milestone?.splat == null) it
                else it.copy(revealedPlace = event.index, selectedWaypoint = null)
            }

            ExploreEvent.HidePlace -> _state.update { it.copy(revealedPlace = null) }

            is ExploreEvent.SelectTab -> {
                if (_state.value.mode is ExploreMode.Hike) {
                    if (event.tab == HikeTab.History) {
                        if (_state.value.story == null) onEvent(ExploreEvent.StartStory)
                    } else {
                        if (_state.value.story != null) onEvent(ExploreEvent.ExitStory)
                        _state.update { it.copy(hikeTab = event.tab) }
                    }
                }
            }

            is ExploreEvent.SetViewHours -> _state.update {
                val hours = event.hours.coerceIn(0, VIEW_HOURS_MAX)
                val hour = clock() / HOUR_MS * HOUR_MS
                it.copy(viewTimeMs = if (hours == 0) null else hour + hours * HOUR_MS)
            }

            is ExploreEvent.ShowPicture -> _state.update { it.copy(pictureOpen = event.open && it.story != null) }

            ExploreEvent.TogglePlay -> if (_state.value.playing) stopPlayback() else startPlayback()

            ExploreEvent.StayOnMap -> Unit // the countdown already stopped above

            is ExploreEvent.ShowPassport -> _state.update { it.copy(passportOpen = event.open) }
            ExploreEvent.Retry -> load()

            ExploreEvent.StartStory -> {
                val hike = _state.value.activeMountain?.hike
                val story = hike?.story
                if (_state.value.mode is ExploreMode.Hike && story != null) {
                    val at = story.chapters.first().at
                    followMap = true
                    // A timeline holds the map still, turned once so its summit (the highest place)
                    // is at the back and the lower ground, with its stations and huts, faces the viewer.
                    val turn = story.takeIf { it.timeline }?.chapters?.mapNotNull { it.focus }?.maxByOrNull { it.y }
                        ?.let { top -> playback.followRotationDeg(ModelPoint(1f - top.x, top.y, 1f - top.z), hike.northX, hike.northZ, _state.value.mapRotationDeg) }
                    _state.update {
                        it.copy(
                            story = StoryUiState(chapter = 0, fraction = at, position = storyPlayback.positionAt(story, at)),
                            selectedWaypoint = null,
                            mapRotationDeg = turn ?: it.mapRotationDeg,
                        )
                    }
                }
            }

            is ExploreEvent.StoryGoTo -> goToChapter(event.chapter)

            is ExploreEvent.StoryStep -> _state.value.story?.let { goToChapter(it.chapter + event.steps) }

            ExploreEvent.StoryTogglePlay -> _state.value.story?.let { story ->
                if (story.playing) {
                    storyPlayJob?.cancel()
                    _state.update { s -> s.copy(story = s.story?.copy(playing = false)) }
                } else {
                    startStoryPlay()
                }
            }

            ExploreEvent.ExitStory -> Unit // handled with the other exits above
        }
    }


    /** Replays launch-script events in order, honouring [ExploreEvent.Wait] pauses. */
    private fun replay(events: List<ExploreEvent>) {
        if (events.isEmpty()) return
        viewModelScope.launch {
            events.forEach { if (it is ExploreEvent.Wait) delay((it.millis * AnimClock.scale).toLong()) else onEvent(it) }
        }
    }

    private fun startPlayback() {
        val start = _state.value
        val hike = start.activeMountain?.hike ?: return
        if (start.mode !is ExploreMode.Hike) return
        val from = start.progress?.fraction?.takeIf { it < 1f } ?: 0f
        val durationMs = playback.durationMs(hikeProgress(hike, 0f).totalMinutes)
        followMap = true
        _state.update { it.copy(playing = true, selectedWaypoint = null) }
        playJob = viewModelScope.launch {
            var fraction = from
            while (fraction < 1f) {
                delay(FRAME_MS)
                fraction = (fraction + FRAME_MS.toFloat() / (durationMs * AnimClock.scale)).coerceAtMost(1f)
                val progress = hikeProgress(hike, fraction)
                _state.update { s ->
                    val target = progress.position?.takeIf { followMap }
                        ?.let { playback.followRotationDeg(it, hike.northX, hike.northZ, s.mapRotationDeg) }
                    s.copy(
                        progress = progress,
                        mapRotationDeg = target?.let { s.mapRotationDeg + (it - s.mapRotationDeg) * FOLLOW_EASE } ?: s.mapRotationDeg,
                    )
                }
            }
            // Arrival, the summit moment: the finish popover celebrates and counts down to its scene
            // around the viewer. The countdown is visible and any action stops it, so the immersive
            // scene never opens by surprise.
            val finish = hike.milestones.lastIndex.takeIf { it >= 0 } ?: return@launch
            val hasScene = hike.milestones[finish].splat != null
            // Walking a hike to its finish stamps the summit passport.
            val stamp = stampSummit((start.mode as ExploreMode.Hike).mountainId, finish)
            _state.update {
                it.copy(
                    playing = false,
                    selectedWaypoint = finish,
                    arrival = stamp.copy(secondsLeft = ARRIVAL_COUNTDOWN_S.takeIf { hasScene }),
                )
            }
            if (hasScene) arrivalJob = viewModelScope.launch {
                for (left in ARRIVAL_COUNTDOWN_S downTo 1) {
                    _state.update { s -> s.copy(arrival = s.arrival?.copy(secondsLeft = left)) }
                    delay((1000 * AnimClock.scale).toLong())
                }
                arrivalJob = null
                onEvent(ExploreEvent.ShowPlace(finish))
            }
        }
    }

    private var arrivalJob: Job? = null

    /** Stamps [mountainId] in the passport and returns the tally for the finish at [finish]. */
    private fun stampSummit(mountainId: String, finish: Int): Arrival {
        val newStamp = mountainId !in _state.value.summited
        passport.stamp(mountainId)
        val summited = _state.value.summited + mountainId
        val tally = tallyPassport(_state.value.catalogues, summited)
        _state.update { it.copy(summited = summited) }
        return Arrival(finish, null, tally.stamped, tally.total, newStamp)
    }

    private fun stopArrivalCountdown() {
        arrivalJob?.cancel()
        arrivalJob = null
        _state.update { s -> s.copy(arrival = s.arrival?.copy(secondsLeft = null)) }
    }

    private fun stopPlayback() {
        playJob?.cancel()
        playJob = null
        if (_state.value.playing) _state.update { it.copy(playing = false) }
    }

    private var storyTravelJob: Job? = null
    private var storyPlayJob: Job? = null

    /**
     * Shows [chapter] and walks the party there along the story route, the map turning to keep it
     * in view. A user's own step stops Play.
     */
    private fun goToChapter(chapter: Int, fromPlay: Boolean = false): Job? {
        val s = _state.value
        val story = s.activeMountain?.hike?.story ?: return null
        val current = s.story ?: return null
        val target = chapter.coerceIn(story.chapters.indices)
        if (!fromPlay) {
            storyPlayJob?.cancel()
            storyPlayJob = null
        }
        _state.update { it.copy(story = it.story?.copy(chapter = target, playing = fromPlay && it.story.playing)) }
        val from = current.fraction
        val to = story.chapters[target].at
        val durationMs = storyPlayback.travelMs(from, to)
        followMap = true
        storyTravelJob?.cancel()
        return viewModelScope.launch {
            var elapsed = 0L
            while (true) {
                delay(FRAME_MS)
                elapsed += FRAME_MS
                val t = (elapsed / (durationMs * AnimClock.scale)).toFloat().coerceAtMost(1f)
                val fraction = from + (to - from) * storyPlayback.ease(t)
                val position = storyPlayback.positionAt(story, fraction)
                // A chapter that reveals a line (the fall) turns its far end to the viewer instead.
                val focus = story.lines.firstOrNull { it.fromChapter == target }?.model?.lastOrNull() ?: position
                _state.update { st ->
                    // A timeline keeps the map still: its places are spread over the whole map, and
                    // turning to each would swing the view (and the tile's cut edges) around.
                    val target = focus?.takeIf { followMap && !story.timeline }
                        ?.let { playback.followRotationDeg(it, hike(st)?.northX ?: 0f, hike(st)?.northZ ?: 0f, st.mapRotationDeg) }
                    st.copy(
                        story = st.story?.copy(fraction = fraction, position = position),
                        mapRotationDeg = target?.let { st.mapRotationDeg + (it - st.mapRotationDeg) * FOLLOW_EASE } ?: st.mapRotationDeg,
                    )
                }
                if (t >= 1f) break
            }
            // Following the story to its end stamps the summit, as walking the hike does.
            val mode = _state.value.mode
            if (target == story.chapters.lastIndex && mode is ExploreMode.Hike && _state.value.story?.stamp == null) {
                val stamp = stampSummit(mode.mountainId, hike(s)?.milestones?.lastIndex ?: 0)
                _state.update { it.copy(story = it.story?.copy(stamp = stamp)) }
            }
        }.also { storyTravelJob = it }
    }

    private fun hike(s: ExploreUiState) = s.activeMountain?.hike

    /** Play: read the current chapter, move on, and repeat until the last one has been read. */
    private fun startStoryPlay() {
        val story = _state.value.activeMountain?.hike?.story ?: return
        val start = _state.value.story ?: return
        // Playing from the end starts the story over.
        val first = if (start.chapter == story.chapters.lastIndex) 0 else start.chapter
        _state.update { it.copy(story = it.story?.copy(playing = true)) }
        storyPlayJob = viewModelScope.launch {
            var chapter = first
            if (chapter != start.chapter) goToChapter(chapter, fromPlay = true)?.join()
            while (true) {
                storyTravelJob?.join()
                delay((storyPlayback.readMs(story.chapters[chapter]) * AnimClock.scale).toLong())
                if (chapter == story.chapters.lastIndex) break
                chapter++
                goToChapter(chapter, fromPlay = true)
            }
            _state.update { it.copy(story = it.story?.copy(playing = false)) }
        }
    }

    private fun stopStory() {
        storyPlayJob?.cancel()
        storyTravelJob?.cancel()
        storyPlayJob = null
        storyTravelJob = null
        if (_state.value.story != null) _state.update { it.copy(story = null, pictureOpen = false) }
    }

    private fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runCatching { loadCatalogue() }
                .onSuccess { catalogues ->
                    _state.update { it.copy(loading = false, catalogues = catalogues, summited = passport.load()) }
                    replay(startupEvents)
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message ?: e.toString()) } }
        }
    }
}

private fun ExploreEvent.changesCarousel() = when (this) {
    is ExploreEvent.SelectCountry, is ExploreEvent.RotateBy, is ExploreEvent.BringToFront,
    is ExploreEvent.TapItem, ExploreEvent.RequestExplore -> true
    else -> false
}

/** Events that leave the arrival countdown running: the map turning on its own, script pauses. */
private fun ExploreEvent.keepsArrivalCountdown() = when (this) {
    is ExploreEvent.Wait, is ExploreEvent.ShowPlace -> true
    else -> false
}

/** Seconds the summit moment counts down before stepping into the finish's scene. */
private const val ARRIVAL_COUNTDOWN_S = 4

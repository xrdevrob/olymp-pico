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
import com.ambientintent.olymp.domain.usecase.NarrationUseCase
import com.ambientintent.olymp.data.audio.NarrationPlayer
import com.ambientintent.olymp.data.audio.NoNarrationPlayer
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
    /** Which story chapters have a narration clip, and where narration goes after one. */
    private val narration: NarrationUseCase = NarrationUseCase(),
    /** Speaks the clips; [NoNarrationPlayer] stays silent. */
    private val narrator: NarrationPlayer = NoNarrationPlayer,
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

    private var followMap = true

    fun onEvent(event: ExploreEvent) {
        // While Explore sinks the carousel (exploreRequested until ExploreFront), the carousel stays
        // put: its bar is still on screen, but switching country or mountain then would explore a
        // different mountain than the one sinking.
        if (_state.value.exploreRequested && event.changesCarousel()) return
        // Leaving the hike ends the arrival (moving along the trail decides it below).
        when (event) {
            ExploreEvent.BackToCarousel, ExploreEvent.LandscapeFailed, is ExploreEvent.SelectCountry, ExploreEvent.StartStory, is ExploreEvent.ShowPlace ->
                if (_state.value.arrival != null) _state.update { it.copy(arrival = null) }
            is ExploreEvent.RotateMap, ExploreEvent.ResetMapNorth -> followMap = false
            else -> Unit
        }
        // Taking the hiker in hand, or leaving the trail, stops the walk.
        when (event) {
            is ExploreEvent.SetProgress, is ExploreEvent.JumpToMilestone, ExploreEvent.BackToCarousel,
            ExploreEvent.LandscapeFailed, is ExploreEvent.SelectCountry, ExploreEvent.StartStory,
            is ExploreEvent.ShowPlace, is ExploreEvent.SelectTab -> stopWalk()
            else -> Unit
        }
        // Leaving the hike view ends its story.
        when (event) {
            ExploreEvent.BackToCarousel, ExploreEvent.LandscapeFailed, is ExploreEvent.SelectCountry, ExploreEvent.ExitStory -> stopStory()
            else -> Unit
        }
        // Moving on from a place closes its 3D view.
        when (event) {
            is ExploreEvent.SetProgress, is ExploreEvent.JumpToMilestone, ExploreEvent.BackToCarousel,
            ExploreEvent.LandscapeFailed, is ExploreEvent.SelectCountry ->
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
                val opened = _state.value.activeMountain ?: return
                if (_state.value.mode !is ExploreMode.Hike) return
                opened.hike?.let(::fetchLiveWeather)
                if (!_state.value.explored) {
                    passport.markExplored()
                    _state.update { it.copy(explored = true) }
                }
                // A mountain with a timeline opens on its history, the trail its last stop; once its
                // story has been heard to the end, it opens on the trail.
                if (opened.hike?.story?.timeline == true && opened.id !in _state.value.storiesHeard) onEvent(ExploreEvent.StartStory)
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

            is ExploreEvent.SetProgress -> {
                val hike = _state.value.activeMountain?.hike ?: return
                moveAlongTrail(hike, event.fraction)
            }

            ExploreEvent.ToggleWalk -> if (walkJob != null) stopWalk() else startWalk()

            is ExploreEvent.JumpToMilestone -> {
                val hike = _state.value.activeMountain?.hike ?: return
                val milestone = hike.milestones.getOrNull(event.index) ?: return
                moveAlongTrail(hike, hikeProgress.fractionOf(hike, milestone))
            }

            is ExploreEvent.ShowPlace -> {
                _state.update {
                    val milestone = it.activeMountain?.hike?.milestones?.getOrNull(event.index)
                    if (it.mode !is ExploreMode.Hike || milestone?.splat == null) it
                    else it.copy(revealedPlace = event.index, selectedWaypoint = null)
                }
                // The place Stage takes the viewer away from the map: the narration stops with it.
                if (_state.value.revealedPlace != null) stopNarration()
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
                            story = StoryUiState(
                                chapter = 0,
                                fraction = at,
                                position = storyPlayback.positionAt(story, at),
                                narrated = narration.clipFor(story, 0, it.narrationLanguage) != null,
                            ),
                            selectedWaypoint = null,
                            mapRotationDeg = turn ?: it.mapRotationDeg,
                        )
                    }
                }
            }

            is ExploreEvent.StoryGoTo -> {
                goToChapter(event.chapter)
                // Narration follows the chapter shown.
                if (_state.value.story?.narrating == true) startNarration()
            }

            ExploreEvent.ExitStory -> Unit // handled with the other exits above

            ExploreEvent.ToggleNarration -> if (_state.value.story?.narrating == true) stopNarration() else startNarration()

            ExploreEvent.StopNarration -> stopNarration()

            is ExploreEvent.SetNarrationAutoAdvance -> _state.update { it.copy(narrationAutoAdvance = event.on) }

            is ExploreEvent.SetNarrationLanguage -> {
                if (_state.value.narrationLanguage != event.language) {
                    _state.update { it.copy(narrationLanguage = event.language) }
                    refreshNarrated()
                    // Switching language mid-clip starts the chapter again in the new one.
                    if (_state.value.story?.narrating == true) startNarration()
                }
            }
        }
    }


    /** Replays launch-script events in order, honouring [ExploreEvent.Wait] pauses. */
    private fun replay(events: List<ExploreEvent>) {
        if (events.isEmpty()) return
        viewModelScope.launch {
            events.forEach {
                if (it is ExploreEvent.Wait) delay((it.millis * AnimClock.scale).toLong())
                else {
                    com.ambientintent.olymp.ui.explore.components.PerfMarks.mark("script $it")
                    onEvent(it)
                }
            }
        }
    }

    /**
     * Moves the hiker to [fraction] along the trail. Reaching the finish is the summit moment: the
     * finish's card celebrates (with "Stand here" when it has a scene) and the summit passport is
     * stamped; leaving the finish ends it.
     */
    private fun moveAlongTrail(hike: Hike, fraction: Float) {
        val mode = _state.value.mode as? ExploreMode.Hike ?: return
        val progress = hikeProgress(hike, fraction)
        val finish = hike.milestones.lastIndex
        val atFinish = finish >= 0 && progress.fraction >= ARRIVAL_FRACTION
        val arrival = when {
            !atFinish -> null
            else -> _state.value.arrival ?: stampSummit(mode.mountainId, finish)
        }
        _state.update {
            it.copy(
                progress = progress,
                arrival = arrival,
                selectedWaypoint = if (atFinish && it.arrival == null) finish else it.selectedWaypoint,
            )
        }
    }

    /** Stamps [mountainId] in the passport and returns the tally for the finish at [finish]. */
    private fun stampSummit(mountainId: String, finish: Int): Arrival {
        val newStamp = mountainId !in _state.value.summited
        passport.stamp(mountainId)
        val summited = _state.value.summited + mountainId
        val tally = tallyPassport(_state.value.catalogues, summited)
        _state.update { it.copy(summited = summited) }
        return Arrival(finish, tally.stamped, tally.total, newStamp)
    }

    private var storyTravelJob: Job? = null

    /**
     * Shows [chapter] and walks the party there along the story route, the map turning to keep it
     * in view.
     */
    private fun goToChapter(chapter: Int): Job? {
        val s = _state.value
        val story = s.activeMountain?.hike?.story ?: return null
        val current = s.story ?: return null
        val target = chapter.coerceIn(story.chapters.indices)
        _state.update {
            it.copy(story = it.story?.copy(chapter = target, narrated = narration.clipFor(story, target, it.narrationLanguage) != null))
        }
        val from = current.fraction
        val to = story.chapters[target].at
        val durationMs = storyPlayback.travelMs(from, to)
        followMap = true
        storyTravelJob?.cancel()
        return viewModelScope.launch {
            var elapsed = 0L
            var tickNs = System.nanoTime()
            while (true) {
                delay(FRAME_MS)
                val nowNs = System.nanoTime()
                elapsed += tickMs(tickNs, nowNs)
                tickNs = nowNs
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
            // Following the story to its end: the mountain opens on its trail from now on, and the bar
            // points on to walking it (only the walk to the finish stamps the summit).
            val mode = _state.value.mode
            if (target == story.chapters.lastIndex && mode is ExploreMode.Hike && _state.value.story?.ended == false) {
                passport.markStoryHeard(mode.mountainId)
                _state.update { it.copy(story = it.story?.copy(ended = true), storiesHeard = it.storiesHeard + mode.mountainId) }
            }
        }.also { storyTravelJob = it }
    }

    private fun hike(s: ExploreUiState) = s.activeMountain?.hike

    private var walkJob: Job? = null

    /**
     * Walks the hiker from where it stands to the finish (from the start again if it is there), at
     * a pace that takes [WALK_MS] for the whole trail, arriving as a drag to the finish does.
     */
    private fun startWalk() {
        val hike = hike(_state.value) ?: return
        if (_state.value.mode !is ExploreMode.Hike || _state.value.story != null) return
        val start = _state.value.progress?.fraction?.takeIf { it < ARRIVAL_FRACTION } ?: 0f
        _state.update { it.copy(walking = true) }
        walkJob = viewModelScope.launch {
            var fraction = start
            var tickNs = System.nanoTime()
            while (fraction < 1f) {
                delay(FRAME_MS)
                val nowNs = System.nanoTime()
                fraction = (fraction + tickMs(tickNs, nowNs) / (WALK_MS * AnimClock.scale)).coerceAtMost(1f)
                tickNs = nowNs
                moveAlongTrail(hike, fraction)
            }
            walkJob = null
            _state.update { it.copy(walking = false) }
        }
    }

    private fun stopWalk() {
        walkJob?.cancel()
        walkJob = null
        if (_state.value.walking) _state.update { it.copy(walking = false) }
    }

    // Each clip started gets a new token; callbacks from an older clip (or after a stop) are ignored.
    private var narrationToken = 0
    private var nextClipJob: Job? = null

    /** Speaks the chapter shown, in the narration language; a chapter without a clip ends the narration. */
    private fun startNarration() {
        val s = _state.value
        val story = hike(s)?.story ?: return
        val told = s.story ?: return
        val path = narration.clipFor(story, told.chapter, s.narrationLanguage) ?: return stopNarration()
        nextClipJob?.cancel()
        val token = ++narrationToken
        _state.update { it.copy(story = it.story?.copy(narrating = true)) }
        narrator.play(path, onFinished = { onClipFinished(token) }, onInterrupted = { if (token == narrationToken) stopNarration() })
    }

    /** A clip played to its end: on to the next narrated chapter (auto-advance), or the narration ends. */
    private fun onClipFinished(token: Int) {
        if (token != narrationToken) return
        val s = _state.value
        val story = hike(s)?.story
        val told = s.story
        val next = if (story == null || told == null) null else narration.nextAfter(story, told.chapter, s.narrationLanguage, s.narrationAutoAdvance)
        if (next == null) {
            _state.update { it.copy(story = it.story?.copy(narrating = false)) }
            return
        }
        goToChapter(next)
        // The party sets off first; the next clip starts once it is under way.
        nextClipJob = viewModelScope.launch {
            delay((NarrationUseCase.NEXT_CLIP_PAUSE_MS * AnimClock.scale).toLong())
            if (token == narrationToken) startNarration()
        }
    }

    private fun stopNarration() {
        narrationToken++
        nextClipJob?.cancel()
        nextClipJob = null
        if (_state.value.story?.narrating == true) {
            narrator.stop()
            _state.update { it.copy(story = it.story?.copy(narrating = false)) }
        }
    }

    /** Whether the chapter shown has a clip in the narration language (the control shows only then). */
    private fun refreshNarrated() = _state.update { s ->
        val story = hike(s)?.story
        val told = s.story
        if (story == null || told == null) s
        else s.copy(story = told.copy(narrated = narration.clipFor(story, told.chapter, s.narrationLanguage) != null))
    }

    override fun onCleared() {
        stopNarration()
        narrator.release()
    }

    private fun stopStory() {
        stopNarration()
        storyTravelJob?.cancel()
        storyTravelJob = null
        if (_state.value.story != null) _state.update { it.copy(story = null, pictureOpen = false) }
    }

    private fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runCatching { loadCatalogue() }
                .onSuccess { catalogues ->
                    _state.update {
                        it.copy(
                            loading = false,
                            catalogues = catalogues,
                            summited = passport.load(),
                            storiesHeard = passport.storiesHeard(),
                            explored = passport.explored(),
                        )
                    }
                    replay(startupEvents)
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message ?: e.toString()) } }
        }
    }
}

private fun ExploreEvent.changesCarousel() = when (this) {
    is ExploreEvent.SelectCountry, is ExploreEvent.RotateBy, is ExploreEvent.BringToFront,
    ExploreEvent.RequestExplore -> true
    else -> false
}

/**
 * Time a timer tick moves an animation on: as long as the tick really took (a slow device, where a
 * 16 ms delay often takes 30-60 ms, moves at the same speed), at least a frame (tests run on virtual
 * time, where no real time passes), and at most [MAX_TICK_MS] (no leap after a pause).
 */
private fun tickMs(fromNs: Long, toNs: Long): Long = ((toNs - fromNs) / 1_000_000).coerceIn(FRAME_MS, MAX_TICK_MS)

private const val MAX_TICK_MS = 100L

/** The walk control takes the hiker over the whole trail in this time. */
private const val WALK_MS = 40_000f

/** The hiker this close to the end of the trail (0..1) has reached the finish. */
private const val ARRIVAL_FRACTION = 0.995f

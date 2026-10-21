package com.ambientintent.olymp.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ambientintent.olymp.domain.usecase.CarouselLayoutUseCase
import com.ambientintent.olymp.domain.usecase.HikePlanUseCase
import com.ambientintent.olymp.domain.usecase.HikePlaybackUseCase
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase
import com.ambientintent.olymp.domain.usecase.LoadCatalogueUseCase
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

class ExploreViewModel(
    private val loadCatalogue: LoadCatalogueUseCase,
    private val hikeProgress: HikeProgressUseCase,
    private val playback: HikePlaybackUseCase = HikePlaybackUseCase(),
    private val planHike: HikePlanUseCase = HikePlanUseCase(),
    /** Events replayed once the catalogue has loaded (debug launch scripts). */
    private val startupEvents: List<ExploreEvent> = emptyList(),
) : ViewModel() {

    private val _state = MutableStateFlow(ExploreUiState())
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    init {
        load()
    }

    private var playJob: Job? = null
    private var followMap = true

    fun onEvent(event: ExploreEvent) {
        // While Explore sinks the carousel (exploreRequested until ExploreFront), the carousel stays
        // put: its bar is still on screen, but switching country or mountain then would explore a
        // different mountain than the one sinking.
        if (_state.value.exploreRequested && event.changesCarousel()) return
        // Anything that takes over the hike view stops playback; the user's own scrub pauses it.
        when (event) {
            is ExploreEvent.SetProgress, is ExploreEvent.JumpToMilestone, ExploreEvent.BackToCarousel,
            ExploreEvent.LandscapeFailed, is ExploreEvent.SelectCountry -> stopPlayback()
            is ExploreEvent.RotateMap, ExploreEvent.ResetMapNorth -> followMap = false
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

            ExploreEvent.ExploreFront -> _state.update {
                val mountain = it.frontMountain
                val hike = mountain?.hike
                if (it.mode != ExploreMode.Carousel || hike == null) it
                else it.copy(
                    exploreRequested = false,
                    mode = ExploreMode.Hike(mountain.id),
                    progress = hikeProgress(hike, 0f),
                    mapRotationDeg = playback.openingRotationDeg(hike.route, hike.northX, hike.northZ),
                )
            }

            ExploreEvent.BackToCarousel -> _state.update {
                it.copy(mode = ExploreMode.Carousel, progress = null, selectedWaypoint = null, planOpen = false)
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

            is ExploreEvent.StepDeparture -> _state.update {
                if (it.focusedMountain?.hike == null) return@update it
                val departure = (it.departureMinutes + event.steps * HikePlanUseCase.DEPARTURE_STEP_MIN)
                    .coerceIn(HikePlanUseCase.DEPARTURE_RANGE_MIN)
                it.copy(departureMinutes = departure)
            }

            is ExploreEvent.ShowPlace -> _state.update {
                val milestone = it.activeMountain?.hike?.milestones?.getOrNull(event.index)
                if (it.mode !is ExploreMode.Hike || milestone?.splat == null) it
                else it.copy(revealedPlace = event.index, selectedWaypoint = null)
            }

            ExploreEvent.HidePlace -> _state.update { it.copy(revealedPlace = null) }

            is ExploreEvent.ShowPlan -> _state.update {
                it.copy(planOpen = event.open && it.focusedMountain?.hike != null)
            }

            ExploreEvent.TogglePlay -> if (_state.value.playing) stopPlayback() else startPlayback()

            ExploreEvent.Retry -> load()
        }
        refreshPlan()
    }

    /** Keeps [ExploreUiState.plan] on the focused hike and departure, recomputed only when either changes. */
    private fun refreshPlan() {
        val s = _state.value
        val hike = s.focusedMountain?.hike
        val key = hike?.id to s.departureMinutes
        if (key == planKey && (hike == null) == (s.plan == null)) return
        planKey = key
        _state.update { it.copy(plan = hike?.let { h -> planHike(h, it.departureMinutes) }) }
    }

    private var planKey: Pair<String?, Int>? = null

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
            // Arrival: open the finish waypoint. Its scene surrounds the viewer, so it opens only
            // when they choose "View in 3D" there.
            val finish = hike.milestones.lastIndex.takeIf { it >= 0 }
            _state.update { it.copy(playing = false, selectedWaypoint = finish) }
        }
    }

    private fun stopPlayback() {
        playJob?.cancel()
        playJob = null
        if (_state.value.playing) _state.update { it.copy(playing = false) }
    }

    private fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runCatching { loadCatalogue() }
                .onSuccess { catalogues ->
                    _state.update { it.copy(loading = false, catalogues = catalogues) }
                    refreshPlan()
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

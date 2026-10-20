package com.ambientintent.olymp.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ambientintent.olymp.domain.usecase.CarouselLayoutUseCase
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase
import com.ambientintent.olymp.domain.usecase.LoadCatalogueUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExploreViewModel(
    private val loadCatalogue: LoadCatalogueUseCase,
    private val hikeProgress: HikeProgressUseCase,
    /** Events replayed once the catalogue has loaded (debug launch scripts). */
    private val startupEvents: List<ExploreEvent> = emptyList(),
) : ViewModel() {

    private val _state = MutableStateFlow(ExploreUiState())
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun onEvent(event: ExploreEvent) {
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

            ExploreEvent.ExploreFront -> _state.update {
                val mountain = it.frontMountain
                val hike = mountain?.hike
                if (it.mode != ExploreMode.Carousel || hike == null) it
                else it.copy(mode = ExploreMode.Hike(mountain.id), progress = hikeProgress(hike, 0f), mapRotationDeg = 0f)
            }

            ExploreEvent.BackToCarousel -> _state.update {
                it.copy(mode = ExploreMode.Carousel, progress = null, selectedWaypoint = null)
            }

            ExploreEvent.LandscapeFailed -> _state.update {
                val mode = it.mode as? ExploreMode.Hike ?: return@update it
                it.copy(mode = ExploreMode.Unavailable(mode.mountainId), progress = null, selectedWaypoint = null)
            }

            is ExploreEvent.SelectWaypoint -> _state.update {
                val hike = it.activeMountain?.hike
                if (it.mode !is ExploreMode.Hike || hike == null || event.index !in hike.milestones.indices) it
                else it.copy(selectedWaypoint = event.index)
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

            ExploreEvent.Retry -> load()
        }
    }

    private fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runCatching { loadCatalogue() }
                .onSuccess { catalogues ->
                    _state.update { it.copy(loading = false, catalogues = catalogues) }
                    startupEvents.forEach(::onEvent)
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message ?: e.toString()) } }
        }
    }
}

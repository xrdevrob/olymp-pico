package com.ambientintent.olymp.ui.settings

import androidx.lifecycle.ViewModel
import com.ambientintent.olymp.data.repository.SettingsRepository
import com.ambientintent.olymp.domain.model.TourStep
import com.ambientintent.olymp.domain.usecase.TourUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Settings (the app's language) and the first-run tour, which starts on the first launch and can be
 * replayed from Settings. The tour counts as seen once it is finished or skipped.
 */
class SettingsViewModel(
    private val repository: SettingsRepository,
    private val tour: TourUseCase = TourUseCase(),
) : ViewModel() {
    private val _state = MutableStateFlow(
        withTour(SettingsUiState(language = repository.language), if (repository.tourSeen) null else tour.first()),
    )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    fun onEvent(event: SettingsEvent) {
        when (event) {
            SettingsEvent.OpenSettings -> _state.update { it.copy(settingsOpen = true) }
            SettingsEvent.CloseSettings -> _state.update { it.copy(settingsOpen = false) }
            is SettingsEvent.SelectLanguage -> {
                repository.language = event.language
                _state.update { it.copy(language = event.language) }
            }
            SettingsEvent.ReplayTour -> _state.update { withTour(it.copy(settingsOpen = false), tour.first()) }
            SettingsEvent.TourNext -> _state.update { s ->
                val next = s.tourStep?.let(tour::next)
                if (next == null) repository.tourSeen = true
                withTour(s, next)
            }
            SettingsEvent.TourBack -> _state.update { s -> withTour(s, s.tourStep?.let(tour::previous)) }
            SettingsEvent.TourSkip -> {
                repository.tourSeen = true
                _state.update { withTour(it, null) }
            }
        }
    }

    private fun withTour(state: SettingsUiState, step: TourStep?) = state.copy(
        tourStep = step,
        tourNumber = step?.let(tour::number) ?: 0,
        tourCount = tour.count,
        tourLast = step != null && tour.isLast(step),
    )
}

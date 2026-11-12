package com.ambientintent.olymp.ui.settings

import com.ambientintent.olymp.domain.model.AppLanguage
import com.ambientintent.olymp.domain.model.TourStep

data class SettingsUiState(
    val language: AppLanguage = AppLanguage.System,
    val settingsOpen: Boolean = false,
    /** The tour step on show; null when the tour is not running. */
    val tourStep: TourStep? = null,
    /** [tourStep]'s position from 1, and the number of steps. */
    val tourNumber: Int = 0,
    val tourCount: Int = 0,
    val tourLast: Boolean = false,
)

sealed interface SettingsEvent {
    data object OpenSettings : SettingsEvent
    data object CloseSettings : SettingsEvent
    data class SelectLanguage(val language: AppLanguage) : SettingsEvent
    /** Closes Settings and runs the tour from its first step. */
    data object ReplayTour : SettingsEvent
    data object TourNext : SettingsEvent
    data object TourBack : SettingsEvent
    data object TourSkip : SettingsEvent
}

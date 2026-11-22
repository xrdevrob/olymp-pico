package com.ambientintent.olymp.ui.settings

import android.content.res.Configuration
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ambientintent.olymp.domain.model.AppLanguage
import com.ambientintent.olymp.ui.settings.components.PassportSummary
import com.ambientintent.olymp.ui.settings.components.SettingsSheet
import com.ambientintent.olymp.ui.settings.components.TourCard

@Composable
internal fun settingsViewModel(): SettingsViewModel {
    val app = LocalContext.current.applicationContext
    return viewModel(viewModelStoreOwner = SettingsViewModelFactory.Shared, factory = SettingsViewModelFactory(app))
}

/** Shows [content] in the language picked in Settings (the headset's, unless one was picked). */
@Composable
fun LocalizedApp(content: @Composable () -> Unit) {
    val state by settingsViewModel().state.collectAsStateWithLifecycle()
    LocalizedContent(state.language, content)
}

/**
 * Provides [language]'s configuration and resources to [content], so string resources, number
 * formats and catalogue text (which read [LocalConfiguration]) follow it without restarting the
 * app. The context itself is kept: spatial gestures and windows need the real activity.
 */
@Composable
internal fun LocalizedContent(language: AppLanguage, content: @Composable () -> Unit) {
    val tag = language.tag
    if (tag == null) {
        content()
        return
    }
    val context = LocalContext.current
    val base = LocalConfiguration.current
    val configuration = remember(base, tag) {
        Configuration(base).apply { setLocales(LocaleList.forLanguageTags(tag)) }
    }
    val resources = remember(context, configuration) { context.createConfigurationContext(configuration).resources }
    CompositionLocalProvider(
        LocalConfiguration provides configuration,
        LocalResources provides resources,
        content = content,
    )
}

/**
 * The Settings sheet and the tour card, over the hike volume. [onOpenCredits] opens the credits
 * sheet, which Settings links to.
 */
@Composable
fun SettingsLayer(
    state: SettingsUiState,
    onEvent: (SettingsEvent) -> Unit,
    onOpenCredits: () -> Unit,
    /** The summit passport, shown at the top of Settings. */
    passport: PassportSummary? = null,
) {
    LaunchedEffect(Unit) {
        if (SettingsViewModelFactory.debugOpenCredits) {
            SettingsViewModelFactory.debugOpenCredits = false
            onOpenCredits()
        }
    }
    state.tourStep?.let { step ->
        TourCard(
            step = step,
            number = state.tourNumber,
            count = state.tourCount,
            last = state.tourLast,
            onNext = { onEvent(SettingsEvent.TourNext) },
            onBack = { onEvent(SettingsEvent.TourBack) },
            onSkip = { onEvent(SettingsEvent.TourSkip) },
        )
    }
    if (state.settingsOpen) {
        SettingsSheet(
            passport = passport,
            language = state.language,
            onSelectLanguage = { onEvent(SettingsEvent.SelectLanguage(it)) },
            onReplayTour = { onEvent(SettingsEvent.ReplayTour) },
            onOpenCredits = {
                onEvent(SettingsEvent.CloseSettings)
                onOpenCredits()
            },
            onDismiss = { onEvent(SettingsEvent.CloseSettings) },
        )
    }
}

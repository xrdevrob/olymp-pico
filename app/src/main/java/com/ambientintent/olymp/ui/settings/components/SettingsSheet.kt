package com.ambientintent.olymp.ui.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.AppLanguage
import com.ambientintent.olymp.ui.explore.components.SheetCloseButton
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Sheet

/** The summit passport as Settings shows it: all stamps, then each country's (its name, stamped, of). */
class PassportSummary(val stamped: Int, val total: Int, val countries: List<Triple<Int, Int, Int>>)

/** Settings: the summit passport, the app's language, the tour again, and the credits. */
@Composable
internal fun SettingsSheet(
    passport: PassportSummary?,
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onReplayTour: () -> Unit,
    onOpenCredits: () -> Unit,
    onDismiss: () -> Unit,
) {
    Sheet(
        leadingAction = null,
        trailingAction = { SheetCloseButton(onClose = onDismiss) },
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_title)) },
    ) {
        Column(Modifier.width(480.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            if (passport != null && passport.total > 0) {
                Section(R.string.settings_passport, R.string.settings_passport_body) {
                    Text(
                        stringResource(R.string.settings_passport_total, passport.stamped, passport.total),
                        style = PicoTheme.typography.titleSmall,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                    val countries = passport.countries.map { (name, stamped, of) ->
                        stringResource(R.string.settings_passport_country, stringResource(name), stamped, of)
                    }
                    Text(
                        countries.joinToString("  ·  "),
                        style = PicoTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                }
            }
            Section(R.string.settings_language, R.string.settings_language_body) {
                LanguageToggle(language, onSelectLanguage)
            }
            Section(R.string.settings_tour, R.string.settings_tour_body) {
                Button(colors = OlympButtons.colors(), onClick = onReplayTour) { Text(stringResource(R.string.settings_tour_replay)) }
            }
            Section(R.string.credits_title, R.string.settings_credits_body) {
                Button(colors = OlympButtons.colors(), onClick = onOpenCredits) { Text(stringResource(R.string.settings_credits_show)) }
            }
        }
    }
}

@Composable
private fun Section(heading: Int, body: Int, control: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // A step above the body (titleSmall read barely heavier than it on the glass in captures).
        Text(stringResource(heading), style = PicoTheme.typography.titleMedium, color = PicoTheme.colorScheme.labelPrimary)
        Text(stringResource(body), style = PicoTheme.typography.bodyMediumMultiline, color = PicoTheme.colorScheme.labelSecondary)
        control()
    }
}

/** System | English | 中文: each language named in itself, so it can be found in either. */
@Composable
private fun LanguageToggle(language: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    SegmentControl(modifier = Modifier.fillMaxWidth()) {
        listOf(
            AppLanguage.System to R.string.settings_language_system,
            AppLanguage.English to R.string.settings_language_english,
            AppLanguage.Chinese to R.string.settings_language_chinese,
        ).forEach { (option, label) ->
            SegmentItem(
                selected = language == option,
                onClick = { onSelect(option) },
                title = { Text(stringResource(label)) },
            )
        }
    }
}

package com.ambientintent.olymp.ui.explore.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.LocalizedText
import java.text.NumberFormat
import java.util.Locale

/**
 * The locale the UI is shown in: that of the string resources, which follow the language picked in
 * Settings in every window (a window ornament provides its own configuration, but not resources).
 */
@Composable
@ReadOnlyComposable
internal fun uiLocale(): Locale = LocalResources.current.configuration.locales[0]

@Composable
@ReadOnlyComposable
internal fun isChinese(): Boolean = uiLocale().language == Locale.CHINESE.language

@Composable
@ReadOnlyComposable
internal fun LocalizedText.text(): String = resolve(isChinese())

@Composable
@ReadOnlyComposable
internal fun km(value: Double): String {
    val format = NumberFormat.getNumberInstance(uiLocale()).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    return stringResource(R.string.unit_km, format.format(value))
}

@Composable
@ReadOnlyComposable
internal fun meters(value: Int): String =
    stringResource(R.string.unit_m, NumberFormat.getIntegerInstance(uiLocale()).format(value))

@Composable
@ReadOnlyComposable
internal fun duration(minutes: Int): String =
    if (minutes >= 60) stringResource(R.string.duration_h_min, minutes / 60, minutes % 60)
    else stringResource(R.string.duration_min, minutes)

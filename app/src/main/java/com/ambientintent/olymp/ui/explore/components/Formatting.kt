package com.ambientintent.olymp.ui.explore.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.LocalizedText
import java.text.NumberFormat
import java.util.Locale

@Composable
@ReadOnlyComposable
internal fun isChinese(): Boolean = LocalConfiguration.current.locales[0].language == Locale.CHINESE.language

@Composable
@ReadOnlyComposable
internal fun LocalizedText.text(): String = resolve(isChinese())

@Composable
@ReadOnlyComposable
internal fun km(value: Double): String {
    val format = NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0]).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    return stringResource(R.string.unit_km, format.format(value))
}

@Composable
@ReadOnlyComposable
internal fun meters(value: Int): String =
    stringResource(R.string.unit_m, NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0]).format(value))

@Composable
@ReadOnlyComposable
internal fun duration(minutes: Int): String =
    if (minutes >= 60) stringResource(R.string.duration_h_min, minutes / 60, minutes % 60)
    else stringResource(R.string.duration_min, minutes)

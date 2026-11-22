package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Hike
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import java.time.Month
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle

/**
 * What to know before setting out, in the start pin's popover: difficulty (estimated outside
 * Switzerland), the season (flagged when today is outside it), getting there, and any caution.
 */
@Composable
internal fun StartFacts(hike: Hike, estimatedGrade: Boolean) {
    val facts = hike.facts ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // The grade and the season need no headings: "T4 · Alpine hike · Jul – Sep".
        val grade = stringResource(
            if (estimatedGrade) R.string.plan_grade_value_estimated else R.string.plan_grade_value,
            facts.difficulty,
            stringResource(gradeName(facts.difficulty)),
        )
        Text(
            "$grade · ${months(facts.bestMonths)}",
            style = PicoTheme.typography.bodyMediumMultiline,
            color = PicoTheme.colorScheme.labelPrimary,
        )
        val zone = runCatching { ZoneId.of(hike.timeZone) }.getOrDefault(ZoneId.of("UTC"))
        if (ZonedDateTime.ofInstant(SunClock.now(), zone).monthValue !in facts.bestMonths) {
            Warning(stringResource(R.string.plan_out_of_season))
        }
        Fact(stringResource(R.string.plan_access), facts.access.text())
        facts.note?.let { Warning(it.text()) }
    }
}

/** What waits at the end, in the finish pin's popover: the lift back, and food and lodging. */
@Composable
internal fun FinishFacts(hike: Hike) {
    val facts = hike.facts ?: return
    if (facts.lift == null && facts.stops == null) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        facts.lift?.let { Fact(stringResource(R.string.plan_lift), it.text()) }
        facts.stops?.let { Fact(stringResource(R.string.plan_stops), it.text()) }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // A step stronger than tertiary: the headings were near invisible on the light glass.
        Text(label, style = PicoTheme.typography.labelSmall, color = PicoTheme.colorScheme.labelSecondary)
        Text(value, style = PicoTheme.typography.bodyMediumMultiline, color = PicoTheme.colorScheme.labelPrimary)
    }
}

/** A caution line: readable primary text, flagged by an alert-tinted icon (amber text is too faint on glass). */
@Composable
private fun Warning(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(
            painter = painterResource(R.drawable.ic_exclamation_mark_fill),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = PicoTheme.colorScheme.alert,
        )
        Text(text, style = PicoTheme.typography.bodyMediumMultiline, color = PicoTheme.colorScheme.labelPrimary, modifier = Modifier.weight(1f))
    }
}

private fun gradeName(grade: String): Int = when (grade) {
    "T1" -> R.string.sac_t1
    "T2" -> R.string.sac_t2
    "T3" -> R.string.sac_t3
    "T4" -> R.string.sac_t4
    "T5" -> R.string.sac_t5
    else -> R.string.sac_t6
}

/** "Jul – Sep" (zh "7月至9月"), or a list when the season wraps or has gaps. */
@Composable
internal fun months(months: Set<Int>): String {
    val locale = uiLocale()
    val sorted = months.sorted()
    fun name(m: Int) = Month.of(m).getDisplayName(TextStyle.SHORT, locale)
    return if (sorted.isNotEmpty() && sorted.last() - sorted.first() == sorted.size - 1) {
        if (sorted.size == 1) name(sorted.first()) else stringResource(R.string.months_range, name(sorted.first()), name(sorted.last()))
    } else {
        sorted.joinToString(stringResource(R.string.months_separator)) { name(it) }
    }
}

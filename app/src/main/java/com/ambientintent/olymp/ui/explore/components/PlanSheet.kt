package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.usecase.HikePlanUseCase
import com.ambientintent.olymp.domain.usecase.HikePlanUseCase.Daylight
import com.pico.spatial.ui.design.HorizontalDivider
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Stepper
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Sheet
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.abs

/** Hike facts and start-time planning for the open hike. */
@Composable
internal fun PlanSheet(
    mountain: Mountain,
    hike: Hike,
    plan: HikePlanUseCase.Plan,
    estimatedGrade: Boolean,
    onStepDeparture: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Sheet(
        leadingAction = null,
        trailingAction = { SheetCloseButton(onClose = onDismiss) },
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plan_title, mountain.name.text(), hike.name.text())) },
    ) {
        Column(Modifier.width(620.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val facts = hike.facts
            if (facts != null) {
                Fact(
                    stringResource(R.string.plan_grade),
                    stringResource(
                        if (estimatedGrade) R.string.plan_grade_value_estimated else R.string.plan_grade_value,
                        facts.difficulty,
                        stringResource(gradeName(facts.difficulty)),
                    ),
                )
                Fact(stringResource(R.string.plan_season), months(facts.bestMonths))
                if (!plan.inSeason) Warning(stringResource(R.string.plan_out_of_season))
                Fact(stringResource(R.string.plan_access), facts.access.text())
                facts.lift?.let { Fact(stringResource(R.string.plan_lift), it.text()) }
                facts.stops?.let { Fact(stringResource(R.string.plan_stops), it.text()) }
                facts.note?.let { Warning(it.text()) }
                HorizontalDivider()
            }
            // Planner: departure → arrival, against today's sunset at the trailhead.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.plan_start), style = PicoTheme.typography.titleSmall, color = PicoTheme.colorScheme.labelPrimary)
                // The default step icons are faint on the sheet's glass; full-contrast ones read as enabled.
                Stepper(
                    value = clock(plan.departure),
                    onStep = onStepDeparture,
                    decreaseIcon = { StepIcon(R.drawable.ic_minus) },
                    increaseIcon = { StepIcon(R.drawable.ic_plus) },
                )
            }
            Fact(stringResource(R.string.plan_arrive), stringResource(R.string.plan_arrive_value, clock(plan.arrival), duration(plan.walkingMinutes)))
            plan.sunset?.let { Fact(stringResource(R.string.plan_sunset), clock(it)) }
            plan.daylightMarginMinutes?.let { margin ->
                val (text, color) = when (plan.daylight) {
                    Daylight.Comfortable -> stringResource(R.string.plan_daylight_ok, duration(margin)) to PicoTheme.colorScheme.passable
                    Daylight.Tight -> stringResource(R.string.plan_daylight_tight, duration(margin)) to PicoTheme.colorScheme.alert
                    Daylight.AfterDark -> stringResource(R.string.plan_daylight_dark, duration(abs(margin))) to PicoTheme.colorScheme.error
                }
                Status(text, color)
            }
            Text(stringResource(R.string.plan_sunset_note), style = PicoTheme.typography.labelSmall, color = PicoTheme.colorScheme.labelTertiary)
        }
    }
}

@Composable
private fun StepIcon(icon: Int) {
    Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp), tint = PicoTheme.colorScheme.labelPrimary)
}

@Composable
private fun Fact(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelTertiary, modifier = Modifier.width(140.dp))
        Text(value, style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelPrimary)
    }
}

/** The daylight verdict: readable primary text, its state carried by a tinted clock icon. */
@Composable
private fun Status(text: String, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painter = painterResource(R.drawable.ic_clock), contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
        Text(text, style = PicoTheme.typography.titleSmall, color = PicoTheme.colorScheme.labelPrimary)
    }
}

/** A caution line: readable primary text, flagged by an alert-tinted icon (amber text is too faint on glass). */
@Composable
private fun Warning(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(
            painter = painterResource(R.drawable.ic_exclamation_mark_fill),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = PicoTheme.colorScheme.alert,
        )
        Text(text, style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelPrimary)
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

private fun clock(time: LocalTime): String = time.format(DateTimeFormatter.ofPattern("HH:mm"))

/** "Jul – Sep" (zh "7月至9月"), or a list when the season wraps or has gaps. */
@Composable
private fun months(months: Set<Int>): String {
    val locale = LocalConfiguration.current.locales[0]
    val sorted = months.sorted()
    fun name(m: Int) = Month.of(m).getDisplayName(TextStyle.SHORT, locale)
    return if (sorted.isNotEmpty() && sorted.last() - sorted.first() == sorted.size - 1) {
        if (sorted.size == 1) name(sorted.first()) else stringResource(R.string.months_range, name(sorted.first()), name(sorted.last()))
    } else {
        sorted.joinToString(stringResource(R.string.months_separator)) { name(it) }
    }
}


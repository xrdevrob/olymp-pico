package com.ambientintent.olymp.ui.planner.components

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Guide
import com.ambientintent.olymp.domain.model.GuideSection
import com.ambientintent.olymp.ui.explore.components.text
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.HorizontalDivider
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.ToggleableChip

private const val FACT_LABEL_DP = 200

/** The section that belongs to story [chapter]: the last one whose chapter is at or before it. */
internal fun Guide.sectionFor(chapter: Int): Int? =
    sections.indices.lastOrNull { i -> sections[i].chapter?.let { it <= chapter } == true }

/**
 * The field guide: one chip per section, and the selected section's text and facts. A section
 * that belongs to a story chapter can show that chapter on the map while the hike is explored.
 */
@Composable
internal fun FieldGuide(
    guide: Guide,
    selected: Int,
    exploring: Boolean,
    onSelect: (Int) -> Unit,
    onShowChapter: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val section = guide.sections[selected.coerceIn(guide.sections.indices)]
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(guide.sections.size) { i ->
                ToggleableChip({ Text(guide.sections[i].title.text()) }, isToggleOn = i == selected, onClick = { onSelect(i) })
            }
        }
        SectionBody(section)
        section.chapter?.let { chapter ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(colors = OlympButtons.colors(), onClick = { onShowChapter(chapter) }, enabled = exploring) {
                    Text(stringResource(R.string.guide_show_on_map))
                }
                if (!exploring) {
                    Text(
                        stringResource(R.string.guide_explore_first),
                        style = PicoTheme.typography.labelSmall,
                        color = PicoTheme.colorScheme.labelTertiary,
                    )
                }
            }
        }
        HorizontalDivider()
        Text(
            stringResource(R.string.guide_sources, guide.sources.mapNotNull { Uri.parse(it).host }.distinct().joinToString(", ")),
            style = PicoTheme.typography.labelSmall,
            color = PicoTheme.colorScheme.labelTertiary,
        )
    }
}

@Composable
private fun SectionBody(section: GuideSection) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(section.title.text(), style = PicoTheme.typography.titleLarge, color = PicoTheme.colorScheme.labelPrimary)
        Text(section.body.text(), style = PicoTheme.typography.bodyLarge, color = PicoTheme.colorScheme.labelSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            section.facts.forEach { fact ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Text(
                        fact.label.text(),
                        style = PicoTheme.typography.labelLarge,
                        color = PicoTheme.colorScheme.labelPrimary,
                        modifier = Modifier.width(FACT_LABEL_DP.dp).padding(end = 12.dp),
                    )
                    Text(fact.value.text(), style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelSecondary)
                }
            }
        }
    }
}

package com.ambientintent.olymp.ui.planner.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.Milestone
import com.ambientintent.olymp.domain.model.MilestoneKind
import com.ambientintent.olymp.ui.explore.ExploreMode
import com.ambientintent.olymp.ui.explore.ExploreUiState
import com.ambientintent.olymp.ui.explore.components.PlanDetails
import com.ambientintent.olymp.ui.explore.components.km
import com.ambientintent.olymp.ui.explore.components.meters
import com.ambientintent.olymp.ui.explore.components.text
import com.ambientintent.olymp.ui.theme.OlympColors
import com.pico.spatial.ui.design.HorizontalDivider
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.ListItem
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text

/**
 * The planner window's content: the focused hike (carousel front, or the hike being explored),
 * its waypoints and the departure plan. Waypoints are actionable while the hike is explored.
 */
@Composable
internal fun PlannerContent(
    state: ExploreUiState,
    onSelectWaypoint: (Int) -> Unit,
    onStepDeparture: (Int) -> Unit,
    onShowChapter: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mountain = state.focusedMountain
    val hike = mountain?.hike
    if (mountain == null || hike == null) {
        Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.planner_empty), style = PicoTheme.typography.bodyLarge, color = PicoTheme.colorScheme.labelSecondary)
        }
        return
    }
    val exploring = state.mode is ExploreMode.Hike
    val progress = state.progress.takeIf { exploring }
    val guide = hike.guide
    var showGuide by rememberSaveable(hike.id) { mutableStateOf(guide != null) }
    var section by rememberSaveable(hike.id) { mutableIntStateOf(0) }
    // The guide follows the story: each chapter opens the section that belongs to it.
    val chapter = state.story?.chapter
    LaunchedEffect(guide, chapter) {
        val follow = chapter?.let { guide?.sectionFor(it) } ?: return@LaunchedEffect
        showGuide = true
        section = follow
    }
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Column(Modifier.padding(top = 24.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.plan_title, mountain.name.text(), hike.name.text()),
                    style = PicoTheme.typography.headlineSmall,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (progress != null) {
                        stringResource(R.string.planner_progress, km(progress.distanceKm), km(hike.distanceKm), meters(progress.elevationM))
                    } else {
                        stringResource(R.string.planner_preview_hint)
                    },
                    style = PicoTheme.typography.bodyMedium,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
            }
        }
        // While a timeline is open, this window shows its event as a picture.
        val timeline = hike.story?.takeIf { it.timeline && exploring }
        val event = state.story?.chapter?.let { timeline?.chapters?.getOrNull(it) }
        if (event != null) {
            item { TimelineCompanion(event) }
            return@LazyColumn
        }
        if (guide != null) {
            item {
                SegmentControl(modifier = Modifier.width(320.dp).padding(bottom = 12.dp)) {
                    SegmentItem(selected = showGuide, onClick = { showGuide = true }, title = { Text(stringResource(R.string.guide_tab)) })
                    SegmentItem(selected = !showGuide, onClick = { showGuide = false }, title = { Text(stringResource(R.string.plan_tab)) })
                }
            }
            if (showGuide) {
                item {
                    FieldGuide(
                        guide = guide,
                        selected = section,
                        exploring = exploring,
                        onSelect = { section = it },
                        onShowChapter = onShowChapter,
                        modifier = Modifier.padding(bottom = 24.dp),
                    )
                }
                return@LazyColumn
            }
        }
        item { SectionHeading(stringResource(R.string.planner_route_heading)) }
        var waypointNumber = 0
        val badges = hike.milestones.map {
            when (it.kind) {
                MilestoneKind.Start -> "A"
                MilestoneKind.Finish -> "B"
                MilestoneKind.Waypoint -> (++waypointNumber).toString()
            }
        }
        itemsIndexed(hike.milestones) { index, milestone ->
            WaypointRow(
                milestone = milestone,
                badge = badges[index],
                reached = progress != null && progress.distanceKm >= milestone.distanceKm - REACHED_TOLERANCE_KM,
                enabled = exploring,
                onClick = { onSelectWaypoint(index) },
            )
        }
        item {
            Column(Modifier.padding(top = 16.dp)) {
                HorizontalDivider()
                SectionHeading(stringResource(R.string.planner_plan_heading))
            }
        }
        state.plan?.let { plan ->
            item {
                PlanDetails(
                    hike = hike,
                    plan = plan,
                    estimatedGrade = state.country == Country.China,
                    onStepDeparture = onStepDeparture,
                    modifier = Modifier.padding(bottom = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text,
        style = PicoTheme.typography.titleMedium,
        color = PicoTheme.colorScheme.labelPrimary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun WaypointRow(milestone: Milestone, badge: String, reached: Boolean, enabled: Boolean, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick),
        headlineContent = { Text(milestone.name.text(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    milestone.elevationM?.let { stringResource(R.string.planner_waypoint_meta, km(milestone.distanceKm), meters(it)) }
                        ?: km(milestone.distanceKm),
                )
                // Inline rather than in ListItem's trailing slot, which 6.1.9 can lay out outside the row.
                if (reached) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check_circle_fill),
                        contentDescription = stringResource(R.string.planner_reached),
                        modifier = Modifier.size(16.dp),
                        tint = PicoTheme.colorScheme.passable,
                    )
                }
            }
        },
        leadingContent = {
            Box(Modifier.size(BADGE_DP.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(BADGE_DP.dp)) { drawCircle(color = OlympColors.waypointPeach) }
                Text(badge, style = PicoTheme.typography.labelLarge, color = OlympColors.waypointInk)
            }
        },
    )
}

private const val BADGE_DP = 32f
private const val REACHED_TOLERANCE_KM = 0.01

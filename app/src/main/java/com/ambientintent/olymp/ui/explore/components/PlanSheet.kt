package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.ui.explore.ExploreEvent
import com.ambientintent.olymp.ui.explore.ExploreUiState
import com.ambientintent.olymp.ui.planner.components.PlannerContent
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Sheet

/**
 * The plan and field guide for the focused hike (carousel front, or the hike being explored), as a
 * sheet over the volume: waypoints, start time vs sunset, and the guide. Choosing a waypoint closes
 * it, so the hiker and the waypoint's popover are in view on the map.
 */
@Composable
internal fun PlanSheet(state: ExploreUiState, onEvent: (ExploreEvent) -> Unit) {
    val mountain = state.focusedMountain ?: return
    val hike = mountain.hike ?: return
    val close = { onEvent(ExploreEvent.ShowPlan(false)) }
    Sheet(
        leadingAction = null,
        trailingAction = { SheetCloseButton(onClose = close) },
        onDismissRequest = close,
        title = { Text(stringResource(R.string.plan_title, mountain.name.text(), hike.name.text()), maxLines = 1, overflow = TextOverflow.Ellipsis) },
    ) {
        PlannerContent(
            state = state,
            onSelectWaypoint = { index ->
                onEvent(ExploreEvent.JumpToMilestone(index))
                if (state.selectedWaypoint != index) onEvent(ExploreEvent.SelectWaypoint(index))
                close()
            },
            onStepDeparture = { onEvent(ExploreEvent.StepDeparture(it)) },
            // A guide section shows its place on the map by telling its story chapter there.
            onShowChapter = { chapter ->
                if (state.story == null) onEvent(ExploreEvent.StartStory)
                onEvent(ExploreEvent.StoryGoTo(chapter))
                close()
            },
            modifier = Modifier.size(width = PLAN_SHEET_WIDTH.dp, height = PLAN_SHEET_HEIGHT.dp),
        )
    }
}

private const val PLAN_SHEET_WIDTH = 640
private const val PLAN_SHEET_HEIGHT = 680

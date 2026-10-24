package com.ambientintent.olymp.ui.planner

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ambientintent.olymp.ui.explore.ExploreEvent
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ambientintent.olymp.ui.explore.ExploreViewModel
import com.ambientintent.olymp.ui.explore.ExploreViewModelFactory
import com.ambientintent.olymp.ui.planner.components.PlannerContent

/** The planner window's id (a planar WindowContainer declared in mainApp, beside the map volume). */
const val PLANNER_WINDOW_ID = "planner"

/**
 * The trip planner, a window of its own linked to the map: it shares the map's ViewModel, so it
 * follows the carousel's front mountain or the hike being explored, shows the hiker's progress
 * live, and selecting a waypoint here jumps the hiker there and opens its popover on the map.
 */
@Composable
fun PlannerScreen(modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext
    val vm: ExploreViewModel = viewModel(viewModelStoreOwner = ExploreViewModelFactory.Shared, factory = ExploreViewModelFactory(app))
    val state by vm.state.collectAsStateWithLifecycle()
    PlannerContent(
        state = state,
        onSelectWaypoint = { index ->
            vm.onEvent(ExploreEvent.JumpToMilestone(index))
            if (state.selectedWaypoint != index) vm.onEvent(ExploreEvent.SelectWaypoint(index))
        },
        onStepDeparture = { vm.onEvent(ExploreEvent.StepDeparture(it)) },
        // A guide section shows its place on the map by telling its story chapter there.
        onShowChapter = { chapter ->
            if (state.story == null) vm.onEvent(ExploreEvent.StartStory)
            vm.onEvent(ExploreEvent.StoryGoTo(chapter))
        },
        modifier = modifier,
    )
}

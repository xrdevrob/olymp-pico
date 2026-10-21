package com.ambientintent.olymp.ui.planner

import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.Placement
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize

/** Declares the trip planner: a second, planar window linked to the map, opened to its right. */
fun SpatialAppScope.plannerWindow() {
    WindowContainer(
        PLANNER_WINDOW_ID,
        form = Form.Planar,
        defaultSize = WindowContainerSize(width = 720.dp, height = 900.dp),
        placement = { containers.firstOrNull()?.let { Placement.right(it) } ?: Placement.none() },
    ) {
        PicoTheme { PlannerScreen() }
    }
}

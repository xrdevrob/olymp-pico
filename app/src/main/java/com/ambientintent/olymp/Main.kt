package com.ambientintent.olymp

import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.ui.explore.ExploreScreen
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                // design-spec.json surface `hike-volume`: resize between 800 and 1440 dp per side.
                ExploreScreen(
                    modifier = Modifier.windowConstraints(
                        minWidth = 800.dp,
                        minHeight = 800.dp,
                        minDepth = 800.dp,
                        maxWidth = 1440.dp,
                        maxHeight = 1440.dp,
                        maxDepth = 1440.dp,
                    ),
                )
            }
        }
    }

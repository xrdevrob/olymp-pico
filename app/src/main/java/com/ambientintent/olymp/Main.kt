package com.ambientintent.olymp

import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.ui.explore.ExploreScreen
import com.ambientintent.olymp.ui.place.PLACE_STAGE_ID
import com.ambientintent.olymp.ui.place.PlaceStageArgs
import com.ambientintent.olymp.ui.place.PlaceStageScreen
import com.ambientintent.olymp.ui.terrain.TERRAIN_STAGE_ID
import com.ambientintent.olymp.ui.terrain.TerrainStageScreen
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage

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
        // A place's scene around the viewer at life size; opened from the hike view (Mixed: the
        // room stays visible until the scene covers it).
        Stage(id = PLACE_STAGE_ID) {
            PicoTheme {
                PlaceStageScreen(PlaceStageArgs.from(bundle))
            }
        }
        // The explored hike's map in full space, zoomable; opened from the hike's bar (Mixed: the map
        // stands in the room).
        Stage(id = TERRAIN_STAGE_ID) {
            PicoTheme {
                TerrainStageScreen()
            }
        }
    }

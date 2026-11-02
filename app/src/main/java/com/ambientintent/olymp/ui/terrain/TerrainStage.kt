package com.ambientintent.olymp.ui.terrain

import android.content.Context
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.style
import com.ambientintent.olymp.ui.explore.ExploreEvent
import com.ambientintent.olymp.ui.explore.ExploreMode
import com.ambientintent.olymp.ui.explore.ExploreViewModel
import com.ambientintent.olymp.ui.explore.ExploreViewModelFactory
import com.ambientintent.olymp.ui.explore.HikeStrip
import com.ambientintent.olymp.ui.explore.StoryStrip
import com.ambientintent.olymp.ui.explore.components.LandscapePlacement
import com.ambientintent.olymp.ui.explore.components.SINK_MS
import com.ambientintent.olymp.ui.explore.components.TrailLandscape
import com.ambientintent.olymp.ui.explore.components.rememberLandscapePreloader
import com.ambientintent.olymp.ui.place.MAIN_WINDOW_ID
import com.ambientintent.olymp.ui.stage.StageSession
import com.ambientintent.olymp.ui.stage.debugHead
import com.ambientintent.olymp.ui.stage.headingDeg
import com.ambientintent.olymp.ui.stage.readHead
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.hmd.HMDPose
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.SpatialPopup
import com.pico.spatial.ui.design.windows.popup.HorizontalPlacement
import com.pico.spatial.ui.design.windows.popup.VerticalPlacement
import com.pico.spatial.ui.design.windows.rememberSpatialPopupPositionProvider
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.minimizeWindowContainer
import com.pico.spatial.ui.platform.containers.restoreWindowContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val TERRAIN_STAGE_ID = "terrain"

/** Whether the terrain Stage is open (see [StageSession]), and its debug launch script option. */
object TerrainStageSession : StageSession() {
    /** Debug launch scripts (`full-zoom <factor>`): the zoom the map opens at, for captures. */
    @Volatile
    var debugZoom: Float? = null

    /** Debug launch scripts (`full-eyes <metres> [degrees]`): the head the map is placed for. */
    @Volatile
    var debugEyes: Pair<Float, Float>? = null
}

// The map in full space, like a large table model in the room: its centre MAP_DISTANCE_M ahead of
// the viewer, MAP_WIDTH_M across at zoom 1 (the volume's map is about 1 m), on a table TABLE_M high.
private const val MAP_WIDTH_M = 2.0f
private const val MAP_DISTANCE_M = 2.0f
private const val TABLE_M = 0.7f
// Pins, cards and the hiker are read from further away than in the volume.
private const val MARKER_SCALE = 1.6f
// Zoom 1..ZOOM_MAX (about 10 m across: walk around and over it); each button press is one step.
private const val ZOOM_MAX = 5f
private const val ZOOM_STEP = 1.5f
private const val ZOOM_MS = 450
// The bar, low and close like a lectern: under the line of sight to the map.
private const val PANEL_BELOW_EYES_M = 0.75f
private const val PANEL_AHEAD_M = 0.8f
private const val DEFAULT_EYES_M = 1.6f
// After the map has sunk into its table, before the Stage closes.
private const val LEAVE_HOLD_MS = 150L
private const val TAG = "TerrainStage"

/**
 * `terrain-stage`: the explored hike's map in full space, zoomable with both hands or the bar's
 * buttons. It is the volume's map (pins, cards, hiker, timelines), placed in the room in front of the
 * viewer and driven by the same state, so it shows what the volume showed. The volume is minimised
 * meanwhile and restored when the map returns to it.
 */
@Composable
fun TerrainStageScreen() {
    val context = LocalContext.current
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val vm: ExploreViewModel = viewModel(viewModelStoreOwner = ExploreViewModelFactory.Shared, factory = ExploreViewModelFactory(context.applicationContext))
    val state by vm.state.collectAsStateWithLifecycle()
    val preloader = rememberLandscapePreloader()
    var leaving by remember { mutableStateOf(false) }
    val zoom = remember { Animatable(TerrainStageSession.debugZoom?.coerceIn(1f, ZOOM_MAX) ?: 1f) }

    val leave: () -> Unit = {
        if (!leaving) {
            leaving = true
            scope.launch {
                delay(SINK_MS + LEAVE_HOLD_MS)
                returnToVolume(context)
                navigator.closeStage()
            }
        }
    }
    DisposableEffect(Unit) {
        TerrainStageSession.started()
        val minimised = context.minimizeWindowContainer(MAIN_WINDOW_ID)
        Log.i(TAG, "terrain stage open; volume minimised=$minimised")
        onDispose { returnToVolume(context) }
    }
    val closeRequested by TerrainStageSession.closeRequested.collectAsState()
    LaunchedEffect(closeRequested) { if (closeRequested) leave() }

    // The viewer's head, read once: the map is placed in front of where they stand and look.
    var head by remember { mutableStateOf<HMDPose?>(null) }
    var headRead by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        head = TerrainStageSession.debugEyes?.let(::debugHead) ?: readHead()
        headRead = true
    }

    val mode = state.mode as? ExploreMode.Hike
    val mountain = mode?.let { m -> state.mountains.firstOrNull { it.id == m.mountainId } }
    val hike = mountain?.hike
    LaunchedEffect(hike == null) { if (hike == null) leave() }
    if (!headRead || mode == null || mountain == null || hike == null) return

    val placement = remember(hike.id) {
        val p = head?.position
        val eyes = p?.y ?: DEFAULT_EYES_M
        LandscapePlacement.Stage(
            feet = Vector3(p?.x ?: 0f, 0f, p?.z ?: 0f),
            headingDeg = head?.headingDeg() ?: 0f,
            widthM = MAP_WIDTH_M,
            distanceM = MAP_DISTANCE_M,
            baseM = TABLE_M,
            markerScale = MARKER_SCALE,
            zoom = { zoom.value },
            panelAt = Vector3(0f, (eyes - PANEL_BELOW_EYES_M).coerceAtLeast(0.3f), -PANEL_AHEAD_M),
            panel = {
                val live = vm.state.collectAsStateWithLifecycle().value
                val liveMode = live.mode as? ExploreMode.Hike
                if (liveMode != null) {
                    TerrainPanel(
                        zoom = zoom.value,
                        onZoom = { target -> scope.launch { zoom.animateTo(target.coerceIn(1f, ZOOM_MAX), tween(ZOOM_MS, easing = EaseInOutCubic)) } },
                    ) {
                        if (live.story != null) StoryStrip(live, liveMode, compact = false, onEvent = vm::onEvent, fullSpace = true)
                        else HikeStrip(live, liveMode, compact = false, onEvent = vm::onEvent, fullSpace = true)
                    }
                }
            },
        )
    }
    Box(Modifier.fillMaxSize()) {
        TrailLandscape(
            mountain = mountain,
            hike = hike,
            landscapeAsset = hike.style(state.mapStyle).landscapeAsset,
            preloader = preloader,
            visible = { !leaving && (vm.state.value.mode as? ExploreMode.Hike)?.mountainId == mountain.id },
            rotationDeg = { vm.state.value.mapRotationDeg },
            position = { vm.state.value.story?.position ?: vm.state.value.progress?.position },
            storyAt = { vm.state.value.story?.let { it.chapter to it.fraction } },
            selectedWaypoint = state.selectedWaypoint,
            onSelectWaypoint = { vm.onEvent(ExploreEvent.SelectWaypoint(it)) },
            onDismissWaypoint = { vm.onEvent(ExploreEvent.DismissWaypoint) },
            onLoadFailed = { leave() },
            onRotateMap = { vm.onEvent(ExploreEvent.RotateMap(it)) },
            onShowPlace = { vm.onEvent(ExploreEvent.ShowPlace(it)) },
            arrival = state.arrival,
            walkingMinutes = state.progress?.totalMinutes ?: 0,
            onStayOnMap = { vm.onEvent(ExploreEvent.StayOnMap) },
            onStoryGoTo = { vm.onEvent(ExploreEvent.StoryGoTo(it)) },
            pictureOpen = state.pictureOpen,
            onPicture = { vm.onEvent(ExploreEvent.ShowPicture(it)) },
            onExitStory = { vm.onEvent(ExploreEvent.ExitStory) },
            placement = placement,
            onZoomBy = { factor -> scope.launch { zoom.snapTo((zoom.value * factor).coerceIn(1f, ZOOM_MAX)) } },
        )
    }
}

/**
 * The map's bar in full space: the volume's bar for the hike or its timeline (its full-space button
 * returns the map), with the zoom controls under it, in a popup for the system's glass.
 */
@Composable
private fun TerrainPanel(zoom: Float, onZoom: (Float) -> Unit, bar: @Composable () -> Unit) {
    Box(Modifier.size(1.dp)) {
        SpatialPopup(
            onDismissRequest = {},
            popupPositionProvider = rememberSpatialPopupPositionProvider(HorizontalPlacement.center(), VerticalPlacement.center()),
            defaultMinHeight = Dp.Unspecified,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                bar()
                Row(
                    Modifier.padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconButton(colors = OlympButtons.iconColors(), onClick = { onZoom(zoom / ZOOM_STEP) }, enabled = zoom > 1f) {
                        Icon(painter = painterResource(R.drawable.ic_minus), contentDescription = stringResource(R.string.zoom_out))
                    }
                    Button(colors = OlympButtons.colors(), onClick = { onZoom(1f) }) {
                        Text(stringResource(R.string.zoom_reset, "%.1f".format(zoom)))
                    }
                    IconButton(colors = OlympButtons.iconColors(), onClick = { onZoom(zoom * ZOOM_STEP) }, enabled = zoom < ZOOM_MAX) {
                        Icon(painter = painterResource(R.drawable.ic_plus), contentDescription = stringResource(R.string.zoom_in))
                    }
                }
            }
        }
    }
}

private fun returnToVolume(context: Context) {
    if (!TerrainStageSession.isOpen.value) return
    TerrainStageSession.ended()
    val restored = context.restoreWindowContainer(MAIN_WINDOW_ID)
    Log.i(TAG, "terrain stage closed; volume restored=$restored")
}

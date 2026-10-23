package com.ambientintent.olymp.ui.place

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.GaussianSplattingComponent
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.GaussianSplattingResource
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.minimizeWindowContainer
import com.pico.spatial.ui.platform.containers.restoreWindowContainer
import com.ambientintent.olymp.ui.planner.PLANNER_WINDOW_ID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// Life-size: the photo's camera sits at the viewer's eyes. Stage space has its origin on the
// floor under the headset, y up and -z ahead.
private const val EYE_HEIGHT_M = 1.6f
// Stepping into the photo: the place's surround (its sky and ground) dissolves the room away
// around the viewer, then the 3D scene settles in at life size. Leaving runs it back.
private const val SURROUND_IN_MS = 2400
private const val SCENE_IN_MS = 1800
private const val SCENE_OUT_MS = 700
private const val SURROUND_OUT_MS = 1600
// The scene settles from slightly larger (about the viewer's eye) as it fades in.
private const val SETTLE_FROM_SCALE = 1.08f
// The SDK reads SPZ with y down and z forward (measured in the emulator); the files are y up.
private const val SPLAT_FLIP_X_DEG = 180f
private const val PANEL_ID = "place-panel"
// The scene waits before fading in: a splat added to the scene is drawn only after a while (about
// as long as loading took, several times that in the emulator), and its entrance should be seen.
private const val HOLD_PER_LOAD = 3.0f
private const val HOLD_MIN_MS = 1200L
private const val HOLD_MAX_MS = 9000L
private const val TAG = "PlaceStage"
private const val PERFORMANCE_MODE = true
private val PanelPosition = Vector3(0f, 1.0f, -1.1f)

private class PlaceScene {
    /** Life-size root (the photo's camera at the viewer's eyes). */
    var root: Entity? = null
    var surround: Entity? = null
    var splat: Entity? = null
    /** The photo's camera in asset units: the scene settles about it. */
    var eye = Vector3(0f, 0f, 0f)
}

/**
 * The place Stage: the photo's scene around the viewer at life size. The place's surround (its sky
 * and ground, continued from the photo) dissolves the room away, then the 3D scene settles in, so
 * the viewer stands where the photo was taken; leaving runs it back into the room. The hike
 * volume is minimised meanwhile (windows always render in front of a Stage) and restored after.
 *
 * One splat entity, animated by transform and opacity only: on PICO SDK 6.1.9 overlapping splat
 * entities do not blend reliably (a transparent one still hides others), and splats offer no
 * material or shader for a per-splat dissolve. The surround is an ordinary textured mesh.
 */
@Composable
fun PlaceStageScreen(args: PlaceStageArgs?) {
    val navigator = LocalSpatialNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scene = remember { PlaceScene() }
    val surround = remember { Animatable(0f) }
    val place = remember { Animatable(0f) }
    var ready by remember { mutableStateOf(false) }
    var loadMs by remember { mutableStateOf(0L) }
    var leaving by remember { mutableStateOf(false) }

    val leave: () -> Unit = {
        if (!leaving) {
            leaving = true
            scope.launch {
                place.animateTo(0f, tween(SCENE_OUT_MS, easing = EaseInOutCubic)) { apply(scene, surround.value, value) }
                surround.animateTo(0f, tween(SURROUND_OUT_MS, easing = EaseInOutCubic)) { apply(scene, value, place.value) }
                returnToVolume(context)
                navigator.closeStage()
            }
        }
    }

    // The volume steps aside (windows always render in front of a Stage); however the Stage
    // closes, it comes back and learns the place view has ended.
    DisposableEffect(Unit) {
        PlaceStageSession.started()
        val minimised = context.minimizeWindowContainer(MAIN_WINDOW_ID)
        // The planner window too, if it is open: the place surrounds the viewer, with no windows in it.
        plannerMinimised = context.minimizeWindowContainer(PLANNER_WINDOW_ID)
        Log.i(TAG, "place stage open; volume minimised=$minimised, planner minimised=$plannerMinimised")
        onDispose { returnToVolume(context) }
    }
    LaunchedEffect(args) { if (args == null) leave() }
    val closeRequested by PlaceStageSession.closeRequested.collectAsState()
    LaunchedEffect(closeRequested) { if (closeRequested) leave() }
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        val hold = (loadMs * HOLD_PER_LOAD).toLong().coerceIn(HOLD_MIN_MS, HOLD_MAX_MS)
        coroutineScope {
            launch { surround.animateTo(1f, tween(SURROUND_IN_MS, easing = EaseInOutCubic)) { apply(scene, value, place.value) } }
            delay(maxOf(hold, SURROUND_IN_MS / 2L))
            if (!leaving) {
                Log.i(TAG, "scene fades in")
                place.animateTo(1f, tween(SCENE_IN_MS, easing = EaseInOutCubic)) { apply(scene, surround.value, value) }
            }
        }
    }
    args ?: return

    SpatialView(
        modifier = Modifier.fillMaxSize(),
        initial = { content, attachments ->
            val loadStart = SystemClock.uptimeMillis()
            val resource = runCatching {
                withContext(Dispatchers.IO) { GaussianSplattingResource.load(args.asset, LoadType.FROM_ASSETS) }
            }.getOrElse {
                leave()
                return@SpatialView
            }
            // root (life size) > surround dome and splat, each faded on its own
            val root = Entity()
            placeAtLifeSize(root, args)
            content.addEntity(root)
            scene.eye = args.cameraPosition.let { Vector3(it[0], it[1], it[2]) }
            args.dome?.let { dome ->
                runCatching { Entity.loadSuspend(uriString = "asset://$dome") }
                    .onFailure { Log.w(TAG, "surround failed to load: $dome", it) }
                    .getOrNull()?.let { surroundEntity ->
                    surroundEntity.components.set(OpacityControllerComponent(0f))
                    surroundEntity.components[TransformComponent::class.java]?.setPosition(scene.eye)
                    root.addChild(surroundEntity)
                    scene.surround = surroundEntity
                }
            }
            val splat = Entity().apply {
                components.set(OpacityControllerComponent(0f))
                root.addChild(this)
                addChild(
                    Entity().apply {
                        components.set(GaussianSplattingComponent().apply { gaussianSplattingResource = resource; enablePerformanceMode = PERFORMANCE_MODE })
                        components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(SPLAT_FLIP_X_DEG, 0f, 0f))
                    },
                )
            }
            scene.root = root
            scene.splat = splat
            apply(scene, 0f, 0f)
            attachments.entity(PANEL_ID)?.let { panel ->
                panel.components[TransformComponent::class.java]?.setPosition(PanelPosition)
                content.addEntity(panel)
            }
            loadMs = SystemClock.uptimeMillis() - loadStart
            Log.i(TAG, "place scene loaded in $loadMs ms")
            ready = true
        },
        attachments = {
            AttachmentPanel(id = PANEL_ID) {
                PlacePanel(args, enabled = ready && !leaving, onBack = leave)
            }
        },
    )
}

/** Scales the scene to metres and turns it so the photo's camera sits at the viewer's eyes, looking ahead. */
private fun placeAtLifeSize(root: Entity, args: PlaceStageArgs) {
    val k = args.metresPerUnit
    val (fx, _, fz) = args.cameraForward
    // A turn about +y maps (x, z) to (x cos t + z sin t, -x sin t + z cos t); this one points the
    // camera's heading along -z.
    val yaw = atan2(fx, -fz)
    val (cx, cy, cz) = args.cameraPosition
    val rx = cx * cos(yaw) + cz * sin(yaw)
    val rz = -cx * sin(yaw) + cz * cos(yaw)
    root.components[TransformComponent::class.java]?.apply {
        setScaleVector(Vector3(k, k, k))
        setEulerAngles(EulerAngles(0f, Math.toDegrees(yaw.toDouble()).toFloat(), 0f))
        setPosition(Vector3(-k * rx, EYE_HEIGHT_M - k * cy, -k * rz))
    }
}

/**
 * [surroundShown] (0..1, eased) fades the place's sky and ground in around the viewer, replacing the
 * room; [sceneShown] (0..1, eased) fades the 3D scene in while it settles from slightly larger about
 * the viewer's eye, which keeps what they look at in place.
 */
private fun apply(scene: PlaceScene, surroundShown: Float, sceneShown: Float) {
    scene.surround?.components[OpacityControllerComponent::class.java]?.opacity = surroundShown
    val splat = scene.splat ?: return
    splat.components[OpacityControllerComponent::class.java]?.opacity = sceneShown
    val s = SETTLE_FROM_SCALE + (1f - SETTLE_FROM_SCALE) * sceneShown
    val e = scene.eye
    splat.components[TransformComponent::class.java]?.apply {
        setScaleVector(Vector3(s, s, s))
        setPosition(Vector3(e.x * (1f - s), e.y * (1f - s), e.z * (1f - s)))
    }
}

private fun returnToVolume(context: Context) {
    if (!PlaceStageSession.isOpen.value) return
    PlaceStageSession.ended()
    val restored = context.restoreWindowContainer(MAIN_WINDOW_ID)
    if (plannerMinimised) context.restoreWindowContainer(PLANNER_WINDOW_ID) // only if it was open
    plannerMinimised = false
    Log.i(TAG, "place stage closed; volume restored=$restored")
}

/** In front of the viewer, below eye level: what this is, the photo credit, and the way back. */
@Composable
private fun PlacePanel(args: PlaceStageArgs, enabled: Boolean, onBack: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text(args.name, style = PicoTheme.typography.titleMedium, color = PicoTheme.colorScheme.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.place_credit, args.creditAuthor, args.creditLicense),
                style = PicoTheme.typography.labelSmall,
                color = PicoTheme.colorScheme.labelSecondary,
                maxLines = 1,
            )
        }
        Button(colors = OlympButtons.colors(), onClick = onBack, enabled = enabled) { Text(stringResource(R.string.place_back_to_map)) }
    }
}

/** The planner window was open and minimised for the place; restored with the volume. */
private var plannerMinimised = false

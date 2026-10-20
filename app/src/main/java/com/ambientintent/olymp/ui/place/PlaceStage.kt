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
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// Life-size: the photo's camera sits at the viewer's eyes. Stage space has its origin on the
// floor under the headset, y up and -z ahead.
private const val EYE_HEIGHT_M = 1.6f
// Stepping into the photo: the scene forms as a small diorama a few metres ahead, then grows
// about that point until it surrounds the viewer; leaving shrinks it back and fades it away.
private const val FORM_MS = 900
private const val GROW_MS = 2800
private const val SHRINK_MS = 1500
private const val UNFORM_MS = 500
private const val DIORAMA_SCALE = 0.04f
private val GrowFrom = Vector3(0f, 1.1f, -2.4f)
// The SDK reads SPZ with y down and z forward (measured in the emulator); the files are y up.
private const val SPLAT_FLIP_X_DEG = 180f
private const val PANEL_ID = "place-panel"
// The diorama holds before growing: a splat added to the scene is drawn only after a while (about
// as long as loading took, several times that in the emulator), and the growth should be seen.
private const val HOLD_PER_LOAD = 3.0f
private const val HOLD_MIN_MS = 1200L
private const val HOLD_MAX_MS = 9000L
private const val TAG = "PlaceStage"
private const val PERFORMANCE_MODE = true
private val PanelPosition = Vector3(0f, 1.0f, -1.1f)

private class PlaceScene {
    /** Pivot at [GrowFrom]: its scale grows the scene from a diorama to life size. */
    var pivot: Entity? = null
}

/**
 * The place Stage: the photo's scene around the viewer at life size. It grows from a small
 * diorama in front of them until they stand where the photo was taken, and shrinks back into the
 * room when they leave. The hike volume is minimised meanwhile (windows always render in front of
 * a Stage) and restored on the way out.
 *
 * One splat entity, animated by transform and opacity only: on PICO SDK 6.1.9 overlapping splat
 * entities do not blend reliably (a transparent one still hides others), and splats offer no
 * material or shader for a per-splat dissolve.
 */
@Composable
fun PlaceStageScreen(args: PlaceStageArgs?) {
    val navigator = LocalSpatialNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scene = remember { PlaceScene() }
    val form = remember { Animatable(0f) }
    val grow = remember { Animatable(0f) }
    var ready by remember { mutableStateOf(false) }
    var loadMs by remember { mutableStateOf(0L) }
    var leaving by remember { mutableStateOf(false) }

    val leave: () -> Unit = {
        if (!leaving) {
            leaving = true
            scope.launch {
                grow.animateTo(0f, tween(SHRINK_MS, easing = EaseInOutCubic)) { apply(scene, form.value, value) }
                form.animateTo(0f, tween(UNFORM_MS, easing = EaseInOutCubic)) { apply(scene, value, grow.value) }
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
        Log.i(TAG, "place stage open; volume minimised=$minimised")
        onDispose { returnToVolume(context) }
    }
    LaunchedEffect(args) { if (args == null) leave() }
    val closeRequested by PlaceStageSession.closeRequested.collectAsState()
    LaunchedEffect(closeRequested) { if (closeRequested) leave() }
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        val hold = (loadMs * HOLD_PER_LOAD).toLong().coerceIn(HOLD_MIN_MS, HOLD_MAX_MS)
        form.animateTo(1f, tween(FORM_MS, easing = EaseInOutCubic)) { apply(scene, value, grow.value) }
        delay((hold - FORM_MS).coerceAtLeast(0))
        if (leaving) return@LaunchedEffect
        Log.i(TAG, "growth starts")
        grow.animateTo(1f, tween(GROW_MS, easing = EaseInOutCubic)) { apply(scene, form.value, value) }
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
            // pivot (at GrowFrom, scaled by the entrance) > root (life size) > splat
            val pivot = Entity().apply { components.set(OpacityControllerComponent(0f)) }
            pivot.components[TransformComponent::class.java]?.setPosition(GrowFrom)
            content.addEntity(pivot)
            val root = Entity()
            placeAtLifeSize(root, args)
            pivot.addChild(root)
            root.addChild(
                Entity().apply {
                    components.set(GaussianSplattingComponent().apply { gaussianSplattingResource = resource; enablePerformanceMode = PERFORMANCE_MODE })
                    components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(SPLAT_FLIP_X_DEG, 0f, 0f))
                },
            )
            scene.pivot = pivot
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
    // Relative to the pivot at GrowFrom, so that at full growth the camera lands at the eyes.
    root.components[TransformComponent::class.java]?.apply {
        setScaleVector(Vector3(k, k, k))
        setEulerAngles(EulerAngles(0f, Math.toDegrees(yaw.toDouble()).toFloat(), 0f))
        setPosition(Vector3(-k * rx - GrowFrom.x, EYE_HEIGHT_M - k * cy - GrowFrom.y, -k * rz - GrowFrom.z))
    }
}

/**
 * [formed] (0..1) fades the diorama in where it stands; [grown] (0..1, eased) scales it about
 * [GrowFrom] from the diorama to life size, until the photo's camera reaches the viewer's eyes.
 */
private fun apply(scene: PlaceScene, formed: Float, grown: Float) {
    val pivot = scene.pivot ?: return
    val g = DIORAMA_SCALE + (1f - DIORAMA_SCALE) * grown
    pivot.components[TransformComponent::class.java]?.setScaleVector(Vector3(g, g, g))
    pivot.components[OpacityControllerComponent::class.java]?.opacity = formed
}

private fun returnToVolume(context: Context) {
    if (!PlaceStageSession.isOpen.value) return
    PlaceStageSession.ended()
    val restored = context.restoreWindowContainer(MAIN_WINDOW_ID)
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
            Text(args.name, style = PicoTheme.typography.titleMedium, color = PicoTheme.colorScheme.labelPrimary, maxLines = 1)
            Text(
                stringResource(R.string.place_credit, args.creditAuthor, args.creditLicense),
                style = PicoTheme.typography.labelSmall,
                color = PicoTheme.colorScheme.labelSecondary,
                maxLines = 1,
            )
        }
        Button(onClick = onBack, enabled = enabled) { Text(stringResource(R.string.place_back_to_map)) }
    }
}

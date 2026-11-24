package com.ambientintent.olymp.ui.place

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.width
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.SegmentControl
import com.ambientintent.olymp.BuildConfig
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import com.pico.spatial.ui.design.windows.SpatialPopup
import com.pico.spatial.ui.design.windows.popup.HorizontalPlacement
import com.pico.spatial.ui.design.windows.popup.VerticalPlacement
import com.pico.spatial.ui.design.windows.rememberSpatialPopupPositionProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.GaussianSplattingComponent
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.GaussianSplattingResource
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.minimizeWindowContainer
import com.pico.spatial.ui.platform.containers.restoreWindowContainer
import com.pico.spatial.tracking.hmd.HMDPose
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// Life-size: the photo's camera sits at the viewer's eyes. Stage space has its origin on the
// floor under the headset, y up and -z ahead. The scene is built for eyes at EYE_HEIGHT_M, then
// stood at the viewer's head as read once on opening (seated, standing, turned); a splat made from
// one photo only holds together near where the photo was taken.
private const val EYE_HEIGHT_M = 1.6f
// How long to wait for head tracking before keeping the default eyes (straight ahead, 1.6 m up).
private const val HEAD_WAIT_MS = 1500L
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
// The panel, under the head entity: 0.6 m below the eyes and 1.1 m ahead.
private val PanelPosition = Vector3(0f, 1.0f, -1.1f)
// Debug launch scripts (`place-look`): once the scene is in, a slow look around it with a small
// step to the side, which shows the scene's depth. The emulator has no head input to script.
private const val LOOK_START_MS = 1500L
private const val LOOK_MS = 9000
private const val LOOK_YAW_DEG = 24f
private const val LOOK_SWAY_M = 0.3f

private class PlaceScene {
    /** Life-size root (the photo's camera at the viewer's eyes). */
    var root: Entity? = null
    /** Parent of [root], turned about the viewer by the debug look around. */
    var look: Entity? = null
    var surround: Entity? = null
    var splat: Entity? = null
    /** Debug A/B: the scene as a panorama sphere instead of its splat (and surround). */
    var alternative: Entity? = null
    var showAlternative = false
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
    var loadMs by remember { mutableLongStateOf(0L) }
    var leaving by remember { mutableStateOf(false) }
    // Debug builds: a panorama sphere of this splat scene, if one was built (tools/splats/panorama.py
    // --debug), to compare the two on a headset.
    val alternativeAsset = remember(args) { if (BuildConfig.DEBUG && args != null && !args.panorama) debugPanorama(context, args.asset) else null }
    var showAlternative by remember { mutableStateOf(alternativeAsset != null && PlaceStageSession.debugPreferPanorama) }
    scene.showAlternative = showAlternative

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
        Log.i(TAG, "place stage open; volume minimised=$minimised")
        onDispose {
            returnToVolume(context)
        }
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
                if (PlaceStageSession.debugLookAround && !leaving) lookAround(scene)
            }
        }
    }
    args ?: return

    SpatialView(
        modifier = Modifier.fillMaxSize(),
        initial = { content, attachments ->
            val loadStart = SystemClock.uptimeMillis()
            // The surround (dome or panorama) loads while the splat does, not after it: the model goes to
            // the SDK's own async loader, the splat is read on an IO thread.
            val surroundAsset = if (args.panorama) args.asset else args.dome
            val surroundLoad = surroundAsset?.let { dome ->
                scope.async {
                    runCatching { Entity.loadSuspend(uriString = "asset://$dome") }
                        .onFailure { Log.w(TAG, "surround failed to load: $dome", it) }
                        .getOrNull()
                }
            }
            // A panorama scene is the surround alone: a high-resolution sphere around the viewer.
            val resource = if (args.panorama) null else runCatching {
                withContext(Dispatchers.IO) { GaussianSplattingResource.load(args.asset, LoadType.FROM_ASSETS) }
            }.getOrElse {
                surroundLoad?.let { load -> scope.launch { runCatching { load.await() }.getOrNull()?.destroy(true) } }
                leave()
                return@SpatialView
            }
            // head (the viewer's eyes) > look > root (life size) > surround dome and splat, each
            // faded on its own
            val root = Entity()
            placeAtLifeSize(root, args)
            val look = Entity().apply { addChild(root) }
            val head = Entity().apply { addChild(look) }
            (PlaceStageSession.debugEyes?.let(::debugHead) ?: readHead())?.let { standAtHead(head, it) }
                ?: Log.w(TAG, "no head pose; eyes kept at $EYE_HEIGHT_M m")
            content.addEntity(head)
            scene.look = look
            scene.eye = args.cameraPosition.let { Vector3(it[0], it[1], it[2]) }
            surroundLoad?.let { load ->
                load.await()?.let { surroundEntity ->
                    surroundEntity.components.set(OpacityControllerComponent(0f))
                    // Domes and panoramas show the photo's colours, as the splat does (dome.py).
                    drawUnlit(surroundEntity)
                    surroundEntity.components[TransformComponent::class.java]?.setPosition(scene.eye)
                    root.addChild(surroundEntity)
                    scene.surround = surroundEntity
                }
            }
            val splat = resource?.let { res ->
                Entity().apply {
                    components.set(OpacityControllerComponent(0f))
                    root.addChild(this)
                    addChild(
                        Entity().apply {
                            components.set(GaussianSplattingComponent().apply { gaussianSplattingResource = res; enablePerformanceMode = PERFORMANCE_MODE })
                            components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(SPLAT_FLIP_X_DEG, 0f, 0f))
                        },
                    )
                }
            }
            alternativeAsset?.let { alt ->
                runCatching { Entity.loadSuspend(uriString = "asset://$alt") }.getOrNull()?.let { sphere ->
                    sphere.components.set(OpacityControllerComponent(0f))
                    sphere.enabled = false
                    drawUnlit(sphere)
                    // Panorama spheres are in metres around the viewer; undo the scene's scale.
                    val k = args.metresPerUnit
                    sphere.components[TransformComponent::class.java]?.apply {
                        setPosition(scene.eye)
                        setScaleVector(Vector3(1f / k, 1f / k, 1f / k))
                    }
                    root.addChild(sphere)
                    scene.alternative = sphere
                }
            }
            scene.root = root
            scene.splat = splat
            apply(scene, 0f, 0f)
            attachments.entity(PANEL_ID)?.let { panel ->
                panel.components[TransformComponent::class.java]?.setPosition(PanelPosition)
                head.addChild(panel)
            }
            loadMs = SystemClock.uptimeMillis() - loadStart
            Log.i(TAG, "place scene loaded in $loadMs ms")
            com.ambientintent.olymp.ui.explore.components.PerfMarks.mark("place scene loaded in $loadMs ms")
            ready = true
        },
        attachments = {
            AttachmentPanel(id = PANEL_ID) {
                PlacePanel(
                    args,
                    enabled = ready && !leaving,
                    onBack = leave,
                    alternative = showAlternative.takeIf { alternativeAsset != null && ready },
                    onAlternative = { on ->
                        showAlternative = on
                        scene.showAlternative = on
                        apply(scene, surround.value, place.value)
                    },
                )
            }
        },
    )
}

/**
 * Gives [entity]'s models unlit copies of their materials. PICO lights glTF materials (it ignores
 * KHR_materials_unlit), which dimmed the dome and shifted its colours away from the splat's.
 */
private fun drawUnlit(entity: Entity) {
    entity.components[ModelComponent::class.java]?.materials?.let { materials ->
        val lit = materials.firstOrNull() as? PhysicallyBasedMaterial ?: return@let
        val unlit = UnlitMaterial.create().apply {
            setBaseColorTexture(lit.getBaseColorTexture())
            setCullingMode(MaterialCullingMode.NONE)
            setApplyToneMapping(false)
        }
        materials.removeLast()
        materials.add(unlit)
    }
    entity.getChildren().forEach(::drawUnlit)
}

/** The viewer's head once, in Stage space; null if tracking (full space only) gives nothing in time. */
private suspend fun readHead(): HMDPose? {
    val provider = HMDTrackingProvider()
    return try {
        provider.start()
        withTimeoutOrNull(HEAD_WAIT_MS) {
            provider.dataFlow.first { it.hmdPose.position.y > 0f }.hmdPose
        } ?: provider.latestData.hmdPose.takeIf { it.position.y > 0f }
    } catch (e: Exception) {
        Log.w(TAG, "head tracking failed", e)
        null
    } finally {
        provider.stop()
    }
}

/** Debug: a head at [eyes] (height in metres, heading in degrees left of ahead) over the origin. */
private fun debugHead(eyes: Pair<Float, Float>): HMDPose {
    val half = Math.toRadians(eyes.second / 2.0)
    return HMDPose(Vector3(0f, eyes.first, 0f), Quat(0f, sin(half).toFloat(), 0f, cos(half).toFloat()))
}

/**
 * Moves [head] (built for eyes [EYE_HEIGHT_M] above the origin, looking along -z) to the viewer's
 * eyes: their height and where they stand, turned to face where they look (level, yaw only).
 */
private fun standAtHead(head: Entity, pose: HMDPose) {
    val f = pose.rotation.rotateVector(Vector3(0f, 0f, -1f))
    // A turn t about +y takes -z to (-sin t, -cos t) in (x, z).
    val yaw = atan2(-f.x, -f.z)
    val p = pose.position
    head.components[TransformComponent::class.java]?.apply {
        setPosition(Vector3(p.x, p.y - EYE_HEIGHT_M, p.z))
        setEulerAngles(EulerAngles(0f, Math.toDegrees(yaw.toDouble()).toFloat(), 0f))
    }
    Log.i(TAG, "eyes at ${"%.2f".format(p.y)} m, facing ${"%.0f".format(Math.toDegrees(yaw.toDouble()))}°")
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
    // Debug A/B: show one or the other. A splat at opacity 0 still hides what is behind it, so the
    // hidden side is switched off.
    val alt = scene.showAlternative && scene.alternative != null
    scene.alternative?.let {
        it.enabled = alt
        it.components[OpacityControllerComponent::class.java]?.opacity = surroundShown
    }
    scene.surround?.enabled = !alt
    scene.splat?.enabled = !alt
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

/** Debug: turns the scene about the viewer (head turning one way, then the other) while stepping a little to the side and back. */
private suspend fun lookAround(scene: PlaceScene) {
    delay(LOOK_START_MS)
    PlaceStageSession.debugPan?.let { (deg, ms) ->
        animate(0f, 1f, animationSpec = tween(ms, easing = EaseInOutSine)) { t, _ ->
            scene.look?.components[TransformComponent::class.java]?.apply {
                setEulerAngles(EulerAngles(0f, deg * (t - 0.5f), 0f))
                setPosition(Vector3(LOOK_SWAY_M * 0.5f * sin(PI * t).toFloat(), 0f, 0f))
            }
        }
        return
    }
    animate(0f, 1f, animationSpec = tween(LOOK_MS, easing = EaseInOutSine)) { t, _ ->
        scene.look?.components[TransformComponent::class.java]?.apply {
            setEulerAngles(EulerAngles(0f, LOOK_YAW_DEG * sin(2 * PI * t).toFloat(), 0f))
            setPosition(Vector3(LOOK_SWAY_M * sin(PI * t).toFloat(), 0f, 0f))
        }
    }
}

private fun returnToVolume(context: Context) {
    if (!PlaceStageSession.isOpen.value) return
    PlaceStageSession.ended()
    val restored = context.restoreWindowContainer(MAIN_WINDOW_ID)
    Log.i(TAG, "place stage closed; volume restored=$restored")
}

/** models/<scene>-pano.glb from the debug build's assets, for the splat scene at [splatAsset]. */
private fun debugPanorama(context: Context, splatAsset: String): String? {
    val name = splatAsset.substringAfterLast('/').removeSuffix(".spz") + "-pano.glb"
    return "models/$name".takeIf { runCatching { context.assets.list("models")?.contains(name) }.getOrNull() == true }
}

/**
 * In front of the viewer, below eye level: what this is, the photo credit, and the way back.
 * Debug builds with a panorama alternative ([alternative] not null) also get a 3D | Panorama switch.
 */
@Composable
private fun PlacePanel(
    args: PlaceStageArgs,
    enabled: Boolean,
    onBack: () -> Unit,
    alternative: Boolean? = null,
    onAlternative: (Boolean) -> Unit = {},
) {
    // A popup on the panel's anchor: the scene behind is a bright photo, so the text needs the
    // popup's system glass to read. It stays open until the place closes.
    Box(Modifier.size(1.dp)) {
        SpatialPopup(
            onDismissRequest = {},
            popupPositionProvider = rememberSpatialPopupPositionProvider(HorizontalPlacement.center(), VerticalPlacement.center()),
            defaultMinHeight = Dp.Unspecified,
        ) {
            PlacePanelContent(args, enabled, onBack, alternative, onAlternative)
        }
    }
}

@Composable
private fun PlacePanelContent(
    args: PlaceStageArgs,
    enabled: Boolean,
    onBack: () -> Unit,
    alternative: Boolean?,
    onAlternative: (Boolean) -> Unit,
) {
    // Laid out like the map's bars: the back arrow leading, the same padding, the title and its credit.
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IconButton(colors = OlympButtons.iconColors(), onClick = onBack, enabled = enabled) {
            Icon(painter = painterResource(R.drawable.ic_arrow_left), contentDescription = stringResource(R.string.place_back_to_map))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(args.name, style = PicoTheme.typography.titleMedium, color = PicoTheme.colorScheme.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.place_credit, args.creditAuthor, args.creditLicense),
                style = PicoTheme.typography.labelSmall,
                color = PicoTheme.colorScheme.labelSecondary,
                maxLines = 1,
            )
        }
        alternative?.let { pano ->
            SegmentControl(modifier = Modifier.width(220.dp)) {
                SegmentItem(selected = !pano, onClick = { onAlternative(false) }, title = { Text(stringResource(R.string.place_mode_3d)) })
                SegmentItem(selected = pano, onClick = { onAlternative(true) }, title = { Text(stringResource(R.string.place_mode_panorama)) })
            }
        }
    }
}


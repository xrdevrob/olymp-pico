package com.ambientintent.olymp.ui.explore.components

import com.ambientintent.olymp.domain.model.WeatherKind
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// All lengths are model metres in the map's frame (the landscape disc is [radius] across its half).
// Rain: streaks falling from the cloud base to the ground, where they vanish into the terrain.
private const val RAIN_COUNT = 190
private const val RAIN_SPEED = 0.34f
private const val RAIN_LENGTH = 0.022f
private const val RAIN_WIDTH = 0.0011f
// Snow: flakes drifting down and sideways, swaying as they go.
private const val SNOW_COUNT = 170
private const val SNOW_SPEED = 0.032f
private const val SNOW_SIZE = 0.0036f
private const val SNOW_SWAY = 0.005f
private const val SNOW_DRIFT = 0.008f
// Wind: gusts streaming over the terrain, a little above it, each growing in and fading out.
private const val GUST_COUNT = 36
private const val GUST_SPEED = 0.15f
private const val GUST_LENGTH = 0.13f
private const val GUST_LIFE_S = 2.2f
private const val GUST_LIFT_MIN = 0.012f
private const val GUST_LIFT_MAX = 0.05f
// Fade between conditions (seconds), and the room between the clouds and the volume's ceiling.
private const val FADE_S = 0.6f
private const val CEILING_MARGIN = 0.03f
// Share of the disc the weather keeps to, so nothing pokes out of the diorama's edge.
private const val DISC_FILL = 0.94f
// Cloud layers: rebuilt this often as they drift (the upload is the costly part), as rings x segments.
private const val CLOUD_FRAME_MS = 250L
private const val CLOUD_RINGS = 22
private const val CLOUD_SEGMENTS = 60

/**
 * Templates the weather is made from, loaded once per map: rain, snow and gusts (tools/build_stage.py),
 * and the white and storm-grey cloud materials (tools/build_weather.py).
 */
internal class WeatherTemplates(
    val rain: Entity,
    val snow: Entity,
    val wind: Entity,
    val mist: Entity,
    val darkMist: Entity,
) {
    val all get() = listOf(rain, snow, wind, mist, darkMist)

    companion object {
        suspend fun load(): WeatherTemplates? {
            suspend fun model(name: String) = runCatching { Entity.loadSuspend(uriString = "asset://models/$name.glb") }.getOrNull()
            return WeatherTemplates(
                rain = model("weather-rain") ?: return null,
                snow = model("weather-snow") ?: return null,
                wind = model("weather-wind") ?: return null,
                mist = model("weather-mist") ?: return null,
                darkMist = model("weather-mist-dark") ?: return null,
            )
        }
    }
}

/**
 * A cloud layer: its top at [level] times the terrain's highest point as shown, [thickness] of it (the
 * cloud fades out where the ground rises within that much of the top), [opacity] at most, its texture
 * [tile] metres across, drifting [drift] times the wind speed (negative: against it), [dark] for rain.
 */
private data class LayerSpec(val level: Float, val thickness: Float, val opacity: Float, val tile: Float, val drift: Float, val dark: Boolean = false)

private fun layersFor(kind: WeatherKind) = when (kind) {
    WeatherKind.Clear -> emptyList()
    // A sea of cloud in the valleys, the summits above it, and a thinner layer drifting over it.
    WeatherKind.Clouds -> listOf(LayerSpec(0.45f, 0.06f, 1f, 0.32f, 1f), LayerSpec(0.68f, 0.05f, 0.55f, 0.45f, -0.6f))
    // Low grey cloud wrapping the upper mountain, and dark cloud above it, where the rain comes from.
    WeatherKind.Rain -> listOf(LayerSpec(0.7f, 0.07f, 0.85f, 0.3f, 1f, dark = true), LayerSpec(0.92f, 0.08f, 0.8f, 0.42f, -0.5f, dark = true))
    WeatherKind.Snow -> listOf(LayerSpec(0.72f, 0.07f, 0.85f, 0.3f, 1f), LayerSpec(0.92f, 0.08f, 0.6f, 0.42f, -0.5f, dark = true))
    // Torn cloud streaming over the ridges.
    WeatherKind.Wind -> listOf(LayerSpec(0.7f, 0.06f, 0.5f, 0.38f, 4f))
}

/**
 * One cloud layer: a disc mesh at a fixed height over the terrain, textured with tileable cloud. Each
 * vertex's alpha is the cloud's depth above the ground there (faded out where a slope rises into the
 * cloud, and at the rim), so the terrain passes through it softly, with no edge where they meet. It
 * drifts by moving its texture, rebuilt off the main thread a few times a second.
 */
private class CloudLayer(private val spec: LayerSpec, private val material: Material, private val radius: Float) {
    val entity = Entity()
    private var mesh: MeshResource? = null
    private var level = 0f
    private var alphas: FloatArray? = null
    private var u = 0f
    private var v = 0f
    private var building = false
    private var lastBuildMs: Long? = null

    /** Recomputes the cloud's height and where it thins against the terrain (when the view changes). */
    fun place(top: Float, ground: (Float, Float) -> Float) {
        level = top
        val a = FloatArray(1 + CLOUD_RINGS * CLOUD_SEGMENTS)
        forEachVertex { i, x, z, r ->
            val depth = (top - ground(x, z)) / spec.thickness
            val rim = 1f - smooth(((r / radius) - 0.7f) / 0.22f)
            a[i] = spec.opacity * smooth(depth) * rim
        }
        alphas = a
    }

    fun update(scope: CoroutineScope, nowMs: Long, dt: Float, windX: Float, windZ: Float) {
        u -= windX * spec.drift * CLOUD_DRIFT * dt / spec.tile
        v -= windZ * spec.drift * CLOUD_DRIFT * dt / spec.tile
        val a = alphas ?: return
        if (building || lastBuildMs?.let { nowMs - it < CLOUD_FRAME_MS } == true) return
        building = true
        lastBuildMs = nowMs
        val (du, dv, y) = Triple(u, v, level)
        scope.launch {
            val model = withContext(Dispatchers.Default) { meshModel(a, y, du, dv) }
            show(model, y)
            building = false
        }
    }

    private fun meshModel(a: FloatArray, y: Float, du: Float, dv: Float): MeshModel {
        val n = a.size
        val positions = ArrayList<Vector3>(n)
        val normals = ArrayList<Vector3>(n)
        val uvs = ArrayList<Vector2>(n)
        val colors = ArrayList<Color4>(n)
        val up = Vector3(0f, 1f, 0f)
        forEachVertex { i, x, z, _ ->
            positions += Vector3(x, y, z)
            normals += up
            uvs += Vector2(x / spec.tile + du, z / spec.tile + dv)
            colors += Color4(1f, 1f, 1f, a[i])
        }
        val indices = ArrayList<Int>(6 * CLOUD_RINGS * CLOUD_SEGMENTS)
        fun ring(r: Int, s: Int) = 1 + (r - 1) * CLOUD_SEGMENTS + (s % CLOUD_SEGMENTS)
        fun clear(vararg i: Int) = i.all { a[it] <= 0.001f }
        for (s in 0 until CLOUD_SEGMENTS) {
            val (p, q) = ring(1, s + 1) to ring(1, s)
            if (!clear(0, p, q)) indices += listOf(0, p, q)
        }
        for (r in 1 until CLOUD_RINGS) for (s in 0 until CLOUD_SEGMENTS) {
            val p = ring(r, s)
            val q = ring(r, s + 1)
            val c = ring(r + 1, s)
            val d = ring(r + 1, s + 1)
            // Triangles wholly clear of cloud are left out: less to draw.
            if (!clear(p, q, c)) indices += listOf(p, q, c)
            if (!clear(q, d, c)) indices += listOf(q, d, c)
        }
        if (indices.isEmpty()) indices += listOf(0, 0, 0)
        return MeshModel(positions, indices, normals, null, uvs, null, colors)
    }

    private fun show(model: MeshModel, y: Float) {
        val bounds = BoundingBox(Vector3(-radius, y - 0.01f, -radius), Vector3(radius, y + 0.01f, radius))
        val current = mesh
        if (current != null && current.replaceWithMeshModel(model, bounds)) return
        val created = runCatching { MeshResource.createWithMeshModel(model, bounds, "cloud-layer") }.getOrNull() ?: return
        entity.components.set(ModelComponent(created, arrayOf(material)))
        mesh = created
    }

    private inline fun forEachVertex(f: (Int, Float, Float, Float) -> Unit) {
        f(0, 0f, 0f, 0f)
        for (r in 1..CLOUD_RINGS) {
            val rr = radius * r / CLOUD_RINGS
            for (s in 0 until CLOUD_SEGMENTS) {
                val t = s * 2 * PI.toFloat() / CLOUD_SEGMENTS
                f(1 + (r - 1) * CLOUD_SEGMENTS + s, rr * cos(t), rr * sin(t), rr)
            }
        }
    }

    private fun smooth(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private companion object {
        /** Cloud drifts at this speed (metres a second in the model) times the layer's [LayerSpec.drift]. */
        const val CLOUD_DRIFT = 0.006f
    }
}

/**
 * Weather over the diorama's terrain: clouds, rain, snow or wind, in the map's frame (so it turns with
 * the map). Cloud is drawn as layers that thin out against the terrain ([CloudLayer]); rain, snow and
 * gusts are pooled clones of small models moved on the map's timer. Rain and snow stop where they meet
 * the terrain as shown, zoomed or not; everything keeps to the disc.
 *
 * [ceiling] is the top of the volume; [windX], [windZ] the way the wind blows (a unit vector);
 * [onCreated] is told of every model made, so the daylight can tint it.
 */
internal class WeatherLayer(
    private val templates: WeatherTemplates,
    private val radius: Float,
    private val ceiling: Float,
    private var windX: Float,
    private var windZ: Float,
    private val onCreated: (Entity) -> Unit = {},
) {
    /** Turns the wind to blow along (x, z) (a unit vector in the map's frame); gusts take it as they renew. */
    fun setWind(x: Float, z: Float) {
        windX = x
        windZ = z
    }

    private class Particle(val entity: Entity) {
        val transform: TransformComponent? = entity.components[TransformComponent::class.java]
        var x = 0f
        var y = 0f
        var z = 0f
        var age = 0f
        var life = 1f
        var size = 1f
        var phase = 0f
        var lift = 0f
    }

    val entity = Entity()
    private val opacity = OpacityControllerComponent(0f).also { entity.components.set(it) }
    private val random = Random(7)
    private val disc = radius * DISC_FILL
    private val mistMaterial = ZoomedLandscape.modelMaterials(templates.mist).firstOrNull()
    private val darkMistMaterial = ZoomedLandscape.modelMaterials(templates.darkMist).firstOrNull()

    /** Condition drawn now, and how far it has faded in (0..1). */
    private var shown = WeatherKind.Clear
    private var fade = 0f
    private val particles = mutableListOf<Particle>()
    private val layers = mutableListOf<CloudLayer>()
    private var placedFor: Any? = null

    /**
     * Moves the weather on by [dt] seconds towards [kind]; [visible] fades it out (a map not yet
     * risen, or sinking). Switching condition fades the old one out before the new one fades in.
     * [view] identifies the terrain as shown: when it changes (a zoom), the clouds are placed again.
     */
    fun update(scope: CoroutineScope, nowMs: Long, dt: Float, kind: WeatherKind, visible: Boolean, ground: (Float, Float) -> Float, peak: Float, view: Any) {
        val wanted = if (visible) kind else WeatherKind.Clear
        if (wanted != shown) {
            fade = (fade - dt / FADE_S).coerceAtLeast(0f)
            if (fade == 0f) start(wanted, ground, peak)
        } else if (shown != WeatherKind.Clear) {
            fade = (fade + dt / FADE_S).coerceAtMost(1f)
        }
        opacity.opacity = fade * fade * (3f - 2f * fade)
        entity.enabled = shown != WeatherKind.Clear && fade > 0f
        if (!entity.enabled) return
        if (view != placedFor) place(ground, peak, view)
        when (shown) {
            WeatherKind.Rain -> rain(dt, ground, peak)
            WeatherKind.Snow -> snow(dt, ground, peak)
            WeatherKind.Wind -> wind(dt, ground)
            else -> Unit
        }
        layers.forEach { it.update(scope, nowMs, dt, windX, windZ) }
    }

    fun destroy() = entity.destroy(true)

    private fun layerTop(spec: LayerSpec, peak: Float) = (peak * spec.level).coerceIn(0.01f, ceiling - CEILING_MARGIN)

    private fun place(ground: (Float, Float) -> Float, peak: Float, view: Any) {
        placedFor = view
        layers.forEachIndexed { i, layer -> layer.place(layerTop(layersFor(shown)[i], peak), ground) }
    }

    /** Rain and snow fall from the lowest cloud layer's top (from inside the cloud). */
    private fun precipitationTop(peak: Float) =
        layersFor(shown).minOfOrNull { layerTop(it, peak) } ?: minOf(peak + 0.06f, ceiling - CEILING_MARGIN - 0.03f)

    private fun start(kind: WeatherKind, ground: (Float, Float) -> Float, peak: Float) {
        particles.forEach { it.entity.destroy(true) }
        layers.forEach { it.entity.destroy(true) }
        particles.clear()
        layers.clear()
        placedFor = null
        shown = kind
        val (count, template) = when (kind) {
            WeatherKind.Rain -> RAIN_COUNT to templates.rain
            WeatherKind.Snow -> SNOW_COUNT to templates.snow
            WeatherKind.Wind -> GUST_COUNT to templates.wind
            else -> 0 to null
        }
        if (template != null) repeat(count) {
            val p = clone(template) ?: return@repeat
            spawn(p, kind, ground, peak, first = true)
            particles += p
        }
        layersFor(kind).forEach { spec ->
            val material = (if (spec.dark) darkMistMaterial else mistMaterial) ?: return@forEach
            val layer = CloudLayer(spec, material, radius)
            entity.addChild(layer.entity)
            layers += layer
        }
    }

    private fun clone(template: Entity): Particle? {
        val e = template.clone(Entity.CloneOptions()) ?: return null
        entity.addChild(e)
        onCreated(e)
        return Particle(e)
    }

    private fun inDisc(r: Float): Pair<Float, Float> {
        val a = random.nextFloat() * 2f * PI.toFloat()
        val d = r * sqrt(random.nextFloat())
        return Pair(d * cos(a), d * sin(a))
    }

    private fun spawn(p: Particle, kind: WeatherKind, ground: (Float, Float) -> Float, peak: Float, first: Boolean) {
        val (x, z) = inDisc(disc)
        p.x = x
        p.z = z
        p.phase = random.nextFloat() * 2f * PI.toFloat()
        when (kind) {
            WeatherKind.Rain, WeatherKind.Snow -> {
                val top = precipitationTop(peak)
                val g = ground(x, z)
                // At first spread through the whole fall, so it does not arrive as one sheet.
                p.y = if (first) g + random.nextFloat() * (top - g).coerceAtLeast(0.01f) else top + random.nextFloat() * 0.02f
                p.size = if (kind == WeatherKind.Rain) 0.8f + random.nextFloat() * 0.4f else 0.6f + random.nextFloat() * 0.7f
                p.transform?.setScaleVector(
                    if (kind == WeatherKind.Rain) Vector3(RAIN_WIDTH, RAIN_LENGTH * p.size, RAIN_WIDTH)
                    else Vector3(SNOW_SIZE * p.size, SNOW_SIZE * p.size, SNOW_SIZE * p.size),
                )
            }
            WeatherKind.Wind -> {
                // Gusts start upwind of the middle more often, so they cross the map.
                p.x -= windX * disc * 0.4f
                p.z -= windZ * disc * 0.4f
                p.life = GUST_LIFE_S * (0.7f + random.nextFloat() * 0.6f)
                p.age = if (first) random.nextFloat() * p.life else 0f
                p.lift = GUST_LIFT_MIN + random.nextFloat() * (GUST_LIFT_MAX - GUST_LIFT_MIN)
                p.size = 0.7f + random.nextFloat() * 0.6f
                p.transform?.setEulerAngles(EulerAngles(0f, Math.toDegrees(atan2(-windZ, windX).toDouble()).toFloat(), 0f))
            }
            else -> Unit
        }
    }

    private fun rain(dt: Float, ground: (Float, Float) -> Float, peak: Float) {
        particles.forEach { p ->
            p.y -= RAIN_SPEED * p.size * dt
            if (p.y < ground(p.x, p.z)) spawn(p, WeatherKind.Rain, ground, peak, first = false)
            p.transform?.setPosition(Vector3(p.x, p.y, p.z))
        }
    }

    private fun snow(dt: Float, ground: (Float, Float) -> Float, peak: Float) {
        particles.forEach { p ->
            p.phase += dt * 1.6f
            p.y -= SNOW_SPEED * dt
            p.x += windX * SNOW_DRIFT * dt
            p.z += windZ * SNOW_DRIFT * dt
            val sx = p.x + cos(p.phase) * SNOW_SWAY
            val sz = p.z + sin(p.phase * 0.7f) * SNOW_SWAY
            if (p.y < ground(sx, sz) || hypot(sx, sz) > disc) spawn(p, WeatherKind.Snow, ground, peak, first = false)
            p.transform?.setPosition(Vector3(sx, p.y, sz))
        }
    }

    private fun wind(dt: Float, ground: (Float, Float) -> Float) {
        particles.forEach { p ->
            p.age += dt
            p.x += windX * GUST_SPEED * p.size * dt
            p.z += windZ * GUST_SPEED * p.size * dt
            val length = GUST_LENGTH * p.size
            // The gust's head runs ahead along +x of its model: keep the whole of it inside the disc.
            val hx = p.x + windX * length
            val hz = p.z + windZ * length
            if (p.age > p.life || hypot(hx, hz) > disc) {
                spawn(p, WeatherKind.Wind, ground, 0f, first = false)
                return@forEach
            }
            val t = p.age / p.life
            val grow = sin(PI.toFloat() * t)
            // Ride over the terrain: the higher of the ground under its tail and its head.
            p.y = maxOf(ground(p.x, p.z), ground(hx, hz)) + p.lift
            p.transform?.setPosition(Vector3(p.x, p.y, p.z))
            p.transform?.setScaleVector(Vector3(length * grow.coerceAtLeast(0.001f), length, length * (0.4f + 0.6f * grow)))
        }
    }
}

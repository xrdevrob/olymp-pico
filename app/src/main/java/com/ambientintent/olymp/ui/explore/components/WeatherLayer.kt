package com.ambientintent.olymp.ui.explore.components

import com.ambientintent.olymp.domain.model.WeatherKind
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// All lengths are model metres in the map's frame (the landscape disc is [radius] across its half).
// Rain: streaks falling from under the clouds to the ground, where they vanish into the terrain.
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
private const val GUST_COUNT = 30
private const val GUST_SPEED = 0.15f
private const val GUST_LENGTH = 0.09f
private const val GUST_LIFE_S = 2.2f
private const val GUST_LIFT_MIN = 0.012f
private const val GUST_LIFT_MAX = 0.05f
// Clouds drift with the wind (faster when it blows), swell in at the upwind edge and dissolve downwind.
private const val CLOUD_SPEED = 0.007f
private const val WINDY_CLOUD_SPEED = 0.035f
private const val CLOUD_EDGE = 0.15f
// Fade between conditions (seconds), and the room between the clouds' tops and the volume's ceiling.
private const val FADE_S = 0.6f
private const val CEILING_MARGIN = 0.03f
// Share of the disc the weather keeps to, so nothing pokes out of the diorama's edge.
private const val DISC_FILL = 0.94f

/** Templates the weather is cloned from (tools/build_stage.py), loaded once per map. */
internal class WeatherTemplates(val rain: Entity, val snow: Entity, val wind: Entity, val clouds: List<Entity>, val darkClouds: List<Entity>) {
    companion object {
        suspend fun load(): WeatherTemplates? {
            suspend fun model(name: String) = runCatching { Entity.loadSuspend(uriString = "asset://models/$name.glb") }.getOrNull()
            val clouds = (0..2).mapNotNull { model("weather-cloud-$it") }
            val dark = (0..2).mapNotNull { model("weather-cloud-dark-$it") }
            return WeatherTemplates(
                rain = model("weather-rain") ?: return null,
                snow = model("weather-snow") ?: return null,
                wind = model("weather-wind") ?: return null,
                clouds = clouds.ifEmpty { return null },
                darkClouds = dark.ifEmpty { clouds },
            )
        }
    }
}

/**
 * Weather over the diorama's terrain: clouds, rain, snow or wind, in the map's frame (so it turns with
 * the map), drawn by moving pooled clones of small models on the map's timer. Rain and snow stop where
 * they meet the terrain as shown, zoomed or not; everything keeps to the disc.
 *
 * [ground] gives the height of the terrain as shown at (x, z); [peak] its highest point as shown;
 * [ceiling] is the top of the volume. [windX], [windZ] is the way the wind blows (a unit vector).
 */
internal class WeatherLayer(
    private val templates: WeatherTemplates,
    private val radius: Float,
    private val ceiling: Float,
    private val windX: Float,
    private val windZ: Float,
) {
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

    /** Condition drawn now, and how far it has faded in (0..1). */
    private var shown = WeatherKind.Clear
    private var fade = 0f
    private val particles = mutableListOf<Particle>()
    private val clouds = mutableListOf<Particle>()

    /**
     * Moves the weather on by [dt] seconds towards [kind]; [visible] fades it out (a map not yet
     * risen, or sinking). Switching condition fades the old one out before the new one fades in.
     */
    fun update(dt: Float, kind: WeatherKind, visible: Boolean, ground: (Float, Float) -> Float, peak: Float) {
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
        when (shown) {
            WeatherKind.Rain -> rain(dt, ground, peak)
            WeatherKind.Snow -> snow(dt, ground, peak)
            WeatherKind.Wind -> wind(dt, ground)
            else -> Unit
        }
        clouds(dt, peak)
    }

    fun destroy() = entity.destroy(true)

    // The band clouds float in: around the summits for cloud and wind, above them when it rains or snows.
    private fun cloudBand(peak: Float): ClosedFloatingPointRange<Float> {
        val top = ceiling - CEILING_MARGIN
        val (lo, hi) = when (shown) {
            WeatherKind.Rain, WeatherKind.Snow -> Pair(peak + 0.02f, peak + 0.07f)
            // Among the peaks, so summits come and go through it.
            else -> Pair(peak * 0.5f, peak * 1.05f)
        }
        val h = minOf(hi, top - 0.02f)
        return minOf(lo, h).coerceAtLeast(0.01f)..h.coerceAtLeast(0.02f)
    }

    private fun precipitationTop(peak: Float) = minOf(peak + 0.06f, ceiling - CEILING_MARGIN - 0.03f).coerceAtLeast(0.05f)

    private fun start(kind: WeatherKind, ground: (Float, Float) -> Float, peak: Float) {
        particles.forEach { it.entity.destroy(true) }
        clouds.forEach { it.entity.destroy(true) }
        particles.clear()
        clouds.clear()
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
        val (cloudCount, shapes) = when (kind) {
            WeatherKind.Clear -> 0 to templates.clouds
            WeatherKind.Clouds -> 13 to templates.clouds
            WeatherKind.Rain -> 9 to templates.darkClouds
            WeatherKind.Snow -> 8 to templates.clouds
            WeatherKind.Wind -> 5 to templates.clouds
        }
        val band = cloudBand(peak)
        repeat(cloudCount) { i ->
            val c = clone(shapes[i % shapes.size]) ?: return@repeat
            val (x, z) = inDisc(disc * 0.85f)
            c.x = x
            c.z = z
            c.y = band.start + random.nextFloat() * (band.endInclusive - band.start)
            c.size = when (kind) {
                WeatherKind.Clouds, WeatherKind.Wind -> 0.055f + random.nextFloat() * 0.05f
                else -> 0.075f + random.nextFloat() * 0.05f
            }
            c.phase = random.nextFloat() * 2f * PI.toFloat()
            c.transform?.setEulerAngles(EulerAngles(0f, random.nextFloat() * 360f, 0f))
            clouds += c
        }
    }

    private fun clone(template: Entity): Particle? {
        val e = template.clone(Entity.CloneOptions()) ?: return null
        entity.addChild(e)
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

    private fun clouds(dt: Float, peak: Float) {
        val speed = if (shown == WeatherKind.Wind) WINDY_CLOUD_SPEED else CLOUD_SPEED
        val band = cloudBand(peak)
        clouds.forEach { c ->
            c.x += windX * speed * dt
            c.z += windZ * speed * dt
            c.phase += dt * 0.35f
            val reach = disc - c.size * 0.5f
            var d = hypot(c.x, c.z)
            if (d > reach && (c.x * windX + c.z * windZ) > 0f) {
                // Gone downwind: come back in at the upwind edge, somewhere across it.
                val across = (random.nextFloat() * 2f - 1f) * reach * 0.8f
                c.x = -windX * reach * 0.98f - windZ * across
                c.z = -windZ * reach * 0.98f + windX * across
                c.y = band.start + random.nextFloat() * (band.endInclusive - band.start)
                d = hypot(c.x, c.z)
            }
            // Swell in from the edge and dissolve towards it; a cloud is never cut by the disc's rim.
            val edge = ((reach - d) / (disc * CLOUD_EDGE)).coerceIn(0f, 1f)
            val s = c.size * (edge * edge * (3f - 2f * edge)).coerceAtLeast(0.001f)
            c.transform?.setPosition(Vector3(c.x, c.y.coerceIn(band) + sin(c.phase) * 0.003f, c.z))
            c.transform?.setScaleVector(Vector3(s, s, s))
        }
    }
}

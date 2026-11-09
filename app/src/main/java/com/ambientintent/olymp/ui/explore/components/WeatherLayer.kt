package com.ambientintent.olymp.ui.explore.components

import com.ambientintent.olymp.domain.model.WeatherKind
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.LookAtComponent
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope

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
// Main-thread time a frame may spend making a new condition's clouds and drops.
private const val GROW_BUDGET_NS = 3_000_000L
// Fade between conditions (seconds), and the room between the clouds and the volume's ceiling.
private const val FADE_S = 0.6f
private const val CEILING_MARGIN = 0.03f
// Share of the disc the weather keeps to, so nothing pokes out of the diorama's edge.
private const val DISC_FILL = 0.94f
// Cloud: banks of billows drift at this speed (model metres a second) times the bank's drift.
private const val CLOUD_DRIFT = 0.008f
// A billow fades where the ground rises within this share of its size below it, and where it nears the rim.
private const val BILLOW_GROUND_FADE = 0.6f
private const val PUFF_VARIANTS = 3
// Each billow samples the ground under it every GROUND_EVERY frames, in turn with the others.
private const val GROUND_EVERY = 4

/**
 * Templates the weather is made from, loaded once per map: rain, snow and gusts (tools/build_stage.py),
 * and white and storm-grey billows of cloud (tools/build_weather.py).
 */
internal class WeatherTemplates(
    val rain: Entity,
    val snow: Entity,
    val wind: Entity,
    val puffs: List<Entity>,
    val lowPuffs: List<Entity>,
    val darkPuffs: List<Entity>,
    val darkLowPuffs: List<Entity>,
) {
    val all get() = listOf(rain, snow, wind) + puffs + lowPuffs + darkPuffs + darkLowPuffs

    companion object {
        suspend fun load(): WeatherTemplates? {
            suspend fun model(name: String) = runCatching { Entity.loadSuspend(uriString = "asset://models/$name.glb") }.getOrNull()
            return WeatherTemplates(
                rain = model("weather-rain") ?: return null,
                snow = model("weather-snow") ?: return null,
                wind = model("weather-wind") ?: return null,
                puffs = (0 until PUFF_VARIANTS).map { model("weather-puff-$it") ?: return null },
                lowPuffs = (0 until PUFF_VARIANTS).map { model("weather-puff-low-$it") ?: return null },
                darkPuffs = (0 until PUFF_VARIANTS).map { model("weather-puff-dark-$it") ?: return null },
                darkLowPuffs = (0 until PUFF_VARIANTS).map { model("weather-puff-dark-low-$it") ?: return null },
            )
        }
    }
}

/**
 * A bank of cloud: [clusters] heaps of [billows] billows each, their bases at [level] times the terrain's
 * highest point as shown and piled [depth] times it higher, each billow [size] times the disc's radius,
 * spread [spread] times it around its heap, at most [opacity], drifting [drift] times the wind (negative:
 * against it), [dark] for storm cloud.
 */
private data class BankSpec(
    val level: Float,
    val depth: Float,
    val clusters: Int,
    val billows: Int,
    val size: Float,
    val spread: Float,
    val opacity: Float,
    val drift: Float,
    val dark: Boolean = false,
)

private fun banksFor(kind: WeatherKind) = when (kind) {
    WeatherKind.Clear -> emptyList()
    // Heaps of fair-weather cumulus about the upper mountain, the summit showing between them, and a
    // few wisps lower down in the valleys.
    WeatherKind.Clouds -> listOf(
        BankSpec(0.55f, 0.22f, clusters = 9, billows = 9, size = 0.38f, spread = 0.16f, opacity = 0.95f, drift = 1f),
        BankSpec(0.3f, 0.08f, clusters = 6, billows = 5, size = 0.30f, spread = 0.20f, opacity = 0.6f, drift = 0.6f),
    )
    // A low, heavy grey ceiling over the whole map, the rain falling from its base, the summit in it.
    WeatherKind.Rain -> listOf(
        BankSpec(0.62f, 0.3f, clusters = 12, billows = 10, size = 0.46f, spread = 0.19f, opacity = 0.95f, drift = 1f, dark = true),
        BankSpec(0.4f, 0.1f, clusters = 5, billows = 5, size = 0.34f, spread = 0.18f, opacity = 0.55f, drift = 0.7f, dark = true),
    )
    WeatherKind.Snow -> listOf(
        BankSpec(0.64f, 0.28f, clusters = 11, billows = 10, size = 0.46f, spread = 0.19f, opacity = 0.9f, drift = 0.8f),
        BankSpec(0.85f, 0.12f, clusters = 6, billows = 6, size = 0.42f, spread = 0.19f, opacity = 0.7f, drift = 0.8f, dark = true),
    )
    // Torn cloud racing over the ridges, stretched along the wind.
    WeatherKind.Wind -> listOf(BankSpec(0.75f, 0.1f, clusters = 7, billows = 6, size = 0.32f, spread = 0.22f, opacity = 0.6f, drift = 4f))
}

/**
 * Cloud as a bank of billows: soft, top-lit puffs of cumulus, each turned to the viewer, heaped into
 * clusters that drift with the wind, so cloud has depth from every side, wraps round the summit, and is
 * seen through in its thin parts. A billow fades where the ground rises into it (the cloud parts round
 * the peak rather than cutting through it) and towards the disc's rim; a heap blown off the disc comes
 * back in upwind.
 */
private class CloudBank(
    private val spec: BankSpec,
    /** Billows for the heaps' lit crowns, and for their shaded bases. */
    crowns: List<Entity>,
    bases: List<Entity>,
    private val parent: Entity,
    private val radius: Float,
    private val random: Random,
    private val onCreated: (Entity) -> Unit,
    private val onDestroying: (Entity) -> Unit,
) {
    private class Billow(val entity: Entity, val dx: Float, val dy: Float, val dz: Float, val size: Float, val phase: Float, val density: Float) {
        val transform: TransformComponent? = entity.components[TransformComponent::class.java]
        val opacity = OpacityControllerComponent(0f).also { entity.components.set(it) }
        var shown = -1f
        /** The highest ground under the billow, sampled every few frames (it drifts a hair a frame). */
        var ground = Float.NaN
        var sentSize = -1f
    }

    private class Heap(var x: Float, var z: Float, val billows: List<Billow>)

    private val disc = radius * DISC_FILL
    private val heaps = mutableListOf<Heap>()
    private var time = 0f
    private var frame = 0

    private val crowns = crowns
    private val bases = bases

    /** Every heap has been made (they are made one at a time, see [grow]). */
    val grown get() = heaps.size >= spec.clusters

    /** Makes the next heap: cloning its billows takes a few milliseconds, so heaps are made a few a frame. */
    fun grow() {
        if (grown) return
        run {
            val (x, z) = inDisc(disc * 0.9f)
            val spread = spec.spread * radius
            val billows = (0 until spec.billows).mapNotNull {
                // Bigger billows low in the middle, smaller ones on the crown and the flanks.
                val out = sqrt(random.nextFloat())
                val a = random.nextFloat() * 2f * PI.toFloat()
                val up = random.nextFloat() * (1f - 0.6f * out)
                val templates = if (up < 0.3f) bases else crowns
                val e = templates[random.nextInt(templates.size)].clone(Entity.CloneOptions()) ?: return@mapNotNull null
                e.components.set(LookAtComponent().apply { setViewerAsTarget(); alignLocalUpToWorldUp = true })
                // Soft-edged quads blended over each other: none may write depth, or a billow's clear
                // corners would hide the billows behind it in hard rectangles.
                ZoomedLandscape.modelMaterials(e).forEach { (it as? PhysicallyBasedMaterial)?.setDepthWrite(false) }
                parent.addChild(e)
                onCreated(e)
                val size = spec.size * radius * (1.15f - 0.45f * out - 0.3f * up) * (0.85f + 0.3f * random.nextFloat())
                // Stretched along the wind a little: heaps are longer than they are wide.
                Billow(e, out * spread * cos(a) * 1.3f, up, out * spread * sin(a), size, random.nextFloat() * 6.28f, 0.75f + 0.25f * random.nextFloat())
            }
            heaps += Heap(x, z, billows)
        }
    }

    fun update(dt: Float, windX: Float, windZ: Float, ground: (Float, Float) -> Float, peak: Float, ceiling: Float) {
        time += dt
        frame++
        var index = 0
        val base = peak * spec.level
        val depth = peak * spec.depth
        heaps.forEach { h ->
            h.x += windX * spec.drift * CLOUD_DRIFT * dt
            h.z += windZ * spec.drift * CLOUD_DRIFT * dt
            if (hypot(h.x, h.z) > disc * 1.05f) {
                // Back in upwind, somewhere across the wind's path.
                val across = (random.nextFloat() * 2f - 1f) * disc * 0.7f
                val sign = if (spec.drift >= 0f) -1f else 1f
                h.x = sign * windX * disc * 0.95f - windZ * across
                h.z = sign * windZ * disc * 0.95f + windX * across
            }
            h.billows.forEach { b ->
                // Turn the heap's offsets with the wind, so heaps stretch along it.
                val x = h.x + b.dx * windX - b.dz * windZ
                val z = h.z + b.dx * windZ + b.dz * windX
                val breathe = 1f + 0.05f * sin(time * 0.35f + b.phase)
                val size = b.size * breathe
                // The highest ground under the billow's width (it turns to face the viewer, so any side
                // of it may meet a slope). Cloud rides up over rising ground, as it does on a mountain,
                // keeping its lower half clear of the terrain; where it would have to climb more than
                // the bank's depth to clear it, it thins away instead.
                if (b.ground.isNaN() || (index++ + frame) % GROUND_EVERY == 0) {
                    val reach = size * 0.4f
                    var g = ground(x, z)
                    for (k in 0 until 8) {
                        val t = k * PI.toFloat() / 4f
                        g = maxOf(g, ground(x + reach * cos(t), z + reach * sin(t)))
                    }
                    b.ground = g
                }
                val g = b.ground
                val nominal = base + b.dy * depth
                val needed = g + size * 0.32f
                val y = maxOf(nominal, minOf(needed, nominal + depth)).coerceAtMost(ceiling - size * 0.35f)
                val clear = smooth(1f - (needed - y) / (size * BILLOW_GROUND_FADE))
                // Its whole width inside the disc: faded out before its edge would pass the rim.
                val rim = 1f - smooth(((hypot(x, z) + size * 0.4f) / disc - 0.68f) / 0.3f)
                val o = spec.opacity * b.density * clear * rim
                if (abs(o - b.shown) > 0.01f) {
                    b.opacity.opacity = o
                    b.shown = o
                }
                b.entity.enabled = o > 0.005f
                if (b.entity.enabled) {
                    b.transform?.setPosition(Vector3(x, y, z))
                    // Breathing is slow: the scale is sent only when it has changed visibly.
                    if (abs(size - b.sentSize) > size * 0.004f) {
                        b.transform?.setScaleVector(Vector3(size, size, size))
                        b.sentSize = size
                    }
                }
            }
        }
    }

    /** A point under one of the heaps (where rain or snow comes from), kept inside the disc; null if none. */
    fun pointUnder(): Pair<Float, Float>? {
        val h = heaps.randomOrNull(random) ?: return null
        val (dx, dz) = inDisc(spec.spread * radius * 1.1f)
        val x = h.x + dx
        val z = h.z + dz
        return if (hypot(x, z) < disc * 0.92f) Pair(x, z) else null
    }

    fun forgetAll() = heaps.forEach { h -> h.billows.forEach { onDestroying(it.entity) } }

    fun destroy() = heaps.forEach { h ->
        h.billows.forEach {
            onDestroying(it.entity)
            it.entity.destroy(true)
        }
    }

    private fun inDisc(r: Float): Pair<Float, Float> {
        val a = random.nextFloat() * 2f * PI.toFloat()
        val d = r * sqrt(random.nextFloat())
        return Pair(d * cos(a), d * sin(a))
    }

    private fun smooth(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/**
 * Weather over the diorama's terrain: clouds, rain, snow or wind, in the map's frame (so it turns with
 * the map). Cloud is drawn as banks of billows heaped in 3D ([CloudBank]); rain, snow and
 * gusts are pooled clones of small models moved on the map's timer. Rain and snow stop where they meet
 * the terrain as shown, zoomed or not; everything keeps to the disc.
 *
 * [ceiling] is the top of the volume; [windX], [windZ] the way the wind blows (a unit vector);
 * [onCreated] is told of every model made, so the daylight can tint it, and [onDestroying] of every one
 * about to be destroyed (its materials close with it), so the daylight lets go of it first.
 */
internal class WeatherLayer(
    private val templates: WeatherTemplates,
    private val radius: Float,
    private val ceiling: Float,
    private var windX: Float,
    private var windZ: Float,
    private val onCreated: (Entity) -> Unit = {},
    private val onDestroying: (Entity) -> Unit = {},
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

    /** Condition drawn now, and how far it has faded in (0..1). */
    private var shown = WeatherKind.Clear
    private var fade = 0f
    private val particles = mutableListOf<Particle>()
    private val banks = mutableListOf<CloudBank>()
    private var toSpawn = 0
    private var spawnTemplate: Entity? = null

    /**
     * Moves the weather on by [dt] seconds towards [kind]; [visible] fades it out (a map not yet
     * risen, or sinking). Switching condition fades the old one out before the new one fades in.
     * [view] identifies the terrain as shown (unused: clouds follow [ground] every frame).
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
        grow(shown, ground, peak)
        when (shown) {
            WeatherKind.Rain -> rain(dt, ground, peak)
            WeatherKind.Snow -> snow(dt, ground, peak)
            WeatherKind.Wind -> wind(dt, ground)
            else -> Unit
        }
        banks.forEach { it.update(dt, windX, windZ, ground, peak, ceiling - CEILING_MARGIN) }
    }

    fun destroy() {
        particles.forEach { onDestroying(it.entity) }
        banks.forEach { it.forgetAll() }
        entity.destroy(true)
    }

    /** Rain and snow fall from the lowest cloud bank's base (from inside the cloud). */
    private fun precipitationTop(peak: Float) =
        banksFor(shown).minOfOrNull { (peak * it.level).coerceIn(0.01f, ceiling - CEILING_MARGIN) }
            ?: minOf(peak + 0.06f, ceiling - CEILING_MARGIN - 0.03f)

    private fun start(kind: WeatherKind, ground: (Float, Float) -> Float, peak: Float) {
        particles.forEach {
            onDestroying(it.entity)
            it.entity.destroy(true)
        }
        banks.forEach { it.destroy() }
        particles.clear()
        banks.clear()
        shown = kind
        banksFor(kind).forEach { spec ->
            banks += if (spec.dark) CloudBank(spec, templates.darkPuffs, templates.darkLowPuffs, entity, radius, random, onCreated, onDestroying)
            else CloudBank(spec, templates.puffs, templates.lowPuffs, entity, radius, random, onCreated, onDestroying)
        }
        val (count, template) = when (kind) {
            WeatherKind.Rain -> RAIN_COUNT to templates.rain
            WeatherKind.Snow -> SNOW_COUNT to templates.snow
            WeatherKind.Wind -> GUST_COUNT to templates.wind
            else -> 0 to null
        }
        toSpawn = if (template != null) count else 0
        spawnTemplate = template
    }

    /**
     * Makes what the condition still lacks, cloud heaps first, then the falling rain or snow, within
     * [GROW_BUDGET_NS] a frame: cloning a few hundred entities at once stalled a frame for half a second.
     */
    private fun grow(kind: WeatherKind, ground: (Float, Float) -> Float, peak: Float) {
        val start = System.nanoTime()
        while (System.nanoTime() - start < GROW_BUDGET_NS) {
            val bank = banks.firstOrNull { !it.grown }
            if (bank != null) {
                bank.grow()
                continue
            }
            val template = spawnTemplate ?: return
            if (toSpawn <= 0) return
            toSpawn--
            val p = clone(template) ?: continue
            spawn(p, kind, ground, peak, first = true)
            particles += p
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
        // Rain and snow fall from under the main bank's heaps, not out of clear sky.
        val under = if (kind == WeatherKind.Rain || kind == WeatherKind.Snow) banks.firstOrNull()?.pointUnder() else null
        val (x, z) = under ?: inDisc(disc)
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

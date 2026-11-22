package com.ambientintent.olymp.ui.explore.components

import com.ambientintent.olymp.domain.model.WeatherKind
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.LookAtComponent
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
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
// Wind (lengths as shares of the disc's radius): streams of air drawn as soft ribbons that follow the
// terrain, parting round high ground and arcing over ridges, each a chain of short segments sliding
// along a path traced once when it starts.
private const val STREAM_COUNT = 14
private const val STREAM_SEGMENTS = 4
private const val STREAM_PATH_POINTS = 30
private const val STREAM_STEP = 0.05f
private const val STREAM_LENGTH = 0.45f
private const val STREAM_WIDTH = 0.04f
private const val STREAM_SPEED = 0.55f
private const val STREAM_OPACITY = 0.75f
private const val STREAM_LIFT_MIN = 0.03f
private const val STREAM_LIFT_MAX = 0.14f
// Share of a ribbon segment's length that fades at each end (tools/build_weather.py RIBBON_END).
private const val RIBBON_END = 0.18f
// How hard air turns away from ground rising across its way, and how fast it sinks again past a ridge.
private const val STREAM_DEFLECT = 1.6f
private const val STREAM_LEE_DROP = 0.35f
private const val STREAM_CLIMB = 0.9f
// Paths retraced a frame while the terrain shown changes (zooming), so ribbons keep to it.
private const val STREAM_RETRACE_PER_FRAME = 3
// Gusts: waves of stronger wind sweeping downwind every GUST_PERIOD_S, GUST_WAVELENGTH (radii) apart.
private const val GUST_PERIOD_S = 4.5f
private const val GUST_WAVELENGTH = 1.3f
// Spindrift: plumes of blown snow streaming off the summit and the highest crests.
private const val SPRAY_COUNT = 20
/** A ribbon segment's turn and size are sent every this many frames (staggered); its position every frame. */
private const val SHAPE_EVERY = 3
/** Destroying the last condition's entities, spread over frames, takes at most this long a frame. */
private const val RETIRE_BUDGET_NS = 1_500_000L
private const val SPRAY_CRESTS = 5
private const val SPRAY_LIFE_S = 1.8f
private const val SPRAY_SPEED = 0.2f
private const val SPRAY_OPACITY = 0.85f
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
 * Templates the weather is made from, loaded once per map: rain and snow (tools/build_stage.py), and
 * white and storm-grey billows of cloud, wind ribbons and spindrift (tools/build_weather.py).
 */
/**
 * A copy of this template that shares its materials. Nothing per copy is made, changed or tinted (the
 * caller tints the templates' materials, and copies follow); each copy fades by its own
 * OpacityControllerComponent. Copying with materials of their own cost a material change and a tint a
 * copy, and stalled the switch to wind by up to a quarter of a second on the emulator.
 */
private fun Entity.shareClone(): Entity? = clone(Entity.CloneOptions(true, true))

internal class WeatherTemplates(
    val rain: Entity,
    val snow: Entity,
    val wind: Entity,
    val spray: Entity,
    val puffs: List<Entity>,
    val lowPuffs: List<Entity>,
    val darkPuffs: List<Entity>,
    val darkLowPuffs: List<Entity>,
) {
    val all get() = listOf(rain, snow, wind, spray) + puffs + lowPuffs + darkPuffs + darkLowPuffs

    companion object {
        suspend fun load(): WeatherTemplates? {
            suspend fun model(name: String) = runCatching { Entity.loadSuspend(uriString = "asset://models/$name.glb") }.getOrNull()
            return WeatherTemplates(
                rain = model("weather-rain") ?: return null,
                snow = model("weather-snow") ?: return null,
                wind = model("weather-wind") ?: return null,
                spray = model("weather-spray") ?: return null,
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
 * against it), [dark] for storm cloud; [stretch] widens each billow along the view (torn streamers), and
 * [shred] tears heaps apart along the wind and thins them as they cross the map.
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
    val stretch: Float = 1f,
    val shred: Float = 0f,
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
    // Torn cloud racing high over the ridges, drawn out into streamers and shredding as it crosses.
    WeatherKind.Wind -> listOf(
        BankSpec(0.8f, 0.1f, clusters = 7, billows = 6, size = 0.3f, spread = 0.2f, opacity = 0.6f, drift = 10f, stretch = 1.8f, shred = 1f),
    )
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
) {
    private class Billow(val entity: Entity, val dx: Float, val dy: Float, val dz: Float, val size: Float, val phase: Float, val density: Float) {
        val transform: TransformComponent? = entity.components[TransformComponent::class.java]
        val opacity = OpacityControllerComponent(0f).also { entity.components.set(it) }
        var shown = -1f
        /** The highest ground under the billow, sampled every few frames (it drifts a hair a frame). */
        var ground = Float.NaN
        var sentSize = -1f
        var on = true
        /** Its place in its heap as last sent (NaN: never). */
        var sentX = Float.NaN
        var sentY = Float.NaN
        var sentZ = Float.NaN
    }

    /**
     * A heap's billows hang in its own entity, so its drift moves one entity a frame, not every billow:
     * a billow is moved only when its place in the heap changes (riding up over ground as it breathes,
     * the wind turning, or torn cloud shredding).
     */
    private inner class Heap(var x: Float, var z: Float, val billows: MutableList<Billow>) {
        val entity = Entity().also { parent.addChild(it) }
        val transform: TransformComponent? = entity.components[TransformComponent::class.java]
        var sentX = Float.NaN
        var sentZ = Float.NaN
    }

    private val disc = radius * DISC_FILL
    private val heaps = mutableListOf<Heap>()
    private var time = 0f
    private var frame = 0

    private val crowns = crowns
    private val bases = bases

    /** Every heap has been made (billow by billow, see [grow]). */
    val grown get() = heaps.size >= spec.clusters

    private var building: Heap? = null

    /** Makes the next billow of the heap being built (one copy a call, so the creation budget holds). */
    fun grow() {
        if (grown) return
        val heap = building ?: inDisc(disc * 0.9f).let { (x, z) -> Heap(x, z, ArrayList(spec.billows)) }.also { building = it }
        val billows = heap.billows
        // Bigger billows low in the middle, smaller ones on the crown and the flanks.
        val spread = spec.spread * radius
        val out = sqrt(random.nextFloat())
        val a = random.nextFloat() * 2f * PI.toFloat()
        val up = random.nextFloat() * (1f - 0.6f * out)
        val templates = if (up < 0.3f) bases else crowns
        templates[random.nextInt(templates.size)].shareClone()?.let { e ->
            e.components.set(LookAtComponent().apply { setViewerAsTarget(); alignLocalUpToWorldUp = true })
            heap.entity.addChild(e)
            val size = spec.size * radius * (1.15f - 0.45f * out - 0.3f * up) * (0.85f + 0.3f * random.nextFloat())
            // Stretched along the wind a little: heaps are longer than they are wide.
            billows += Billow(e, out * spread * cos(a) * 1.3f, up, out * spread * sin(a), size, random.nextFloat() * 6.28f, 0.75f + 0.25f * random.nextFloat())
        }
        if (billows.size >= spec.billows || templates.isEmpty()) {
            heaps += heap
            building = null
        }
    }

    fun update(dt: Float, windX: Float, windZ: Float, ground: Ground, peak: Float, ceiling: Float) {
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
            // Torn cloud comes apart as it goes: heaps downwind are strung out along the wind and thinner.
            val shred = if (spec.shred > 0f) spec.shred * smooth(((h.x * windX + h.z * windZ) / disc + 0.6f) / 1.4f) else 0f
            if (h.x != h.sentX || h.z != h.sentZ) {
                h.transform?.setPosition(Vector3(h.x, 0f, h.z))
                h.sentX = h.x
                h.sentZ = h.z
            }
            h.billows.forEach { b ->
                // Turn the heap's offsets with the wind, so heaps stretch along it.
                val along = b.dx * (1f + 1.8f * shred)
                val across = b.dz * (1f - 0.3f * shred)
                val x = h.x + along * windX - across * windZ
                val z = h.z + along * windZ + across * windX
                val breathe = 1f + 0.05f * sin(time * 0.35f + b.phase)
                val size = b.size * breathe * (1f - 0.2f * shred)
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
                val o = spec.opacity * b.density * clear * rim * (1f - 0.6f * shred)
                if (abs(o - b.shown) > 0.01f) {
                    b.opacity.opacity = o
                    b.shown = o
                }
                val on = o > 0.005f
                if (on != b.on) {
                    b.entity.enabled = on
                    b.on = on
                }
                if (on) {
                    // In the heap's frame: the heap's entity stands at (h.x, 0, h.z).
                    val lx = along * windX - across * windZ
                    val lz = along * windZ + across * windX
                    if (lx != b.sentX || y != b.sentY || lz != b.sentZ) {
                        b.transform?.setPosition(Vector3(lx, y, lz))
                        b.sentX = lx
                        b.sentY = y
                        b.sentZ = lz
                    }
                    // Breathing is slow: the scale is sent only when it has changed visibly.
                    if (abs(size - b.sentSize) > size * 0.004f) {
                        val wide = spec.stretch * (1f + 0.4f * shred)
                        b.transform?.setScaleVector(Vector3(size * wide, size * (1f - 0.25f * shred), size))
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

    /** Every billow made, then the heaps they hang in, for destroying them (the layer spreads that over frames). */
    fun entities(): List<Entity> = (heaps + listOfNotNull(building)).let { all ->
        all.flatMap { h -> h.billows.map { it.entity } } + all.map { it.entity }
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
 * The geometry of wind over terrain, free of the scene so it can be tested: how air finds its way over
 * the ground, how gusts pulse through it, and how ribbons taper and turn.
 */
/**
 * The terrain's height as shown at model (x, z), in the map's frame. A plain interface on primitive
 * floats: the weather calls it hundreds of times a frame, and a `(Float, Float) -> Float` boxed both
 * arguments and the result on every call.
 */
internal fun interface Ground {
    operator fun invoke(x: Float, z: Float): Float
}

internal object WindFlow {
    /**
     * Traces the path of air leaving (x0, z0) at [lift] above the ground, blowing along (windX, windZ),
     * in steps of [step], into [xs], [ys], [zs] and the distance along it into [along]; returns how many
     * points it took (it stops at [disc] from the middle). Air turns away from ground rising across its
     * way (round the flanks of a peak rather than over it), climbs over what it cannot get round, and
     * sinks back slowly past a crest, so it arcs over ridges. Meeting a face square on, it turns to [side]
     * (1 or -1: left or right of the wind).
     */
    fun trace(
        x0: Float, z0: Float, lift: Float, windX: Float, windZ: Float, step: Float, disc: Float, ceiling: Float,
        ground: Ground, xs: FloatArray, ys: FloatArray, zs: FloatArray, along: FloatArray,
        side: Float = 1f,
    ): Int {
        val h = step * 0.6f
        var x = x0
        var z = z0
        var y = min(ground(x, z) + lift, ceiling)
        var dx = windX
        var dz = windZ
        var n = 0
        while (n < xs.size) {
            xs[n] = x
            ys[n] = y
            zs[n] = z
            along[n] = if (n == 0) 0f else along[n - 1] + hypot3(x - xs[n - 1], y - ys[n - 1], z - zs[n - 1])
            n++
            if (n == xs.size) break
            val gx = (ground(x + h, z) - ground(x - h, z)) / (2f * h)
            val gz = (ground(x, z + h) - ground(x, z - h)) / (2f * h)
            val rise = windX * gx + windZ * gz
            val k = STREAM_DEFLECT * max(0f, rise) / sqrt(1f + gx * gx + gz * gz)
            var vx = windX - k * gx
            var vz = windZ - k * gz
            // Never back against the wind: what it cannot get round it slips past sideways, away from
            // the slope's rise across the wind (or to its own side when the face is square on).
            val forward = vx * windX + vz * windZ
            if (forward < 0.3f) {
                val lateral = -windZ * gx + windX * gz
                val away = if (abs(lateral) > 0.05f * hypot(gx, gz)) -kotlin.math.sign(lateral) else side
                vx += windX * (0.3f - forward) - windZ * away * 0.8f
                vz += windZ * (0.3f - forward) + windX * away * 0.8f
            }
            val len = hypot(vx, vz)
            if (len < 1e-3f) {
                vx = windX
                vz = windZ
            } else {
                vx /= len
                vz /= len
            }
            // Smoothly: the air's heading changes over a few steps, never at a corner.
            dx = 0.5f * dx + 0.5f * vx
            dz = 0.5f * dz + 0.5f * vz
            val d = hypot(dx, dz).coerceAtLeast(1e-4f)
            dx /= d
            dz /= d
            val nx = x + dx * step
            val nz = z + dz * step
            if (hypot(nx, nz) > disc) break
            val g = ground(nx, nz)
            val target = g + lift
            // Climbing at most as steeply as STREAM_CLIMB, unless the ground forces it higher.
            y = if (target > y) y + min((target - y) * 0.6f, step * STREAM_CLIMB) else max(target, y - step * STREAM_LEE_DROP)
            y = min(max(y, g + lift * 0.45f), ceiling)
            x = nx
            z = nz
        }
        return n
    }

    /**
     * Strength of the wind (0..1) at (x, z) after [time] seconds: waves of gusts sweeping downwind, each
     * arriving sharply and dying away, with lulls between.
     */
    fun gust(time: Float, x: Float, z: Float, windX: Float, windZ: Float, wavelength: Float): Float {
        val phase = time / GUST_PERIOD_S - (x * windX + z * windZ) / wavelength
        val wave = 0.5f + 0.5f * sin(2f * PI.toFloat() * phase)
        return wave * wave * wave
    }

    /** Width of a ribbon at [u] (0 its tail, 1 its head): fine at both ends, fullest towards the head. */
    fun taper(u: Float): Float {
        val t = u.coerceIn(0f, 1f)
        return sin(PI.toFloat() * t).coerceAtLeast(0f) * (0.55f + 0.45f * t)
    }

    /** The rotation turning +x to the unit vector (dx, dy, dz), as (x, y, z, w), into [out]. */
    fun rotationTo(dx: Float, dy: Float, dz: Float, out: FloatArray) {
        val w = 1f + dx
        if (w < 1e-4f) {
            out[0] = 0f; out[1] = 1f; out[2] = 0f; out[3] = 0f
            return
        }
        // Shortest arc from (1, 0, 0): axis (1, 0, 0) x d = (0, -dz, dy).
        val n = sqrt(dz * dz + dy * dy + w * w)
        out[0] = 0f
        out[1] = -dz / n
        out[2] = dy / n
        out[3] = w / n
    }

    /** Where along a traced path (of [n] points) a distance [s] falls, as (x, y, z) into [out]. */
    fun pointAt(s: Float, n: Int, xs: FloatArray, ys: FloatArray, zs: FloatArray, along: FloatArray, out: FloatArray) {
        if (n <= 1 || s <= 0f) {
            out[0] = xs[0]; out[1] = ys[0]; out[2] = zs[0]
            return
        }
        if (s >= along[n - 1]) {
            out[0] = xs[n - 1]; out[1] = ys[n - 1]; out[2] = zs[n - 1]
            return
        }
        var lo = 0
        var hi = n - 1
        while (hi - lo > 1) {
            val mid = (lo + hi) ushr 1
            if (along[mid] <= s) lo = mid else hi = mid
        }
        val t = (s - along[lo]) / (along[hi] - along[lo]).coerceAtLeast(1e-6f)
        out[0] = xs[lo] + (xs[hi] - xs[lo]) * t
        out[1] = ys[lo] + (ys[hi] - ys[lo]) * t
        out[2] = zs[lo] + (zs[hi] - zs[lo]) * t
    }

    /**
     * The summit and the highest crests (points above their surroundings, within 70% of the summit's
     * height), up to [count], at least a sixth of [radius] apart, as (x, z) pairs, highest first; spindrift streams off them.
     */
    fun crests(ground: Ground, radius: Float, disc: Float, count: Int): List<Pair<Float, Float>> {
        val grid = 13
        val near = radius * 0.08f
        val found = ArrayList<Triple<Float, Float, Float>>()
        var top = -Float.MAX_VALUE
        for (i in 0 until grid) for (j in 0 until grid) {
            val x = (i / (grid - 1f) * 2f - 1f) * disc * 0.85f
            val z = (j / (grid - 1f) * 2f - 1f) * disc * 0.85f
            if (hypot(x, z) > disc * 0.85f) continue
            val y = ground(x, z)
            top = max(top, y)
            val around = (ground(x + near, z) + ground(x - near, z) + ground(x, z + near) + ground(x, z - near)) / 4f
            if (y > around) found += Triple(x, z, y)
        }
        // Climb each candidate to its local top, so the summit itself is found, not a point on its flank.
        val step = radius * 0.02f
        val climbed = found.map { (x0, z0, _) ->
            var x = x0
            var z = z0
            repeat(6) {
                var bx = x
                var bz = z
                var by = ground(x, z)
                for (k in 0 until 8) {
                    val a = k * PI.toFloat() / 4f
                    val cx = x + step * cos(a)
                    val cz = z + step * sin(a)
                    val cy = ground(cx, cz)
                    if (cy > by && hypot(cx, cz) < disc * 0.85f) { bx = cx; bz = cz; by = cy }
                }
                x = bx
                z = bz
            }
            Triple(x, z, ground(x, z))
        }
        val floor = 0.7f * top
        val picked = ArrayList<Pair<Float, Float>>()
        climbed.filter { it.third > floor }.sortedByDescending { it.third }.forEach { (x, z, _) ->
            if (picked.size < count && picked.none { hypot(it.first - x, it.second - z) < radius / 6f }) picked += Pair(x, z)
        }
        return picked
    }

    private fun hypot3(x: Float, y: Float, z: Float) = sqrt(x * x + y * y + z * z)
}

/**
 * Wind over the terrain: streams of air drawn as soft, tapered ribbons that hug the ground, part round
 * the summit and arc over ridges, pulsing in waves of gusts; and spindrift streaming off the summit and
 * the highest crests. Each ribbon is a chain of short segments sliding along a path traced once when it
 * starts (and again while the terrain shown changes); each plume is pointed along the wind once, when it
 * leaves its crest. Per frame a segment costs a position, a rotation and a scale; a plume a position, a
 * scale and (when it has visibly changed) an opacity.
 */
private class WindStreams(
    private val ribbon: Entity,
    private val spray: Entity,
    private val parent: Entity,
    private val radius: Float,
    private val ceiling: Float,
    private val random: Random,
    private val perf: PerfMeter,
) {
    private class Segment(val entity: Entity, opacity: Float, val phase: Int) {
        val transform: TransformComponent? = entity.components[TransformComponent::class.java]
        init { entity.components.set(OpacityControllerComponent(opacity)) }
        var shown = false
        var dx = 0f
        var dy = 0f
        var dz = 0f
        var sentLength = -1f
        var sentWidth = -1f
    }

    private class Stream(val segments: List<Segment>) {
        val xs = FloatArray(STREAM_PATH_POINTS)
        val ys = FloatArray(STREAM_PATH_POINTS)
        val zs = FloatArray(STREAM_PATH_POINTS)
        val along = FloatArray(STREAM_PATH_POINTS)
        var points = 0
        var x0 = 0f
        var z0 = 0f
        var lift = 0f
        var side = 1f
        var length = 0f
        var speed = 1f
        /** How far the head has gone along the path (it stops at the end, and the tail catches up). */
        var s = 0f
        var stale = false
    }

    private class Plume(val entity: Entity, val phase: Int) {
        val transform: TransformComponent? = entity.components[TransformComponent::class.java]
        val opacity = OpacityControllerComponent(0f).also { entity.components.set(it) }
        var shownOpacity = -1f
        var x = 0f
        var y = 0f
        var z = 0f
        var dx = 1f
        var dz = 0f
        var age = 0f
        var life = 1f
        var speed = 1f
        var floor = 0f
        var sentLength = -1f
        var steps = 0
    }

    private val disc = radius * DISC_FILL
    private val streams = ArrayList<Stream>(STREAM_COUNT)
    private val building = ArrayList<Segment>(STREAM_SEGMENTS)
    private val plumes = ArrayList<Plume>(SPRAY_COUNT)
    private var crests: List<Pair<Float, Float>> = emptyList()
    private var crestsStale = true
    private var settled = 0f
    private var lastView: Any? = null
    private var time = 0f
    private var retraceAt = 0
    private var frame = 0
    private val at = FloatArray(3)
    private val to = FloatArray(3)
    private val rotation = FloatArray(4)

    val grown get() = streams.size >= STREAM_COUNT && plumes.size >= SPRAY_COUNT

    /**
     * Makes the next ribbon segment (a stream starts once it has all of them) or plume: one clone a
     * call, as the layer checks its per-frame budget between calls.
     */
    fun grow(windX: Float, windZ: Float, ground: Ground) {
        if (streams.size < STREAM_COUNT) {
            val i = building.size
            val e = clone(ribbon)
            // Fainter towards the ends, so a ribbon fades out rather than stopping.
            if (e != null) building += Segment(e, STREAM_OPACITY * (0.45f + 0.55f * WindFlow.taper((i + 0.5f) / STREAM_SEGMENTS)), streams.size + i)
            if (building.size >= STREAM_SEGMENTS || e == null) {
                val stream = Stream(building.toList())
                building.clear()
                renew(stream, windX, windZ, ground, first = true)
                streams += stream
            }
            return
        }
        if (crestsStale) refreshCrests(ground)
        val e = clone(spray) ?: return
        val plume = Plume(e, plumes.size)
        launch(plume, windX, windZ, ground, first = true)
        plumes += plume
    }

    fun update(dt: Float, windX: Float, windZ: Float, ground: Ground, view: Any) {
        time += dt
        frame++
        if (view != lastView) {
            if (lastView != null) {
                streams.forEach { it.stale = true }
                crestsStale = true
            }
            lastView = view
            settled = 0f
        } else {
            settled += dt
        }
        // While the terrain shown changes, retrace a few paths a frame; find the crests once it settles.
        var retraced = 0
        for (k in streams.indices) {
            if (retraced >= STREAM_RETRACE_PER_FRAME) break
            val stream = streams[(retraceAt + k) % streams.size]
            if (!stream.stale) continue
            trace(stream, windX, windZ, ground)
            stream.stale = false
            retraced++
        }
        if (streams.isNotEmpty()) retraceAt = (retraceAt + retraced) % streams.size
        if (crestsStale && settled > 0.3f && plumes.isNotEmpty()) refreshCrests(ground)
        perf.time("ribbons") { streams.forEach { step(it, dt, windX, windZ, ground) } }
        perf.time("plumes") { plumes.forEach { stepPlume(it, dt, windX, windZ, ground) } }
    }

    /** Every segment and plume made, for destroying them (the layer spreads that over frames). */
    fun entities(): List<Entity> = building.map { it.entity } + streams.flatMap { s -> s.segments.map { it.entity } } + plumes.map { it.entity }

    private fun clone(template: Entity): Entity? {
        val e = perf.time("clone") { template.shareClone() } ?: return null
        e.enabled = false
        parent.addChild(e)
        return e
    }

    private fun refreshCrests(ground: Ground) {
        crests = perf.time("crests") { WindFlow.crests(ground, radius, disc, SPRAY_CRESTS) }
        crestsStale = false
    }

    /** Starts [stream] again upwind, across the wind's path, and traces where its air goes. */
    private fun renew(stream: Stream, windX: Float, windZ: Float, ground: Ground, first: Boolean) {
        val across = (random.nextFloat() * 2f - 1f) * disc * 0.9f
        val back = disc * (0.2f + 0.75f * random.nextFloat())
        var x = -windX * back - windZ * across
        var z = -windZ * back + windX * across
        val d = hypot(x, z)
        if (d > disc * 0.92f) {
            x *= disc * 0.92f / d
            z *= disc * 0.92f / d
        }
        stream.x0 = x
        stream.z0 = z
        stream.side = if (random.nextBoolean()) 1f else -1f
        stream.lift = radius * (STREAM_LIFT_MIN + (STREAM_LIFT_MAX - STREAM_LIFT_MIN) * random.nextFloat() * random.nextFloat())
        stream.length = radius * STREAM_LENGTH * (0.7f + 0.6f * random.nextFloat())
        stream.speed = radius * STREAM_SPEED * (0.8f + 0.4f * random.nextFloat())
        trace(stream, windX, windZ, ground)
        // At first, spread along their lives, so the wind does not arrive as one front.
        stream.s = if (first) random.nextFloat() * (stream.along[stream.points - 1] + stream.length) else 0f
    }

    private fun trace(stream: Stream, windX: Float, windZ: Float, ground: Ground) {
        stream.points = perf.time("trace") {
            WindFlow.trace(
            stream.x0, stream.z0, stream.lift, windX, windZ, radius * STREAM_STEP, disc * 0.96f, ceiling, ground,
                stream.xs, stream.ys, stream.zs, stream.along, stream.side,
            )
        }
    }

    private fun step(stream: Stream, dt: Float, windX: Float, windZ: Float, ground: Ground) {
        val n = stream.points
        val end = stream.along[(n - 1).coerceAtLeast(0)]
        WindFlow.pointAt(stream.s.coerceAtMost(end), n, stream.xs, stream.ys, stream.zs, stream.along, at)
        val gust = WindFlow.gust(time, at[0], at[2], windX, windZ, radius * GUST_WAVELENGTH)
        stream.s += stream.speed * (0.55f + 0.9f * gust) * dt
        if (n < 2 || stream.s - stream.length >= end) {
            renew(stream, windX, windZ, ground, first = false)
            stream.segments.forEach { hide(it) }
            return
        }
        val head = stream.s.coerceAtMost(end)
        val tail = (stream.s - stream.length).coerceIn(0f, end)
        val span = head - tail
        if (span < radius * 0.005f) {
            stream.segments.forEach { hide(it) }
            return
        }
        // Thin while it grows from nothing and as it runs out; fuller in a gust.
        val width = radius * STREAM_WIDTH * (0.7f + 0.6f * gust) * (span / (stream.length * 0.5f)).coerceAtMost(1f)
        val count = stream.segments.size
        stream.segments.forEachIndexed { i, seg ->
            WindFlow.pointAt(tail + span * i / count, n, stream.xs, stream.ys, stream.zs, stream.along, at)
            WindFlow.pointAt(tail + span * (i + 1) / count, n, stream.xs, stream.ys, stream.zs, stream.along, to)
            val cx = to[0] - at[0]
            val cy = to[1] - at[1]
            val cz = to[2] - at[2]
            val chord = sqrt(cx * cx + cy * cy + cz * cz)
            if (chord < 1e-5f) {
                hide(seg)
                return@forEachIndexed
            }
            // Its turn and size change slowly and are sent every few frames, a third of the segments each
            // frame; its position every frame, as it slides.
            var shape = (frame + seg.phase) % SHAPE_EVERY == 0
            if (!seg.shown) {
                seg.entity.enabled = true
                seg.shown = true
                shape = true
            }
            val t = seg.transform ?: return@forEachIndexed
            t.setPosition(Vector3((at[0] + to[0]) * 0.5f, (at[1] + to[1]) * 0.5f, (at[2] + to[2]) * 0.5f))
            val dx = cx / chord
            val dy = cy / chord
            val dz = cz / chord
            // Turned only when its heading has changed visibly (straight stretches need nothing).
            if (shape && dx * seg.dx + dy * seg.dy + dz * seg.dz < 0.9998f) {
                WindFlow.rotationTo(dx, dy, dz, rotation)
                t.setQuaternion(Quat(rotation[0], rotation[1], rotation[2], rotation[3]))
                seg.dx = dx
                seg.dy = dy
                seg.dz = dz
            }
            // Long enough that each segment's faded ends overlap its neighbours'.
            val length = chord / (1f - RIBBON_END)
            val w = width * WindFlow.taper((i + 0.5f) / count).coerceAtLeast(0.15f)
            if (shape && (abs(length - seg.sentLength) > length * 0.04f || abs(w - seg.sentWidth) > w * 0.04f)) {
                t.setScaleVector(Vector3(length, w, w))
                seg.sentLength = length
                seg.sentWidth = w
            }
        }
    }

    private fun hide(seg: Segment) {
        if (seg.shown) {
            seg.entity.enabled = false
            seg.shown = false
        }
    }

    /** Sends [plume] off a crest (the summit most often), pointed down the wind. */
    private fun launch(plume: Plume, windX: Float, windZ: Float, ground: Ground, first: Boolean) {
        plume.steps = 0
        plume.sentLength = -1f
        val crest = crests.takeIf { it.isNotEmpty() }?.let { if (random.nextFloat() < 0.6f) it[0] else it[random.nextInt(it.size)] }
        if (crest == null) {
            plume.age = 0f
            plume.life = 0.5f
            plume.entity.enabled = false
            return
        }
        val jitter = radius * 0.025f
        plume.x = crest.first + (random.nextFloat() * 2f - 1f) * jitter
        plume.z = crest.second + (random.nextFloat() * 2f - 1f) * jitter
        plume.y = ground(plume.x, plume.z) + radius * 0.01f
        val spread = (random.nextFloat() * 2f - 1f) * 0.25f
        plume.dx = windX - windZ * spread
        plume.dz = windZ + windX * spread
        val d = hypot(plume.dx, plume.dz)
        plume.dx /= d
        plume.dz /= d
        plume.life = SPRAY_LIFE_S * (0.7f + 0.6f * random.nextFloat())
        plume.age = if (first) random.nextFloat() * plume.life else 0f
        plume.speed = radius * SPRAY_SPEED * (0.7f + 0.6f * random.nextFloat())
        // Lifting a little as it leaves the crest.
        WindFlow.rotationTo(plume.dx * 0.985f, 0.17f, plume.dz * 0.985f, rotation)
        plume.transform?.setQuaternion(Quat(rotation[0], rotation[1], rotation[2], rotation[3]))
        plume.entity.enabled = true
    }

    private fun stepPlume(plume: Plume, dt: Float, windX: Float, windZ: Float, ground: Ground) {
        plume.age += dt
        if (plume.age >= plume.life) {
            launch(plume, windX, windZ, ground, first = false)
            if (!plume.entity.enabled) return
        }
        val t = plume.age / plume.life
        val gust = WindFlow.gust(time, plume.x, plume.z, windX, windZ, radius * GUST_WAVELENGTH)
        // The head drifts off the crest slowly while the plume streams out behind it and spreads.
        val v = plume.speed * (0.6f + 0.8f * gust)
        plume.x += plume.dx * v * dt
        plume.z += plume.dz * v * dt
        plume.y += radius * 0.03f * dt
        val length = radius * (0.08f + 0.26f * t) * (0.8f + 0.4f * gust)
        val width = radius * (0.025f + 0.05f * t)
        // The plume's middle, half its length downwind of its head, kept above the ground and the disc.
        val cx = plume.x + plume.dx * length * 0.45f
        val cz = plume.z + plume.dz * length * 0.45f
        if (hypot(cx, cz) + length * 0.5f > disc) {
            plume.age = plume.life
            plume.entity.enabled = false
            return
        }
        // The ground under the head changes slowly as it drifts: sampled every few frames.
        if (plume.steps++ % 6 == 0) plume.floor = ground(plume.x, plume.z) + radius * 0.008f
        plume.y = max(plume.y, plume.floor)
        val cy = min(plume.y + length * 0.08f, ceiling)
        val o = SPRAY_OPACITY * smoothstep(t / 0.15f) * (1f - smoothstep((t - 0.45f) / 0.55f)) * (0.55f + 0.45f * gust)
        if (abs(o - plume.shownOpacity) > 0.02f) {
            plume.opacity.opacity = o
            plume.shownOpacity = o
        }
        // It drifts slowly: sent every other frame, half the plumes each frame (and at once when launched).
        if (plume.steps > 1 && (frame + plume.phase) % 2 == 0) return
        plume.transform?.setPosition(Vector3(cx, cy, cz))
        if (abs(length - plume.sentLength) > length * 0.04f) {
            plume.transform?.setScaleVector(Vector3(length, width, width))
            plume.sentLength = length
        }
    }

    private fun smoothstep(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/**
 * Weather over the diorama's terrain: clouds, rain, snow or wind, in the map's frame (so it turns with
 * the map). Cloud is drawn as banks of billows heaped in 3D ([CloudBank]); wind as ribbons of air
 * and spindrift ([WindStreams]); rain and snow are pooled clones of small models moved on the map's timer. Rain and snow stop where they meet
 * the terrain as shown, zoomed or not; everything keeps to the disc.
 *
 * [ceiling] is the top of the volume; [windX], [windZ] the way the wind blows (a unit vector);
 * Every model is a copy of one of [templates] sharing its materials, so the caller tints the templates
 * (the daylight) and the copies follow. [onCreated] and [onDestroying] are no longer called: a copy has
 * no materials of its own to tint or to let go of.
 */
internal class WeatherLayer(
    private val templates: WeatherTemplates,
    private val radius: Float,
    private val ceiling: Float,
    private var windX: Float,
    private var windZ: Float,
    @Suppress("UNUSED_PARAMETER") onCreated: (Entity) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onDestroying: (Entity) -> Unit = {},
) {
    init {
        // Soft-edged quads and strips blended over each other: none may write depth, or a billow's clear
        // corners would hide the billows behind it in hard rectangles. Set once here; copies share it.
        (listOf(templates.wind, templates.spray) + templates.puffs + templates.lowPuffs + templates.darkPuffs + templates.darkLowPuffs)
            .forEach { t -> ZoomedLandscape.modelMaterials(t).forEach { (it as? PhysicallyBasedMaterial)?.setDepthWrite(false) } }
    }

    /** Turns the wind to blow along (x, z) (a unit vector in the map's frame); streams take it as they renew. */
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
    }

    val entity = Entity()
    private val opacity = OpacityControllerComponent(0f).also { entity.components.set(it) }
    /** The condition shown now: its models hang under here, so the last one's can be hidden at once. */
    private var group = Entity().also { entity.addChild(it) }
    /** The last conditions' models, hidden, being destroyed a few a frame (see [retire]). */
    private val retiring = ArrayDeque<Entity>()
    private val random = Random(7)
    private val disc = radius * DISC_FILL

    /** Condition drawn now, and how far it has faded in (0..1). */
    private var shown = WeatherKind.Clear
    private var fade = 0f
    private val particles = mutableListOf<Particle>()
    private val banks = mutableListOf<CloudBank>()
    private var streams: WindStreams? = null
    /** Debug (`perf-log`): the weather's own share of the map loop, by part. */
    private val perf = PerfMeter("weather")
    private var toSpawn = 0
    private var spawnTemplate: Entity? = null

    /**
     * Moves the weather on by [dt] seconds towards [kind]; [visible] fades it out (a map not yet
     * risen, or sinking). Switching condition fades the old one out before the new one fades in.
     * [view] identifies the terrain as shown (unused: clouds follow [ground] every frame).
     */
    private var sentOpacity = Float.NaN
    private var sentEnabled: Boolean? = null

    fun update(scope: CoroutineScope, nowMs: Long, dt: Float, kind: WeatherKind, visible: Boolean, ground: Ground, peak: Float, view: Any) {
        val wanted = if (visible) kind else WeatherKind.Clear
        if (wanted != shown) {
            fade = (fade - dt / FADE_S).coerceAtLeast(0f)
            if (fade == 0f) start(wanted, ground, peak)
        } else if (shown != WeatherKind.Clear) {
            fade = (fade + dt / FADE_S).coerceAtMost(1f)
        }
        if (retiring.isNotEmpty()) perf.time("retire") { retire() }
        // Written only when they change: in clear weather, or once faded in, nothing is sent.
        val o = fade * fade * (3f - 2f * fade)
        if (o != sentOpacity) { sentOpacity = o; opacity.opacity = o }
        val on = shown != WeatherKind.Clear && fade > 0f
        if (on != sentEnabled) { sentEnabled = on; entity.enabled = on }
        if (!on) return
        perf.frame {
            perf.time("grow") { grow(shown, ground, peak) }
            perf.time("move") {
                when (shown) {
                    WeatherKind.Rain -> rain(dt, ground, peak)
                    WeatherKind.Snow -> snow(dt, ground, peak)
                    WeatherKind.Wind -> streams?.update(dt, windX, windZ, ground, view)
                    else -> Unit
                }
            }
            perf.time("cloud") { banks.forEach { it.update(dt, windX, windZ, ground, peak, ceiling - CEILING_MARGIN) } }
        }
    }

    fun destroy() {
        entity.destroy(true)
    }

    /** Rain and snow fall from the lowest cloud bank's base (from inside the cloud). */
    private fun precipitationTop(peak: Float) =
        banksFor(shown).minOfOrNull { (peak * it.level).coerceIn(0.01f, ceiling - CEILING_MARGIN) }
            ?: minOf(peak + 0.06f, ceiling - CEILING_MARGIN - 0.03f)

    private fun start(kind: WeatherKind, ground: Ground, peak: Float) {
        // The last condition's models are hidden at once (one call) and destroyed over the next frames:
        // destroying a hundred and more in one frame stalled it.
        group.enabled = false
        retiring += particles.map { it.entity }
        banks.forEach { retiring += it.entities() }
        streams?.let { retiring += it.entities() }
        retiring += group
        group = Entity().also { entity.addChild(it) }
        particles.clear()
        banks.clear()
        streams = if (kind == WeatherKind.Wind) {
            WindStreams(templates.wind, templates.spray, group, radius, ceiling - CEILING_MARGIN, random, perf)
        } else null
        shown = kind
        banksFor(kind).forEach { spec ->
            banks += if (spec.dark) CloudBank(spec, templates.darkPuffs, templates.darkLowPuffs, group, radius, random)
            else CloudBank(spec, templates.puffs, templates.lowPuffs, group, radius, random)
        }
        val (count, template) = when (kind) {
            WeatherKind.Rain -> RAIN_COUNT to templates.rain
            WeatherKind.Snow -> SNOW_COUNT to templates.snow
            else -> 0 to null
        }
        toSpawn = if (template != null) count else 0
        spawnTemplate = template
    }

    /**
     * Makes what the condition still lacks, cloud heaps first, then the wind's streams or the falling rain or snow, within
     * [GROW_BUDGET_NS] a frame: cloning a few hundred entities at once stalled a frame for half a second.
     */
    private fun grow(kind: WeatherKind, ground: Ground, peak: Float) {
        val start = System.nanoTime()
        while (System.nanoTime() - start < GROW_BUDGET_NS) {
            val bank = banks.firstOrNull { !it.grown }
            if (bank != null) {
                bank.grow()
                continue
            }
            val wind = streams
            if (wind != null && !wind.grown) {
                wind.grow(windX, windZ, ground)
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
        val e = template.shareClone() ?: return null
        group.addChild(e)
        return Particle(e)
    }

    /** Destroys the last conditions' hidden models, as many as fit in [RETIRE_BUDGET_NS] (the group last). */
    private fun retire() {
        val start = System.nanoTime()
        while (retiring.isNotEmpty() && System.nanoTime() - start < RETIRE_BUDGET_NS) {
            retiring.removeFirst().destroy(true)
        }
    }

    private fun inDisc(r: Float): Pair<Float, Float> {
        val a = random.nextFloat() * 2f * PI.toFloat()
        val d = r * sqrt(random.nextFloat())
        return Pair(d * cos(a), d * sin(a))
    }

    private fun spawn(p: Particle, kind: WeatherKind, ground: Ground, peak: Float, first: Boolean) {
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
            else -> Unit
        }
    }

    private fun rain(dt: Float, ground: Ground, peak: Float) {
        particles.forEach { p ->
            p.y -= RAIN_SPEED * p.size * dt
            if (p.y < ground(p.x, p.z)) spawn(p, WeatherKind.Rain, ground, peak, first = false)
            p.transform?.setPosition(Vector3(p.x, p.y, p.z))
        }
    }

    private fun snow(dt: Float, ground: Ground, peak: Float) {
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
}

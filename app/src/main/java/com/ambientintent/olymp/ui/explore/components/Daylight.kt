package com.ambientintent.olymp.ui.explore.components

import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.usecase.SunPositionUseCase
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.Color4
import java.time.Instant

/** The time the daylight is drawn for: now, or a fixed instant from a debug launch script (`sun-time`). */
internal object SunClock {
    @Volatile
    var fixed: Instant? = null

    fun now(): Instant = fixed ?: Instant.now()
}

/** The sun at a hike's trailhead at [time] (now by default). */
internal fun Hike.sunAt(time: Instant = SunClock.now()): SunPositionUseCase.SunPosition = SunPositionUseCase()(startLat, startLon, time)

/**
 * The light at the trailhead now, on the diorama: its terrain (and the weather over it) is tinted by the
 * sun's height, full daylight from 20° up, warming through the golden hour, rose and blue at sunset and
 * in twilight, and a dark blue at night. The tint multiplies each material's own colour, so it is blended
 * smoothly as the sun moves.
 *
 * (The SDK's directional lights were tried first: in the emulator they had no visible effect on the
 * terrain, wherever they were attached and however strong.)
 */
internal class DaylightTint(private val hike: Hike) {
    private class Target(val material: PhysicallyBasedMaterial, val base: Color4, val emissive: Color4, val lift: Float)

    private val targets = mutableListOf<Target>()
    private var lastUpdateMs: Long? = null
    private var lastTime: Instant? = null
    var tint: Color4 = DAY
        private set

    /**
     * Tints every material under [entity] from now on (models, the zoomed disc, weather). [lift] keeps
     * that share of full daylight: cloud, rain and snow catch the moon and the last light, so they stay
     * lighter than the ground they hang over.
     */
    fun track(entity: Entity, lift: Float = 0f) {
        collect(entity).forEach { m ->
            if (targets.none { it.material === m }) {
                targets += Target(m, m.getBaseColor(), m.getEmissiveColor(), lift).also { apply(it) }
            }
        }
    }

    /** Stops tinting the materials under [entity]: call before destroying it, as that closes them. */
    fun forget(entity: Entity) {
        val gone = collect(entity).toSet()
        targets.removeAll { it.material in gone }
    }

    /** Follows the sun at [time]: at once when the time is moved, else every few seconds as it rises and sets. */
    fun update(nowMs: Long, time: Instant, force: Boolean = false) {
        val moved = time != lastTime && kotlin.math.abs(time.toEpochMilli() - (lastTime?.toEpochMilli() ?: 0L)) > MOVED_MS
        if (!force && !moved && lastUpdateMs?.let { nowMs - it < UPDATE_MS } == true) return
        lastUpdateMs = nowMs
        lastTime = time
        val next = tintFor(hike.sunAt(time).elevationDeg)
        if (next == tint && !force) return
        tint = next
        applyAll()
    }

    private fun applyAll() = targets.forEach(::apply)

    private fun apply(t: Target) {
        val c = if (t.lift <= 0f) tint else Color4(
            tint.red + (1f - tint.red) * t.lift,
            tint.green + (1f - tint.green) * t.lift,
            tint.blue + (1f - tint.blue) * t.lift,
            1f,
        )
        t.material.setBaseColor(t.base * c)
        // Clouds and rain glow a little from within; at night that glow is dimmed with them.
        t.material.setEmissiveColor(t.emissive * c)
    }

    private operator fun Color4.times(o: Color4) = Color4(red * o.red, green * o.green, blue * o.blue, alpha)

    private fun collect(entity: Entity): List<PhysicallyBasedMaterial> {
        val own = entity.components[ModelComponent::class.java]?.materials?.let { array ->
            (0 until array.size).mapNotNull { array[it] as? PhysicallyBasedMaterial }
        }.orEmpty()
        return own + entity.getChildren().flatMap { collect(it) }
    }

    companion object {
        private const val UPDATE_MS = 5_000L
        /** A jump of the shown time bigger than this (the slider moved) updates the light at once. */
        private const val MOVED_MS = 10 * 60_000L
        private val DAY = Color4(1f, 1f, 1f, 1f)
        /** Weather keeps this share of daylight in the dark (see [track]). */
        const val WEATHER_LIFT = 0.35f

        /** Tint by the sun's height (degrees), between these stops. */
        private val STOPS = listOf(
            -12.0 to Color4(0.16f, 0.2f, 0.34f, 1f), // night
            -6.0 to Color4(0.3f, 0.33f, 0.52f, 1f), // end of civil twilight
            -2.0 to Color4(0.62f, 0.5f, 0.6f, 1f), // after sunset: rose and lilac
            1.0 to Color4(1f, 0.66f, 0.46f, 1f), // the sun on the horizon
            6.0 to Color4(1f, 0.84f, 0.66f, 1f), // golden hour
            20.0 to DAY,
        )

        internal fun tintFor(elevationDeg: Double): Color4 {
            if (elevationDeg <= STOPS.first().first) return STOPS.first().second
            if (elevationDeg >= STOPS.last().first) return STOPS.last().second
            val i = STOPS.indexOfLast { it.first <= elevationDeg }
            val (e0, c0) = STOPS[i]
            val (e1, c1) = STOPS[i + 1]
            val t = ((elevationDeg - e0) / (e1 - e0)).toFloat()
            fun mix(a: Float, b: Float) = a + (b - a) * t
            return Color4(mix(c0.red, c1.red), mix(c0.green, c1.green), mix(c0.blue, c1.blue), 1f)
        }
    }
}

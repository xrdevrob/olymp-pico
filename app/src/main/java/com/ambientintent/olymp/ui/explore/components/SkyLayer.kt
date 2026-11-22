package com.ambientintent.olymp.ui.explore.components

import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.WeatherKind
import com.ambientintent.olymp.domain.usecase.MoonPositionUseCase
import com.ambientintent.olymp.domain.usecase.SunPositionUseCase
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.round
import kotlinx.coroutines.CoroutineScope

// Model metres in the map's frame: the sun and its glow, the moon, the path dots, the room under the ceiling.
private const val SUN_DIAMETER = 0.02f
private const val GLOW_DIAMETER = 0.05f
private const val MOON_DIAMETER = 0.022f
private const val PATH_DOT = 0.0035f
private const val CEILING_MARGIN = 0.03f
/** The sky's horizon sits this far above the highest ground on the dome's rim. */
private const val HORIZON_LIFT = 0.012f
/** Below the horizon a body shrinks away over this many degrees. */
private const val SETTING_DEG = 3.0
/** A moon this little lit cannot be seen (it is beside the sun, a day or two from new). */
private const val MOON_VISIBLE = 0.05
/** The sun's path: a dot every this many minutes from sunrise to sunset. */
private const val PATH_STEP_MIN = 30L
private const val PATH_DOTS = 40
/** The moon can be up longer than the sun (a winter full moon), so its path has more dots. */
private const val MOON_PATH_DOTS = 48

/** The sky's models (tools/build_stage.py), loaded once per map. */
internal class SkyTemplates(val sun: Entity, val glow: Entity, val moon: Entity, val pathDot: Entity, val moonPathDot: Entity) {
    companion object {
        suspend fun load(): SkyTemplates? {
            suspend fun model(name: String) = runCatching { Entity.loadSuspend(uriString = "asset://models/$name.glb") }.getOrNull()
            return SkyTemplates(
                sun = model("sky-sun") ?: return null,
                glow = model("sky-sun-glow") ?: return null,
                moon = model("sky-moon") ?: return null,
                pathDot = model("sky-path") ?: return null,
                moonPathDot = model("sky-moon-path") ?: return null,
            )
        }
    }
}

/**
 * The sun and moon over the diorama, where they stand in the trailhead's sky at the hour shown, and the
 * light they leave on it: a cartoon sun on a dome whose horizon is just above the highest ground at its
 * rim, in its real compass direction and height; the day's sun and moon paths as faint dots from where
 * each rises to where it sets (only on the Weather tab, see [update]); the way to the sun for the terrain's shade ([sunForShade], see [SunShade]); and a crescent moon turning its bulge
 * to the sun (hidden while too little of it is lit to see). Rain and snow cloud hide the sky and its
 * shadows; under cloud the sun loses its glow. A child of the map's root: it turns with the map.
 */
internal class SkyLayer(templates: SkyTemplates, private val hike: Hike, private val radius: Float, private val ceiling: Float) {
    val entity = Entity()
    private val bodies = Entity()
    private val sun = Entity()
    private val glow = templates.glow
    private val moon = Entity()
    private val moonTilt = Entity()
    private val paths = Entity()
    private val path = (0 until PATH_DOTS).mapNotNull { templates.pathDot.clone(Entity.CloneOptions()) }
    private val moonPath = Entity()
    private val moonDots = (0 until MOON_PATH_DOTS).mapNotNull { templates.moonPathDot.clone(Entity.CloneOptions()) }
    private val sunPosition = SunPositionUseCase()
    private val moonPosition = MoonPositionUseCase()
    private val zone = runCatching { ZoneId.of(hike.timeZone) }.getOrDefault(ZoneId.of("UTC"))
    private var horizon = 0f
    private var placedFor: Any? = null
    private var lastTime: Instant? = null
    private var pathDay: java.time.LocalDate? = null
    /** What was last written to the three switches, so a frame that changes nothing writes nothing. */
    private var shownVisible: Boolean? = null
    private var shownBodies: Boolean? = null
    private var shownGlow: Boolean? = null
    private var shownPaths: Boolean? = null
    private var shownMoonPath: Boolean? = null
    private var lastWeather: WeatherKind? = null

    /** The way to the sun while it shades the terrain (see [update]); null at night or under overcast. */
    var sunForShade: Vector3? = null
        private set

    init {
        sun.addChild(templates.sun.also { scale(it, SUN_DIAMETER) })
        sun.addChild(glow.also { scale(it, GLOW_DIAMETER) })
        moonTilt.addChild(templates.moon.also { scale(it, MOON_DIAMETER) })
        moon.addChild(moonTilt)
        bodies.addChild(sun)
        bodies.addChild(moon)
        path.forEach { scale(it, PATH_DOT); paths.addChild(it) }
        moonDots.forEach { scale(it, PATH_DOT); moonPath.addChild(it) }
        paths.addChild(moonPath)
        bodies.addChild(paths)
        entity.addChild(bodies)
    }

    /**
     * Places the sky for [time]; [visible] hides it all (a map not yet risen, or a timeline shown), and
     * [showPaths] shows the sun's and moon's paths (the Weather tab, where the hour can be moved).
     */
    fun update(scope: CoroutineScope, time: Instant, weather: WeatherKind, visible: Boolean, ground: Ground, peak: Float, view: Any, showPaths: Boolean = false) {
        if (shownVisible != visible) { shownVisible = visible; entity.enabled = visible }
        if (shownPaths != showPaths) { shownPaths = showPaths; paths.enabled = showPaths }
        if (!visible) {
            sunForShade = null
            // Shown again, it is placed at once.
            lastTime = null
            return
        }
        val overcast = weather == WeatherKind.Rain || weather == WeatherKind.Snow
        if (shownBodies != !overcast) { shownBodies = !overcast; bodies.enabled = !overcast }
        val glowing = weather == WeatherKind.Clear || weather == WeatherKind.Wind
        if (shownGlow != glowing) { shownGlow = glowing; glow.enabled = glowing }
        // Live time moves every frame, but the sun and moon cross a pixel in seconds: they are placed
        // again once a second (at once when the time jumps, the view changes or the weather turns).
        val last = lastTime
        if (view == placedFor && weather == lastWeather && last != null && abs(java.time.Duration.between(last, time).toMillis()) < REPLACE_MS) return
        lastWeather = weather
        if (view != placedFor) {
            placedFor = view
            // The dome's horizon: just above the highest ground around its rim.
            val r = radius * DOME
            horizon = (0 until 48).maxOf { i -> val a = i * Math.PI * 2 / 48; ground((r * cos(a)).toFloat(), (r * sin(a)).toFloat()) } + HORIZON_LIFT
            lastTime = null
            pathDay = null
        }
        val s = sunPosition(hike.startLat, hike.startLon, time)
        // Shadows need the sun: up, and not behind rain or snow overcast (broken cloud lets it through).
        // Rounded to about a degree, so the terrain is shaded again only when the sun has moved.
        sunForShade = if (overcast || s.elevationDeg <= 0.5) null else direction(round(s.azimuthDeg), round(s.elevationDeg))
        if (time == lastTime) return
        lastTime = time
        val m = moonPosition(hike.startLat, hike.startLon, time)
        val sunAt = place(sun, s.azimuthDeg, s.elevationDeg)
        val moonAt = place(moon, m.azimuthDeg, m.elevationDeg)
        val moonSeen = m.illuminated >= MOON_VISIBLE
        if (!moonSeen) moon.enabled = false
        if (shownMoonPath != moonSeen) { shownMoonPath = moonSeen; moonPath.enabled = moonSeen }
        // Turn the moon's bulge (+z) to the sun: +z pitched by p is (0, -sin p, cos p), then yawed by t (cos p sin t, -sin p, cos p cos t).
        val v = Triple(sunAt.x - moonAt.x, sunAt.y - moonAt.y, sunAt.z - moonAt.z)
        val len = sqrt(v.first * v.first + v.second * v.second + v.third * v.third).coerceAtLeast(1e-6f)
        val pitch = Math.toDegrees(asin((-v.second / len).toDouble().coerceIn(-1.0, 1.0))).toFloat()
        val yaw = Math.toDegrees(atan2(v.first.toDouble(), v.third.toDouble())).toFloat()
        moon.components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(0f, yaw, 0f))
        moonTilt.components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(pitch, 0f, 0f))
        placePath(time)
    }

    /** The day's sun and moon paths: dots while each is up during the local day of [time]. */
    private fun placePath(time: Instant) {
        val day = ZonedDateTime.ofInstant(time, zone).toLocalDate()
        if (day == pathDay) return
        pathDay = day
        val start = day.atStartOfDay(zone).toInstant()
        val up = (0 until 24 * 60 / PATH_STEP_MIN.toInt()).map { start.plusSeconds(it * PATH_STEP_MIN * 60) }
            .map { sunPosition(hike.startLat, hike.startLon, it) }.filter { it.elevationDeg > 0 }
        path.forEachIndexed { i, dot ->
            val p = up.getOrNull(i)
            dot.enabled = p != null
            if (p != null) place(dot, p.azimuthDeg, p.elevationDeg, keepScale = true)
        }
        val moonUp = (0 until 24 * 60 / PATH_STEP_MIN.toInt()).map { start.plusSeconds(it * PATH_STEP_MIN * 60) }
            .map { moonPosition(hike.startLat, hike.startLon, it) }.filter { it.elevationDeg > 0 }
        moonDots.forEachIndexed { i, dot ->
            val p = moonUp.getOrNull(i)
            dot.enabled = p != null
            if (p != null) place(dot, p.azimuthDeg, p.elevationDeg, keepScale = true)
        }
    }

    /** The unit vector towards [azimuthDeg], [elevationDeg] in the map's frame (north is the hike's north). */
    private fun direction(azimuthDeg: Double, elevationDeg: Double): Vector3 {
        val az = Math.toRadians(azimuthDeg)
        val el = Math.toRadians(elevationDeg)
        val (nx, nz) = hike.northX.toDouble() to hike.northZ.toDouble()
        val (ex, ez) = -nz to nx
        return Vector3(
            (cos(el) * (cos(az) * nx + sin(az) * ex)).toFloat(),
            sin(el).toFloat(),
            (cos(el) * (cos(az) * nz + sin(az) * ez)).toFloat(),
        )
    }

    /** Puts [body] at [azimuthDeg], [elevationDeg] on the dome, shrinking it away below the horizon. */
    private fun place(body: Entity, azimuthDeg: Double, elevationDeg: Double, keepScale: Boolean = false): Vector3 {
        val d = direction(azimuthDeg, elevationDeg.coerceAtLeast(-SETTING_DEG))
        val flat = sqrt(d.x * d.x + d.z * d.z)
        val r = radius * DOME
        val top = ceiling - CEILING_MARGIN
        // A round dome (as tall as it is wide) where the volume has room, so a low sun stays low.
        val p = Vector3(d.x / flat.coerceAtLeast(1e-4f) * r * flat, horizon + minOf(top - horizon, r).coerceAtLeast(0.02f) * d.y, d.z / flat.coerceAtLeast(1e-4f) * r * flat)
        val shown = ((elevationDeg + SETTING_DEG) / SETTING_DEG).coerceIn(0.0, 1.0).toFloat()
        body.enabled = shown > 0f
        body.components[TransformComponent::class.java]?.apply {
            setPosition(p)
            if (!keepScale) setScaleVector(Vector3(shown, shown, shown))
        }
        return p
    }

    private fun scale(e: Entity, d: Float) {
        e.components[TransformComponent::class.java]?.setScaleVector(Vector3(d, d, d))
    }

    private companion object {
        /** The dome's radius, as a share of the disc's, so the sun near the horizon stays over the diorama. */
        const val DOME = 0.9f
        /** Live time within this of the last placing doesn't move the sky. */
        const val REPLACE_MS = 1_000L
    }
}

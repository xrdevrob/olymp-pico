package com.ambientintent.olymp.ui.explore.components

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** A pin on the map as shown: where its stem meets the terrain, in the map's frame (model metres). */
internal data class PinSpot(val x: Float, val z: Float, val ground: Float)

/** One box of the map's hit volume: centred at ([x], [z]), [size] across, from the plate up to [top]. */
internal data class HitColumn(val x: Float, val z: Float, val size: Float, val top: Float)

/**
 * The map's hit volume as a grid of columns that follow the terrain shown, in place of one box as tall
 * as the highest peak.
 *
 * The runtime gives a hand's ray to the nearest thing it meets. A pin's panel stands on the terrain, so
 * with one tall box around the whole map the ray met the box's face before every pin below the top
 * and the pin never got its tap. With columns each as tall as the highest terrain in its cell, the
 * terrain itself is still covered (a grab anywhere on it turns the map), and every column near a pin
 * ([clear] of it) is cut down to the ground at the pin, so a ray reaching the pin's badge, which stands
 * on a stem above that ground, meets the badge first. A grab that lands on the pin turns the map as
 * well (its panel is part of the map, see LandscapeScene.isMapEntity), so the cut costs no grabs.
 *
 * [cells] across the disc of [radius] (centred on the origin); [ground] is the terrain height shown at
 * (x, z); each cell's height is the most of [samples] × [samples] points over it inside the disc.
 * Columns are at least [minTop] tall, so a flat stretch still takes a grab.
 */
internal fun hitColumns(
    radius: Float,
    cells: Int,
    ground: (Float, Float) -> Float,
    pins: List<PinSpot>,
    clear: Float,
    minTop: Float,
    samples: Int = 4,
): List<HitColumn> {
    if (radius <= 0f || cells <= 0) return emptyList()
    val step = 2f * radius / cells
    val out = ArrayList<HitColumn>(cells * cells)
    for (i in 0 until cells) for (j in 0 until cells) {
        val x0 = -radius + i * step
        val z0 = -radius + j * step
        val x1 = x0 + step
        val z1 = z0 + step
        // Cells that don't reach into the disc hold no terrain.
        if (rectDistance(0f, 0f, x0, z0, x1, z1) >= radius) continue
        var top = Float.NEGATIVE_INFINITY
        for (a in 0..samples) for (b in 0..samples) {
            var x = x0 + step * a / samples
            var z = z0 + step * b / samples
            val d = hypot(x, z)
            if (d > radius) {
                // Clamp onto the rim, so a cell the rim cuts through is still sampled where it has terrain.
                x *= radius / d
                z *= radius / d
            }
            top = max(top, ground(x, z))
        }
        for (pin in pins) {
            if (rectDistance(pin.x, pin.z, x0, z0, x1, z1) < clear) top = min(top, pin.ground)
        }
        top = max(top, minTop)
        out += HitColumn((x0 + x1) / 2f, (z0 + z1) / 2f, step, top)
    }
    return out
}

/** Distance from (px, pz) to the rectangle [x0, x1] × [z0, z1] (0 inside it). */
internal fun rectDistance(px: Float, pz: Float, x0: Float, z0: Float, x1: Float, z1: Float): Float {
    val dx = max(max(x0 - px, 0f), px - x1)
    val dz = max(max(z0 - pz, 0f), pz - z1)
    return hypot(dx, dz)
}

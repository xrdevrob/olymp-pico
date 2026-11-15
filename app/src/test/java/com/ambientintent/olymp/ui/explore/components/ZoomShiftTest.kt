package com.ambientintent.olymp.ui.explore.components

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomShiftTest {
    private val radius = 0.5f

    private fun rim(s: ZoomShift) = radius * s.sx + hypot(s.tx, s.tz)

    @Test
    fun `a shift that stays on the plate is left alone`() {
        val shift = ZoomShift(1.0f, 1.2f, 0.002f, 0.01f, -0.001f)
        assertSame(shift, shift.keptInside(radius))
    }

    @Test
    fun `a stretched layer is drawn back to the limit`() {
        val kept = ZoomShift(1.3f, 1.1f, 0f, 0.02f, 0f).keptInside(radius)
        assertEquals(radius * MAX_RIM_SCALE, rim(kept), 1e-5f)
    }

    @Test
    fun `an off-centre shift counts towards the rim`() {
        val kept = ZoomShift(1.0f, 1f, 0.03f, 0f, 0.04f).keptInside(radius)
        assertTrue(rim(kept) <= radius * MAX_RIM_SCALE + 1e-5f)
    }

    @Test
    fun `a layer far off its view holds whole instead of shrinking`() {
        val kept = ZoomShift(3f, 2f, 0.6f, 0.05f, 0.4f).keptInside(radius)
        assertTrue(kept.sx >= 1f)
        assertTrue(kept.sy >= 1f)
        assertTrue(rim(kept) <= radius * MAX_RIM_SCALE + 1e-5f)
    }

    @Test
    fun `a layer built inside the plate may stretch to the plate's limit`() {
        val inner = radius * MOVING_INSET
        val shift = ZoomShift(1.04f, 1.02f, 0f, 0f, 0f)
        // Too far for a layer built to the plate, within reach for one built inside it.
        assertTrue(shift.keptInside(radius) != shift)
        assertSame(shift, shift.keptInside(radius, geometry = inner))
        val kept = ZoomShift(1.2f, 1.1f, 0f, 0f, 0f).keptInside(radius, geometry = inner)
        assertEquals(radius * MAX_RIM_SCALE, inner * kept.sx, 1e-5f)
    }
}

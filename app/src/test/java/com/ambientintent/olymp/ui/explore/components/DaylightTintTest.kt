package com.ambientintent.olymp.ui.explore.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DaylightTintTest {
    @Test
    fun `full daylight is untinted, the golden hour warm, the night dark blue`() {
        val day = DaylightTint.tintFor(35.0)
        assertEquals(1f, day.red)
        assertEquals(1f, day.blue)
        val golden = DaylightTint.tintFor(4.0)
        assertTrue(golden.red > golden.green && golden.green > golden.blue)
        val night = DaylightTint.tintFor(-30.0)
        assertTrue(night.blue > night.red && night.red < 0.25f)
        // Smooth: no jump across a stop.
        assertEquals(DaylightTint.tintFor(5.999).green, DaylightTint.tintFor(6.001).green, 0.01f)
    }
}

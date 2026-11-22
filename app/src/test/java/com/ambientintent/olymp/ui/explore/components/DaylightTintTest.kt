package com.ambientintent.olymp.ui.explore.components

import com.pico.spatial.core.math.Color4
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
        // Blue and dark, but not near black: the mountain must still read at night.
        assertTrue(night.blue > night.red && night.red < 0.45f && night.red > 0.25f)
        // Smooth: no jump across a stop.
        assertEquals(DaylightTint.tintFor(5.999).green, DaylightTint.tintFor(6.001).green, 0.01f)
    }
}

class TintTargetsTest {
    /** A material stand-in: closing it makes painting throw, as the SDK's does. */
    private class FakePaint : TintPaint {
        var closed = false
        var painted = 0
        override val isValid get() = !closed
        override val base = Color4(1f, 1f, 1f, 1f)
        override val emissive = Color4(0f, 0f, 0f, 1f)
        override fun set(base: Color4, emissive: Color4) {
            check(!closed) { "You can't setBaseColor on a closed PhysicallyBasedMaterial." }
            painted++
        }
    }

    private val dusk = DaylightTint.tintFor(-3.0)

    @Test
    fun `a material forgotten before its entity is destroyed is no longer painted`() {
        val targets = TintTargets()
        val a = FakePaint()
        val b = FakePaint()
        targets.add(a, 0f, dusk)
        targets.add(b, 0.35f, dusk)
        targets.add(a, 0f, dusk)
        assertEquals("each material once", 2, targets.size)
        targets.remove(listOf(a))
        a.closed = true
        targets.applyAll(dusk)
        assertEquals(1, a.painted)
        assertEquals(2, b.painted)
        assertEquals(1, targets.size)
    }

    @Test
    fun `a material closed without being forgotten is dropped instead of crashing the repaint`() {
        val targets = TintTargets()
        val a = FakePaint()
        val b = FakePaint()
        targets.add(a, 0f, dusk)
        targets.add(b, 0f, dusk)
        a.closed = true
        targets.applyAll(dusk)
        assertEquals(1, targets.size)
        assertEquals(2, b.painted)
        // Closed between the validity check and the paint: still dropped, not thrown.
        targets.add(FakePaint().also { it.closed = true }, 0f, dusk)
        assertEquals(1, targets.size)
    }
}

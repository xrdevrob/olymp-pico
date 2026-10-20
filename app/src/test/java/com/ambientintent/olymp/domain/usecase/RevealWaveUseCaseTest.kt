package com.ambientintent.olymp.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RevealWaveUseCaseTest {

    private val wave = RevealWaveUseCase(softness = 0.38f)

    @Test
    fun `every band is hidden at the start and shown at the end`() {
        repeat(8) { band ->
            assertEquals(0f, wave(0f, band, 8), 1e-6f)
            assertEquals(1f, wave(1f, band, 8), 1e-6f)
        }
    }

    @Test
    fun `inner bands lead outer bands`() {
        val t = 0.4f
        val opacities = List(8) { wave(t, it, 8) }
        opacities.zipWithNext().forEach { (inner, outer) -> assertTrue(inner >= outer) }
        assertTrue(opacities.first() > 0.9f)
        assertEquals(0f, opacities.last(), 1e-6f)
    }

    @Test
    fun `a single band follows progress`() {
        assertEquals(0.25f, wave(0.25f, 0, 1), 1e-6f)
    }
}

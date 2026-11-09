package com.ambientintent.olymp.domain.usecase

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoonPositionUseCaseTest {
    private val moon = MoonPositionUseCase()

    @Test
    fun `full and new moons of January 2026 are lit and dark`() {
        // Full moon 3 Jan 2026 10:03 UTC; new moon 18 Jan 2026 19:52 UTC (published phases).
        assertTrue(moon(45.99, 7.71, Instant.parse("2026-01-03T10:03:00Z")).illuminated > 0.99)
        assertTrue(moon(45.99, 7.71, Instant.parse("2026-01-18T19:52:00Z")).illuminated < 0.01)
        // First quarter, 26 Jan 04:47 UTC: half lit, and waxing.
        val quarter = moon(45.99, 7.71, Instant.parse("2026-01-26T04:47:00Z"))
        assertEquals(0.5, quarter.illuminated, 0.03)
        assertTrue(quarter.waxing)
        assertFalse(moon(45.99, 7.71, Instant.parse("2026-01-10T15:00:00Z")).waxing)
    }

    @Test
    fun `positions match an independent ephemeris (PyEphem) within a degree`() {
        // Zermatt; PyEphem 4.x topocentric altitude and azimuth, no refraction.
        fun check(time: String, alt: Double, az: Double) {
            val p = moon(45.99, 7.71, Instant.parse(time))
            assertEquals("altitude at $time", alt, p.elevationDeg, 1.0)
            assertEquals("azimuth at $time", az, p.azimuthDeg, 1.5)
        }
        check("2026-01-03T23:30:00Z", 67.69, 155.42)
        check("2026-01-03T11:30:00Z", -18.01, 357.85)
        check("2026-11-08T20:00:00Z", -47.8, 293.65)
        check("2026-11-09T06:00:00Z", -7.17, 114.56)
    }
}

package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.usecase.SunPositionUseCase.Daylight
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SunPositionUseCaseTest {
    private val sun = SunPositionUseCase()
    // Zermatt, below the Matterhorn.
    private val lat = 45.992
    private val lon = 7.709

    @Test
    fun `midsummer noon over Zermatt is high in the south`() {
        val p = sun(lat, lon, Instant.parse("2026-06-21T11:30:00Z")) // solar noon is about 11:30 UTC
        assertEquals(67.5, p.elevationDeg, 1.0) // 90 - 46 + 23.4
        assertEquals(180.0, p.azimuthDeg, 5.0)
        assertEquals(Daylight.Day, p.daylight)
    }

    @Test
    fun `the day turns through golden hour and twilight into night`() {
        // Zermatt, 7 November: sunset about 17:02 UTC+1 (16:02 UTC).
        assertEquals(Daylight.Day, sun(lat, lon, Instant.parse("2026-11-07T12:00:00Z")).daylight)
        assertEquals(Daylight.GoldenHour, sun(lat, lon, Instant.parse("2026-11-07T15:40:00Z")).daylight)
        assertEquals(Daylight.Twilight, sun(lat, lon, Instant.parse("2026-11-07T16:20:00Z")).daylight)
        assertEquals(Daylight.Night, sun(lat, lon, Instant.parse("2026-11-07T20:00:00Z")).daylight)
        // Setting in the west-south-west.
        val evening = sun(lat, lon, Instant.parse("2026-11-07T15:40:00Z"))
        assertTrue(evening.azimuthDeg in 225.0..250.0)
        // Morning sun in the east-south-east.
        assertTrue(sun(lat, lon, Instant.parse("2026-11-07T08:00:00Z")).azimuthDeg in 110.0..150.0)
    }
}

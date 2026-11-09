package com.ambientintent.olymp.domain.usecase

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

class SunTimesUseCaseTest {

    private val sun = SunTimesUseCase()

    private fun assertNear(expected: LocalTime, actual: LocalTime?, toleranceMin: Long = 2) {
        val diff = abs(Duration.between(expected, actual!!).toMinutes())
        assertTrue("expected $expected, got $actual", diff <= toleranceMin)
    }

    @Test
    fun `sunset matches published times`() {
        assertNear(LocalTime.of(21, 26), sun(47.3769, 8.5417, LocalDate.of(2026, 6, 21), ZoneId.of("Europe/Zurich")).sunset)
        assertNear(LocalTime.of(17, 28), sun(39.9042, 116.4074, LocalDate.of(2026, 10, 20), ZoneId.of("Asia/Shanghai")).sunset)
        assertNear(LocalTime.of(8, 13), sun(47.3769, 8.5417, LocalDate.of(2026, 12, 21), ZoneId.of("Europe/Zurich")).sunrise, 4)
    }

}

package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.bundledCatalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

class SunAndPlanTest {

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

    @Test
    fun `a summer morning start on the Hörnliweg leaves plenty of daylight`() {
        val hike = bundledCatalogue.first().mountains.first().hike!!
        val plan = HikePlanUseCase()(hike, departureMinutes = 8 * 60, date = LocalDate.of(2026, 8, 15))
        assertEquals(LocalTime.of(8, 0), plan.departure)
        assertEquals(plan.departure.plusMinutes(plan.walkingMinutes.toLong()), plan.arrival)
        assertEquals(HikePlanUseCase.Daylight.Comfortable, plan.daylight)
        assertTrue(plan.inSeason)
    }

    @Test
    fun `a late autumn afternoon start ends after dark and out of season`() {
        val hike = bundledCatalogue.first().mountains.first().hike!!
        val plan = HikePlanUseCase()(hike, departureMinutes = 16 * 60, date = LocalDate.of(2026, 11, 20))
        assertEquals(HikePlanUseCase.Daylight.AfterDark, plan.daylight)
        assertTrue(plan.daylightMarginMinutes!! < 0)
        assertFalse(plan.inSeason)
    }
}

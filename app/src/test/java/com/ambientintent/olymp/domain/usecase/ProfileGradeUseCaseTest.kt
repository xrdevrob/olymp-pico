package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.bundledCatalogue
import com.ambientintent.olymp.domain.usecase.ProfileGradeUseCase.Steepness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileGradeUseCaseTest {

    @Test
    fun `thresholds follow Olymp for climbs and descents`() {
        assertEquals(Steepness.Gentle, ProfileGradeUseCase.steepness(9.9))
        assertEquals(Steepness.Moderate, ProfileGradeUseCase.steepness(-15.0))
        assertEquals(Steepness.Steep, ProfileGradeUseCase.steepness(20.0))
        assertEquals(Steepness.Steep, ProfileGradeUseCase.steepness(-35.0))
    }

    @Test
    fun `segments cover the whole route and the steep Hörnliweg shows red`() {
        val hike = bundledCatalogue.first().mountains.first().hike!!
        val segments = ProfileGradeUseCase()(hike)
        assertEquals(hike.profile.size - 1, segments.size)
        assertEquals(0.0, segments.first().fromKm, 1e-9)
        assertEquals(hike.profile.last().distanceKm, segments.last().toKm, 1e-9)
        assertTrue(segments.any { it.steepness == Steepness.Steep })
    }
}

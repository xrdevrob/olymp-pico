package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.TourStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TourUseCaseTest {
    private val tour = TourUseCase()

    @Test
    fun `steps run in order and end after the last`() {
        var step: TourStep? = tour.first()
        val seen = mutableListOf<TourStep>()
        while (step != null) {
            seen += step
            step = tour.next(step)
        }
        assertEquals(TourStep.entries, seen)
    }

    @Test
    fun `back stops at the first step`() {
        assertEquals(TourStep.Welcome, tour.previous(TourStep.Welcome))
        assertEquals(TourStep.Countries, tour.previous(TourStep.Carousel))
    }

    @Test
    fun `numbers count from one and the last step is known`() {
        assertEquals(1, tour.number(TourStep.Welcome))
        assertEquals(tour.count, tour.number(TourStep.Settings))
        assertTrue(tour.isLast(TourStep.Settings))
        assertFalse(tour.isLast(TourStep.Welcome))
        assertNull(tour.next(TourStep.Settings))
    }
}

package com.ambientintent.olymp.ui.explore.components

import org.junit.Assert.assertTrue
import org.junit.Test

class TimelinePinTargetTest {
    @Test
    fun `a place's target is the 56 dp hotspot`() {
        for (tier in 0..5) {
            val band = timelinePinHitBand(tier)
            assertTrue(band.endInclusive - band.start >= 56f)
        }
    }

    @Test
    fun `stacked places' targets meet without overlapping`() {
        // Places near each other on a summit stack a tier apart: a tap between them is never ambiguous.
        for (tier in 0..10) {
            assertTrue(timelinePinHitBand(tier).endInclusive <= timelinePinHitBand(tier + 1).start)
        }
    }

    @Test
    fun `the lowest target stands clear of the terrain`() {
        assertTrue(timelinePinHitBand(0).start > 0f)
    }
}

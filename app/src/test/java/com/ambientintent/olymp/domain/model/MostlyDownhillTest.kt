package com.ambientintent.olymp.domain.model

import com.ambientintent.olymp.bundledCatalogue
import org.junit.Assert.assertEquals
import org.junit.Test

class MostlyDownhillTest {
    @Test
    fun `only the hikes that lose more height than they gain show their descent`() {
        val downhill = bundledCatalogue.flatMap { it.mountains }
            .filter { it.hike?.mostlyDownhill == true }
            .map { it.id }
        assertEquals(listOf("eiger", "rigi"), downhill)
    }
}

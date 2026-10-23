package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.bundledCatalogue
import org.junit.Assert.assertEquals
import org.junit.Test

class PassportUseCaseTest {
    private val tally = PassportUseCase()

    @Test
    fun `counts walkable summits and ignores stamps for unknown mountains`() {
        assertEquals(PassportUseCase.Tally(0, 10), tally(bundledCatalogue, emptySet()))
        assertEquals(PassportUseCase.Tally(2, 10), tally(bundledCatalogue, setOf("matterhorn", "taishan", "atlantis")))
    }
}

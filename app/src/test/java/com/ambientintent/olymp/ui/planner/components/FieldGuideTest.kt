package com.ambientintent.olymp.ui.planner.components

import com.ambientintent.olymp.domain.model.Guide
import com.ambientintent.olymp.domain.model.GuideSection
import com.ambientintent.olymp.domain.model.LocalizedText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FieldGuideTest {

    private fun section(chapter: Int?) = GuideSection("s$chapter", LocalizedText("", ""), chapter, LocalizedText("", ""), emptyList())

    @Test
    fun `each story chapter opens the last section at or before it`() {
        val guide = Guide(listOf(section(0), section(null), section(2), section(5)), emptyList())
        assertEquals(0, guide.sectionFor(0))
        assertEquals(0, guide.sectionFor(1))
        assertEquals(2, guide.sectionFor(3))
        assertEquals(3, guide.sectionFor(6))
        assertNull(Guide(listOf(section(2)), emptyList()).sectionFor(1))
    }
}

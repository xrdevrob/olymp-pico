package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.bundledCatalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryPlaybackUseCaseTest {

    private val playback = StoryPlaybackUseCase()
    private val story = bundledCatalogue.flatMap { it.mountains }.first { it.id == "matterhorn" }.hike?.story

    @Test
    fun `the Matterhorn story climbs to the summit and comes back down`() {
        val s = assertNotNull(story).let { story!! }
        assertEquals(7, s.chapters.size)
        val summit = s.chapters.first { it.title.en == "The summit" }
        val top = playback.positionAt(s, summit.at)!!
        // The summit is the highest point of the route, and the party ends where it set out.
        assertEquals(s.route.maxOf { it.y }, top.y, 0.01f)
        val start = playback.positionAt(s, 0f)!!
        val end = playback.positionAt(s, 1f)!!
        assertEquals(start.x, end.x, 0.01f)
        assertEquals(start.z, end.z, 0.01f)
        // The fall's pins appear with its chapter.
        assertTrue(s.pins.filter { it.fromChapter == 4 }.all { it.kind.name == "Loss" })
        assertEquals(4, s.lines.single().fromChapter)
    }

    @Test
    fun `travel and reading times stay within bounds`() {
        assertEquals(1_500L, playback.travelMs(0.5f, 0.51f))
        assertEquals(6_000L, playback.travelMs(0f, 1f))
        assertEquals(4_000L, playback.travelMs(0f, 0.1f))
        story!!.chapters.forEach { assertTrue(playback.readMs(it) in 8_000L..20_000L) }
    }

    @Test
    fun `easing starts and ends at rest`() {
        assertEquals(0f, playback.ease(0f), 1e-6f)
        assertEquals(0.5f, playback.ease(0.5f), 1e-6f)
        assertEquals(1f, playback.ease(1f), 1e-6f)
        assertTrue(playback.ease(0.1f) < 0.1f)
    }
}

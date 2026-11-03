package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.bundledCatalogue
import com.ambientintent.olymp.domain.model.Country
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryPlaybackUseCaseTest {

    private val playback = StoryPlaybackUseCase()
    private val story = bundledCatalogue.flatMap { it.mountains }.first { it.id == "matterhorn" }.hike?.story

    @Test
    fun `the Matterhorn timeline runs through the years, from ridge to ridge`() {
        val s = assertNotNull(story).let { story!! }
        assertTrue(s.timeline)
        assertEquals(13, s.chapters.size)
        val years = s.chapters.map { it.year!! }
        assertEquals(years.sorted(), years)
        // The first ascent looks at the summit, the highest point the party visits.
        val first = s.chapters.first { it.title.en == "First on top" }
        assertEquals(s.route.maxOf { it.y }, playback.positionAt(s, first.at)!!.y, 0.01f)
        // Four ridges and the north face are climbing routes; the 1865 fall is the only loss.
        assertEquals(5, s.lines.count { !it.loss })
        val fall = s.chapters.indexOfFirst { it.title.en == "The fall" }
        assertEquals(fall, s.lines.single { it.loss }.fromChapter)
        assertTrue(s.pins.filter { it.fromChapter == fall }.all { it.kind.name == "Loss" })
        // It ends today, at the trail, with the hut's scene one stop before.
        assertTrue(s.chapters.last().today)
        assertEquals(1, s.chapters[s.chapters.lastIndex - 1].place)
    }

    @Test
    fun `timeline events share a pin by place, and clicking it steps through them`() {
        val s = story!!
        val places = playback.places(s)
        assertEquals(s.chapters.indices.toList(), places.flatMap { it.chapters }.sorted())
        // The summit holds the first ascent, Carrel's climb from Italy and Lucy Walker.
        val summit = places.single { s.chapters[it.chapters.first()].title.en == "First on top" }
        assertEquals(listOf(2, 4, 5), summit.chapters)
        assertEquals(4, playback.nextAt(summit, 2))
        assertEquals(2, playback.nextAt(summit, 5)) // past the last, back to the first
        assertEquals(2, playback.nextAt(summit, 0))
    }

    @Test
    fun `the Eiger timeline runs from 1858 to the trail under the north face`() {
        val s = bundledCatalogue.flatMap { it.mountains }.first { it.id == "eiger" }.hike!!.story!!
        assertTrue(s.timeline)
        val years = s.chapters.map { it.year!! }
        assertEquals(years.sorted(), years)
        assertEquals(1858, years.first())
        // The west flank, the Mittellegi ridge and the north face; no falls drawn.
        assertEquals(3, s.lines.size)
        assertTrue(s.lines.none { it.loss })
        val last = s.chapters.last()
        assertTrue(last.today)
        assertEquals(3, last.place) // Alpiglen's scene: the north face from below
        assertEquals(s.chapters.indices.toList(), playback.places(s).flatMap { it.chapters }.sorted())
    }

    @Test
    fun `every timeline runs forward in time, places every event and ends on its trail`() {
        val timelines = bundledCatalogue.flatMap { it.mountains }.mapNotNull { it.hike?.story?.takeIf { s -> s.timeline } }
        // Every mountain tells its history (Japan's are being written, Fuji first; restore this to
        // every mountain once they are all in).
        val untold = bundledCatalogue.filter { it.country == Country.Japan }.flatMap { it.mountains }.filter { it.hike?.story == null }
        assertTrue(untold.map { it.id }.toString(), untold.map { it.id }.toSet() == setOf("takao", "tateyama", "misen", "asahidake"))
        assertEquals(bundledCatalogue.sumOf { it.mountains.size } - untold.size, timelines.size)
        timelines.forEach { s ->
            val years = s.chapters.map { it.year!! }
            assertEquals(s.id, years.sorted(), years)
            assertEquals(s.id, s.chapters.indices.toList(), playback.places(s).flatMap { it.chapters }.sorted())
            assertTrue(s.id, s.chapters.last().today)
            assertTrue(s.id, s.lines.isNotEmpty())
            assertTrue(s.id, s.chapters.count { it.image != null } >= s.chapters.size / 2)
        }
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

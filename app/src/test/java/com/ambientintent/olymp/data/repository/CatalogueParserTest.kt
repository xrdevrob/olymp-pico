package com.ambientintent.olymp.data.repository

import com.ambientintent.olymp.bundledCatalogue
import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.LocalizedText
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.MilestoneKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueParserTest {

    @Test
    fun `Taishan's timeline runs from Confucius to the stairway today, with a field guide that follows it`() {
        val hike = bundledCatalogue.flatMap { it.mountains }.first { it.id == "taishan" }.hike!!
        val story = hike.story!!
        assertTrue(story.timeline)
        assertEquals(-500, story.chapters.first().year) // BCE years are negative
        assertTrue(story.chapters.last().today)
        assertEquals(1, story.lines.size) // the Zhongtianmen cableway
        assertTrue(story.credit.en.isNotBlank() && story.credit.zh.isNotBlank())
        val guide = hike.guide!!
        assertTrue(guide.sections.size >= 5)
        guide.sections.forEach { section ->
            assertTrue(section.body.zh.isNotBlank() && section.facts.isNotEmpty())
            section.chapter?.let { assertTrue("${section.id} links a missing chapter", it in story.chapters.indices) }
        }
        // Sections follow the timeline, so each chapter opens the right one.
        val linked = guide.sections.mapNotNull { it.chapter }
        assertEquals(linked.sorted(), linked)
        assertTrue(guide.sources.all { it.startsWith("https://") })
    }

    @Test
    fun `every hike has its usual weather, with a note in both languages and the models it is drawn with`() {
        bundledCatalogue.flatMap { it.mountains }.mapNotNull { it.hike }.forEach { hike ->
            val weather = hike.weather
            assertNotNull("${hike.id} has no weather", weather)
            assertTrue(hike.id, weather!!.note.en.isNotBlank() && weather.note.zh.isNotBlank())
        }
        val kinds = bundledCatalogue.flatMap { it.mountains }.mapNotNull { it.hike?.weather?.typical }.toSet()
        assertTrue("every condition is someone's usual weather", kinds.containsAll(com.ambientintent.olymp.domain.model.WeatherKind.entries))
        (listOf("rain", "snow", "wind") + (0..2).flatMap { listOf("cloud-$it", "cloud-dark-$it") }).forEach {
            assertTrue(it, java.io.File("src/main/assets/models/weather-$it.glb").isFile)
        }
    }

    @Test
    fun `no sounds ship any more`() {
        assertTrue(!java.io.File("src/main/assets/audio").exists())
        assertTrue(!com.ambientintent.olymp.bundledCatalogueText.contains("audio/"))
    }

    @Test
    fun `every story credits where it is retold from`() {
        bundledCatalogue.flatMap { it.mountains }.mapNotNull { it.hike?.story }.forEach {
            assertTrue("${it.id} has no credit", it.credit.en.isNotBlank())
        }
    }

    @Test
    fun `every place scene ships its file, in a format the place view can show`() {
        val scenes = bundledCatalogue.flatMap { it.mountains }.flatMap { it.hike?.milestones.orEmpty() }.mapNotNull { it.splat }
        assertTrue(scenes.size >= 9)
        scenes.forEach { scene ->
            assertTrue("${scene.asset}: unknown format ${scene.format}", scene.format in setOf("spz", "panorama"))
            assertTrue("${scene.asset} is not in the app's assets", java.io.File("src/main/assets/${scene.asset}").isFile)
            scene.dome?.let { assertTrue("$it is not in the app's assets", java.io.File("src/main/assets/$it").isFile) }
            assertTrue(scene.credit.url.startsWith("https://commons.wikimedia.org/"))
        }
    }

    @Test
    fun `Taishan's scene is named for the South Gate, where its photo was taken`() {
        val finish = bundledCatalogue.flatMap { it.mountains }.mapNotNull { it.hike }
            .first { it.id == "taishan-red-gate" }.milestones.last()
        assertEquals("Jade Emperor Peak", finish.name.en)
        assertEquals(LocalizedText("South Gate to Heaven", "南天门"), finish.splat?.name)
    }

    @Test
    fun `every waypoint has its own Chinese name`() {
        val milestones = bundledCatalogue.flatMap { it.mountains }.flatMap { it.hike?.milestones.orEmpty() }
        assertTrue(milestones.isNotEmpty())
        milestones.forEach { assertTrue("${it.name.en} has no Chinese name", it.name.zh.isNotBlank() && it.name.zh != it.name.en) }
    }

    @Test
    fun `bundled catalogue has five mountains per country`() {
        assertEquals(listOf(Country.Switzerland, Country.China, Country.Japan), bundledCatalogue.map { it.country })
        bundledCatalogue.forEach { assertEquals(5, it.mountains.size) }
    }

    @Test
    fun `swiss hikes carry models, profile and start and finish milestones`() {
        val swiss = bundledCatalogue.first { it.country == Country.Switzerland }
        swiss.mountains.forEach { mountain ->
            val hike = requireNotNull(mountain.hike) { mountain.id }
            assertEquals(MapStyleId.Aerial, hike.styles.first().id)
            hike.styles.forEach {
                assertTrue(it.puckAsset.startsWith("models/") && it.puckAsset.endsWith(".glb"))
                assertTrue(it.landscapeAsset.startsWith("models/") && it.landscapeAsset.endsWith(".glb"))
            }
            assertEquals(64, hike.profile.size)
            assertEquals(MilestoneKind.Start, hike.milestones.first().kind)
            assertEquals(MilestoneKind.Finish, hike.milestones.last().kind)
            assertTrue(hike.styles.all { it.attribution.contains("swisstopo") })
        }
    }

    @Test
    fun `china mountains have terrain-only hikes`() {
        val china = bundledCatalogue.first { it.country == Country.China }
        china.mountains.forEach {
            val hike = requireNotNull(it.hike) { it.id }
            assertEquals(listOf(MapStyleId.Terrain), hike.styles.map { s -> s.id })
            assertTrue(hike.styles.first().attribution.contains("Copernicus"))
            assertEquals(64, hike.route.size)
        }
        assertEquals("黄山", china.mountains.first().name.zh)
    }

    @Test
    fun `japan mountains have terrain-only hikes in Tokyo time`() {
        val japan = bundledCatalogue.first { it.country == Country.Japan }
        japan.mountains.forEach {
            val hike = requireNotNull(it.hike) { it.id }
            assertEquals(listOf(MapStyleId.Terrain), hike.styles.map { s -> s.id })
            assertTrue(hike.styles.first().attribution.contains("Copernicus"))
            assertEquals("Asia/Tokyo", hike.timeZone)
        }
        assertEquals("Fuji", japan.mountains.first().name.en)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `unknown schema version is rejected`() {
        CatalogueParser.parse("""{"schemaVersion":2,"countries":[]}""")
    }
}

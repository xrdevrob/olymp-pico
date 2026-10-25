package com.ambientintent.olymp.data.repository

import com.ambientintent.olymp.bundledCatalogue
import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.MilestoneKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueParserTest {

    @Test
    fun `Taishan tells its story up the stairway, with a field guide that follows it`() {
        val hike = bundledCatalogue.flatMap { it.mountains }.first { it.id == "taishan" }.hike!!
        val story = hike.story!!
        assertEquals(7, story.chapters.size)
        assertEquals(0f, story.chapters.first().at)
        assertEquals(1f, story.chapters.last().at, 1e-4f) // ends on the summit
        assertTrue(story.lines.isEmpty())
        assertTrue(story.credit.en.isNotBlank() && story.credit.zh.isNotBlank())
        val guide = hike.guide!!
        assertTrue(guide.sections.size >= 5)
        guide.sections.forEach { section ->
            assertTrue(section.body.zh.isNotBlank() && section.facts.isNotEmpty())
            section.chapter?.let { assertTrue("${section.id} links a missing chapter", it in story.chapters.indices) }
        }
        assertTrue(guide.sources.all { it.startsWith("https://") })
    }

    @Test
    fun `every timeline picture ships, with its credit`() {
        val pictures = bundledCatalogue.flatMap { it.mountains }.flatMap { it.hike?.story?.chapters.orEmpty() }
            .flatMap { listOfNotNull(it.image, it.now) }
        assertTrue(pictures.size >= 10)
        pictures.forEach {
            assertTrue("${it.asset} is not in the app's assets", java.io.File("src/main/assets/${it.asset}").isFile)
            assertTrue(it.author.isNotBlank() && it.license.isNotBlank())
            assertTrue(it.url.startsWith("https://commons.wikimedia.org/"))
        }
    }

    @Test
    fun `every story credits where it is retold from`() {
        bundledCatalogue.flatMap { it.mountains }.mapNotNull { it.hike?.story }.forEach {
            assertTrue("${it.id} has no credit", it.credit.en.isNotBlank())
        }
    }

    @Test
    fun `every hike has a soundscape whose loops ship and are credited`() {
        val hikes = bundledCatalogue.flatMap { it.mountains }.mapNotNull { it.hike }
        val credited = CatalogueParser.parseSounds(com.ambientintent.olymp.bundledCatalogueText).map { it.asset }.toSet()
        hikes.forEach { hike ->
            val ambience = hike.ambience
            assertNotNull("${hike.id} has no soundscape", ambience)
            (listOf(ambience!!.bed) + ambience.accents.map { it.asset }).forEach { asset ->
                assertTrue("$asset is not in the app's assets", java.io.File("src/main/assets/$asset").isFile)
                assertTrue("$asset has no credit", asset in credited)
            }
            ambience.accents.forEach { assertTrue(it.milestone in hike.milestones.indices) }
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
    fun `every waypoint has its own Chinese name`() {
        val milestones = bundledCatalogue.flatMap { it.mountains }.flatMap { it.hike?.milestones.orEmpty() }
        assertTrue(milestones.isNotEmpty())
        milestones.forEach { assertTrue("${it.name.en} has no Chinese name", it.name.zh.isNotBlank() && it.name.zh != it.name.en) }
    }

    @Test
    fun `bundled catalogue has five mountains per country`() {
        assertEquals(listOf(Country.Switzerland, Country.China), bundledCatalogue.map { it.country })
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

    @Test(expected = IllegalArgumentException::class)
    fun `unknown schema version is rejected`() {
        CatalogueParser.parse("""{"schemaVersion":2,"countries":[]}""")
    }
}

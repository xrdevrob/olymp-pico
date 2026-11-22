package com.ambientintent.olymp.ui.explore

import com.ambientintent.olymp.FakeCatalogueRepository
import com.ambientintent.olymp.data.repository.InMemoryPassportRepository
import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.WeatherKind
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase
import com.ambientintent.olymp.domain.usecase.LoadCatalogueUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import com.ambientintent.olymp.data.audio.NarrationPlayer
import com.ambientintent.olymp.data.repository.NarrationRepository
import com.ambientintent.olymp.domain.model.NarrationLanguage
import com.ambientintent.olymp.domain.usecase.NarrationUseCase
import org.junit.Assert.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(repository: FakeCatalogueRepository = FakeCatalogueRepository()) =
        ExploreViewModel(LoadCatalogueUseCase(repository), HikeProgressUseCase())

    @Test
    fun `init loads the catalogue with Matterhorn at the front`() = runTest {
        val vm = viewModel()
        assertEquals(true, vm.state.value.loading)
        advanceUntilIdle()
        val s = vm.state.value
        assertFalse(s.loading)
        assertEquals(Country.Switzerland, s.country)
        assertEquals("Matterhorn", s.frontMountain?.name?.en)
    }

    @Test
    fun `tapping a mountain rotates it to the front and explore opens its hike`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.BringToFront(4))
        assertEquals(-1, vm.state.value.rotation)
        assertEquals("Säntis", vm.state.value.frontMountain?.name?.en)

        vm.onEvent(ExploreEvent.ExploreFront)
        val s = vm.state.value
        assertEquals(ExploreMode.Hike("saentis"), s.mode)
        assertEquals(0f, s.progress?.fraction)

        vm.onEvent(ExploreEvent.JumpToMilestone(1)) // Tierwis
        assertEquals("Tierwis", vm.state.value.progress?.lastMilestone?.name?.en)

        vm.onEvent(ExploreEvent.BackToCarousel)
        assertEquals(ExploreMode.Carousel, vm.state.value.mode)
        assertNull(vm.state.value.progress)
        assertEquals("Säntis", vm.state.value.frontMountain?.name?.en)
    }

    @Test
    fun `the map shows the weather at the hour shown, now or the forecast hour the slider rests on`() = runTest {
        val hour = 3_600_000L
        val start = 100 * hour
        fun reading(kind: WeatherKind, at: Long) = com.ambientintent.olymp.domain.model.LiveWeather(kind, 4.0, 20.0, 250.0, atMs = at)
        var asked = 0
        val forecast = object : com.ambientintent.olymp.data.repository.WeatherRepository {
            override suspend fun forecast(lat: Double, lon: Double): com.ambientintent.olymp.domain.model.Forecast {
                asked++
                return com.ambientintent.olymp.domain.model.Forecast(
                    current = reading(WeatherKind.Rain, start),
                    hourly = (0..48).map { h -> reading(if (h < 10) WeatherKind.Rain else WeatherKind.Snow, start + h * hour) },
                    fetchedAtMs = start,
                )
            }
        }
        val vm = ExploreViewModel(LoadCatalogueUseCase(FakeCatalogueRepository()), HikeProgressUseCase(), weatherNow = forecast, clock = { start + 60_000L })
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront)
        assertEquals(WeatherKind.Clear, vm.state.value.shownWeather) // before the reading arrives
        advanceUntilIdle()
        assertEquals(WeatherKind.Rain, vm.state.value.shownWeather)
        vm.onEvent(ExploreEvent.SetViewHours(12)) // the forecast turns to snow from hour 10
        assertEquals(start + 12 * hour, vm.state.value.viewTimeMs)
        assertEquals(WeatherKind.Snow, vm.state.value.shownWeather)
        vm.onEvent(ExploreEvent.SetViewHours(0))
        assertNull(vm.state.value.viewTimeMs)
        assertEquals(WeatherKind.Rain, vm.state.value.shownWeather)
        // A recent forecast is kept: exploring again does not ask again, and starts at now.
        vm.onEvent(ExploreEvent.SetViewHours(5))
        vm.onEvent(ExploreEvent.BackToCarousel)
        vm.onEvent(ExploreEvent.ExploreFront)
        advanceUntilIdle()
        assertEquals(1, asked)
        assertNull(vm.state.value.viewTimeMs)
    }

    @Test
    fun `the side tabs show one feature at a time, and History is the open timeline`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront) // the Matterhorn opens on its timeline
        assertEquals(HikeTab.History, vm.state.value.shownTab)
        vm.onEvent(ExploreEvent.SelectTab(HikeTab.Weather))
        assertNull(vm.state.value.story)
        assertEquals(HikeTab.Weather, vm.state.value.shownTab)
        vm.onEvent(ExploreEvent.SelectTab(HikeTab.Trail))
        assertEquals(HikeTab.Trail, vm.state.value.shownTab)
        vm.onEvent(ExploreEvent.SelectTab(HikeTab.History))
        assertNotNull(vm.state.value.story)
        assertEquals(HikeTab.History, vm.state.value.shownTab)
        // Back and in again: the trail tab, or the timeline for a mountain that opens on one.
        vm.onEvent(ExploreEvent.SelectTab(HikeTab.Weather))
        vm.onEvent(ExploreEvent.BackToCarousel)
        vm.onEvent(ExploreEvent.ExploreFront)
        assertEquals(HikeTab.Trail, vm.state.value.hikeTab)
    }

    @Test
    fun `offline, the map shows no weather`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront)
        advanceUntilIdle()
        assertEquals(WeatherKind.Clear, vm.state.value.shownWeather)
    }

    @Test
    fun `the carousel ignores country and mountain changes while explore is under way`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.RequestExplore)
        vm.onEvent(ExploreEvent.SelectCountry(Country.China))
        vm.onEvent(ExploreEvent.RotateBy(1))
        vm.onEvent(ExploreEvent.BringToFront(2))
        assertEquals(Country.Switzerland, vm.state.value.country)
        assertEquals("Matterhorn", vm.state.value.frontMountain?.name?.en)

        vm.onEvent(ExploreEvent.ExploreFront)
        assertEquals(ExploreMode.Hike("matterhorn"), vm.state.value.mode)
        vm.onEvent(ExploreEvent.BackToCarousel)
        vm.onEvent(ExploreEvent.SelectCountry(Country.China))
        assertEquals(Country.China, vm.state.value.country)
    }

    @Test
    fun `switching to China resets the carousel and opens its terrain hikes`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.RotateBy(2))
        vm.onEvent(ExploreEvent.SelectCountry(Country.China))
        val s = vm.state.value
        assertEquals(0, s.rotation)
        assertEquals("Huangshan", s.frontMountain?.name?.en)

        vm.onEvent(ExploreEvent.ExploreFront)
        assertEquals(ExploreMode.Hike("huangshan"), vm.state.value.mode)
    }

    @Test
    fun `mountains without terrain cannot be explored`() = runTest {
        val noTerrain = com.ambientintent.olymp.bundledCatalogue.map { country ->
            country.copy(mountains = country.mountains.map { it.copy(hike = null) })
        }
        val vm = viewModel(FakeCatalogueRepository { noTerrain })
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront)
        assertEquals(ExploreMode.Carousel, vm.state.value.mode)
    }

    @Test
    fun `carousel ignores rotation while a hike is open and progress is clamped`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront)
        vm.onEvent(ExploreEvent.RotateBy(1))
        assertEquals(0, vm.state.value.rotation)

        vm.onEvent(ExploreEvent.SetProgress(2f))
        assertEquals(1f, vm.state.value.progress?.fraction)
    }

    @Test
    fun `load failure surfaces an error and retry recovers`() = runTest {
        var fail = true
        val repository = FakeCatalogueRepository {
            if (fail) error("catalogue missing") else com.ambientintent.olymp.bundledCatalogue
        }
        val vm = viewModel(repository)
        advanceUntilIdle()
        assertEquals("catalogue missing", vm.state.value.error)
        assertEquals(emptyList<Any>(), vm.state.value.mountains)

        fail = false
        vm.onEvent(ExploreEvent.Retry)
        advanceUntilIdle()
        assertNull(vm.state.value.error)
        assertNotNull(vm.state.value.frontMountain)
        assertEquals(2, repository.loads)
    }

    @Test
    fun `map rotation accumulates and resets to north the shorter way`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront)
        val opening = vm.state.value.mapRotationDeg // turned so the route faces the viewer
        vm.onEvent(ExploreEvent.ResetMapNorth)
        val north = vm.state.value.mapRotationDeg
        assertEquals(0f, north % 360f, 1e-3f)
        vm.onEvent(ExploreEvent.RotateMap(200f))
        vm.onEvent(ExploreEvent.RotateMap(100f))
        assertEquals(north + 300f, vm.state.value.mapRotationDeg, 1e-3f)

        vm.onEvent(ExploreEvent.ResetMapNorth) // 300° is 60° short of north going on
        assertEquals(north + 360f, vm.state.value.mapRotationDeg, 1e-3f)

        vm.onEvent(ExploreEvent.BackToCarousel)
        vm.onEvent(ExploreEvent.ExploreFront)
        assertEquals(opening, vm.state.value.mapRotationDeg, 1e-3f)
    }

    @Test
    fun `bringing the hiker to the finish is the summit moment, and leaving it ends it`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront)
        vm.onEvent(ExploreEvent.SetProgress(0.5f))
        assertNull(vm.state.value.arrival)
        vm.onEvent(ExploreEvent.SetProgress(1f)) // scrubbed to the end of the profile
        val s = vm.state.value
        val finish = s.activeMountain!!.hike!!.milestones.lastIndex
        assertEquals(finish, s.selectedWaypoint) // its card celebrates
        assertNotNull(s.arrival)
        assertNull(s.revealedPlace) // the scene opens only on request
        vm.onEvent(ExploreEvent.SetProgress(1f)) // still there: the same moment
        assertEquals(s.arrival, vm.state.value.arrival)
        vm.onEvent(ExploreEvent.SetProgress(0.6f))
        assertNull(vm.state.value.arrival)
        vm.onEvent(ExploreEvent.JumpToMilestone(finish))
        assertNotNull(vm.state.value.arrival)
    }

    @Test
    fun `reaching a hike's finish stamps the summit passport, once`() = runTest {
        val passport = InMemoryPassportRepository(setOf("eiger"))
        val vm = ExploreViewModel(LoadCatalogueUseCase(FakeCatalogueRepository()), HikeProgressUseCase(), passport = passport)
        advanceUntilIdle()
        assertEquals(setOf("eiger"), vm.state.value.summited) // loaded from the device
        vm.onEvent(ExploreEvent.ExploreFront)
        vm.onEvent(ExploreEvent.SetProgress(1f))
        val first = vm.state.value.arrival!!
        assertEquals(true, first.newStamp)
        assertEquals(2, first.stamped)
        assertEquals(15, first.total)
        assertEquals(setOf("eiger", "matterhorn"), passport.load()) // saved

        vm.onEvent(ExploreEvent.SetProgress(0.2f))
        vm.onEvent(ExploreEvent.SetProgress(1f)) // again: already stamped
        val again = vm.state.value.arrival!!
        assertFalse(again.newStamp)
        assertEquals(2, again.stamped)
    }

    @Test
    fun `view in 3D opens the place scene and closes the popover`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.BringToFront(2)) // Pilatus: its scene is at Pilatus Kulm, the start
        vm.onEvent(ExploreEvent.ExploreFront)
        val place = vm.state.value.activeMountain!!.hike!!.milestones.indexOfFirst { it.splat != null }
        assertEquals(0, place)
        vm.onEvent(ExploreEvent.SelectWaypoint(place))
        vm.onEvent(ExploreEvent.ShowPlace(place))
        assertEquals(place, vm.state.value.revealedPlace)
        assertNull(vm.state.value.selectedWaypoint)
        vm.onEvent(ExploreEvent.HidePlace)
        assertNull(vm.state.value.revealedPlace)
    }

    @Test
    fun `the map zooms only on a hike, within its range, and opens unzoomed`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ZoomMap(2f))
        assertEquals(1f, vm.state.value.mapZoom)
        vm.onEvent(ExploreEvent.ExploreFront)
        vm.onEvent(ExploreEvent.ZoomMap(1.5f))
        assertEquals(1.5f, vm.state.value.mapZoom)
        repeat(5) { vm.onEvent(ExploreEvent.ZoomMap(1.5f)) }
        assertEquals(MAP_ZOOM_MAX, vm.state.value.mapZoom)
        vm.onEvent(ExploreEvent.ZoomMap(0.01f))
        assertEquals(1f, vm.state.value.mapZoom)
        vm.onEvent(ExploreEvent.ZoomMap(3f))
        vm.onEvent(ExploreEvent.ResetMapZoom)
        assertEquals(1f, vm.state.value.mapZoom)
        vm.onEvent(ExploreEvent.ZoomMap(3f))
        vm.onEvent(ExploreEvent.BackToCarousel)
        vm.onEvent(ExploreEvent.ExploreFront)
        assertEquals(1f, vm.state.value.mapZoom)
    }

    @Test
    fun `tapping the open waypoint again closes its popover`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront)
        vm.onEvent(ExploreEvent.SelectWaypoint(1))
        assertEquals(1, vm.state.value.selectedWaypoint)
        vm.onEvent(ExploreEvent.SelectWaypoint(1))
        assertNull(vm.state.value.selectedWaypoint)
        vm.onEvent(ExploreEvent.SelectWaypoint(0))
        vm.onEvent(ExploreEvent.SelectWaypoint(1))
        assertEquals(1, vm.state.value.selectedWaypoint)
    }

    @Test
    fun `the Matterhorn story walks the party chapter by chapter and ends with the hike`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront) // Matterhorn
        vm.onEvent(ExploreEvent.StartStory)
        val story = vm.state.value.activeMountain?.hike?.story!!
        assertEquals(0, vm.state.value.story?.chapter)

        vm.onEvent(ExploreEvent.StoryGoTo(1))
        assertEquals(1, vm.state.value.story?.chapter)
        advanceTimeBy(10_000)
        assertEquals(story.chapters[1].at, vm.state.value.story!!.fraction, 1e-4f)

        vm.onEvent(ExploreEvent.StoryGoTo(99)) // clamped to the last chapter
        assertEquals(story.chapters.lastIndex, vm.state.value.story?.chapter)

        vm.onEvent(ExploreEvent.ExitStory)
        assertNull(vm.state.value.story)
        assertNotNull(vm.state.value.progress)
    }

    @Test
    fun `following a story to its end opens the mountain on its trail next time, without a stamp`() = runTest {
        val passport = InMemoryPassportRepository()
        val vm = ExploreViewModel(LoadCatalogueUseCase(FakeCatalogueRepository()), HikeProgressUseCase(), passport = passport)
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront) // Matterhorn: its story first
        assertNotNull(vm.state.value.story)
        vm.onEvent(ExploreEvent.StoryGoTo(1))
        advanceTimeBy(10_000)
        assertEquals(false, vm.state.value.story?.ended)

        vm.onEvent(ExploreEvent.StoryGoTo(99))
        advanceTimeBy(10_000) // the party arrives
        assertEquals(true, vm.state.value.story?.ended)
        // Only walking to the finish stamps the summit.
        assertEquals(emptySet<String>(), passport.load())
        assertEquals(emptySet<String>(), vm.state.value.summited)
        assertEquals(setOf("matterhorn"), passport.storiesHeard())

        vm.onEvent(ExploreEvent.BackToCarousel)
        vm.onEvent(ExploreEvent.ExploreFront)
        assertNull(vm.state.value.story) // on the trail this time
    }

    @Test
    fun `the walk takes the hiker to the finish, which stamps the summit`() = runTest {
        val passport = InMemoryPassportRepository()
        val vm = ExploreViewModel(LoadCatalogueUseCase(FakeCatalogueRepository()), HikeProgressUseCase(), passport = passport)
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront)
        vm.onEvent(ExploreEvent.ExitStory)
        vm.onEvent(ExploreEvent.ToggleWalk)
        assertEquals(true, vm.state.value.walking)
        advanceTimeBy(10_000)
        val partway = vm.state.value.progress!!.fraction
        assertTrue(partway > 0f && partway < 1f)

        // Dragging the hiker takes over from the walk.
        vm.onEvent(ExploreEvent.SetProgress(0.5f))
        assertEquals(false, vm.state.value.walking)
        advanceTimeBy(5_000)
        assertEquals(0.5f, vm.state.value.progress!!.fraction, 1e-4f)

        vm.onEvent(ExploreEvent.ToggleWalk)
        advanceTimeBy(60_000)
        assertEquals(false, vm.state.value.walking)
        assertEquals(1f, vm.state.value.progress!!.fraction, 1e-4f)
        assertNotNull(vm.state.value.arrival)
        assertEquals(setOf("matterhorn"), passport.load())
    }

    @Test
    fun `the explore hint shows until the first hike is opened`() = runTest {
        val passport = InMemoryPassportRepository()
        val vm = ExploreViewModel(LoadCatalogueUseCase(FakeCatalogueRepository()), HikeProgressUseCase(), passport = passport)
        advanceUntilIdle()
        assertEquals(false, vm.state.value.explored)
        vm.onEvent(ExploreEvent.ExploreFront)
        assertEquals(true, vm.state.value.explored)
        assertEquals(true, passport.explored())
    }

    /** Records what it was asked to play; [finish] and [interrupt] end the clip playing. */
    private class FakeNarrator : NarrationPlayer {
        val played = mutableListOf<String>()
        var stops = 0
        private var finished: (() -> Unit)? = null
        private var interrupted: (() -> Unit)? = null
        override fun play(path: String, onFinished: () -> Unit, onInterrupted: () -> Unit) {
            played += path
            finished = onFinished
            interrupted = onInterrupted
        }
        override fun stop() { stops++; finished = null; interrupted = null }
        override fun release() = Unit
        fun finish() = finished?.also { finished = null }?.invoke()
        fun interrupt() = interrupted?.also { interrupted = null }?.invoke()
    }

    /** Every chapter narrated in English except [silent]; Chinese only for chapter 0. */
    private class FakeClips(private val silent: Set<Int> = emptySet()) : NarrationRepository {
        override fun clip(storyId: String, chapter: Int, language: NarrationLanguage): String? = when {
            language == NarrationLanguage.Chinese -> if (chapter == 0) "zh/$storyId/$chapter" else null
            chapter in silent -> null
            else -> "en/$storyId/$chapter"
        }
    }

    private fun narratedViewModel(narrator: FakeNarrator, clips: NarrationRepository = FakeClips()) =
        ExploreViewModel(LoadCatalogueUseCase(FakeCatalogueRepository()), HikeProgressUseCase(), narration = NarrationUseCase(clips), narrator = narrator)

    @Test
    fun `narration plays the chapter shown and follows the chapters picked`() = runTest {
        val narrator = FakeNarrator()
        val vm = narratedViewModel(narrator)
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront) // the Matterhorn opens on its timeline
        val id = vm.state.value.activeMountain?.hike?.story!!.id
        assertEquals(true, vm.state.value.story?.narrated)

        vm.onEvent(ExploreEvent.ToggleNarration)
        assertEquals(listOf("en/$id/0"), narrator.played)
        assertEquals(true, vm.state.value.story?.narrating)

        vm.onEvent(ExploreEvent.StoryGoTo(3))
        assertEquals("en/$id/3", narrator.played.last())

        vm.onEvent(ExploreEvent.ToggleNarration) // pause
        assertEquals(false, vm.state.value.story?.narrating)
        assertEquals(1, narrator.stops)
        vm.onEvent(ExploreEvent.StoryGoTo(4)) // paused: picking a chapter doesn't speak
        assertEquals(2, narrator.played.size)
    }

    @Test
    fun `auto-advance narrates chapter after chapter, passing over silent ones, and stops at the end`() = runTest {
        val narrator = FakeNarrator()
        val vm = narratedViewModel(narrator, FakeClips(silent = setOf(1)))
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront)
        val story = vm.state.value.activeMountain?.hike?.story!!
        vm.onEvent(ExploreEvent.ToggleNarration)
        narrator.finish()
        assertEquals(2, vm.state.value.story?.chapter) // chapter 1 has no clip
        assertEquals(true, vm.state.value.story?.narrating)
        assertEquals(1, narrator.played.size) // the party sets off first
        advanceTimeBy(NarrationUseCase.NEXT_CLIP_PAUSE_MS + 1)
        assertEquals("en/${story.id}/2", narrator.played.last())

        vm.onEvent(ExploreEvent.StoryGoTo(story.chapters.lastIndex))
        narrator.finish()
        advanceUntilIdle()
        assertEquals(false, vm.state.value.story?.narrating)
        assertEquals(story.chapters.lastIndex, vm.state.value.story?.chapter)

        // Without auto-advance a clip ends the narration on its chapter.
        vm.onEvent(ExploreEvent.SetNarrationAutoAdvance(false))
        vm.onEvent(ExploreEvent.StoryGoTo(2))
        vm.onEvent(ExploreEvent.ToggleNarration)
        narrator.finish()
        advanceUntilIdle()
        assertEquals(2, vm.state.value.story?.chapter)
        assertEquals(false, vm.state.value.story?.narrating)
    }

    @Test
    fun `narration speaks the app's language, and the control hides for a chapter without a clip`() = runTest {
        val narrator = FakeNarrator()
        val vm = narratedViewModel(narrator)
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.ExploreFront)
        val id = vm.state.value.activeMountain?.hike?.story!!.id
        vm.onEvent(ExploreEvent.ToggleNarration)
        vm.onEvent(ExploreEvent.SetNarrationLanguage(NarrationLanguage.Chinese)) // restarts in Chinese
        assertEquals(listOf("en/$id/0", "zh/$id/0"), narrator.played)

        vm.onEvent(ExploreEvent.StoryGoTo(1)) // no Chinese clip: the narration ends, the control hides
        assertEquals(false, vm.state.value.story?.narrated)
        assertEquals(false, vm.state.value.story?.narrating)
        vm.onEvent(ExploreEvent.ToggleNarration)
        assertEquals(2, narrator.played.size)

        vm.onEvent(ExploreEvent.SetNarrationLanguage(NarrationLanguage.English))
        assertEquals(true, vm.state.value.story?.narrated)
    }

    @Test
    fun `narration stops leaving the history, the hike, or for the place Stage, and when the audio is taken`() = runTest {
        val narrator = FakeNarrator()
        val vm = narratedViewModel(narrator)
        advanceUntilIdle()
        vm.onEvent(ExploreEvent.BringToFront(2)) // Pilatus, which has a place scene
        vm.onEvent(ExploreEvent.ExploreFront)
        fun play() {
            if (vm.state.value.story == null) vm.onEvent(ExploreEvent.SelectTab(HikeTab.History))
            vm.onEvent(ExploreEvent.ToggleNarration)
            assertEquals(true, vm.state.value.story?.narrating)
        }

        play()
        vm.onEvent(ExploreEvent.SelectTab(HikeTab.Trail))
        assertEquals(1, narrator.stops)

        play()
        vm.onEvent(ExploreEvent.ShowPlace(vm.state.value.activeMountain?.hike?.milestones!!.indexOfFirst { it.splat != null }))
        assertEquals(2, narrator.stops)
        assertEquals(false, vm.state.value.story?.narrating)

        vm.onEvent(ExploreEvent.ToggleNarration)
        narrator.interrupt() // a call takes the audio
        assertEquals(false, vm.state.value.story?.narrating)

        vm.onEvent(ExploreEvent.ToggleNarration)
        vm.onEvent(ExploreEvent.StopNarration) // the app went to the background
        assertEquals(false, vm.state.value.story?.narrating)

        vm.onEvent(ExploreEvent.ToggleNarration)
        val before = narrator.played.size
        vm.onEvent(ExploreEvent.BackToCarousel)
        assertNull(vm.state.value.story)
        narrator.finish() // a late callback from the stopped clip does nothing
        advanceUntilIdle()
        assertEquals(before, narrator.played.size)
        assertTrue(narrator.stops >= 4)
    }
}

package com.ambientintent.olymp.ui.explore

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UiSoundsTest {
    private val ready = ExploreUiState(loading = false)

    @Test
    fun `turning the carousel ticks, exploring rises and Back sinks`() {
        assertEquals(listOf(UiSound.Tick), soundsFor(ready, ready.copy(rotation = 1)))
        val hike = ready.copy(mode = ExploreMode.Hike("matterhorn"))
        assertEquals(listOf(UiSound.Rise), soundsFor(ready, hike))
        assertEquals(listOf(UiSound.Sink), soundsFor(hike, ready))
    }

    @Test
    fun `nothing plays while loading or when nothing heard changes`() {
        assertTrue(soundsFor(ExploreUiState(), ready.copy(rotation = 1)).isEmpty())
        assertTrue(soundsFor(ready, ready.copy(departureMinutes = 420)).isEmpty())
    }

    @Test
    fun `arriving with a new stamp chimes, then stamps, without the card's pop`() {
        val hike = ready.copy(mode = ExploreMode.Hike("matterhorn"))
        val arrived = hike.copy(selectedWaypoint = 5, arrival = Arrival(finish = 5, secondsLeft = 4), summited = setOf("matterhorn"))
        assertEquals(listOf(UiSound.Arrive, UiSound.Stamp), soundsFor(hike, arrived))
    }

    @Test
    fun `opening a waypoint pops and opening its place whooshes`() {
        val hike = ready.copy(mode = ExploreMode.Hike("matterhorn"))
        assertEquals(listOf(UiSound.Pop), soundsFor(hike, hike.copy(selectedWaypoint = 2)))
        assertEquals(listOf(UiSound.Whoosh), soundsFor(hike, hike.copy(revealedPlace = 2)))
    }

    @Test
    fun `every sound ships`() {
        UiSound.entries.forEach { assertTrue(it.asset, File("src/main/assets/${it.asset}").isFile) }
    }
}

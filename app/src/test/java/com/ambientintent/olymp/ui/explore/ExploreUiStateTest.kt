package com.ambientintent.olymp.ui.explore

import com.ambientintent.olymp.domain.model.ModelPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ExploreUiStateTest {

    @Test
    fun `the composed state leaves out the party's moving place but keeps the chapter`() {
        val state = ExploreUiState(story = StoryUiState(chapter = 3, fraction = 0.42f, position = ModelPoint(0.1f, 0.2f, 0.3f)))
        val composed = state.forComposition()
        assertEquals(StoryUiState(chapter = 3, fraction = 0f, position = null), composed.story)
        assertEquals(state.copy(story = composed.story), composed)
    }

    @Test
    fun `frames of one chapter's travel compose to the same state`() {
        val a = ExploreUiState(story = StoryUiState(chapter = 2, fraction = 0.30f, position = ModelPoint(0.1f, 0f, 0.1f)))
        val b = a.copy(story = a.story?.copy(fraction = 0.31f, position = ModelPoint(0.2f, 0f, 0.2f)))
        assertEquals(a.forComposition(), b.forComposition())
        val next = a.copy(story = a.story?.copy(chapter = 3))
        assert(a.forComposition() != next.forComposition())
    }

    @Test
    fun `a state without a story, unturned and unzoomed, is composed as it is`() {
        val state = ExploreUiState(mode = ExploreMode.Carousel)
        assertSame(state, state.forComposition())
    }

    @Test
    fun `turning and zooming the map compose to the same state`() {
        val a = ExploreUiState(mapRotationDeg = 12f, mapZoom = 1.4f)
        val b = a.copy(mapRotationDeg = 47f, mapZoom = 2.2f)
        assertEquals(a.forComposition(), b.forComposition())
        // Composition keeps only whether the zoom can go in or out (for the zoom buttons).
        assertEquals(ExploreUiState(mapZoom = (1f + MAP_ZOOM_MAX) / 2f), a.forComposition())
        assertEquals(1f, a.copy(mapZoom = 1f).forComposition().mapZoom)
        assertEquals(MAP_ZOOM_MAX, a.copy(mapZoom = MAP_ZOOM_MAX).forComposition().mapZoom)
        val told = a.copy(story = StoryUiState(chapter = 1, fraction = 0.5f, position = ModelPoint(0f, 0f, 0f)))
        assertEquals(StoryUiState(chapter = 1, fraction = 0f, position = null), told.forComposition().story)
    }
}

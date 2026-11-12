package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.data.repository.AssetNarrationRepository
import com.ambientintent.olymp.data.repository.NarrationRepository
import com.ambientintent.olymp.domain.model.LocalizedText
import com.ambientintent.olymp.domain.model.NarrationLanguage
import com.ambientintent.olymp.domain.model.Story
import com.ambientintent.olymp.domain.model.StoryChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NarrationUseCaseTest {
    private fun text(s: String) = LocalizedText(s, s)
    private val story = Story(
        id = "test-history",
        title = text("Test"),
        route = emptyList(),
        chapters = List(4) { StoryChapter(text("$it"), text("$it"), text("$it"), at = it / 3f) },
        pins = emptyList(),
        lines = emptyList(),
        credit = text(""),
        sources = emptyList(),
        timeline = true,
    )

    /** English clips for chapters 0, 1 and 3; Chinese only for chapter 0. */
    private val clips = object : NarrationRepository {
        override fun clip(storyId: String, chapter: Int, language: NarrationLanguage): String? {
            val narrated = if (language == NarrationLanguage.English) setOf(0, 1, 3) else setOf(0)
            return if (storyId == story.id && chapter in narrated) "narration/${language.dir}/$storyId/0$chapter.ogg" else null
        }
    }
    private val narration = NarrationUseCase(clips)

    @Test
    fun `the clip is the chapter's in the language asked for, or none`() {
        assertEquals("narration/en/test-history/01.ogg", narration.clipFor(story, 1, NarrationLanguage.English))
        assertNull(narration.clipFor(story, 1, NarrationLanguage.Chinese))
        assertNull(narration.clipFor(story, 2, NarrationLanguage.English))
        assertNull(narration.clipFor(story, 9, NarrationLanguage.English))
    }

    @Test
    fun `auto-advance goes on to the next narrated chapter and ends after the last`() {
        assertEquals(1, narration.nextAfter(story, 0, NarrationLanguage.English, autoAdvance = true))
        assertEquals(3, narration.nextAfter(story, 1, NarrationLanguage.English, autoAdvance = true)) // 2 has no clip
        assertNull(narration.nextAfter(story, 3, NarrationLanguage.English, autoAdvance = true))
        assertNull(narration.nextAfter(story, 0, NarrationLanguage.Chinese, autoAdvance = true))
        assertNull(narration.nextAfter(story, 0, NarrationLanguage.English, autoAdvance = false))
    }

    @Test
    fun `bundled clips are found by listing each story's folder once`() {
        val listed = mutableListOf<String>()
        val repository = AssetNarrationRepository { folder ->
            listed += folder
            if (folder == "narration/zh/test-history") arrayOf("00.ogg", "02.ogg") else null
        }
        assertEquals("narration/zh/test-history/02.ogg", repository.clip("test-history", 2, NarrationLanguage.Chinese))
        assertNull(repository.clip("test-history", 1, NarrationLanguage.Chinese))
        assertNull(repository.clip("test-history", 0, NarrationLanguage.English))
        assertEquals(listOf("narration/zh/test-history", "narration/en/test-history"), listed)
    }
}

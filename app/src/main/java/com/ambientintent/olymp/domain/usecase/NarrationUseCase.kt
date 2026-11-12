package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.data.repository.NarrationRepository
import com.ambientintent.olymp.data.repository.NoNarrationRepository
import com.ambientintent.olymp.domain.model.NarrationLanguage
import com.ambientintent.olymp.domain.model.Story

/** Story narration: the clip for the chapter shown, and where narration goes when a clip ends. */
class NarrationUseCase(private val clips: NarrationRepository = NoNarrationRepository) {

    /** [chapter]'s clip in [language], or null when it has none. */
    fun clipFor(story: Story, chapter: Int, language: NarrationLanguage): String? =
        if (chapter in story.chapters.indices) clips.clip(story.id, chapter, language) else null

    /**
     * After [chapter]'s clip: with [autoAdvance], the next chapter that has a clip (chapters without
     * one are passed over); null ends the narration.
     */
    fun nextAfter(story: Story, chapter: Int, language: NarrationLanguage, autoAdvance: Boolean): Int? {
        if (!autoAdvance) return null
        return (chapter + 1 until story.chapters.size).firstOrNull { clipFor(story, it, language) != null }
    }

    companion object {
        /** Pause between one chapter's clip and the next, while the map moves on. */
        const val NEXT_CLIP_PAUSE_MS = 900L
    }
}

package com.ambientintent.olymp.data.repository

import com.ambientintent.olymp.domain.model.NarrationLanguage

/** Which narration clips are bundled: one per story chapter and language, where there is one. */
interface NarrationRepository {
    /** The asset path of [chapter]'s clip in [language], or null when the chapter isn't narrated. */
    fun clip(storyId: String, chapter: Int, language: NarrationLanguage): String?
}

object NoNarrationRepository : NarrationRepository {
    override fun clip(storyId: String, chapter: Int, language: NarrationLanguage): String? = null
}

/**
 * Clips bundled as `narration/<lang>/<story id>/<NN>.ogg` (written by tools/narration.py), found by
 * listing each story's folder once; [list] lists an asset folder (empty or null when it is missing).
 */
class AssetNarrationRepository(private val list: (String) -> Array<String>?) : NarrationRepository {
    private val folders = mutableMapOf<String, Set<String>>()

    override fun clip(storyId: String, chapter: Int, language: NarrationLanguage): String? {
        val folder = "$ROOT/${language.dir}/$storyId"
        val names = synchronized(folders) { folders.getOrPut(folder) { list(folder)?.toSet().orEmpty() } }
        val name = "%02d.ogg".format(chapter)
        return if (name in names) "$folder/$name" else null
    }

    private companion object {
        const val ROOT = "narration"
    }
}

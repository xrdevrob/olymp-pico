package com.ambientintent.olymp.domain.model

/** The language a story is narrated in; [dir] is its folder under `assets/narration/`. */
enum class NarrationLanguage(val dir: String) {
    English("en"),
    Chinese("zh"),
    ;

    companion object {
        fun of(chinese: Boolean): NarrationLanguage = if (chinese) Chinese else English
    }
}

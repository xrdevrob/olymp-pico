package com.ambientintent.olymp.domain.model

/**
 * The language the app shows, picked in Settings. [System] follows the headset's language; the
 * others hold whatever the headset is set to. [tag] is the BCP 47 tag of the resources to show.
 */
enum class AppLanguage(val tag: String?) {
    System(null),
    English("en"),
    Chinese("zh-CN"),
}

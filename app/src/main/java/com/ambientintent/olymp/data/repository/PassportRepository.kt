package com.ambientintent.olymp.data.repository

import android.content.SharedPreferences

/** The summit passport: ids of the mountains whose hike the viewer has walked to the finish. */
interface PassportRepository {
    fun load(): Set<String>
    fun stamp(mountainId: String)
    fun clear()
}

/** Kept on the device in [prefs] (no account, nothing leaves the headset). */
class PreferencesPassportRepository(private val prefs: SharedPreferences) : PassportRepository {
    override fun load(): Set<String> = prefs.getStringSet(KEY, emptySet()).orEmpty().toSet()

    override fun stamp(mountainId: String) {
        prefs.edit().putStringSet(KEY, load() + mountainId).apply()
    }

    override fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private companion object {
        const val KEY = "summited"
    }
}

/** In memory only: tests, previews, and builds without storage. */
class InMemoryPassportRepository(initial: Set<String> = emptySet()) : PassportRepository {
    private var stamps = initial
    override fun load() = stamps
    override fun stamp(mountainId: String) {
        stamps = stamps + mountainId
    }
    override fun clear() {
        stamps = emptySet()
    }
}

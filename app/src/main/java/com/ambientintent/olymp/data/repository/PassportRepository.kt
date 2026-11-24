package com.ambientintent.olymp.data.repository

import android.content.SharedPreferences
import androidx.core.content.edit

/** The summit passport: ids of the mountains whose hike the viewer has walked to the finish. */
interface PassportRepository {
    fun load(): Set<String>
    fun stamp(mountainId: String)
    /** Empties the passport, and forgets the stories heard and that a hike was ever opened. */
    fun clear()

    /** Mountains whose story has been followed to its last chapter: they open on their trail. */
    fun storiesHeard(): Set<String> = emptySet()
    fun markStoryHeard(mountainId: String) = Unit

    /** Whether a hike has ever been opened (the carousel shows how until then). */
    fun explored(): Boolean = false
    fun markExplored() = Unit
}

/** Kept on the device in [prefs] (no account, nothing leaves the headset). */
class PreferencesPassportRepository(private val prefs: SharedPreferences) : PassportRepository {
    override fun load(): Set<String> = prefs.getStringSet(KEY, emptySet()).orEmpty().toSet()

    override fun stamp(mountainId: String) {
        prefs.edit { putStringSet(KEY, load() + mountainId) }
    }

    override fun clear() {
        prefs.edit { remove(KEY); remove(KEY_HEARD); remove(KEY_EXPLORED) }
    }

    override fun storiesHeard(): Set<String> = prefs.getStringSet(KEY_HEARD, emptySet()).orEmpty().toSet()

    override fun markStoryHeard(mountainId: String) {
        prefs.edit { putStringSet(KEY_HEARD, storiesHeard() + mountainId) }
    }

    override fun explored(): Boolean = prefs.getBoolean(KEY_EXPLORED, false)

    override fun markExplored() {
        prefs.edit { putBoolean(KEY_EXPLORED, true) }
    }

    private companion object {
        const val KEY = "summited"
        const val KEY_HEARD = "storiesHeard"
        const val KEY_EXPLORED = "explored"
    }
}

/** In memory only: tests, previews, and builds without storage. */
class InMemoryPassportRepository(initial: Set<String> = emptySet()) : PassportRepository {
    private var stamps = initial
    private var heard = emptySet<String>()
    private var explored = false
    override fun storiesHeard() = heard
    override fun markStoryHeard(mountainId: String) {
        heard = heard + mountainId
    }
    override fun explored() = explored
    override fun markExplored() {
        explored = true
    }
    override fun load() = stamps
    override fun stamp(mountainId: String) {
        stamps = stamps + mountainId
    }
    override fun clear() {
        stamps = emptySet()
        heard = emptySet()
        explored = false
    }
}

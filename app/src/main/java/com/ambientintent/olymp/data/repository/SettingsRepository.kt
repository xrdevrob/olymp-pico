package com.ambientintent.olymp.data.repository

import android.content.SharedPreferences
import androidx.core.content.edit
import com.ambientintent.olymp.domain.model.AppLanguage

/** The viewer's settings: the app's language, and whether the first-run tour has been seen. */
interface SettingsRepository {
    var language: AppLanguage
    var tourSeen: Boolean
}

/** Kept on the device in [prefs]. */
class PreferencesSettingsRepository(private val prefs: SharedPreferences) : SettingsRepository {
    override var language: AppLanguage
        get() = AppLanguage.entries.firstOrNull { it.name == prefs.getString(KEY_LANGUAGE, null) } ?: AppLanguage.System
        set(value) = prefs.edit { putString(KEY_LANGUAGE, value.name) }

    override var tourSeen: Boolean
        get() = prefs.getBoolean(KEY_TOUR_SEEN, false)
        set(value) = prefs.edit { putBoolean(KEY_TOUR_SEEN, value) }

    private companion object {
        const val KEY_LANGUAGE = "language"
        const val KEY_TOUR_SEEN = "tour_seen"
    }
}

/** In memory only: tests and previews. */
class InMemorySettingsRepository(
    override var language: AppLanguage = AppLanguage.System,
    override var tourSeen: Boolean = false,
) : SettingsRepository

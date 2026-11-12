package com.ambientintent.olymp.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.ambientintent.olymp.BuildConfig
import com.ambientintent.olymp.data.repository.PreferencesSettingsRepository
import com.ambientintent.olymp.domain.model.AppLanguage
import com.ambientintent.olymp.ui.explore.ExploreViewModelFactory
import java.io.File

/**
 * One [SettingsViewModel] for the whole app: the volume and the place Stage run in their own
 * activities and pass [Shared] as the owner, so both show the same language.
 */
class SettingsViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    object Shared : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val app = context.applicationContext
        val repository = PreferencesSettingsRepository(app.getSharedPreferences("settings", Context.MODE_PRIVATE))
        var openSettings = false
        if (BuildConfig.LAUNCH_SCRIPTS) {
            // Debug launch script: `tour-reset` shows the first-run tour again; `tour-off` hides it
            // (for scripted captures); `language system|english|chinese` sets the app's language;
            // `settings` opens the Settings sheet.
            val lines = File(app.filesDir, ExploreViewModelFactory.DEBUG_SCRIPT).takeIf { it.exists() }?.readLines().orEmpty()
                .map { it.trim().split(Regex("\\s+")) }
            if (lines.any { it.firstOrNull() == "tour-reset" }) repository.tourSeen = false
            if (lines.any { it.firstOrNull() == "tour-off" }) repository.tourSeen = true
            openSettings = lines.any { it.firstOrNull() == "settings" }
            lines.firstOrNull { it.firstOrNull() == "language" }?.getOrNull(1)?.let { arg ->
                AppLanguage.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }?.let { repository.language = it }
            }
        }
        return SettingsViewModel(repository).also { if (openSettings) it.onEvent(SettingsEvent.OpenSettings) } as T
    }
}

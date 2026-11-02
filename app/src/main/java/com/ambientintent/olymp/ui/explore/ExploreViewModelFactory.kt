package com.ambientintent.olymp.ui.explore

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.ambientintent.olymp.BuildConfig
import com.ambientintent.olymp.data.repository.AssetCatalogueRepository
import com.ambientintent.olymp.data.repository.PreferencesPassportRepository
import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase
import com.ambientintent.olymp.domain.usecase.LoadCatalogueUseCase
import com.ambientintent.olymp.ui.explore.components.AnimClock
import com.ambientintent.olymp.ui.place.PlaceStageSession
import com.ambientintent.olymp.ui.terrain.TerrainStageSession
import java.io.File

/**
 * Keeps one [ExploreViewModel] for the whole app. Each window (the map volume and the planner)
 * runs in its own activity, so an activity-scoped ViewModel would give each window its own state;
 * screens pass [ExploreViewModelFactory.Shared] as the owner, which links them: the planner follows
 * the map, and the map follows the planner.
 */
class ExploreViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    object Shared : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }


    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val app = context.applicationContext
        val repository = AssetCatalogueRepository {
            app.assets.open("catalogue.json").bufferedReader().use { it.readText() }
        }
        val script = if (BuildConfig.LAUNCH_SCRIPTS) File(app.filesDir, DEBUG_SCRIPT) else null
        val lines = script?.takeIf { it.exists() }?.readLines().orEmpty()
        // `timescale <n>`: slow every animation (and script waits) down n times, for demo recording.
        PlaceStageSession.debugPreferPanorama = lines.any { it.trim() == "place-panorama" }
        PlaceStageSession.debugLookAround = lines.any { it.trim() == "place-look" }
        TerrainStageSession.debugZoom = lines.firstNotNullOfOrNull { l ->
            l.trim().split(Regex("\\s+")).takeIf { it.firstOrNull() == "full-zoom" }?.getOrNull(1)?.toFloatOrNull()
        }
        TerrainStageSession.debugEyes = lines.firstNotNullOfOrNull { l ->
            val parts = l.trim().split(Regex("\\s+"))
            if (parts.firstOrNull() != "full-eyes") null
            else parts.getOrNull(1)?.toFloatOrNull()?.let { it to (parts.getOrNull(2)?.toFloatOrNull() ?: 0f) }
        }
        PlaceStageSession.debugEyes = lines.firstNotNullOfOrNull { l ->
            val parts = l.trim().split(Regex("\\s+"))
            if (parts.firstOrNull() != "place-eyes") null
            else parts.getOrNull(1)?.toFloatOrNull()?.let { it to (parts.getOrNull(2)?.toFloatOrNull() ?: 0f) }
        }
        AnimClock.scale = lines.firstNotNullOfOrNull { l ->
            l.trim().split(Regex("\\s+")).takeIf { it.firstOrNull() == "timescale" }?.getOrNull(1)?.toFloatOrNull()
        }?.coerceIn(1f, 50f) ?: 1f
        val passport = PreferencesPassportRepository(app.getSharedPreferences("passport", Context.MODE_PRIVATE))
        // `passport-reset`: start the demo with an empty passport.
        if (lines.any { it.trim() == "passport-reset" }) passport.clear()
        return ExploreViewModel(
            LoadCatalogueUseCase(repository),
            HikeProgressUseCase(),
            passport = passport,
            startupEvents = lines.mapNotNull(::parseDebugEvent),
        ) as T
    }

    companion object {
        /**
         * Debug and staging builds only: events replayed after launch, one per line, so emulator
         * states can be captured without spatial input, e.g.
         * `adb shell run-as com.ambientintent.olymp sh -c 'printf "rotate 1\nexplore\n" > files/debug_launch'`.
         * Commands: `country switzerland|china`, `rotate <steps>`, `front <index>`, `explore`,
         * `progress <0..1>`, `waypoint <index>`, `style aerial|terrain`, `rotate-map <degrees>`, `play`, `plan`, `depart <steps>`, `place <milestone>`, `tap-explore` (with the morph), `wait <ms>`, `back`, `close-plan`, `hide-place`,
         * `story`, `chapter <index>`, `story-play`, `story-exit`; `place-look` looks around each place scene;
         * `place-eyes <metres> [degrees]` stands each place scene at that head height and heading;
         * `full-space`, `close-full-space` open and close the map in full space, `full-zoom <factor>`
         * and `full-eyes <metres> [degrees]` set its zoom and the head it is placed for.
         */
        const val DEBUG_SCRIPT = "debug_launch"

        internal fun parseDebugEvent(line: String): ExploreEvent? {
            val parts = line.trim().split(Regex("\\s+"))
            val arg = parts.getOrNull(1)
            return when (parts.firstOrNull()) {
                "country" -> Country.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }
                    ?.let { ExploreEvent.SelectCountry(it) }
                "rotate" -> arg?.toIntOrNull()?.let { ExploreEvent.RotateBy(it) }
                "front" -> arg?.toIntOrNull()?.let { ExploreEvent.BringToFront(it) }
                "explore" -> ExploreEvent.ExploreFront
                "tap-explore" -> ExploreEvent.RequestExplore
                "wait" -> arg?.toLongOrNull()?.let { ExploreEvent.Wait(it) }
                "hide-place" -> ExploreEvent.HidePlace
                "full-space" -> ExploreEvent.ShowFullSpace(true)
                "close-full-space" -> ExploreEvent.ShowFullSpace(false)
                "back" -> ExploreEvent.BackToCarousel
                "close-plan" -> ExploreEvent.ShowPlan(false)
                "progress" -> arg?.toFloatOrNull()?.let { ExploreEvent.SetProgress(it) }
                "waypoint" -> arg?.toIntOrNull()?.let { ExploreEvent.SelectWaypoint(it) }
                "rotate-map" -> arg?.toFloatOrNull()?.let { ExploreEvent.RotateMap(it) }
                "play" -> ExploreEvent.TogglePlay
                "passport" -> ExploreEvent.ShowPassport(true)
                "plan" -> ExploreEvent.ShowPlan(true)
                "picture" -> ExploreEvent.ShowPicture(true)
                "close-picture" -> ExploreEvent.ShowPicture(false)
                "place" -> arg?.toIntOrNull()?.let { ExploreEvent.ShowPlace(it) }
                "depart" -> arg?.toIntOrNull()?.let { ExploreEvent.StepDeparture(it) }
                "story" -> ExploreEvent.StartStory
                "chapter" -> arg?.toIntOrNull()?.let { ExploreEvent.StoryGoTo(it) }
                "story-play" -> ExploreEvent.StoryTogglePlay
                "story-exit" -> ExploreEvent.ExitStory
                "style" -> MapStyleId.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }
                    ?.let { ExploreEvent.SelectMapStyle(it) }
                else -> null
            }
        }
    }
}

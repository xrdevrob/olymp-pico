package com.ambientintent.olymp.ui.explore

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.ambientintent.olymp.BuildConfig
import com.ambientintent.olymp.data.audio.MediaNarrationPlayer
import com.ambientintent.olymp.data.repository.AssetCatalogueRepository
import com.ambientintent.olymp.data.repository.AssetNarrationRepository
import com.ambientintent.olymp.domain.usecase.NarrationUseCase
import com.ambientintent.olymp.data.repository.NoWeatherRepository
import com.ambientintent.olymp.data.repository.OpenMeteoWeatherRepository
import com.ambientintent.olymp.data.repository.PreferencesPassportRepository
import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.NarrationLanguage
import com.ambientintent.olymp.domain.model.WeatherKind
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase
import com.ambientintent.olymp.domain.usecase.LoadCatalogueUseCase
import com.ambientintent.olymp.ui.explore.components.AnimClock
import com.ambientintent.olymp.ui.explore.components.SunClock
import com.ambientintent.olymp.ui.place.PlaceStageSession
import java.io.File

/**
 * Keeps one [ExploreViewModel] for the whole app: the volume and the place Stage run in their own
 * activities, and pass [ExploreViewModelFactory.Shared] as the owner so they share one state.
 */
class ExploreViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    object Shared : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }


    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val app = context.applicationContext
        val assetRepository = AssetCatalogueRepository {
            app.assets.open("catalogue.json").bufferedReader().use { it.readText() }
        }
        // `perf-log`: time the catalogue's load, and on which thread it ran.
        val repository = object : com.ambientintent.olymp.data.repository.CatalogueRepository {
            override suspend fun load(): List<com.ambientintent.olymp.domain.model.CountryCatalogue> {
                val t0 = System.nanoTime()
                return assetRepository.load().also {
                    com.ambientintent.olymp.ui.explore.components.PerfMarks.mark(
                        "catalogue loaded in ${(System.nanoTime() - t0) / 1_000_000}ms",
                    )
                }
            }
        }
        val script = if (BuildConfig.LAUNCH_SCRIPTS) File(app.filesDir, DEBUG_SCRIPT) else null
        val lines = script?.takeIf { it.exists() }?.readLines().orEmpty()
        // `timescale <n>`: slow every animation (and script waits) down n times, for demo recording.
        PlaceStageSession.debugPreferPanorama = lines.any { it.trim() == "place-panorama" }
        PlaceStageSession.debugLookAround = lines.any { it.trim() == "place-look" || it.trim().startsWith("place-pan ") }
        PlaceStageSession.debugPan = lines.firstNotNullOfOrNull { l ->
            val parts = l.trim().split(Regex("\\s+"))
            if (parts.firstOrNull() != "place-pan") null
            else parts.getOrNull(1)?.toFloatOrNull()?.let { d -> d to (parts.getOrNull(2)?.toIntOrNull() ?: 30_000) }
        }
        PlaceStageSession.debugEyes = lines.firstNotNullOfOrNull { l ->
            val parts = l.trim().split(Regex("\\s+"))
            if (parts.firstOrNull() != "place-eyes") null
            else parts.getOrNull(1)?.toFloatOrNull()?.let { it to (parts.getOrNull(2)?.toFloatOrNull() ?: 0f) }
        }
        // `perf-log`: log the 3D motion loops' frame rate and main-thread time (tag OlympPerf).
        com.ambientintent.olymp.ui.explore.components.PerfMeter.enabled = lines.any { it.trim() == "perf-log" }
        if (com.ambientintent.olymp.ui.explore.components.PerfMeter.enabled) {
            com.ambientintent.olymp.ui.explore.components.perfFile = File(app.filesDir, "perf.log").apply { delete() }
        }
        com.ambientintent.olymp.ui.explore.components.PerfMarks.mark("view model")
        AnimClock.scale = lines.firstNotNullOfOrNull { l ->
            l.trim().split(Regex("\\s+")).takeIf { it.firstOrNull() == "timescale" }?.getOrNull(1)?.toFloatOrNull()
        }?.coerceIn(1f, 50f) ?: 1f
        // `sun-time 2026-11-07T15:40:00Z`: draw the daylight of that instant (to record dusk or night).
        SunClock.fixed = lines.firstNotNullOfOrNull { l ->
            l.trim().split(Regex("\\s+")).takeIf { it.firstOrNull() == "sun-time" }?.getOrNull(1)
                ?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() }
        }
        // `compact`: lay out the bars as in a narrow volume (the emulator cannot resize the volume).
        debugCompact = lines.any { it.trim() == "compact" }
        val passport = PreferencesPassportRepository(app.getSharedPreferences("passport", Context.MODE_PRIVATE))
        // `passport-reset`: start the demo with an empty passport.
        if (lines.any { it.trim() == "passport-reset" }) passport.clear()
        return ExploreViewModel(
            LoadCatalogueUseCase(repository),
            HikeProgressUseCase(),
            passport = passport,
            startupEvents = lines.mapNotNull(::parseDebugEvent),
            // `weather-offline`: no live weather (demos that should show each hike's usual weather).
            weatherNow = if (lines.any { it.trim() == "weather-offline" }) NoWeatherRepository else OpenMeteoWeatherRepository(),
            narration = NarrationUseCase(AssetNarrationRepository { folder -> runCatching { app.assets.list(folder) }.getOrNull() }),
            narrator = MediaNarrationPlayer(app),
        ) as T
    }

    companion object {
        /**
         * Debug and staging builds only: events replayed after launch, one per line, so emulator
         * states can be captured without spatial input, e.g.
         * `adb shell run-as com.ambientintent.olymp sh -c 'printf "rotate 1\nexplore\n" > files/debug_launch'`.
         * Commands: `country switzerland|china|japan`, `rotate <steps>`, `front <index>`, `explore`,
         * `progress <0..1>`, `walk` (starts or pauses the walk), `waypoint <index>`, `style aerial|terrain`, `rotate-map <degrees>`, `time <hours ahead>`, `place <milestone>`, `tap-explore` (with the morph), `wait <ms>`, `back`, `hide-place`,
         * `story`, `chapter <index>`, `story-exit`; `place-look` looks around each place scene;
         * `zoom <factor>` zooms the diorama by that factor, `zoom-reset` back to the whole landscape;
         * `place-eyes <metres> [degrees]` stands each place scene at that head height and heading;
         * `landscape-failed` shows the hike's unavailable screen; `compact` lays the bars out narrow.
         * `narrate` plays or pauses the narration, `narrate-stop` stops it, `narrate-auto on|off`
         * turns auto-advance on or off, `narrate-lang en|zh` narrates in that language.
         */
        const val DEBUG_SCRIPT = "debug_launch"

        /** Debug launch script `compact`: the bars take their narrow-volume layout. */
        @Volatile
        internal var debugCompact = false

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
                "zoom" -> arg?.toFloatOrNull()?.let { ExploreEvent.ZoomMap(it) }
                "zoom-reset" -> ExploreEvent.ResetMapZoom
                "landscape-failed" -> ExploreEvent.LandscapeFailed
                "time" -> arg?.toIntOrNull()?.let { ExploreEvent.SetViewHours(it) }
                "tab" -> HikeTab.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }?.let { ExploreEvent.SelectTab(it) }
                "back" -> ExploreEvent.BackToCarousel
                "progress" -> arg?.toFloatOrNull()?.let { ExploreEvent.SetProgress(it) }
                "walk" -> ExploreEvent.ToggleWalk
                "waypoint" -> arg?.toIntOrNull()?.let { ExploreEvent.SelectWaypoint(it) }
                "rotate-map" -> arg?.toFloatOrNull()?.let { ExploreEvent.RotateMap(it) }
                "picture" -> ExploreEvent.ShowPicture(true)
                "close-picture" -> ExploreEvent.ShowPicture(false)
                "place" -> arg?.toIntOrNull()?.let { ExploreEvent.ShowPlace(it) }
                "story" -> ExploreEvent.StartStory
                "chapter" -> arg?.toIntOrNull()?.let { ExploreEvent.StoryGoTo(it) }
                "story-exit" -> ExploreEvent.ExitStory
                "narrate" -> ExploreEvent.ToggleNarration
                "narrate-stop" -> ExploreEvent.StopNarration
                "narrate-auto" -> ExploreEvent.SetNarrationAutoAdvance(arg != "off")
                "narrate-lang" -> ExploreEvent.SetNarrationLanguage(NarrationLanguage.of(arg == "zh"))
                "weather" -> if (arg == "now") ExploreEvent.SelectWeather(null)
                    else WeatherKind.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }?.let { ExploreEvent.SelectWeather(it) }
                "style" -> MapStyleId.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }
                    ?.let { ExploreEvent.SelectMapStyle(it) }
                else -> null
            }
        }
    }
}

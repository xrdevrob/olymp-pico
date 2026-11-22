package com.ambientintent.olymp.ui.explore

import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.CountryCatalogue
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.ModelPoint
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.model.NarrationLanguage
import com.ambientintent.olymp.domain.model.WeatherKind
import com.ambientintent.olymp.domain.model.LiveWeather
import com.ambientintent.olymp.domain.model.Forecast
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase

/** What the hike's ornament shows, picked in the side tab bar: one feature at a time. */
enum class HikeTab { Trail, Weather, History }

sealed interface ExploreMode {
    data object Carousel : ExploreMode
    data class Hike(val mountainId: String) : ExploreMode
    /** The landscape model failed to load. */
    data class Unavailable(val mountainId: String) : ExploreMode
}

/** Most the diorama zooms in: a quarter of the landscape across. */
const val MAP_ZOOM_MAX = 4f
/** The time slider reaches this many hours ahead of now. */
const val VIEW_HOURS_MAX = 48

data class ExploreUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val catalogues: List<CountryCatalogue> = emptyList(),
    val country: Country = Country.Switzerland,
    /** Unbounded item steps; the front item is `rotation mod count`. */
    val rotation: Int = 0,
    val mode: ExploreMode = ExploreMode.Carousel,
    val progress: HikeProgressUseCase.Progress? = null,
    /** Index into the active hike's milestones whose popover is open. */
    val selectedWaypoint: Int? = null,
    /** The map style the user picked; hikes without it fall back to their default. */
    // Stylized terrain by default; satellite (aerial photo) is the alternative where available.
    val mapStyle: MapStyleId? = MapStyleId.Terrain,
    /** Map rotation about the vertical axis in degrees, clockwise seen from above; 0 = north away from the viewer. */
    val mapRotationDeg: Float = 0f,
    /** Zoom into the diorama (1 = the whole landscape, up to [MAP_ZOOM_MAX]), centred on the hiker. */
    val mapZoom: Float = 1f,
    /** Weather forced over the map by a debug launch script (`weather rain`); null shows the weather now. */
    val weather: WeatherKind? = null,
    /** Weather now and hour by hour ahead at trailheads, by hike id, fetched as each hike is explored. */
    val liveWeather: Map<String, Forecast> = emptyMap(),
    /** The hour the map shows (time slider, epoch ms, on the hour); null is now. Light and weather follow it. */
    val viewTimeMs: Long? = null,
    /** The hike ornament's tab (Trail or Weather; History is [story] being open, see [shownTab]). */
    val hikeTab: HikeTab = HikeTab.Trail,
    /** A timeline's event card shows its picture large; it stays large while stepping through events. */
    val pictureOpen: Boolean = false,
    /** Summit passport: mountains whose hike was walked to the finish (Play the hike). */
    val summited: Set<String> = emptySet(),
    /** Mountains whose story has been heard to the end: they open on their trail, not their history. */
    val storiesHeard: Set<String> = emptySet(),
    /** A hike has been opened before; until then the carousel bar says how. */
    val explored: Boolean = true,
    /** The hiker is walking up the trail on its own (the strip's walk control). */
    val walking: Boolean = false,
    /** Play the hike reached the finish: its popover celebrates, and counts down to its scene. */
    val arrival: Arrival? = null,
    /** Milestone index whose photoreal 3D place view is shown over the map. */
    val revealedPlace: Int? = null,
    /** Explore was asked for: the carousel plays its morph, then sends [ExploreEvent.ExploreFront]. */
    val exploreRequested: Boolean = false,
    /** Story mode on the explored hike; null while the hike view shows the trail. */
    val story: StoryUiState? = null,
    /** The language stories are narrated in: the one the app shows (reported by the UI). */
    val narrationLanguage: NarrationLanguage = NarrationLanguage.English,
    /** When a chapter's clip ends, the story moves on to the next chapter and narrates it. */
    val narrationAutoAdvance: Boolean = true,
) {
    val mountains: List<Mountain>
        get() = catalogues.firstOrNull { it.country == country }?.mountains.orEmpty()

    val frontMountain: Mountain?
        get() = mountains.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(rotation, it.size)] }

    val frontIndex: Int
        get() = if (mountains.isEmpty()) 0 else Math.floorMod(rotation, mountains.size)

    /** The mountain in focus: the hike being explored, else the carousel's front. */
    val focusedMountain: Mountain?
        get() = if (mode == ExploreMode.Carousel) frontMountain else activeMountain

    /** The weather now at the explored hike's trailhead, once fetched. */
    val activeForecast: Forecast?
        get() = activeMountain?.hike?.id?.let { liveWeather[it] }

    /** The tab the hike ornament shows: History while a story or timeline is open, else [hikeTab]. */
    val shownTab: HikeTab
        get() = if (story != null) HikeTab.History else hikeTab

    /** The weather at the trailhead at the time shown ([viewTimeMs], or now); null until known, or offline. */
    val shownReading: LiveWeather?
        get() = activeForecast?.let { f -> viewTimeMs?.let(f::at) ?: f.current }

    /** Weather over the explored hike's terrain at the time shown; nothing until it is known (or offline). */
    val shownWeather: WeatherKind
        get() = weather ?: shownReading?.kind ?: WeatherKind.Clear

    val activeMountain: Mountain?
        get() {
            val id = when (val m = mode) {
                is ExploreMode.Hike -> m.mountainId
                is ExploreMode.Unavailable -> m.mountainId
                ExploreMode.Carousel -> return null
            }
            return mountains.firstOrNull { it.id == id }
        }
}

data class StoryUiState(
    /** Chapter being told (index into the story's chapters). */
    val chapter: Int,
    /** The party's place along the story route (0..1); travels towards the chapter's `at`. */
    val fraction: Float,
    val position: ModelPoint?,
    /** The story has been followed to its last chapter: the bar points on to the trail and its stamp. */
    val ended: Boolean = false,
    /** The chapter shown has a narration clip in the narration language (the play control shows). */
    val narrated: Boolean = false,
    /** Narration is playing (or about to start the next chapter's clip). */
    val narrating: Boolean = false,
)

/**
 * The state the screen is composed from: all of it but the story party's place along its route,
 * which moves every frame while a chapter's travel runs (60 updates a second) and is read only by
 * the 3D map, on its own frames. Without it, a chapter's travel would recompose the whole screen
 * every frame for nothing. The map's rotation and zoom are left out too: a hand turning or pinching
 * the map hands them on every 120 ms, the map reads them on its frames, and the compass needle reads
 * the rotation as it draws.
 */
fun ExploreUiState.forComposition(): ExploreUiState {
    val told = story
    val still = told == null || (told.fraction == 0f && told.position == null)
    if (still && mapRotationDeg == 0f && mapZoom == 1f) return this
    return copy(
        story = if (still) told else told?.copy(fraction = 0f, position = null),
        mapRotationDeg = 0f,
        // The map reads the exact zoom live; the zoom buttons only need whether it can go in or out.
        mapZoom = when {
            mapZoom <= 1f -> 1f
            mapZoom >= MAP_ZOOM_MAX -> MAP_ZOOM_MAX
            else -> (1f + MAP_ZOOM_MAX) / 2f
        },
    )
}

/** The summit moment: the hiker has reached the finish milestone ([finish] is its index). */
data class Arrival(
    val finish: Int,
    /** The passport after this arrival: stamps out of all summits, and whether this one is new. */
    val stamped: Int = 0,
    val total: Int = 0,
    val newStamp: Boolean = false,
)

sealed interface ExploreEvent {
    data class SelectCountry(val country: Country) : ExploreEvent
    /** Rotate by whole items, e.g. ±1 from a swipe. */
    data class RotateBy(val steps: Int) : ExploreEvent
    /** Bring a tapped mountain to the front along the shortest path. */
    data class BringToFront(val index: Int) : ExploreEvent
    /** A tap on a carousel item: explores the front item, otherwise rotates to it. */
    data object ExploreFront : ExploreEvent
    /** Start the puck-to-map morph for the front mountain (Explore button, tap on the front puck). */
    data object RequestExplore : ExploreEvent
    /** A scripted pause between replayed debug events (debug/staging launch scripts only). */
    data class Wait(val millis: Long) : ExploreEvent
    data object BackToCarousel : ExploreEvent
    data class SetProgress(val fraction: Float) : ExploreEvent
    /** Walks the hiker up the trail on its own (from the start again once at the finish), or stops. */
    data object ToggleWalk : ExploreEvent
    data class JumpToMilestone(val index: Int) : ExploreEvent
    data class SelectWaypoint(val index: Int) : ExploreEvent
    data object DismissWaypoint : ExploreEvent
    data object LandscapeFailed : ExploreEvent
    data class SelectMapStyle(val style: MapStyleId) : ExploreEvent
    data class RotateMap(val deltaDeg: Float) : ExploreEvent
    data object ResetMapNorth : ExploreEvent
    /** Zoom the diorama by [factor] (a pinch, or a zoom button's step); clamped to 1..[MAP_ZOOM_MAX]. */
    data class ZoomMap(val factor: Float) : ExploreEvent
    data object ResetMapZoom : ExploreEvent
    /** Show [tab] in the hike ornament (History opens the story or timeline; the others close it). */
    data class SelectTab(val tab: HikeTab) : ExploreEvent
    /** Debug launch scripts only: force [kind] of weather over the map (to record each one); null shows the weather now. */
    data class SelectWeather(val kind: WeatherKind?) : ExploreEvent
    /** Show the map [hours] ahead of now (0..[VIEW_HOURS_MAX], on the hour; 0 is now): its light and forecast weather. */
    data class SetViewHours(val hours: Int) : ExploreEvent
    data class ShowPicture(val open: Boolean) : ExploreEvent
    data class ShowPlace(val index: Int) : ExploreEvent
    data object HidePlace : ExploreEvent
    data object Retry : ExploreEvent
    /** Open the explored hike's story at its first chapter. */
    data object StartStory : ExploreEvent
    data class StoryGoTo(val chapter: Int) : ExploreEvent
    data object ExitStory : ExploreEvent
    /** Play or pause the narration of the chapter shown. */
    data object ToggleNarration : ExploreEvent
    /** Stop narrating (the app went to the background). */
    data object StopNarration : ExploreEvent
    data class SetNarrationAutoAdvance(val on: Boolean) : ExploreEvent
    /** The language the app shows, which narration follows. */
    data class SetNarrationLanguage(val language: NarrationLanguage) : ExploreEvent
}

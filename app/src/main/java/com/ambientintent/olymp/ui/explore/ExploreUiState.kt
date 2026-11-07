package com.ambientintent.olymp.ui.explore

import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.CountryCatalogue
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.ModelPoint
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.model.WeatherKind
import com.ambientintent.olymp.domain.usecase.HikePlanUseCase
import com.ambientintent.olymp.domain.usecase.HikeProgressUseCase

sealed interface ExploreMode {
    data object Carousel : ExploreMode
    data class Hike(val mountainId: String) : ExploreMode
    /** The landscape model failed to load. */
    data class Unavailable(val mountainId: String) : ExploreMode
}

/** Most the diorama zooms in: a quarter of the landscape across. */
const val MAP_ZOOM_MAX = 4f
/** Each zoom button press. */
const val MAP_ZOOM_STEP = 1.5f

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
    /** Weather the viewer picked for the explored hike; null shows the hike's usual weather ([shownWeather]). */
    val weather: WeatherKind? = null,
    /** "Play the hike" is running. */
    val playing: Boolean = false,
    /** Planned departure, minutes after midnight in the trailhead's time zone. */
    val departureMinutes: Int = HikePlanUseCase.DEFAULT_DEPARTURE_MIN,
    /** Plan for [focusedMountain]'s hike at [departureMinutes]. */
    val plan: HikePlanUseCase.Plan? = null,
    /** The plan sheet (waypoints, start time vs sunset, field guide) is open over the volume. */
    val planOpen: Boolean = false,
    /** A timeline's event card shows its picture large; it stays large while stepping through events. */
    val pictureOpen: Boolean = false,
    /** Summit passport: mountains whose hike was walked to the finish (Play the hike). */
    val summited: Set<String> = emptySet(),
    val passportOpen: Boolean = false,
    /** Play the hike reached the finish: its popover celebrates, and counts down to its scene. */
    val arrival: Arrival? = null,
    /** Milestone index whose photoreal 3D place view is shown over the map. */
    val revealedPlace: Int? = null,
    /** Explore was asked for: the carousel plays its morph, then sends [ExploreEvent.ExploreFront]. */
    val exploreRequested: Boolean = false,
    /** Story mode on the explored hike; null while the hike view shows the trail. */
    val story: StoryUiState? = null,
) {
    val mountains: List<Mountain>
        get() = catalogues.firstOrNull { it.country == country }?.mountains.orEmpty()

    val frontMountain: Mountain?
        get() = mountains.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(rotation, it.size)] }

    val frontIndex: Int
        get() = if (mountains.isEmpty()) 0 else Math.floorMod(rotation, mountains.size)

    /** The mountain the planner window shows: the hike being explored, else the carousel's front. */
    val focusedMountain: Mountain?
        get() = if (mode == ExploreMode.Carousel) frontMountain else activeMountain

    /** Weather over the explored hike's terrain: the viewer's pick, else the trail's usual weather. */
    val shownWeather: WeatherKind
        get() = weather ?: activeMountain?.hike?.weather?.typical ?: WeatherKind.Clear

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
    /** Play advances to the next chapter by itself once this one has been read. */
    val playing: Boolean = false,
    /** Set once the story has been followed to its last chapter, which stamps the summit passport. */
    val stamp: Arrival? = null,
)

/**
 * The summit moment. [finish] is the finish milestone's index; [secondsLeft] counts down to opening
 * its place scene around the viewer, null once the viewer chose to stay (or the finish has no scene).
 */
data class Arrival(
    val finish: Int,
    val secondsLeft: Int?,
    /** The passport after this arrival: stamps out of all summits, and whether this one is new. */
    val stamped: Int = 0,
    val total: Int = 0,
    val newStamp: Boolean = false,
)

sealed interface ExploreEvent {
    /** Arrival: stop the countdown and stay on the map. */
    data object StayOnMap : ExploreEvent
    data class ShowPassport(val open: Boolean) : ExploreEvent
    data class SelectCountry(val country: Country) : ExploreEvent
    /** Rotate by whole items, e.g. ±1 from a swipe. */
    data class RotateBy(val steps: Int) : ExploreEvent
    /** Bring a tapped mountain to the front along the shortest path. */
    data class BringToFront(val index: Int) : ExploreEvent
    /** A tap on a carousel item: explores the front item, otherwise rotates to it. */
    data class TapItem(val index: Int) : ExploreEvent
    data object ExploreFront : ExploreEvent
    /** Start the puck-to-map morph for the front mountain (Explore button, tap on the front puck). */
    data object RequestExplore : ExploreEvent
    /** A scripted pause between replayed debug events (debug/staging launch scripts only). */
    data class Wait(val millis: Long) : ExploreEvent
    data object BackToCarousel : ExploreEvent
    data class SetProgress(val fraction: Float) : ExploreEvent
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
    /** Show [kind] of weather over the explored hike's terrain. */
    data class SelectWeather(val kind: WeatherKind) : ExploreEvent
    data object TogglePlay : ExploreEvent
    /** Move the planned departure by whole steps of [HikePlanUseCase.DEPARTURE_STEP_MIN]. */
    data class StepDeparture(val steps: Int) : ExploreEvent
    data class ShowPlan(val open: Boolean) : ExploreEvent
    data class ShowPicture(val open: Boolean) : ExploreEvent
    data class ShowPlace(val index: Int) : ExploreEvent
    data object HidePlace : ExploreEvent
    data object Retry : ExploreEvent
    /** Open the explored hike's story at its first chapter. */
    data object StartStory : ExploreEvent
    data class StoryGoTo(val chapter: Int) : ExploreEvent
    data class StoryStep(val steps: Int) : ExploreEvent
    data object StoryTogglePlay : ExploreEvent
    data object ExitStory : ExploreEvent
}

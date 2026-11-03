package com.ambientintent.olymp.domain.model

enum class Country { Switzerland, China, Japan }

/** Copy that ships in both supported languages. */
data class LocalizedText(val en: String, val zh: String) {
    fun resolve(chinese: Boolean): String = if (chinese) zh else en
}

data class CountryCatalogue(
    val country: Country,
    val name: LocalizedText,
    val mountains: List<Mountain>,
)

data class Mountain(
    val id: String,
    val name: LocalizedText,
    val region: LocalizedText,
    val summitM: Int,
    /** Null while the mountain's terrain is still in preparation. */
    val hike: Hike?,
    /** Shown for mountains without terrain yet. */
    val plannedHike: LocalizedText?,
) {
    val isAvailable: Boolean get() = hike != null
}

data class Hike(
    val id: String,
    val name: LocalizedText,
    val summaryEn: String,
    val routeType: LocalizedText,
    val distanceKm: Double,
    val ascentM: Int,
    val descentM: Int,
    /** Available map styles; the first is the default. */
    val styles: List<MapStyle>,
    /** Landscape model bounding box in metres: x (width), y (height), z (depth). */
    val landscapeSizeM: List<Float>,
    /** Carousel puck bounding box in metres: x (diameter), y (height), z (diameter). */
    val puckSizeM: List<Float>,
    val milestones: List<Milestone>,
    val profile: List<ProfilePoint>,
    /** Trail samples inside the landscape model, normalized to its bounding box. */
    val route: List<ModelPoint>,
    /** Geographic north as a unit vector (x, z) in the landscape model's horizontal plane. */
    val northX: Float,
    val northZ: Float,
    /** Route start, WGS-84. */
    val startLat: Double = 0.0,
    val startLon: Double = 0.0,
    /** IANA time zone of the trailhead, e.g. "Europe/Zurich". */
    val timeZone: String = "UTC",
    val facts: HikeFacts? = null,
    /** A historic event told on this hike's landscape (Story mode), if there is one. */
    val story: Story? = null,
    /** Soundscape on the map and in the place scenes; null for a silent hike. */
    val ambience: Ambience? = null,
    /** What to know about the mountain, in the planner window; null when there is no guide yet. */
    val guide: Guide? = null,
)

/** A field guide: short sections, each linked to the story chapter it belongs to, if any. */
data class Guide(val sections: List<GuideSection>, val sources: List<String>)

data class GuideSection(
    val id: String,
    val title: LocalizedText,
    /** The story chapter this section belongs to (index into [Story.chapters]), or null. */
    val chapter: Int?,
    val body: LocalizedText,
    val facts: List<GuideFact>,
)

data class GuideFact(val label: LocalizedText, val value: LocalizedText)

/**
 * A historic event played out on a hike's landscape: a party moves along [route] (model points,
 * evenly spaced by distance) and stops at each chapter; pins and lines appear from a chapter on.
 */
data class Story(
    val id: String,
    val title: LocalizedText,
    val route: List<ModelPoint>,
    val chapters: List<StoryChapter>,
    val pins: List<StoryPin>,
    val lines: List<StoryLine>,
    /** Where the retelling comes from, shown under each chapter. */
    val credit: LocalizedText,
    val sources: List<String>,
    /** A timeline: the mountain's history as dated events, scrubbed by year, rather than one event. */
    val timeline: Boolean = false,
)

data class StoryChapter(
    val time: LocalizedText,
    val title: LocalizedText,
    val body: LocalizedText,
    /** Where the party stands during this chapter: 0..1 along [Story.route]. */
    val at: Float,
    /** Timeline events: the year, for the scrubber, and the place on the map the event happened. */
    val year: Int? = null,
    val focus: ModelPoint? = null,
    /** A picture of the event, and one of the same view today (then and now). */
    val image: HistoryImage? = null,
    val now: HistoryImage? = null,
    /** A milestone whose place scene shows how it looks today. */
    val place: Int? = null,
    /** The last stop, today: it leads on to the hike itself. */
    val today: Boolean = false,
)

/** A historic picture bundled with the app, with its credit (all are free to reuse with attribution). */
data class HistoryImage(
    val asset: String,
    val caption: LocalizedText,
    val author: String,
    val license: String,
    val url: String,
)

enum class StoryPinKind { Place, Loss }

data class StoryPin(val kind: StoryPinKind, val name: LocalizedText, val fromChapter: Int, val model: ModelPoint)

/** An extra path drawn from [fromChapter] on: a climbing route, or a fall ([loss]). */
data class StoryLine(val fromChapter: Int, val model: List<ModelPoint>, val loss: Boolean = true)

/** Practical facts for planning; optional texts are null when they do not apply. */
data class HikeFacts(
    /** SAC hiking scale, "T1" (easy) to "T6" (very difficult alpine). */
    val difficulty: String,
    /** Months (1–12) when the route is normally open and snow-free. */
    val bestMonths: Set<Int>,
    val access: LocalizedText,
    val lift: LocalizedText?,
    val stops: LocalizedText?,
    val note: LocalizedText?,
)

enum class MapStyleId { Aerial, Terrain }

/** One rendering of a hike: puck and landscape models with the data attribution they need. */
data class MapStyle(
    val id: MapStyleId,
    val puckAsset: String,
    val landscapeAsset: String,
    val attribution: String,
)

/** The style to show: [preferred] when this hike has it, otherwise the hike's default. */
fun Hike.style(preferred: MapStyleId?): MapStyle = styles.firstOrNull { it.id == preferred } ?: styles.first()

enum class MilestoneKind { Start, Waypoint, Finish }

data class Milestone(
    val kind: MilestoneKind,
    val name: LocalizedText,
    val distanceKm: Double,
    val elevationM: Int?,
    /** Position inside the landscape model, normalized to its bounding box. */
    val model: ModelPoint,
    /** Optional photoreal 3D view of this place, revealed when the hiker arrives. */
    val splat: PlaceSplat? = null,
)

/**
 * A Gaussian splat made from a photo of the place ([asset]), with the photo's credit.
 * [cameraPosition] and [cameraForward] (scene units, y up) and [metresPerUnit] place the viewer
 * where the photo was taken, at life size.
 */
data class PlaceSplat(
    val asset: String,
    val format: String,
    val credit: PhotoCredit,
    val cameraPosition: List<Float>,
    val cameraForward: List<Float>,
    val metresPerUnit: Float,
    /** Sphere around the photo's camera continuing the photo into sky and ground; replaces the room. */
    val dome: String? = null,
    /** The photo's own place, when it is not the milestone's (shown in the place view instead). */
    val name: LocalizedText? = null,
)

data class PhotoCredit(val title: String, val author: String, val license: String, val url: String)

/** 0..1 along each axis of a model's bounding box (y up, z toward the viewer's front edge). */
data class ModelPoint(val x: Float, val y: Float, val z: Float)

data class ProfilePoint(val distanceKm: Double, val elevationM: Int)

/** A hike's soundscape: a quiet [bed] over the whole map, and [accents] anchored to waypoints. */
data class Ambience(val bed: String, val accents: List<SoundAccent>)

/** A sound heard from a waypoint on the map ([milestone] index), and around the viewer in its place scene. */
data class SoundAccent(val asset: String, val milestone: Int)

/** A field recording's credit (Wikimedia Commons). */
data class SoundCredit(val asset: String, val what: String, val author: String, val license: String, val url: String)

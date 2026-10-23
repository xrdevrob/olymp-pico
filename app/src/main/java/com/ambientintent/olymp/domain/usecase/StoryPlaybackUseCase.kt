package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.ModelPoint
import com.ambientintent.olymp.domain.model.Story
import com.ambientintent.olymp.domain.model.StoryChapter
import kotlin.math.abs

/** Story mode: where the party is, how long it takes between chapters, and how long each one reads. */
class StoryPlaybackUseCase {

    fun positionAt(story: Story, fraction: Float): ModelPoint? = routePositionAt(story.route, fraction)

    /** Travel time between two points of the story route: the whole route in about 40 s, each leg 1.5–6 s. */
    fun travelMs(fromFraction: Float, toFraction: Float): Long =
        (abs(toFraction - fromFraction) * FULL_ROUTE_MS).toLong().coerceIn(MIN_TRAVEL_MS, MAX_TRAVEL_MS)

    /** How long Play stays on a chapter: time to read it at a relaxed pace, 8–20 s. */
    fun readMs(chapter: StoryChapter): Long =
        (chapter.body.en.length * MS_PER_CHARACTER).coerceIn(MIN_READ_MS, MAX_READ_MS)

    /** Smooth start and stop, so the party sets off and arrives rather than jumping. */
    fun ease(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
    }

    companion object {
        private const val FULL_ROUTE_MS = 40_000f
        private const val MIN_TRAVEL_MS = 1_500L
        private const val MAX_TRAVEL_MS = 6_000L
        private const val MS_PER_CHARACTER = 45L
        private const val MIN_READ_MS = 8_000L
        private const val MAX_READ_MS = 20_000L
    }
}

package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.ModelPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HikePlaybackUseCaseTest {

    private val playback = HikePlaybackUseCase()

    @Test
    fun `duration is six seconds per walking hour within bounds`() {
        assertEquals(15_900L, playback.durationMs(159)) // Hörnliweg, 2 h 39
        assertEquals(10_000L, playback.durationMs(40))
        assertEquals(30_000L, playback.durationMs(400))
    }

    @Test
    fun `hiker due north turns the map so north faces the viewer`() {
        // Model north along -z; a hiker towards -z is north of centre.
        val rotation = playback.followRotationDeg(ModelPoint(0.5f, 0f, 0.1f), northX = 0f, northZ = -1f, currentDeg = 0f)
        assertEquals(180f, kotlin.math.abs(rotation!!), 1e-3f)
    }

    @Test
    fun `hiker already in front needs no turn and the shorter way is taken`() {
        val front = playback.followRotationDeg(ModelPoint(0.5f, 0f, 0.9f), northX = 0f, northZ = -1f, currentDeg = 360f)
        assertEquals(360f, front!!, 1e-3f)
        val east = playback.followRotationDeg(ModelPoint(0.9f, 0f, 0.5f), northX = 0f, northZ = -1f, currentDeg = 0f)
        assertEquals(90f, kotlin.math.abs(east!!), 1e-3f)
    }

    @Test
    fun `positions near the centre do not steer the map`() {
        assertNull(playback.followRotationDeg(ModelPoint(0.52f, 0f, 0.48f), 0f, -1f, 0f))
    }

    @Test
    fun `a hike opens with its route facing the viewer`() {
        // Route north of centre (towards -z with north along -z): turned half way round.
        val north = listOf(ModelPoint(0.4f, 0f, 0.2f), ModelPoint(0.6f, 0f, 0.1f))
        assertEquals(180f, kotlin.math.abs(playback.openingRotationDeg(north, 0f, -1f)), 1e-3f)
        // Route in front already, or centred: north-up.
        assertEquals(0f, playback.openingRotationDeg(listOf(ModelPoint(0.5f, 0f, 0.9f)), 0f, -1f), 1e-3f)
        assertEquals(0f, playback.openingRotationDeg(listOf(ModelPoint(0.2f, 0f, 0.5f), ModelPoint(0.8f, 0f, 0.5f)), 0f, -1f), 1e-3f)
    }
}

package com.ambientintent.olymp.domain.usecase

import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.LocalizedText
import com.ambientintent.olymp.domain.model.MapStyle
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.Milestone
import com.ambientintent.olymp.domain.model.MilestoneKind
import com.ambientintent.olymp.domain.model.ModelPoint
import com.ambientintent.olymp.domain.model.ProfilePoint
import org.junit.Assert.assertEquals
import org.junit.Test

class HikeProgressUseCaseTest {

    private val useCase = HikeProgressUseCase()

    /** 4 km flat, then 2 km climbing 600 m. */
    private val hike = Hike(
        id = "test",
        name = LocalizedText("Test", "测试"),
        summaryEn = "",
        routeType = LocalizedText("Point to point", "点对点"),
        distanceKm = 6.0,
        ascentM = 600,
        descentM = 0,
        styles = listOf(MapStyle(MapStyleId.Terrain, puckAsset = "", landscapeAsset = "", attribution = "")),
        landscapeSizeM = listOf(0.5f, 0.2f, 0.5f),
        puckSizeM = listOf(0.16f, 0.1f, 0.16f),
        milestones = listOf(
            Milestone(MilestoneKind.Start, LocalizedText("A", "A"), 0.0, 1000, ModelPoint(0f, 0f, 0f)),
            Milestone(MilestoneKind.Waypoint, LocalizedText("Hut", "Hut"), 4.0, 1000, ModelPoint(0f, 0f, 0f)),
            Milestone(MilestoneKind.Finish, LocalizedText("B", "B"), 6.0, 1600, ModelPoint(0f, 0f, 0f)),
        ),
        profile = listOf(ProfilePoint(0.0, 1000), ProfilePoint(4.0, 1000), ProfilePoint(6.0, 1600)),
        route = emptyList(),
        northX = 0f,
        northZ = -1f,
    )

    @Test
    fun `total walking time uses the SAC rule on the published figures`() {
        // 6 km at 4 km/h = 90 min; 600 m up at 400 m/h = 90 min → 90 + 90 / 2.
        val start = useCase(hike, 0f)
        assertEquals(135, start.totalMinutes)
        assertEquals(135, start.remainingMinutes)
    }

    @Test
    fun `profile noise does not inflate the total`() {
        val noisy = hike.copy(
            profile = (0..60).map { ProfilePoint(it * 0.1, 1000 + if (it % 2 == 0) 0 else 40) } +
                ProfilePoint(6.0, 1600),
        )
        assertEquals(135, useCase(noisy, 0f).totalMinutes)
    }

    @Test
    fun `midway position interpolates elevation and remaining time`() {
        val p = useCase(hike, 5.0f / 6.0f) // 5 km: halfway up the climb
        assertEquals(5.0, p.distanceKm, 1e-3)
        assertEquals(1300, p.elevationM)
        assertEquals(1.0, p.remainingKm, 1e-3)
        // Effort by segment: flat 60, climb 105 (90 + 30 / 2); the last half of the climb is 52.5 of 165.
        assertEquals(43, p.remainingMinutes)
        assertEquals("Hut", p.lastMilestone?.name?.en)
    }

    @Test
    fun `fraction is clamped to the route`() {
        val p = useCase(hike, 1.5f)
        assertEquals(1f, p.fraction)
        assertEquals(0, p.remainingMinutes)
        assertEquals("B", p.lastMilestone?.name?.en)
    }

    @Test
    fun `milestone fraction maps distance onto the route`() {
        assertEquals(4f / 6f, useCase.fractionOf(hike, hike.milestones[1]), 1e-5f)
    }
}

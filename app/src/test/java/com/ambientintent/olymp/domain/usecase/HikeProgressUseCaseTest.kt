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
        milestones = listOf(
            Milestone(MilestoneKind.Start, "A", 0.0, 1000, ModelPoint(0f, 0f, 0f)),
            Milestone(MilestoneKind.Waypoint, "Hut", 4.0, 1000, ModelPoint(0f, 0f, 0f)),
            Milestone(MilestoneKind.Finish, "B", 6.0, 1600, ModelPoint(0f, 0f, 0f)),
        ),
        profile = listOf(ProfilePoint(0.0, 1000), ProfilePoint(4.0, 1000), ProfilePoint(6.0, 1600)),
        route = emptyList(),
    )

    @Test
    fun `walking time follows the Swiss hiking rule`() {
        // Flat: 4 km at 4 km/h = 60 min. Climb: 600 m at 300 m/h = 120 min, 2 km = 30 min → 120 + 15.
        val start = useCase(hike, 0f)
        assertEquals(195, start.totalMinutes)
        assertEquals(195, start.remainingMinutes)
    }

    @Test
    fun `midway position interpolates elevation and remaining time`() {
        val p = useCase(hike, 5.0f / 6.0f) // 5 km: halfway up the climb
        assertEquals(5.0, p.distanceKm, 1e-3)
        assertEquals(1300, p.elevationM)
        assertEquals(1.0, p.remainingKm, 1e-3)
        assertEquals(68, p.remainingMinutes) // 300 m → 60 min + 1 km (15 min) / 2 = 67.5
        assertEquals("Hut", p.lastMilestone?.name)
    }

    @Test
    fun `fraction is clamped to the route`() {
        val p = useCase(hike, 1.5f)
        assertEquals(1f, p.fraction)
        assertEquals(0, p.remainingMinutes)
        assertEquals("B", p.lastMilestone?.name)
    }

    @Test
    fun `milestone fraction maps distance onto the route`() {
        assertEquals(4f / 6f, useCase.fractionOf(hike, hike.milestones[1]), 1e-5f)
    }
}

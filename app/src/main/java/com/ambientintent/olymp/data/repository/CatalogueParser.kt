package com.ambientintent.olymp.data.repository

import com.ambientintent.olymp.domain.model.Country
import com.ambientintent.olymp.domain.model.CountryCatalogue
import com.ambientintent.olymp.domain.model.Hike
import com.ambientintent.olymp.domain.model.HikeFacts
import com.ambientintent.olymp.domain.model.LocalizedText
import com.ambientintent.olymp.domain.model.MapStyle
import com.ambientintent.olymp.domain.model.MapStyleId
import com.ambientintent.olymp.domain.model.Milestone
import com.ambientintent.olymp.domain.model.MilestoneKind
import com.ambientintent.olymp.domain.model.ModelPoint
import com.ambientintent.olymp.domain.model.Mountain
import com.ambientintent.olymp.domain.model.PhotoCredit
import com.ambientintent.olymp.domain.model.PlaceSplat
import com.ambientintent.olymp.domain.model.ProfilePoint
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Maps `catalogue.json` (written by tools/build_catalogue.py) to domain models. */
object CatalogueParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<CountryCatalogue> {
        val file = json.decodeFromString<CatalogueFile>(text)
        require(file.schemaVersion == 1) { "Unsupported catalogue schema ${file.schemaVersion}" }
        return file.countries.map { it.toDomain() }
    }

    @Serializable
    private data class CatalogueFile(val schemaVersion: Int, val countries: List<CountryDto>)

    @Serializable
    private data class CountryDto(
        val id: String,
        val nameEn: String,
        val nameZh: String,
        val mountains: List<MountainDto>,
    ) {
        fun toDomain() = CountryCatalogue(
            country = when (id) {
                "switzerland" -> Country.Switzerland
                "china" -> Country.China
                else -> error("Unknown country $id")
            },
            name = LocalizedText(nameEn, nameZh),
            mountains = mountains.map { it.toDomain() },
        )
    }

    @Serializable
    private data class MountainDto(
        val id: String,
        val nameEn: String,
        val nameZh: String,
        val regionEn: String,
        val regionZh: String,
        val summitM: Int,
        val plannedHikeEn: String? = null,
        val plannedHikeZh: String? = null,
        val hike: HikeDto? = null,
    ) {
        fun toDomain() = Mountain(
            id = id,
            name = LocalizedText(nameEn, nameZh),
            region = LocalizedText(regionEn, regionZh),
            summitM = summitM,
            hike = hike?.toDomain(),
            plannedHike = if (plannedHikeEn != null && plannedHikeZh != null) {
                LocalizedText(plannedHikeEn, plannedHikeZh)
            } else {
                null
            },
        )
    }

    @Serializable
    private data class HikeDto(
        val id: String,
        val nameEn: String,
        val nameZh: String,
        val summaryEn: String,
        val routeTypeEn: String,
        val routeTypeZh: String,
        val distanceKm: Double,
        val ascentM: Int,
        val descentM: Int,
        val styles: List<StyleDto>,
        val landscapeSizeM: List<Float>,
        val puckSizeM: List<Float>,
        val milestones: List<MilestoneDto>,
        val profile: List<List<Double>>,
        val routeModel: List<List<Float>>,
        val northXZ: List<Float>,
        val startLatLon: List<Double>,
        val timeZone: String,
        val facts: FactsDto,
    ) {
        fun toDomain() = Hike(
            id = id,
            name = LocalizedText(nameEn, nameZh),
            summaryEn = summaryEn,
            routeType = LocalizedText(routeTypeEn, routeTypeZh),
            distanceKm = distanceKm,
            ascentM = ascentM,
            descentM = descentM,
            styles = styles.map { it.toDomain() }.also { require(it.isNotEmpty()) { "Hike $id has no map style" } },
            landscapeSizeM = landscapeSizeM.also { require(it.size == 3) { "landscapeSizeM needs x, y, z" } },
            puckSizeM = puckSizeM.also { require(it.size == 3) { "puckSizeM needs x, y, z" } },
            milestones = milestones.map { it.toDomain() },
            profile = profile.map { ProfilePoint(it[0], it[1].toInt()) },
            route = routeModel.map { it.toModelPoint() },
            northX = northXZ[0],
            northZ = northXZ[1],
            startLat = startLatLon[0],
            startLon = startLatLon[1],
            timeZone = timeZone,
            facts = facts.toDomain(),
        )
    }

    @Serializable
    private data class FactsDto(
        val difficulty: String,
        val bestMonths: List<Int>,
        val accessEn: String,
        val accessZh: String,
        val liftEn: String? = null,
        val liftZh: String? = null,
        val stopsEn: String? = null,
        val stopsZh: String? = null,
        val noteEn: String? = null,
        val noteZh: String? = null,
    ) {
        fun toDomain() = HikeFacts(
            difficulty = difficulty.also { require(Regex("T[1-6]").matches(it)) { "Bad SAC grade $it" } },
            bestMonths = bestMonths.toSet(),
            access = LocalizedText(accessEn, accessZh),
            lift = text(liftEn, liftZh),
            stops = text(stopsEn, stopsZh),
            note = text(noteEn, noteZh),
        )

        private fun text(en: String?, zh: String?) = if (en != null && zh != null) LocalizedText(en, zh) else null
    }

    @Serializable
    private data class StyleDto(
        val id: String,
        val puckAsset: String,
        val landscapeAsset: String,
        val attribution: String,
    ) {
        fun toDomain() = MapStyle(
            id = when (id) {
                "aerial" -> MapStyleId.Aerial
                "terrain" -> MapStyleId.Terrain
                else -> error("Unknown map style $id")
            },
            puckAsset = puckAsset,
            landscapeAsset = landscapeAsset,
            attribution = attribution,
        )
    }

    @Serializable
    private data class MilestoneDto(
        val kind: String,
        val name: String,
        val nameZh: String? = null,
        val distanceKm: Double,
        val elevationM: Int? = null,
        val model: List<Float>,
        val splat: SplatDto? = null,
    ) {
        fun toDomain() = Milestone(
            kind = when (kind) {
                "start" -> MilestoneKind.Start
                "finish" -> MilestoneKind.Finish
                else -> MilestoneKind.Waypoint
            },
            name = LocalizedText(name, nameZh ?: name),
            distanceKm = distanceKm,
            elevationM = elevationM,
            model = model.toModelPoint(),
            splat = splat?.let {
                PlaceSplat(
                    asset = it.asset,
                    format = it.format,
                    credit = PhotoCredit(it.credit.title, it.credit.author, it.credit.license, it.credit.url),
                    cameraPosition = it.camera.position,
                    cameraForward = it.camera.forward,
                    metresPerUnit = it.metresPerUnit,
                    dome = it.dome,
                )
            },
        )
    }

    @Serializable
    private data class SplatDto(
        val asset: String,
        val format: String = "spz",
        val credit: CreditDto,
        val camera: CameraDto,
        val metresPerUnit: Float,
        val dome: String? = null,
    )

    @Serializable
    private data class CameraDto(val position: List<Float>, val forward: List<Float>)

    @Serializable
    private data class CreditDto(val title: String, val author: String, val license: String, val url: String)

    private fun List<Float>.toModelPoint(): ModelPoint {
        require(size == 3) { "Model point needs x, y, z" }
        return ModelPoint(this[0], this[1], this[2])
    }
}

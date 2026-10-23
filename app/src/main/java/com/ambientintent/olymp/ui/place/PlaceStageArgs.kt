package com.ambientintent.olymp.ui.place

import android.os.Bundle
import com.ambientintent.olymp.domain.model.Milestone

/** The Stage that shows a place's scene around the viewer, at life size. */
const val PLACE_STAGE_ID = "place"

/** The hike volume (AndroidManifest `pico.spatial.windowcontainer.id`), minimised while the Stage is open. */
const val MAIN_WINDOW_ID = "YourVolumetricWindowContainer"

/** What the place Stage shows; travels from the hike volume to the Stage in the open bundle. */
data class PlaceStageArgs(
    val name: String,
    val asset: String,
    val cameraPosition: FloatArray,
    val cameraForward: FloatArray,
    val metresPerUnit: Float,
    val dome: String?,
    /** [asset] is a panorama sphere (a GLB around the viewer), not a splat. */
    val panorama: Boolean,
    /** Loops played around the viewer: the hike's bed, then this place's accents. */
    val sounds: List<String>,
    val creditAuthor: String,
    val creditLicense: String,
) {
    fun toBundle() = Bundle().apply {
        putString(KEY_NAME, name)
        putString(KEY_ASSET, asset)
        putFloatArray(KEY_CAMERA, cameraPosition)
        putFloatArray(KEY_FORWARD, cameraForward)
        putFloat(KEY_METRES, metresPerUnit)
        putString(KEY_DOME, dome)
        putBoolean(KEY_PANORAMA, panorama)
        putStringArrayList(KEY_SOUNDS, ArrayList(sounds))
        putString(KEY_AUTHOR, creditAuthor)
        putString(KEY_LICENSE, creditLicense)
    }

    companion object {
        private const val KEY_NAME = "name"
        private const val KEY_ASSET = "asset"
        private const val KEY_CAMERA = "camera"
        private const val KEY_FORWARD = "forward"
        private const val KEY_METRES = "metresPerUnit"
        private const val KEY_DOME = "dome"
        private const val KEY_PANORAMA = "panorama"
        private const val KEY_SOUNDS = "sounds"
        private const val KEY_AUTHOR = "author"
        private const val KEY_LICENSE = "license"

        fun of(place: Milestone, name: String, sounds: List<String> = emptyList()): PlaceStageArgs? {
            val splat = place.splat ?: return null
            return PlaceStageArgs(
                name = name,
                asset = splat.asset,
                cameraPosition = splat.cameraPosition.toFloatArray(),
                cameraForward = splat.cameraForward.toFloatArray(),
                metresPerUnit = splat.metresPerUnit,
                dome = splat.dome,
                panorama = splat.format == "panorama",
                sounds = sounds,
                creditAuthor = splat.credit.author,
                creditLicense = splat.credit.license,
            )
        }

        fun from(bundle: Bundle?): PlaceStageArgs? {
            bundle ?: return null
            return PlaceStageArgs(
                name = bundle.getString(KEY_NAME) ?: return null,
                asset = bundle.getString(KEY_ASSET) ?: return null,
                cameraPosition = bundle.getFloatArray(KEY_CAMERA)?.takeIf { it.size == 3 } ?: return null,
                cameraForward = bundle.getFloatArray(KEY_FORWARD)?.takeIf { it.size == 3 } ?: return null,
                metresPerUnit = bundle.getFloat(KEY_METRES, 0f).takeIf { it > 0f } ?: return null,
                dome = bundle.getString(KEY_DOME),
                panorama = bundle.getBoolean(KEY_PANORAMA),
                sounds = bundle.getStringArrayList(KEY_SOUNDS).orEmpty(),
                creditAuthor = bundle.getString(KEY_AUTHOR).orEmpty(),
                creditLicense = bundle.getString(KEY_LICENSE).orEmpty(),
            )
        }
    }
}

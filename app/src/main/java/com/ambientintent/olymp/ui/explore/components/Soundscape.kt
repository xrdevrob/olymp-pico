package com.ambientintent.olymp.ui.explore.components

import android.util.Log
import com.pico.spatial.core.ecs.AmbientAudioComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Looping sounds attached to entities, faded together. Each source keeps its own level ([base]);
 * [setLevel] scales them all (0 silent .. 1 full), so a soundscape fades with what it belongs to.
 * Playback starts with the first audible level, so staged, hidden views cost nothing.
 */
internal class Soundscape {
    private class Source(val entity: Entity, val resource: AudioResource, val base: Float) {
        var controller: AudioPlayerController? = null
    }

    private val sources = mutableListOf<Source>()
    private var level = -1f

    /** A sound at [position] (in [parent]'s frame), heard from that direction and louder up close. */
    suspend fun addObject(parent: Entity, asset: String, position: Vector3, base: Float) {
        val resource = load(asset) ?: return
        val entity = Entity().apply {
            components.set(ObjectAudioComponent(volume = 1f, reverbVolume = 0.3f))
            components[TransformComponent::class.java]?.setPosition(position)
        }
        parent.addChild(entity)
        sources += Source(entity, resource, base)
    }

    /** A sound around the listener (an "audio skybox"): it turns with the head but has no distance. */
    suspend fun addAmbient(parent: Entity, asset: String, base: Float) {
        val resource = load(asset) ?: return
        val entity = Entity().apply { components.set(AmbientAudioComponent(volume = 1f)) }
        parent.addChild(entity)
        sources += Source(entity, resource, base)
    }

    fun setLevel(value: Float) {
        val v = value.coerceIn(0f, 1f)
        if (kotlin.math.abs(v - level) < LEVEL_STEP && !(v == 0f && level != 0f)) return
        level = v
        sources.forEach { s ->
            if (v > 0f && s.controller == null) {
                s.controller = runCatching { s.entity.prepareAudio(s.resource).apply { setLoop(true); setVolume(0f); play() } }
                    .onSuccess { Log.i(TAG, "playing ${s.resource.getName()}: ${it.isPlaying()}") }
                    .onFailure { Log.w(TAG, "sound failed to play", it) }
                    .getOrNull()
            }
            s.controller?.setVolume(s.base * v)
        }
    }

    fun release() {
        sources.forEach { s -> runCatching { s.controller?.stop(); s.controller?.close(); s.resource.close() } }
        sources.clear()
    }

    private suspend fun load(asset: String): AudioResource? = runCatching {
        withContext(Dispatchers.IO) { AudioResource.load(asset, "asset://$asset", LoadType.FROM_ASSETS) }
    }.onFailure { Log.w(TAG, "sound failed to load: $asset", it) }.getOrNull()

    private companion object {
        const val TAG = "Soundscape"
        const val LEVEL_STEP = 0.01f
    }
}

package com.ambientintent.olymp.ui.explore

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.util.Log

/** The interface's sound effects (tools/ui_sounds.py), each with its level under the soundscapes. */
internal enum class UiSound(val asset: String, val volume: Float) {
    Tick("audio/ui-tick.ogg", 0.5f),
    Page("audio/ui-page.ogg", 0.45f),
    Pop("audio/ui-pop.ogg", 0.45f),
    Rise("audio/ui-rise.ogg", 0.7f),
    Sink("audio/ui-sink.ogg", 0.6f),
    Arrive("audio/ui-arrive.ogg", 0.7f),
    Stamp("audio/ui-stamp.ogg", 0.65f),
    Whoosh("audio/ui-whoosh.ogg", 0.6f),
}

/**
 * What a change of state sounds like; most changes are silent. Several sounds for one change
 * (arriving and a new stamp) play in this order, staggered by [UiSounds.STAGGER_MS].
 */
internal fun soundsFor(old: ExploreUiState, new: ExploreUiState): List<UiSound> {
    if (old.loading || new.loading) return emptyList()
    val sounds = mutableListOf<UiSound>()
    val wasCarousel = old.mode == ExploreMode.Carousel
    val isCarousel = new.mode == ExploreMode.Carousel
    when {
        wasCarousel && new.mode is ExploreMode.Hike -> sounds += UiSound.Rise
        old.mode is ExploreMode.Hike && isCarousel -> sounds += UiSound.Sink
        isCarousel && (old.rotation != new.rotation || old.country != new.country) -> sounds += UiSound.Tick
    }
    val oldChapter = old.story?.chapter
    val newChapter = new.story?.chapter
    if (oldChapter != null && newChapter != null && oldChapter != newChapter) sounds += UiSound.Page
    val opened = (old.selectedWaypoint == null && new.selectedWaypoint != null) ||
        (!old.planOpen && new.planOpen) || (!old.passportOpen && new.passportOpen) || (!old.pictureOpen && new.pictureOpen)
    if (opened && new.arrival == null) sounds += UiSound.Pop
    if (old.arrival == null && new.arrival != null) sounds += UiSound.Arrive
    if (new.summited.size > old.summited.size) sounds += UiSound.Stamp
    if (old.revealedPlace == null && new.revealedPlace != null) sounds += UiSound.Whoosh
    return sounds
}

/** Plays [UiSound]s from a [SoundPool]; a sound asked for before it has loaded is skipped. */
internal class UiSounds(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val loaded = mutableSetOf<Int>()
    private val ids: Map<UiSound, Int>
    private val handler = Handler(Looper.getMainLooper())

    init {
        pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) loaded += id else Log.w(TAG, "sound $id failed to load: $status") }
        ids = UiSound.entries.mapNotNull { sound ->
            runCatching { context.assets.openFd(sound.asset).use { sound to pool.load(it, 1) } }
                .onFailure { Log.w(TAG, "sound failed to open: ${sound.asset}", it) }
                .getOrNull()
        }.toMap()
    }

    fun play(sounds: List<UiSound>) {
        sounds.forEachIndexed { i, sound ->
            val id = ids[sound]?.takeIf { it in loaded } ?: return@forEachIndexed
            handler.postDelayed({ pool.play(id, sound.volume, sound.volume, 1, 0, 1f) }, i * STAGGER_MS)
        }
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        pool.release()
    }

    companion object {
        const val STAGGER_MS = 700L
        private const val MAX_STREAMS = 4
        private const val TAG = "UiSounds"
    }
}

package com.ambientintent.olymp.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log

private const val TAG = "OlympNarration"
private const val FADE_MS = 240L
private const val FADE_STEPS = 8
// Volume while another app's sound briefly plays over the narration.
private const val DUCKED_VOLUME = 0.25f

/**
 * [NarrationPlayer] on the platform [MediaPlayer] (no extra library), for the Ogg Opus clips bundled
 * in assets. It holds transient audio focus while it speaks: a notification ducks it, a call or
 * another app taking the audio stops it. Call it on the main thread.
 */
class MediaNarrationPlayer(context: Context) : NarrationPlayer {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setWillPauseWhenDucked(false)
        .setOnAudioFocusChangeListener(::onFocusChange, main)
        .build()

    private var current: Clip? = null
    private var fading: MediaPlayer? = null

    private class Clip(val path: String, val player: MediaPlayer, val onInterrupted: () -> Unit)

    override fun play(path: String, onFinished: () -> Unit, onInterrupted: () -> Unit) {
        // The clip before (and any still fading out) ends at once: one voice at a time.
        current?.let { end(it.player, "replaced") }
        current = null
        dropFading()
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            Log.i(TAG, "no audio focus for $path")
            onInterrupted()
            return
        }
        val player = MediaPlayer()
        val clip = Clip(path, player, onInterrupted)
        try {
            player.setAudioAttributes(attributes)
            app.assets.openFd(path).use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
        } catch (e: Exception) {
            Log.w(TAG, "can't open $path", e)
            player.release()
            abandonFocus()
            onInterrupted()
            return
        }
        player.setOnPreparedListener {
            if (current === clip) {
                it.start()
                Log.i(TAG, "play $path (${it.duration} ms)")
            }
        }
        player.setOnCompletionListener {
            if (current !== clip) return@setOnCompletionListener
            Log.i(TAG, "done $path")
            current = null
            it.release()
            abandonFocus()
            onFinished()
        }
        player.setOnErrorListener { mp, what, extra ->
            if (current === clip) {
                Log.w(TAG, "error $what/$extra on $path")
                current = null
                mp.release()
                abandonFocus()
                onInterrupted()
            }
            true
        }
        current = clip
        player.prepareAsync()
    }

    override fun stop() {
        val clip = current ?: return
        current = null
        Log.i(TAG, "stop ${clip.path} at ${runCatching { clip.player.currentPosition }.getOrDefault(0)} ms")
        fadeOut(clip.player)
        abandonFocus()
    }

    override fun release() {
        current?.let { end(it.player, "released") }
        current = null
        dropFading()
        abandonFocus()
    }

    /** A short fade so stopping mid-word doesn't click; the player is released when it is silent. */
    private fun fadeOut(player: MediaPlayer) {
        dropFading()
        fading = player
        var step = 0
        val tick = object : Runnable {
            override fun run() {
                if (fading !== player) return
                step++
                val volume = 1f - step.toFloat() / FADE_STEPS
                runCatching { player.setVolume(volume, volume) }
                if (step < FADE_STEPS) main.postDelayed(this, FADE_MS / FADE_STEPS) else dropFading()
            }
        }
        main.post(tick)
    }

    private fun dropFading() {
        fading?.let { runCatching { it.stop() }; it.release() }
        fading = null
    }

    private fun end(player: MediaPlayer, why: String) {
        Log.i(TAG, "end ($why)")
        runCatching { player.stop() }
        player.release()
    }

    private fun onFocusChange(change: Int) {
        val clip = current ?: return
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                Log.i(TAG, "duck")
                runCatching { clip.player.setVolume(DUCKED_VOLUME, DUCKED_VOLUME) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> runCatching { clip.player.setVolume(1f, 1f) }
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                Log.i(TAG, "audio focus lost")
                current = null
                fadeOut(clip.player)
                abandonFocus()
                clip.onInterrupted()
            }
        }
    }

    private fun abandonFocus() {
        audio.abandonAudioFocusRequest(focus)
    }
}

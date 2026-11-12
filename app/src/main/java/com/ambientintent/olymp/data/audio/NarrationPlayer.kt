package com.ambientintent.olymp.data.audio

/** Plays one narration clip at a time: starting a clip ends the one playing, so clips never overlap. */
interface NarrationPlayer {
    /**
     * Plays the clip at asset [path]. [onFinished] follows when it has played to its end;
     * [onInterrupted] when it stops by itself before then (another app took the audio, or it failed).
     * Neither follows [stop] or a newer [play].
     */
    fun play(path: String, onFinished: () -> Unit, onInterrupted: () -> Unit)

    /** Fades out and stops the clip playing, if any. */
    fun stop()

    fun release()
}

object NoNarrationPlayer : NarrationPlayer {
    override fun play(path: String, onFinished: () -> Unit, onInterrupted: () -> Unit) = Unit
    override fun stop() = Unit
    override fun release() = Unit
}

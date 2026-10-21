package com.ambientintent.olymp.ui.explore.components

import android.os.SystemClock
import kotlinx.coroutines.delay

/**
 * The clock every timer-driven animation reads. [scale] slows all of them down together (debug
 * launch scripts only, `timescale <n>`): the emulator draws just a few frames a second, so demo
 * footage is recorded slowed down and sped back up afterwards to show the motion smoothly.
 */
internal object AnimClock {
    @Volatile
    var scale = 1f

    /** Animation time in milliseconds: real uptime divided by [scale]. */
    fun now(): Long = (SystemClock.uptimeMillis() / scale).toLong()
}

/** [delay] for animation time: [ms] of animation time, stretched by [AnimClock.scale]. */
internal suspend fun animDelay(ms: Long) = delay((ms * AnimClock.scale).toLong())

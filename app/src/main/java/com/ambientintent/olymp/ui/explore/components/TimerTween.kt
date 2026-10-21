package com.ambientintent.olymp.ui.explore.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.EaseInOutCubic
import kotlinx.coroutines.delay

private const val TICK_MS = 16L

/**
 * Tweens this value to [target] on a ~60 Hz timer instead of the Compose frame clock: in a volume
 * that clock slows to about 1 Hz when no 2D content changes, so 3D fades and morphs driven by it
 * stutter. Read the value from a timer-driven loop (not via recomposition), or use [onValue], to see
 * every step.
 */
internal suspend fun Animatable<Float, AnimationVector1D>.tweenOnTimer(
    target: Float,
    durationMs: Int,
    delayMs: Int = 0,
    easing: Easing = EaseInOutCubic,
    onValue: (Float) -> Unit = {},
) {
    if (delayMs > 0) delay(delayMs.toLong())
    val from = value
    if (from == target) return onValue(target)
    val start = SystemClock.uptimeMillis()
    while (true) {
        val t = ((SystemClock.uptimeMillis() - start) / durationMs.toFloat()).coerceIn(0f, 1f)
        snapTo(from + (target - from) * easing.transform(t))
        onValue(value)
        if (t >= 1f) return
        delay(TICK_MS)
    }
}

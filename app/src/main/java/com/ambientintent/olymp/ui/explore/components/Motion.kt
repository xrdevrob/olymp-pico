package com.ambientintent.olymp.ui.explore.components

import kotlin.math.exp
import kotlin.math.sqrt

/**
 * One step of a critically damped spring pulling [position] (moving at [velocity]) towards [target],
 * solved exactly over [dt] seconds rather than integrated: the same motion whatever the frame rate,
 * and no overshoot or ringing on a long frame. (Stepping `v += a dt; x += v dt` with a stiff spring,
 * such as the map's under the hand, overshoots once ω·dt passes about 1.2: at 30 fps, or on any
 * hitch, the map would shake.) Returns the new position and velocity.
 */
internal fun criticallyDamped(position: Float, velocity: Float, target: Float, stiffness: Float, dt: Float): Pair<Float, Float> {
    if (dt <= 0f || stiffness <= 0f) return position to velocity
    val w = sqrt(stiffness)
    val e = position - target
    val c = velocity + w * e
    val decay = exp(-w * dt)
    return (target + (e + c * dt) * decay) to ((velocity - w * c * dt) * decay)
}

/**
 * One step of a glide at [speed] slowing exponentially with time constant [tau] seconds, solved
 * exactly: returns how far it carries over [dt] and the speed left. However the time is cut into
 * frames, the glide goes as far and slows the same.
 */
internal fun glideStep(speed: Float, tau: Float, dt: Float): Pair<Float, Float> {
    if (dt <= 0f || tau <= 0f) return 0f to speed
    val decay = exp(-dt / tau)
    return speed * tau * (1f - decay) to speed * decay
}

/** Weight of a new sample in a speed smoothed with time constant [tau] seconds, after [dt] seconds. */
internal fun smoothingWeight(dt: Float, tau: Float): Float = if (tau <= 0f) 1f else 1f - exp(-dt / tau)

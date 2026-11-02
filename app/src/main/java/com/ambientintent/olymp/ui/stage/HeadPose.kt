package com.ambientintent.olymp.ui.stage

import android.util.Log
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.hmd.HMDPose
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// How long to wait for head tracking before a Stage keeps its default placement.
private const val HEAD_WAIT_MS = 1500L
private const val TAG = "HeadPose"

/** The viewer's head once, in Stage space; null if tracking (full space only) gives nothing in time. */
internal suspend fun readHead(): HMDPose? {
    val provider = HMDTrackingProvider()
    return try {
        provider.start()
        withTimeoutOrNull(HEAD_WAIT_MS) {
            provider.dataFlow.first { it.hmdPose.position.y > 0f }.hmdPose
        } ?: provider.latestData.hmdPose.takeIf { it.position.y > 0f }
    } catch (e: Exception) {
        Log.w(TAG, "head tracking failed", e)
        null
    } finally {
        provider.stop()
    }
}

/** Debug: a head at [eyes] (height in metres, heading in degrees left of ahead) over the origin. */
internal fun debugHead(eyes: Pair<Float, Float>): HMDPose {
    val half = Math.toRadians(eyes.second / 2.0)
    return HMDPose(Vector3(0f, eyes.first, 0f), Quat(0f, sin(half).toFloat(), 0f, cos(half).toFloat()))
}

/** Where [this] head looks, level: degrees about +y, 0 looking along -z (a turn t takes -z to (-sin t, -cos t)). */
internal fun HMDPose.headingDeg(): Float {
    val f = rotation.rotateVector(Vector3(0f, 0f, -1f))
    return Math.toDegrees(atan2(-f.x, -f.z).toDouble()).toFloat()
}

package com.ambientintent.olymp.ui.place

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the place Stage is open. The hike volume and the Stage are separate containers (and
 * activities) in one process; the volume opens the Stage and learns here when it has closed,
 * whether from "Back to map" or the system.
 */
object PlaceStageSession {
    private val open = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = open.asStateFlow()

    private val closing = MutableStateFlow(false)
    /** The volume asks the Stage to leave (it dissolves, then closes). */
    val closeRequested: StateFlow<Boolean> = closing.asStateFlow()

    /** Debug launch scripts (`place-panorama`): open splat scenes on their panorama alternative. */
    @Volatile
    var debugPreferPanorama = false

    /** Debug launch scripts (`place-look`): look slowly around each scene once it is in, for demo recording. */
    @Volatile
    var debugLookAround = false

    /**
     * Debug launch scripts (`place-pan <degrees> <ms>`): instead of the short look around, one slow
     * turn across [first] degrees over [second] ms, for promo footage.
     */
    @Volatile
    var debugPan: Pair<Float, Int>? = null

    /**
     * Debug launch scripts (`place-eyes <metres> [degrees]`): the head pose each scene stands at,
     * instead of the tracked one, to check placement for other heights and headings.
     */
    @Volatile
    var debugEyes: Pair<Float, Float>? = null

    fun requestClose() {
        if (open.value) closing.value = true
    }

    fun started() {
        closing.value = false
        open.value = true
    }

    fun ended() {
        open.value = false
        closing.value = false
    }
}

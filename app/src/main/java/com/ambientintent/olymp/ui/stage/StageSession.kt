package com.ambientintent.olymp.ui.stage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether one of the app's Stages is open. The hike volume and a Stage are separate containers (and
 * activities) in one process; the volume opens the Stage and learns here when it has closed,
 * whether from the Stage's own way back or the system.
 */
open class StageSession {
    private val open = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = open.asStateFlow()

    private val closing = MutableStateFlow(false)
    /** The volume asks the Stage to leave (it plays its exit, then closes). */
    val closeRequested: StateFlow<Boolean> = closing.asStateFlow()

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

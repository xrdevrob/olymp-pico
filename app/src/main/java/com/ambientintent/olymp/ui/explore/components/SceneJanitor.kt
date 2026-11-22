package com.ambientintent.olymp.ui.explore.components

import com.pico.spatial.core.ecs.Entity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tears a 3D scene down over the frames after it leaves, not in the frame that leaves it. Destroying
 * a staged map (hundreds of entities: story dots, cloud billows, pins, disc sectors) inside its
 * composition's disposal cost up to ~70 ms on the main thread in the emulator, a visible hitch on
 * every country switch. The scene is hidden at once, then destroyed leaves first, [PER_FRAME] entities
 * a frame; [after] runs once it is gone (resources whose entities must go first, such as meshes).
 */
internal object SceneJanitor {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private const val PER_FRAME = 48
    private const val FRAME_MS = 16L

    fun destroyGradually(root: Entity, after: () -> Unit = {}) {
        runCatching { root.enabled = false }
        scope.launch {
            delay(FRAME_MS) // let the leaving frame finish first
            val order = ArrayList<Entity>()
            runCatching { collectLeavesFirst(root, order) }
            var n = 0
            for (e in order) {
                runCatching { e.destroy(true) }
                if (++n % PER_FRAME == 0) delay(FRAME_MS)
            }
            runCatching { after() }
        }
    }

    /** [e]'s descendants after their own children, then [e] itself: each destroy has nothing left under it. */
    private fun collectLeavesFirst(e: Entity, out: MutableList<Entity>) {
        e.getChildren().toList().forEach { collectLeavesFirst(it, out) }
        out += e
    }
}

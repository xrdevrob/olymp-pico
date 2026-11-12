package com.ambientintent.olymp.ui.explore.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SidewaysDragTest {
    // A hand moving to the viewer's right, in the volume's frame (x right of the front face, z out of it).
    private val rightOf = mapOf(
        0 to (1f to 0f), // front: facing -z, right is +x
        1 to (0f to -1f), // right side: facing -x, right is -z
        2 to (-1f to 0f), // back: facing +z, right is -x
        3 to (0f to 1f), // left side: facing +x, right is +z
    )

    @Test
    fun `a move to the viewer's right reads as rightward from every side`() {
        rightOf.forEach { (side, d) -> assertEquals("side $side", 1f, sidewaysDrag(d.first, d.second, side), 0f) }
    }

    @Test
    fun `movement towards or away from the viewer does not turn`() {
        assertEquals(0f, sidewaysDrag(0f, 1f, 0), 0f)
        assertEquals(0f, sidewaysDrag(1f, 0f, 1), 0f)
    }

    @Test
    fun `the front is the default for an unknown side`() {
        assertEquals(sidewaysDrag(3f, 2f, 0), sidewaysDrag(3f, 2f, 4), 0f)
    }
}

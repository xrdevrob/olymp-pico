package com.ambientintent.olymp.ui.explore.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangeGateTest {

    @Test
    fun `the first value always counts as a change, a repeat does not`() {
        val gate = ChangeGate<Pair<Float, Int>>()
        assertTrue(gate.changed(0f to 0))
        assertFalse(gate.changed(0f to 0))
        assertTrue(gate.changed(0.5f to 0))
        assertFalse(gate.changed(0.5f to 0))
    }

    @Test
    fun `a null value is a value like any other`() {
        val gate = ChangeGate<String?>()
        assertTrue(gate.changed(null))
        assertFalse(gate.changed(null))
        assertTrue(gate.changed("a"))
    }

    @Test
    fun `after a reset the next value counts as a change`() {
        val gate = ChangeGate<Int>()
        gate.changed(1)
        gate.reset()
        assertTrue(gate.changed(1))
    }
}

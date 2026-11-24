package com.ambientintent.olymp.data.repository

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The PICO 6.2 runtime refuses Gaussian splats over a million points ("decode budget exceeded",
 * BIG_RESOURCE): the place scene closes as soon as it opens. Every bundled SPZ stays under it.
 */
class SplatBudgetTest {
    @Test
    fun `every bundled splat fits the runtime's point budget`() {
        val splats = File("src/main/assets/splats").listFiles { f -> f.extension == "spz" }.orEmpty()
        assertTrue("no splats found", splats.isNotEmpty())
        splats.forEach { file ->
            val header = GZIPInputStream(file.inputStream()).use { it.readNBytes(12) }
            val points = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).getInt(8)
            assertTrue("${file.name}: $points points, over $MAX_POINTS", points in 1..MAX_POINTS)
        }
    }

    private companion object {
        const val MAX_POINTS = 1_000_000
    }
}

package com.ambientintent.olymp.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test

class CarouselLayoutUseCaseTest {

    private val layout = CarouselLayoutUseCase(minOpacity = 0.25f)

    @Test
    fun `front item is centred, opaque and nearest`() {
        val slots = layout(count = 5, rotation = 2f)
        val front = slots[2]
        assertEquals(0f, front.x, 1e-5f)
        assertEquals(1f, front.z, 1e-5f)
        assertEquals(0f, front.depth, 1e-5f)
        assertEquals(1f, front.opacity, 1e-5f)
        slots.filter { it.index != 2 }.forEach { assertEquals(true, it.opacity < 1f) }
    }

    @Test
    fun `items behind fade towards the minimum opacity and mirror left and right`() {
        val slots = layout(count = 4, rotation = 0f)
        assertEquals(0.25f, slots[2].opacity, 1e-5f) // directly behind
        assertEquals(-slots[1].x, slots[3].x, 1e-5f)
    }

    @Test
    fun `items shrink towards the back`() {
        val slots = CarouselLayoutUseCase(minOpacity = 0.25f, minScale = 0.72f)(count = 4, rotation = 0f)
        assertEquals(1f, slots[0].scale, 1e-5f)
        assertEquals(0.86f, slots[1].scale, 1e-5f) // side
        assertEquals(0.72f, slots[2].scale, 1e-5f) // directly behind
    }

    @Test
    fun `rotation to front takes the shortest way round`() {
        assertEquals(1, CarouselLayoutUseCase.rotationToFront(current = 0, target = 1, count = 5))
        assertEquals(-1, CarouselLayoutUseCase.rotationToFront(current = 0, target = 4, count = 5))
        assertEquals(12, CarouselLayoutUseCase.rotationToFront(current = 10, target = 2, count = 5))
        assertEquals(10, CarouselLayoutUseCase.rotationToFront(current = 10, target = 0, count = 5))
    }

    @Test
    fun `front index wraps for negative rotations`() {
        assertEquals(4, CarouselLayoutUseCase.frontIndex(rotation = -1, count = 5))
        assertEquals(0, CarouselLayoutUseCase.frontIndex(rotation = 10, count = 5))
    }
}

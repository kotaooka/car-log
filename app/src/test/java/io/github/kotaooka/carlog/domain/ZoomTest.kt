package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomTest {
    @Test
    fun `端末で使える倍率だけを並べる`() {
        assertEquals(listOf(1f, 2f, 5f), Zoom.steps(0.7f, 10f))
        assertEquals(listOf(1f, 2f), Zoom.steps(1f, 4f))
        assertEquals(listOf(1f), Zoom.steps(1f, 1f))
    }

    @Test
    fun `指で広げた分だけ拡大し、端末の範囲を超えない`() {
        assertEquals(3f, Zoom.by(2f, 1.5f, 0.7f, 10f), 0.0001f)
        assertEquals(10f, Zoom.by(8f, 2f, 0.7f, 10f), 0.0001f)
        assertEquals(0.7f, Zoom.by(1f, 0.1f, 0.7f, 10f), 0.0001f)
    }

    @Test
    fun `今の倍率に一番近い下の段が選ばれる`() {
        val steps = listOf(1f, 2f, 5f)
        assertEquals(1f, Zoom.chosen(0.7f, steps), 0f)
        assertEquals(1f, Zoom.chosen(1.9f, steps), 0f)
        assertEquals(2f, Zoom.chosen(1.999f, steps), 0f)
        assertEquals(2f, Zoom.chosen(4.2f, steps), 0f)
        assertEquals(5f, Zoom.chosen(9f, steps), 0f)
    }

    @Test
    fun `倍率は小数 1 桁までで、端数が無ければ整数で書く`() {
        assertEquals("1", Zoom.label(1f))
        assertEquals("2", Zoom.label(1.999f))
        assertEquals("2.4", Zoom.label(2.43f))
        assertEquals("0.7", Zoom.label(0.7f))
        assertEquals("10", Zoom.label(10f))
    }
}

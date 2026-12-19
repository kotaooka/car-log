package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaintMixTest {
    private fun px(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (b shl 16) or (g shl 8) or r

    @Test
    fun `照り返しに塗装の色を掛けて足す`() {
        val base = intArrayOf(px(255, 10, 20, 30))
        PaintMix.blend(base, intArrayOf(px(255, 100, 100, 100)), Rgb(0.5f, 0f, 1f))
        assertArrayEquals(intArrayOf(px(255, 60, 20, 130)), base)
    }

    @Test
    fun `照り返しの無い所は変えない`() {
        val base = intArrayOf(px(128, 10, 20, 30))
        PaintMix.blend(base, intArrayOf(px(255, 0, 0, 0)), Rgb(1f, 1f, 1f))
        assertArrayEquals(intArrayOf(px(128, 10, 20, 30)), base)
    }

    @Test
    fun `透けた縁では不透明度を超えない`() {
        val base = intArrayOf(px(60, 40, 40, 40))
        PaintMix.blend(base, intArrayOf(px(255, 200, 200, 200)), Rgb(1f, 1f, 1f))
        assertArrayEquals(intArrayOf(px(60, 60, 60, 60)), base)
    }

    @Test
    fun `知らない色の名前は無しとして扱い、名前は重ならない`() {
        assertNull(CarPaint.of("rainbow"))
        assertEquals(CarPaint.RED, CarPaint.of("red"))
        assertEquals(CarPaint.entries.size, CarPaint.entries.map { it.id }.toSet().size)
    }
}

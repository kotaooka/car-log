package io.github.kotaooka.carlog.ui.theme

import androidx.compose.ui.graphics.Color
import io.github.kotaooka.carlog.domain.CarPaint
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ContrastTest {
    private fun part(v: Float) = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    private fun light(c: Color) = 0.2126 * part(c.red) + 0.7152 * part(c.green) + 0.0722 * part(c.blue)
    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = listOf(light(a), light(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }
    private fun need(name: String, a: Color, b: Color, min: Double) = ratio(a, b).let { assertTrue("$name: %.2f".format(it), it >= min) }

    @Test
    fun `どの車の色でも、明暗のどちらでも文字が読める`() {
        for (dark in listOf(false, true)) for (paint in CarPaint.entries) {
            val c = carColors(dark, paint)
            for ((ground, color) in listOf("bg" to c.bg, "surface" to c.surface, "raised" to c.raised)) {
                val at = "$paint dark=$dark $ground"
                need("$at ink", c.ink, color, 7.0)
                need("$at sub", c.sub, color, 4.5)
                need("$at accent", c.accent, color, 4.5)
                need("$at warn", c.warn, color, 4.5)
            }
            need("$paint dark=$dark button", c.onFill, c.fill, 4.5)
            need("$paint dark=$dark route", c.accent, c.land, 3.0)
        }
    }
}

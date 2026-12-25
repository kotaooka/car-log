package io.github.kotaooka.carlog.domain

import kotlin.math.roundToInt

object Zoom {
    private val STEPS = listOf(1f, 2f, 5f)

    fun steps(min: Float, max: Float): List<Float> = STEPS.filter { it in min..max }

    fun by(now: Float, factor: Float, min: Float, max: Float): Float = (now * factor).coerceIn(min, max)

    fun chosen(now: Float, steps: List<Float>): Float = steps.lastOrNull { it <= now + 0.05f } ?: steps.first()

    fun label(zoom: Float): String {
        val tenths = (zoom * 10).roundToInt()
        return if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
    }
}

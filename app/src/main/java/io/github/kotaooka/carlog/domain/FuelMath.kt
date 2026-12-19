package io.github.kotaooka.carlog.domain

import kotlin.math.abs
import kotlin.math.roundToInt

object FuelMath {
    private const val ROUNDING_YEN = 1.5

    private fun exact(centiliters: Int, deciYen: Int) = centiliters * deciYen / 1000.0

    fun totalYen(centiliters: Int, deciYen: Int): Int = exact(centiliters, deciYen).roundToInt()

    fun deciYen(centiliters: Int, totalYen: Int): Int? = if (centiliters <= 0) null else (totalYen * 1000.0 / centiliters).roundToInt()

    fun matches(centiliters: Int, deciYen: Int, totalYen: Int): Boolean = abs(exact(centiliters, deciYen) - totalYen) <= ROUNDING_YEN
}

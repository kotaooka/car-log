package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.FuelEntry
import kotlin.math.roundToInt

data class Range(val km: Int, val fraction: Double)

object RangeEstimate {
    fun of(tankLiters: Int?, fuel: List<FuelEntry>, currentKm: Int?): Range? {
        if (tankLiters == null || tankLiters <= 0 || currentKm == null) return null
        val average = FuelEconomy.averageKmPerL(fuel) ?: return null
        val sorted = FuelEconomy.sorted(fuel)
        val fullAt = sorted.indexOfLast { it.fullTank }
        if (fullAt < 0) return null
        val capacity = tankLiters.toDouble()
        var left = capacity
        var km = sorted[fullAt].odometerKm
        for (e in sorted.drop(fullAt + 1)) {
            left = (left - (e.odometerKm - km) / average).coerceAtLeast(0.0)
            left = (left + e.centiliters / 100.0).coerceAtMost(capacity)
            km = e.odometerKm
        }
        left = (left - (currentKm - km).coerceAtLeast(0) / average).coerceAtLeast(0.0)
        return Range((left * average).roundToInt(), left / capacity)
    }
}

package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.FuelEntry
import java.time.LocalDate

data class FuelSegment(
    val endEntryId: Long,
    val endDate: LocalDate,
    val distanceKm: Int,
    val centiliters: Int,
    val priceYen: Int,
) {
    val kmPerL: Double get() = distanceKm * 100.0 / centiliters
}

object FuelEconomy {

    fun sorted(entries: List<FuelEntry>): List<FuelEntry> =
        entries.sortedWith(compareBy<FuelEntry>({ it.odometerKm }, { it.date }, { it.id }))

    fun segments(entries: List<FuelEntry>): List<FuelSegment> {
        val result = mutableListOf<FuelSegment>()
        var lastFull: FuelEntry? = null
        var liters = 0
        var price = 0
        for (e in sorted(entries)) {
            if (lastFull == null) {
                if (e.fullTank) lastFull = e
                continue
            }
            liters += e.centiliters
            price += e.priceYen
            if (e.fullTank) {
                val distance = e.odometerKm - lastFull.odometerKm
                if (distance > 0 && liters > 0) {
                    result += FuelSegment(e.id, e.date, distance, liters, price)
                }
                lastFull = e
                liters = 0
                price = 0
            }
        }
        return result
    }

    fun averageKmPerL(entries: List<FuelEntry>): Double? {
        val s = segments(entries)
        if (s.isEmpty()) return null
        return s.sumOf { it.distanceKm } * 100.0 / s.sumOf { it.centiliters }
    }

    fun fuelCostPerKm(entries: List<FuelEntry>): Double? {
        val s = segments(entries)
        if (s.isEmpty()) return null
        return s.sumOf { it.priceYen }.toDouble() / s.sumOf { it.distanceKm }
    }

    fun unitPrice(centiliters: Int, priceYen: Int): Double? =
        if (centiliters <= 0) null else priceYen * 100.0 / centiliters

    fun kmPerLIfSaved(existing: List<FuelEntry>, draft: FuelEntry): Double? {
        if (!draft.fullTank) return null
        val key = Long.MIN_VALUE
        val others = existing.filter { it.id != draft.id }
        return segments(others + draft.copy(id = key)).firstOrNull { it.endEntryId == key }?.kmPerL
    }
}

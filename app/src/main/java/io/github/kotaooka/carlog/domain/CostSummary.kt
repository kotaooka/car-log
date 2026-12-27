package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.domain.model.WashRecord
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class MonthCost(val month: YearMonth, val fuelYen: Int, val maintenanceYen: Int) {
    val totalYen: Int get() = fuelYen + maintenanceYen
}

object CostSummary {
    fun monthly(fuel: List<FuelEntry>, records: List<MaintenanceRecord>, endMonth: YearMonth, months: Int = 12, wash: List<WashRecord> = emptyList()): List<MonthCost> {
        val fuelBy = fuel.groupBy { YearMonth.from(it.date) }.mapValues { (_, v) -> v.sumOf { it.priceYen } }
        val recBy = records.groupBy { YearMonth.from(it.date) }.mapValues { (_, v) -> v.sumOf { it.costYen } }
        val washBy = wash.groupBy { YearMonth.from(it.date) }.mapValues { (_, v) -> v.sumOf { it.costYen } }
        return (months - 1 downTo 0).map { back ->
            val m = endMonth.minusMonths(back.toLong())
            MonthCost(m, fuelBy[m] ?: 0, (recBy[m] ?: 0) + (washBy[m] ?: 0))
        }
    }

    fun daysSinceLastFuel(fuel: List<FuelEntry>, today: LocalDate): Long? =
        fuel.filter { !it.date.isAfter(today) }.maxOfOrNull { it.date }?.let { ChronoUnit.DAYS.between(it, today) }
}

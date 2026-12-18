package io.github.kotaooka.carlog.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class TripTotal(val meters: Double, val count: Int, val minutes: Int)

object TripStats {
    fun day(trip: TripSummary, zone: ZoneId): LocalDate = Instant.ofEpochMilli(trip.startedAtMs).atZone(zone).toLocalDate()

    fun weekStart(today: LocalDate): LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun between(trips: List<TripSummary>, from: LocalDate, to: LocalDate, zone: ZoneId): TripTotal {
        val inside = trips.filter { day(it, zone) in from..to }
        return TripTotal(inside.sumOf { it.meters }, inside.size, (inside.sumOf { it.endedAtMs - it.startedAtMs } / 60_000).toInt())
    }

    fun monthlyKm(trips: List<TripSummary>, end: YearMonth, zone: ZoneId, months: Int = 12): List<Pair<YearMonth, Double>> {
        val by = trips.groupBy { YearMonth.from(day(it, zone)) }.mapValues { (_, v) -> v.sumOf { it.meters } / 1000 }
        return (months - 1 downTo 0).map { back -> end.minusMonths(back.toLong()).let { it to (by[it] ?: 0.0) } }
    }
}

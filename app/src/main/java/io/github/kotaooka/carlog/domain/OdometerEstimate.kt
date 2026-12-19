package io.github.kotaooka.carlog.domain

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt

data class TripSummary(val startedAtMs: Long, val endedAtMs: Long, val meters: Double)

data class OdometerReading(val atMs: Long, val km: Int)

data class Odometer(val km: Int, val estimated: Boolean)

object OdometerEstimate {
    const val MIN_FACTOR = 0.9
    const val MAX_FACTOR = 1.1
    const val MIN_CHECK_KM = 50.0

    fun of(readings: List<OdometerReading>, trips: List<TripSummary>, untilMs: Long = Long.MAX_VALUE): Odometer? {
        val sorted = readings.filter { it.atMs <= untilMs }.sortedWith(compareBy({ it.atMs }, { it.km }))
        val last = sorted.lastOrNull() ?: return null
        val added = (kmBetween(trips, last.atMs, untilMs) * factor(sorted, trips)).roundToInt()
        return Odometer(last.km + added, added > 0)
    }

    fun factor(sorted: List<OdometerReading>, trips: List<TripSummary>): Double =
        sorted.zipWithNext().asReversed().firstNotNullOfOrNull { (a, b) ->
            val gps = kmBetween(trips, a.atMs, b.atMs)
            if (gps < MIN_CHECK_KM) null else ((b.km - a.km) / gps).takeIf { it in MIN_FACTOR..MAX_FACTOR }
        } ?: 1.0

    fun kmBetween(trips: List<TripSummary>, fromMs: Long, toMs: Long): Double = trips.sumOf { t ->
        val length = max(1L, t.endedAtMs - t.startedAtMs)
        val inside = (minOf(toMs, t.endedAtMs) - max(fromMs, t.startedAtMs)).coerceIn(0L, length)
        t.meters / 1000 * inside / length
    }

    fun readingTime(date: LocalDate, nowMs: Long, zone: ZoneId): Long =
        minOf(nowMs, date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
}

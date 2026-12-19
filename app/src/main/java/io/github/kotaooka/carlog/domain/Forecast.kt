package io.github.kotaooka.carlog.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object Forecast {
    const val WINDOW_DAYS = 90L
    const val OLDEST_DAYS = 180L
    const val MIN_DAYS = 14.0
    const val MAX_DAYS = 365L * 3
    private const val NEAR_DAYS = 120L
    private const val DAY_MS = 86_400_000L

    fun kmPerDay(readings: List<OdometerReading>, trips: List<TripSummary>, nowMs: Long): Double? {
        val sorted = readings.filter { it.atMs <= nowMs }.sortedWith(compareBy({ it.atMs }, { it.km }))
        val last = sorted.lastOrNull() ?: return null
        val windowMs = nowMs - WINDOW_DAYS * DAY_MS
        val oldestMs = nowMs - OLDEST_DAYS * DAY_MS
        if (last.atMs < oldestMs) return (OdometerEstimate.kmBetween(trips, windowMs, nowMs) / WINDOW_DAYS).takeIf { it > 0 }
        val usable = sorted.filter { it.atMs >= oldestMs }
        val from = usable.lastOrNull { it.atMs <= windowMs } ?: usable.first()
        val end = OdometerEstimate.of(sorted, trips, nowMs) ?: return null
        val endMs = if (end.estimated) nowMs else last.atMs
        val days = (endMs - from.atMs).toDouble() / DAY_MS
        val km = end.km - from.km
        return if (days < MIN_DAYS || km <= 0) null else km / days
    }

    fun dateOf(due: Due, kmPerDay: Double?, today: LocalDate): LocalDate? {
        val left = due.remainingKm ?: return null
        if (kmPerDay == null || kmPerDay <= 0 || left <= 0) return null
        val days = (left / kmPerDay).toLong()
        if (days > MAX_DAYS) return null
        return today.plusDays(days).takeIf { due.nextDate == null || it.isBefore(due.nextDate) }
    }

    fun text(date: LocalDate, today: LocalDate): String {
        if (ChronoUnit.DAYS.between(today, date) > NEAR_DAYS) return "${date.year}年${date.monthValue}月"
        val part = if (date.dayOfMonth <= 10) "上旬" else if (date.dayOfMonth <= 20) "中旬" else "下旬"
        return "${date.monthValue}月$part"
    }
}

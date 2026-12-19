package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class TripStatsTest {
    private val tokyo = ZoneId.of("Asia/Tokyo")
    private fun trip(start: String, minutes: Long, km: Double): TripSummary {
        val from = LocalDateTime.parse(start).atZone(tokyo).toInstant().toEpochMilli()
        return TripSummary(from, from + minutes * 60_000, km * 1000)
    }

    private val trips = listOf(
        trip("2026-12-13T23:50", 30, 9.0),
        trip("2026-12-14T00:10", 10, 4.0),
        trip("2026-12-18T08:05", 46, 22.9),
        trip("2026-12-18T17:54", 48, 23.4),
    )

    @Test
    fun `今日の走行は始まった日で数える`() {
        val s = TripStats.between(trips, LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 18), tokyo)
        assertEquals(46_300.0, s.meters, 0.001)
        assertEquals(2, s.count)
        assertEquals(94, s.minutes)
    }

    @Test
    fun `今週は月曜から数える`() {
        assertEquals(LocalDate.of(2026, 12, 14), TripStats.weekStart(LocalDate.of(2026, 12, 18)))
        assertEquals(LocalDate.of(2026, 12, 14), TripStats.weekStart(LocalDate.of(2026, 12, 14)))
        assertEquals(3, TripStats.between(trips, LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18), tokyo).count)
    }

    @Test
    fun `月ごとの距離は記録の無い月を 0 で埋める`() {
        val m = TripStats.monthlyKm(trips, YearMonth.of(2026, 12), tokyo, 2)
        assertEquals(listOf(YearMonth.of(2026, 11) to 0.0, YearMonth.of(2026, 12) to 59.3), m.map { it.first to Math.round(it.second * 10) / 10.0 })
    }

    @Test
    fun `年のまとめは距離と回数と日数と一番長い走行を出す`() {
        val all = trips + trip("2027-01-02T09:00", 60, 50.0)
        val r = TripStats.review(all, 2026, tokyo)
        assertEquals(59_300.0, r.total.meters, 0.001)
        assertEquals(4, r.total.count)
        assertEquals(3, r.days)
        assertEquals(23_400.0, r.longest!!.meters, 0.0)
        assertEquals(50_000.0, TripStats.review(all, null, tokyo).longest!!.meters, 0.0)
        assertEquals(null, TripStats.review(all, 2025, tokyo).longest)
        assertEquals(listOf(2027, 2026), TripStats.years(all, tokyo))
    }
}

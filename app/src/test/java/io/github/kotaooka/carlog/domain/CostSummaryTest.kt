package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.domain.model.WashRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CostSummaryTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun fuel(id: Long, date: String, yen: Int) = FuelEntry(id, d(date), 1000 * id.toInt(), 3000, yen, true, "")
    private fun rec(id: Long, date: String, yen: Int) = MaintenanceRecord(id, d(date), 0, yen, "", emptyList())

    @Test
    fun 十一月の給油5670円と整備2480円で十一月は8150円() {
        val months = CostSummary.monthly(
            listOf(fuel(1, "2026-11-26", 5_670), fuel(2, "2026-10-28", 6_100)),
            listOf(rec(1, "2026-11-02", 2_480)),
            YearMonth.of(2026, 11),
        )
        val nov = months.last()
        assertEquals(YearMonth.of(2026, 11), nov.month)
        assertEquals(5_670, nov.fuelYen)
        assertEquals(2_480, nov.maintenanceYen)
        assertEquals(8_150, nov.totalYen)
        assertEquals(6_100, months[months.size - 2].fuelYen)
    }

    @Test
    fun 記録の無い月も0で直近12か月が古い順に並ぶ() {
        val months = CostSummary.monthly(listOf(fuel(1, "2025-11-30", 9_999), fuel(2, "2025-12-01", 1_000)), emptyList(), YearMonth.of(2026, 11))
        assertEquals(12, months.size)
        assertEquals(YearMonth.of(2025, 12), months.first().month)
        assertEquals(1_000, months.first().fuelYen)
        assertEquals(0, months[5].totalYen)
    }

    @Test
    fun 前回の給油からの日数() {
        val fuel = listOf(fuel(1, "2026-11-12", 0), fuel(2, "2026-11-26", 0))
        assertEquals(3L, CostSummary.daysSinceLastFuel(fuel, d("2026-11-29")))
        assertNull(CostSummary.daysSinceLastFuel(emptyList(), d("2026-11-29")))
    }

    @Test
    fun 未来の日付の給油は前回の給油に数えない() {
        val fuel = listOf(fuel(1, "2026-11-26", 0), fuel(2, "2026-12-02", 0))
        assertEquals(3L, CostSummary.daysSinceLastFuel(fuel, d("2026-11-29")))
        assertNull(CostSummary.daysSinceLastFuel(listOf(fuel(2, "2026-12-02", 0)), d("2026-11-29")))
    }

    @Test
    fun 洗車の費用は整備の側に足す() {
        val wash = listOf(WashRecord(1, d("2026-11-05"), 1_500, true, "", listOf(1)), WashRecord(2, d("2026-10-05"), 800, null, "", listOf(1)))
        val months = CostSummary.monthly(listOf(fuel(1, "2026-11-26", 5_670)), listOf(rec(1, "2026-11-02", 2_480)), YearMonth.of(2026, 11), 2, wash)
        assertEquals(listOf(800, 3_980), months.map { it.maintenanceYen })
        assertEquals(9_650, months.last().totalYen)
    }
}

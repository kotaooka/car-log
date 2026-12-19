package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ForecastTest {
    private val day = 86_400_000L
    private val now = 1_000 * day
    private val today = LocalDate.parse("2026-12-19")

    private fun at(daysAgo: Int, km: Int) = OdometerReading(now - daysAgo * day, km)

    private fun trip(daysAgo: Int, km: Double) = TripSummary(now - daysAgo * day, now - daysAgo * day + 3_600_000, km * 1000)

    private fun due(remainingKm: Int?) =
        Due(MaintenanceItem(1, "エンジンオイル", 15_000, null, null, null, null, null, null, 0), null, null, null, remainingKm?.let { 48_000 + it }, null, remainingKm, null, false)

    @Test
    fun 九十日で1800km走れば1日20km() {
        assertEquals(20.0, Forecast.kmPerDay(listOf(at(90, 48_000), at(0, 49_800)), emptyList(), now)!!, 1e-9)
    }

    @Test
    fun 九十日より前の値は一番新しいものだけを始まりに使う() {
        val readings = listOf(at(400, 30_000), at(100, 48_000), at(20, 49_500), at(0, 50_000))
        assertEquals(20.0, Forecast.kmPerDay(readings, emptyList(), now)!!, 1e-9)
    }

    @Test
    fun 最後の値の後に走行があれば今日までで割る() {
        val trips = listOf(trip(20, 100.0), trip(10, 200.0))
        assertEquals(10.0, Forecast.kmPerDay(listOf(at(30, 48_000)), trips, now)!!, 1e-9)
    }

    @Test
    fun 走行を記録していなければ最後に入れた値までで割る() {
        assertEquals(20.0, Forecast.kmPerDay(listOf(at(60, 48_000), at(30, 48_600)), emptyList(), now)!!, 1e-9)
    }

    @Test
    fun 二週間に満たない記録や走っていない記録からは出さない() {
        assertNull(Forecast.kmPerDay(listOf(at(13, 48_000), at(0, 49_000)), emptyList(), now))
        assertNull(Forecast.kmPerDay(listOf(at(30, 48_000), at(0, 48_000)), emptyList(), now))
        assertNull(Forecast.kmPerDay(listOf(at(30, 48_000)), emptyList(), now))
        assertNull(Forecast.kmPerDay(emptyList(), emptyList(), now))
    }

    @Test
    fun 残り322kmを1日20kmで走ると16日後() {
        assertEquals(LocalDate.parse("2027-01-04"), Forecast.dateOf(due(322), 20.0, today))
    }

    @Test
    fun 残りが無いときや3年より先は出さない() {
        assertNull(Forecast.dateOf(due(0), 20.0, today))
        assertNull(Forecast.dateOf(due(-10), 20.0, today))
        assertNull(Forecast.dateOf(due(null), 20.0, today))
        assertNull(Forecast.dateOf(due(322), null, today))
        assertNull(Forecast.dateOf(due(160_000), 20.0, today))
    }

    @Test
    fun 近い日は旬で遠い日は月で示す() {
        assertEquals("1月上旬", Forecast.text(LocalDate.parse("2027-01-10"), today))
        assertEquals("1月中旬", Forecast.text(LocalDate.parse("2027-01-11"), today))
        assertEquals("1月下旬", Forecast.text(LocalDate.parse("2027-01-21"), today))
        assertEquals("2027年6月", Forecast.text(LocalDate.parse("2027-06-21"), today))
    }

    @Test
    fun 日付の期限の方が早ければ距離の見込みは出さない() {
        assertNull(Forecast.dateOf(due(322).copy(nextDate = LocalDate.parse("2027-01-04")), 20.0, today))
        assertEquals(LocalDate.parse("2027-01-04"), Forecast.dateOf(due(322).copy(nextDate = LocalDate.parse("2027-01-05")), 20.0, today))
    }

    @Test
    fun 半年より古い値は始まりに使わない() {
        assertNull(Forecast.kmPerDay(listOf(at(700, 10_000), at(5, 50_000)), emptyList(), now))
        assertEquals(20.0, Forecast.kmPerDay(listOf(at(700, 10_000), at(40, 49_200), at(0, 50_000)), emptyList(), now)!!, 1e-9)
    }

    @Test
    fun 最後の値が半年より古ければ直近90日の走行だけで出す() {
        val trips = listOf(trip(150, 999.0), trip(60, 500.0), trip(10, 400.0))
        assertEquals(10.0, Forecast.kmPerDay(listOf(at(200, 48_000)), trips, now)!!, 1e-9)
    }
}

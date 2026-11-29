package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MaintenanceDueTest {
    private fun d(s: String) = LocalDate.parse(s)

    private fun item(
        id: Long = 1, km: Int? = null, months: Int? = null,
        baseDate: String? = null, baseKm: Int? = null,
        overrideDate: String? = null, overrideKm: Int? = null, overrideSetOn: String? = null,
    ) = MaintenanceItem(
        id, "項目$id", km, months, baseDate?.let(::d), baseKm,
        overrideDate?.let(::d), overrideKm, overrideSetOn?.let(::d), 0,
    )

    private fun rec(id: Long, date: String, km: Int, vararg items: Long) =
        MaintenanceRecord(id, d(date), km, 0, "", items.toList())

    @Test
    fun 一万kmか12か月の項目は早く来る方まで残りを出す() {
        val oil = item(km = 10_000, months = 12)
        val due = MaintenanceDue.compute(oil, listOf(rec(1, "2026-01-10", 40_000, 1)), d("2026-11-29"), 48_312)
        assertEquals(d("2027-01-10"), due.nextDate)
        assertEquals(50_000, due.nextKm)
        assertEquals(42L, due.remainingDays)
        assertEquals(1_688, due.remainingKm)
    }

    @Test
    fun 月末に実施した1か月ごとの項目は翌月の末日が次回() {
        val due = MaintenanceDue.compute(item(months = 1, baseDate = "2026-01-31"), emptyList(), d("2026-02-01"), null)
        assertEquals(d("2026-02-28"), due.nextDate)
    }

    @Test
    fun うるう日に実施した12か月ごとの項目は翌年2月28日が次回() {
        assertEquals(d("2028-02-28"), MaintenanceDue.compute(item(months = 12, baseDate = "2027-02-28"), emptyList(), d("2027-03-01"), null).nextDate)
        assertEquals(d("2029-02-28"), MaintenanceDue.compute(item(months = 12, baseDate = "2028-02-29"), emptyList(), d("2028-03-01"), null).nextDate)
    }

    @Test
    fun 車検は入れた満了日までの日数が出る() {
        val shaken = item(months = 24, overrideDate = "2027-03-14", overrideSetOn = "2026-11-29")
        val due = MaintenanceDue.compute(shaken, emptyList(), d("2026-11-29"), 48_312)
        assertEquals(d("2027-03-14"), due.nextDate)
        assertEquals(105L, due.remainingDays)
        assertNull(due.remainingKm)
        assertEquals(105.0 / 730.0, due.fraction!!, 1e-9)
    }

    @Test
    fun 直接入れた次回は間隔の計算より優先する() {
        val oil = item(km = 10_000, months = 12, overrideDate = "2027-03-01", overrideKm = 52_000, overrideSetOn = "2026-11-20")
        val due = MaintenanceDue.compute(oil, listOf(rec(1, "2026-01-10", 40_000, 1)), d("2026-11-29"), 48_312)
        assertEquals(d("2027-03-01"), due.nextDate)
        assertEquals(52_000, due.nextKm)
    }

    @Test
    fun 直接入れた日より後に整備を記録すると間隔の計算に戻る() {
        val oil = item(km = 10_000, months = 12, overrideDate = "2027-03-01", overrideKm = 52_000, overrideSetOn = "2026-11-20")
        val due = MaintenanceDue.compute(oil, listOf(rec(1, "2026-11-25", 48_000, 1)), d("2026-11-29"), 48_312)
        assertEquals(d("2027-11-25"), due.nextDate)
        assertEquals(58_000, due.nextKm)
    }

    @Test
    fun 前回はその項目を含む整備のうち日付が最も新しい記録() {
        val records = listOf(rec(1, "2025-12-01", 35_000, 1, 2), rec(2, "2026-06-01", 44_000, 2), rec(3, "2026-03-01", 40_000, 1))
        assertEquals(d("2026-03-01") to 40_000, MaintenanceDue.lastDone(1, records))
        assertEquals(d("2026-06-01") to 44_000, MaintenanceDue.lastDone(2, records))
        assertNull(MaintenanceDue.lastDone(9, records))
    }

    @Test
    fun 記録より入れた前回の方が新しければ入れた前回を使う() {
        val it = item(months = 12, baseDate = "2026-05-01", baseKm = 42_000)
        val due = MaintenanceDue.compute(it, listOf(rec(1, "2026-01-10", 40_000, 1)), d("2026-11-29"), 48_312)
        assertEquals(d("2027-05-01"), due.nextDate)
    }

    @Test
    fun 期限切れか残り14日以下か500km以下なら赤くする() {
        val today = d("2026-11-29")
        assertTrue(MaintenanceDue.compute(item(months = 1, baseDate = "2026-11-12"), emptyList(), today, null).warn)
        assertFalse(MaintenanceDue.compute(item(months = 1, baseDate = "2026-11-15"), emptyList(), today, null).warn)
        assertTrue(MaintenanceDue.compute(item(km = 10_000, baseDate = "2026-01-01", baseKm = 38_800), emptyList(), today, 48_312).warn)
        assertFalse(MaintenanceDue.compute(item(km = 10_000, baseDate = "2026-01-01", baseKm = 38_900), emptyList(), today, 48_312).warn)
        assertTrue(MaintenanceDue.compute(item(months = 1, baseDate = "2026-09-01"), emptyList(), today, null).warn)
    }

    @Test
    fun 日数と距離のうち残りの割合が小さい方を表示に使う() {
        val today = d("2026-11-29")
        val records = listOf(rec(1, "2026-01-10", 40_000, 1))
        assertFalse(MaintenanceDue.compute(item(km = 10_000, months = 12), records, today, 48_312).kmIsCloser)
        assertTrue(MaintenanceDue.compute(item(km = 10_000, months = 12), listOf(rec(1, "2026-06-01", 39_500, 1)), today, 48_312).kmIsCloser)
        assertTrue(MaintenanceDue.compute(item(km = 10_000), records, today, 48_312).kmIsCloser)
        assertFalse(MaintenanceDue.compute(item(months = 12), records, today, 48_312).kmIsCloser)
    }

    @Test
    fun 記録が無い項目は未記録で次回が無い() {
        val due = MaintenanceDue.compute(item(km = 10_000, months = 12), emptyList(), d("2026-11-29"), 48_312)
        assertFalse(due.recorded)
        assertNull(due.nextDate)
        assertFalse(due.warn)
    }

    @Test
    fun 残りの割合は日数と距離の小さい方で並べると未記録は後ろ() {
        val today = d("2026-11-29")
        val records = listOf(rec(1, "2026-01-10", 40_000, 1))
        val oil = item(id = 1, km = 10_000, months = 12)
        val air = item(id = 2, months = 1, baseDate = "2026-11-26")
        val none = item(id = 3, months = 24)
        val shaken = item(id = 4, months = 24, baseDate = "2025-03-14")
        val dues = MaintenanceDue.sortForHome(listOf(none, shaken, oil, air).map { MaintenanceDue.compute(it, records, today, 48_312) })
        assertEquals(listOf(1L, 4L, 2L, 3L), dues.map { it.item.id })
        assertEquals(42.0 / 365.0, dues[0].fraction!!, 1e-9)
        assertEquals(105.0 / 730.0, dues[1].fraction!!, 1e-9)
        assertEquals(27.0 / 30.0, dues[2].fraction!!, 1e-9)
    }
}

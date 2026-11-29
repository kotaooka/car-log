package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OdometerCheckTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun fuel(id: Long, date: String, odo: Int) = FuelEntry(id, d(date), odo, 3000, 5000, true, "")
    private fun rec(id: Long, date: String, odo: Int) = MaintenanceRecord(id, d(date), odo, 0, "", emptyList())

    private val fuel = listOf(fuel(1, "2026-11-12", 48_000), fuel(2, "2026-11-26", 48_312))
    private val records = listOf(rec(10, "2026-11-20", 48_200))

    @Test
    fun 前回48312kmに48000kmを入れると警告する() {
        val prev = OdometerCheck.previousKm(fuel, records, d("2026-11-29"))
        assertEquals(48_312, prev)
        assertTrue(OdometerCheck.isBelowPrevious(48_000, prev))
    }

    @Test
    fun 前回と同じ値や大きい値は警告しない() {
        assertFalse(OdometerCheck.isBelowPrevious(48_312, 48_312))
        assertFalse(OdometerCheck.isBelowPrevious(48_746, 48_312))
        assertFalse(OdometerCheck.isBelowPrevious(48_746, null))
    }

    @Test
    fun 編集中の自分の記録とは比べない() {
        assertEquals(48_200, OdometerCheck.previousKm(fuel, records, d("2026-11-29"), excludeFuelId = 2))
        assertEquals(48_312, OdometerCheck.previousKm(fuel, records, d("2026-11-29"), excludeRecordId = 10))
    }

    @Test
    fun 同じ日の後の記録がある古い記録を直すときは前の日までと比べる() {
        val sameDay = listOf(fuel(1, "2026-11-26", 48_000), fuel(2, "2026-11-29", 48_100), fuel(3, "2026-11-29", 48_312))
        assertEquals(48_000, OdometerCheck.previousKm(sameDay, emptyList(), d("2026-11-29"), excludeFuelId = 2))
        assertEquals(48_312, OdometerCheck.previousKm(sameDay, emptyList(), d("2026-11-29")))
    }

    @Test
    fun 入れた日付より後の記録とは比べない() {
        assertEquals(48_000, OdometerCheck.previousKm(fuel, records, d("2026-11-15")))
        assertNull(OdometerCheck.previousKm(fuel, records, d("2026-11-01")))
    }
}

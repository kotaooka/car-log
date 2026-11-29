package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.FuelEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class FuelEconomyTest {

    private fun fuel(id: Long, odo: Int, liters: Double, yen: Int, full: Boolean, date: String = "2026-11-01") =
        FuelEntry(id, LocalDate.parse(date), odo, Math.round(liters * 100).toInt(), yen, full, "")

    @Test
    fun 満タンから途中を挟んで満タンまでの燃費は距離を給油量の合計で割った値() {
        val entries = listOf(
            fuel(1, 10_000, 40.0, 7_000, true),
            fuel(2, 10_300, 15.0, 2_600, false),
            fuel(3, 10_620, 30.0, 5_200, true),
        )
        val segments = FuelEconomy.segments(entries)
        assertEquals(1, segments.size)
        assertEquals(3L, segments[0].endEntryId)
        assertEquals(620, segments[0].distanceKm)
        assertEquals(620.0 / 45.0, segments[0].kmPerL, 1e-9)
    }

    @Test
    fun 最初の満タンと途中までの給油には燃費が付かない() {
        val entries = listOf(
            fuel(1, 9_800, 10.0, 1_800, false),
            fuel(2, 10_000, 40.0, 7_000, true),
            fuel(3, 10_300, 15.0, 2_600, false),
            fuel(4, 10_620, 30.0, 5_200, true),
        )
        val ids = FuelEconomy.segments(entries).map { it.endEntryId }
        assertEquals(listOf(4L), ids)
    }

    @Test
    fun 平均燃費は区間の単純平均ではなく総距離を総給油量で割った値() {
        val entries = listOf(
            fuel(1, 10_000, 40.0, 7_000, true),
            fuel(2, 10_600, 40.0, 7_000, true),
            fuel(3, 11_200, 60.0, 10_500, true),
        )
        assertEquals(12.0, FuelEconomy.averageKmPerL(entries)!!, 1e-9)
    }

    @Test
    fun 満タンが1回だけなら平均燃費は無い() {
        val entries = listOf(fuel(1, 10_000, 40.0, 7_000, true), fuel(2, 10_300, 15.0, 2_600, false))
        assertNull(FuelEconomy.averageKmPerL(entries))
        assertNull(FuelEconomy.fuelCostPerKm(entries))
    }

    @Test
    fun 単価は金額を給油量で割った値で5180円と29_6Lなら175円() {
        assertEquals(175.0, FuelEconomy.unitPrice(2_960, 5_180)!!, 1e-9)
        assertNull(FuelEconomy.unitPrice(0, 5_180))
    }

    @Test
    fun 一キロあたりの燃料費は区間の金額の合計を総距離で割った値() {
        val entries = listOf(
            fuel(1, 10_000, 40.0, 7_000, true),
            fuel(2, 10_300, 15.0, 2_600, false),
            fuel(3, 10_620, 30.0, 5_200, true),
            fuel(4, 10_700, 5.0, 900, false),
        )
        assertEquals(7_800.0 / 620.0, FuelEconomy.fuelCostPerKm(entries)!!, 1e-9)
    }

    @Test
    fun 距離が進んでいない満タンを挟んでも給油量を捨てずに次の満タンで計算する() {
        val entries = listOf(
            fuel(1, 10_000, 40.0, 7_000, true),
            fuel(2, 10_000, 0.5, 90, true),
            fuel(3, 10_300, 15.0, 2_600, false),
            fuel(4, 10_620, 30.0, 5_200, true),
        )
        val s = FuelEconomy.segments(entries).single()
        assertEquals(620, s.distanceKm)
        assertEquals(4_550, s.centiliters)
    }

    @Test
    fun 入力中の給油を含めた燃費を保存前に出せる() {
        val existing = listOf(fuel(1, 48_312, 30.0, 5_000, true))
        val draft = fuel(0, 48_746, 29.6, 5_180, true)
        assertEquals(434.0 / 29.6, FuelEconomy.kmPerLIfSaved(existing, draft)!!, 1e-9)
        assertNull(FuelEconomy.kmPerLIfSaved(existing, draft.copy(fullTank = false)))
    }
}

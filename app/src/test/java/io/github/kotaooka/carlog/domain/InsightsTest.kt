package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InsightsTest {
    private val today = LocalDate.parse("2026-12-19")

    private fun fills(vararg kmPerL: Int): List<FuelEntry> {
        var km = 10_000
        val first = FuelEntry(1, today.minusDays(10L * (kmPerL.size + 1)), km, 3_000, 5_000, true, "")
        return listOf(first) + kmPerL.mapIndexed { i, e ->
            km += e * 30
            FuelEntry(i + 2L, today.minusDays(10L * (kmPerL.size - i)), km, 3_000, 5_000, true, "")
        }
    }

    private fun facts(
        fuel: List<FuelEntry> = emptyList(), dues: List<Due> = emptyList(), odometer: Odometer? = null, lastKm: Int? = null,
        range: Range? = null, pace: Double? = null, day: LocalDate = today, month: MonthCost? = null, monthKm: Double = 0.0,
    ) = InsightFacts(day, fuel, dues, odometer, lastKm, range, pace, month, monthKm)

    private fun kinds(f: InsightFacts) = Insights.of(f).map { it.kind }

    private fun due(remainingKm: Int) =
        Due(MaintenanceItem(7, "エンジンオイル", 15_000, null, null, null, null, null, null, 0), null, null, null, 48_000 + remainingKm, null, remainingKm, 0.1, false, true)

    @Test
    fun 記録が無ければ何も言わない() {
        assertTrue(Insights.of(facts()).isEmpty())
    }

    @Test
    fun 直近2回の燃費が前より15パーセント以上低いと知らせる() {
        val found = Insights.of(facts(fuel = fills(15, 15, 15, 12, 12))).single { it.kind == InsightKind.ECONOMY_DROP }
        assertEquals("直近 2 回の燃費が、いつもより 20% 低めです", found.title)
        assertEquals("economy:6", found.key)
    }

    @Test
    fun 低下が15パーセントに届かないときや比べる記録が3回に満たないときは言わない() {
        assertTrue(InsightKind.ECONOMY_DROP !in kinds(facts(fuel = fills(15, 15, 15, 13, 13))))
        assertTrue(InsightKind.ECONOMY_DROP !in kinds(facts(fuel = fills(15, 15, 12, 12))))
    }

    @Test
    fun 一年より前の燃費とは比べない() {
        val old = fills(20, 20, 20, 15, 15).mapIndexed { i, e -> if (i < 4) e.copy(date = e.date.minusDays(500)) else e }
        assertTrue(InsightKind.ECONOMY_DROP !in kinds(facts(fuel = old)))
    }

    @Test
    fun 五回以上の記録で一番良い燃費が出たら知らせる() {
        assertTrue(InsightKind.ECONOMY_BEST in kinds(facts(fuel = fills(14, 13, 15, 14, 16))))
        assertTrue(InsightKind.ECONOMY_BEST !in kinds(facts(fuel = fills(14, 13, 15, 16))))
        assertTrue(InsightKind.ECONOMY_BEST !in kinds(facts(fuel = fills(14, 13, 16, 14, 16))))
    }

    @Test
    fun 燃料が残り15パーセント以下なら給油をすすめる() {
        assertEquals("あと約 84 km で燃料が無くなりそうです", Insights.of(facts(range = Range(84, 0.14))).single().title)
        assertTrue(kinds(facts(range = Range(90, 0.16))).isEmpty())
    }

    @Test
    fun 距離で決まる整備が30日以内に来そうなら先に知らせる() {
        val found = Insights.of(facts(dues = listOf(due(580)), pace = 20.0)).single()
        assertEquals(InsightKind.CARE_SOON, found.kind)
        assertEquals("エンジンオイルは 1月中旬ごろに時期が来そうです", found.title)
        assertEquals(7L, found.itemId)
    }

    @Test
    fun すでに注意が出ている整備と30日より先の整備は言わない() {
        assertTrue(kinds(facts(dues = listOf(due(500)), pace = 20.0)).isEmpty())
        assertTrue(kinds(facts(dues = listOf(due(640)), pace = 20.0)).isEmpty())
    }

    @Test
    fun 推定で1500km以上進んだらメーターの値をすすめる() {
        assertEquals(InsightKind.METER, Insights.of(facts(odometer = Odometer(49_500, true), lastKm = 48_000)).single().kind)
        assertTrue(kinds(facts(odometer = Odometer(49_499, true), lastKm = 48_000)).isEmpty())
    }

    @Test
    fun 一万kmの節目の100km前から100km後まで知らせる() {
        fun title(km: Int) = Insights.of(facts(odometer = Odometer(km, false), lastKm = km)).singleOrNull()?.title
        assertNull(title(49_899))
        assertEquals("あと 100 km で 50,000 km です", title(49_900))
        assertEquals("50,000 km を走りました", title(50_000))
        assertEquals("50,000 km を走りました", title(50_100))
        assertNull(title(50_101))
        assertNull(title(50))
    }

    @Test
    fun 月の初めの7日間は先月のまとめを出す() {
        val month = MonthCost(java.time.YearMonth.of(2026, 11), 12_300, 4_000)
        val found = Insights.of(facts(day = LocalDate.parse("2026-12-07"), month = month, monthKm = 420.4)).single()
        assertEquals("11月は 420 km 走り、16,300 円かかりました", found.title)
        assertTrue(kinds(facts(day = LocalDate.parse("2026-12-08"), month = month, monthKm = 420.4)).isEmpty())
        assertTrue(kinds(facts(day = LocalDate.parse("2026-12-01"), month = month.copy(fuelYen = 0, maintenanceYen = 0))).isEmpty())
    }

    @Test
    fun 急ぐものから並べる() {
        val f = facts(fuel = fills(15, 15, 15, 12, 12), range = Range(40, 0.1), odometer = Odometer(50_000, true), lastKm = 48_000)
        assertEquals(listOf(InsightKind.REFUEL, InsightKind.ECONOMY_DROP, InsightKind.METER, InsightKind.MILESTONE), kinds(f))
    }
}

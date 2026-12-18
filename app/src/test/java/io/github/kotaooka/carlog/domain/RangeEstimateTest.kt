package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.FuelEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RangeEstimateTest {
    private fun fuel(id: Long, km: Int, liters: Int, full: Boolean = true) =
        FuelEntry(id, LocalDate.of(2026, 12, id.toInt()), km, liters * 100, 5000, full, "")

    private val fills = listOf(fuel(1, 1_000, 30), fuel(2, 1_400, 40))

    @Test
    fun `満タン 50 L で 10 km 毎 L なら 120 km 走った後は残り 380 km`() {
        val r = RangeEstimate.of(50, fills, 1_520)!!
        assertEquals(380, r.km)
        assertEquals(0.76, r.fraction, 0.0001)
    }

    @Test
    fun `満タンでない給油は入れた分だけ戻す`() {
        assertEquals(330, RangeEstimate.of(50, fills + fuel(3, 1_600, 10, full = false), 1_670)!!.km)
    }

    @Test
    fun `継ぎ足しても満タンの距離を超えない`() {
        assertEquals(500, RangeEstimate.of(50, fills + fuel(3, 1_410, 30, full = false), 1_410)!!.km)
    }

    @Test
    fun `計算が 0 を下回ったら 0 にする`() {
        assertEquals(0, RangeEstimate.of(50, fills, 2_500)!!.km)
    }

    @Test
    fun `容量が未設定、燃費がまだ出ない、距離が分からないときは出さない`() {
        assertNull(RangeEstimate.of(null, fills, 1_520))
        assertNull(RangeEstimate.of(0, fills, 1_520))
        assertNull(RangeEstimate.of(50, fills.take(1), 1_520))
        assertNull(RangeEstimate.of(50, fills, null))
    }
}

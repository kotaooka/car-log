package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class OdometerEstimateTest {
    private val hour = 3_600_000L
    private fun trip(startHour: Long, km: Double, hours: Long = 1) =
        TripSummary(startHour * hour, (startHour + hours) * hour, km * 1000)

    @Test
    fun `メーターの値が一つも無ければ推定しない`() {
        assertNull(OdometerEstimate.of(emptyList(), listOf(trip(1, 10.0))))
    }

    @Test
    fun `走行が無ければ最後の値のままで推定と付けない`() {
        val e = OdometerEstimate.of(listOf(OdometerReading(0, 47_000), OdometerReading(10 * hour, 47_699)), emptyList())!!
        assertEquals(47_699, e.km)
        assertFalse(e.estimated)
    }

    @Test
    fun `最後の値の後の走行だけを足して推定と付ける`() {
        val e = OdometerEstimate.of(listOf(OdometerReading(10 * hour, 48_000)), listOf(trip(2, 99.0), trip(12, 23.4), trip(20, 22.9)))!!
        assertEquals(48_046, e.km)
        assertTrue(e.estimated)
    }

    @Test
    fun `走行の途中で値を入れたら残りの時間の分だけ足す`() {
        val e = OdometerEstimate.of(listOf(OdometerReading(11 * hour, 48_000)), listOf(trip(10, 40.0, hours = 4)))!!
        assertEquals(48_030, e.km)
    }

    @Test
    fun `新しい値を入れると推定が消える`() {
        val e = OdometerEstimate.of(listOf(OdometerReading(0, 48_000), OdometerReading(30 * hour, 48_050)), listOf(trip(10, 46.0)))!!
        assertEquals(48_050, e.km)
        assertFalse(e.estimated)
    }

    @Test
    fun `メーターが 105 km 進む間に GPS が 100 km なら次の 200 km は 210 km と数える`() {
        val e = OdometerEstimate.of(
            listOf(OdometerReading(0, 1_000), OdometerReading(10 * hour, 1_105)),
            listOf(trip(2, 100.0), trip(12, 200.0)),
        )!!
        assertEquals(1_315, e.km)
    }

    @Test
    fun `ずれが 1 割を超える区間は記録の漏れとみなして補正に使わない`() {
        val e = OdometerEstimate.of(
            listOf(OdometerReading(0, 1_000), OdometerReading(10 * hour, 1_300)),
            listOf(trip(2, 100.0), trip(12, 200.0)),
        )!!
        assertEquals(1_500, e.km)
    }

    @Test
    fun `短い区間は 1 km の丸めの影響が大きいので補正に使わない`() {
        val e = OdometerEstimate.of(
            listOf(OdometerReading(0, 1_000), OdometerReading(10 * hour, 1_021)),
            listOf(trip(2, 20.0), trip(12, 200.0)),
        )!!
        assertEquals(1_221, e.km)
    }

    @Test
    fun `同じ時刻の値は大きい方を使う`() {
        assertEquals(500, OdometerEstimate.of(listOf(OdometerReading(5, 500), OdometerReading(5, 400)), emptyList())!!.km)
    }

    @Test
    fun `今日の記録は今の時刻、過去の日付はその日の終わりとして扱う`() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val now = 1_797_638_400_000L
        assertEquals(now, OdometerEstimate.readingTime(LocalDate.of(2026, 12, 19), now, tokyo))
        assertEquals(1_797_606_000_000L, OdometerEstimate.readingTime(LocalDate.of(2026, 12, 18), now, tokyo))
    }

    @Test
    fun `過去の時点の推定は、その後の走行とメーターの値を含めない`() {
        val readings = listOf(OdometerReading(0, 1_000), OdometerReading(20 * hour, 1_300))
        val trips = listOf(trip(2, 100.0), trip(12, 200.0))
        assertEquals(Odometer(1_100, true), OdometerEstimate.of(readings, trips, 10 * hour))
        assertEquals(Odometer(1_000, false), OdometerEstimate.of(readings, trips, 1 * hour))
        assertEquals(null, OdometerEstimate.of(readings.drop(1), trips, 10 * hour))
    }
}

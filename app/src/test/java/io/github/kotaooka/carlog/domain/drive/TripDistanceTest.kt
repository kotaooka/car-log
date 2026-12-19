package io.github.kotaooka.carlog.domain.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripDistanceTest {
    private fun fix(sec: Int, lat: Double, lon: Double = 0.0, accuracy: Float = 5f, speed: Float? = null) =
        Fix(sec * 1000L, lat, lon, accuracy, speed)

    @Test
    fun `子午線に沿って緯度 0_01 度を進むと 地球の平均半径での手計算 1111_9 m になる`() {
        val d = TripDistance()
        for (i in 0..50) d.add(fix(i * 2, i * 0.0002))
        assertEquals(1111.9, d.meters, 1.0)
    }

    @Test
    fun `北緯 60 度で経度 0_01 度を進むと 赤道の半分の約 556 m になる`() {
        val d = TripDistance()
        for (i in 0..20) d.add(fix(i * 3, 60.0, i * 0.0005))
        assertEquals(556.0, d.meters, 1.0)
    }

    @Test
    fun `止まっている間に位置が数 m 揺れても距離は増えない`() {
        val d = TripDistance()
        val jitter = listOf(0.0, 0.00004, -0.00003, 0.00005, -0.00004, 0.00002)
        for (i in 0 until 600) d.add(fix(i, 35.0 + jitter[i % jitter.size], 135.0 - jitter[(i + 2) % jitter.size]))
        assertEquals(0.0, d.meters, 0.0)
    }

    @Test
    fun `速度がほぼ 0 と分かる間は 位置がゆっくり流れても距離に足さない`() {
        val d = TripDistance()
        for (i in 0 until 100) d.add(fix(i, 35.0 + i * 0.00001, speed = 0.1f))
        assertEquals(0.0, d.meters, 0.0)
    }

    @Test
    fun `誤差の大きい点は使わない`() {
        val d = TripDistance()
        assertTrue(d.add(fix(0, 0.0)))
        assertFalse(d.add(fix(10, 0.002, accuracy = 80f)))
        assertTrue(d.add(fix(20, 0.001)))
        assertEquals(111.2, d.meters, 0.2)
    }

    @Test
    fun `一瞬だけ 5 km 先へ飛んだ点は使わない`() {
        val d = TripDistance()
        d.add(fix(0, 0.0))
        assertFalse(d.add(fix(1, 0.045)))
        d.add(fix(10, 0.001))
        assertEquals(111.2, d.meters, 0.2)
    }

    @Test
    fun `トンネルで 2 分途切れても 入口と出口の間を直線で足す`() {
        val d = TripDistance()
        d.add(fix(0, 0.0))
        d.add(fix(120, 0.02))
        assertEquals(2223.9, d.meters, 1.0)
    }

    @Test
    fun `時刻が戻った点は使わない`() {
        val d = TripDistance()
        d.add(fix(10, 0.0))
        assertFalse(d.add(fix(5, 0.001)))
        assertEquals(0.0, d.meters, 0.0)
    }
}

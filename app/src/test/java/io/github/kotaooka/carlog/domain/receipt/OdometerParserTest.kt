package io.github.kotaooka.carlog.domain.receipt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OdometerParserTest {
    private fun check(km: Int, sure: Boolean, expectedKm: Int?, lines: List<TextLine>) {
        val r = OdometerParser.parse(lines, expectedKm)
        assertEquals(km, r?.value)
        assertEquals(sure, r?.sure)
    }

    @Test
    fun 総走行距離の表示をトリップや時刻や外気温と区別する() =
        check(48_312, true, null, paper("12:34|8℃", "TRIP A|312.4 km", "ODO|48312 km"))

    @Test
    fun 推定値に近い数字を選ぶ() =
        check(48_312, true, 48_290, paper("3124 km", "48312 km", "520 km"))

    @Test
    fun 目印も推定値も無ければ桁の多い数字を確かめる印つきで返す() =
        check(48_312, false, null, paper("0 20 40 60 80 100 120 140 160 180", "48312", "312.4"))

    @Test
    fun 目印があっても推定値から大きく外れたら確かめる() =
        check(43_312, false, 48_290, paper("ODO 43312 km"))

    @Test
    fun 一桁ずつ分かれた数字と先頭のゼロを読む() =
        check(48_312, true, 48_290, paper("0|4|8|3|1|2", "km/h"))

    @Test
    fun オーやエルの読み間違いとカンマを直す() {
        check(48_310, true, 48_290, paper("ODO|4831O km"))
        check(148_310, true, 148_290, paper("ODO|l48,310km"))
    }

    @Test
    fun 目印と数字が上下に分かれていても結び付ける() =
        check(9_876, true, null, paper("TRIP", "312", "ODO", "9876"))

    @Test
    fun 目印と数字がつながっていても読む() =
        check(48_312, true, null, paper("ODO48312km"))

    @Test
    fun 走れる距離や点検までの距離を選ばない() =
        check(48_312, true, null, paper("航続可能距離 5200 km", "オイル交換まで 15000 km", "総走行距離 48312 km"))

    @Test
    fun トリップや速度しか無ければ空になる() {
        assertNull(OdometerParser.parse(paper("TRIP A 312.4 km", "12:34", "60 km/h", "21.5 km/L", "8°C"), 48_290))
        assertNull(OdometerParser.parse(emptyList(), null))
    }
}

package io.github.kotaooka.carlog.domain.drive

import org.junit.Assert.assertEquals
import org.junit.Test

class PathThinTest {
    private fun at(eastM: Double, northM: Double) = GeoPoint(northM / 111_195.0, eastM / 111_195.0)

    @Test
    fun まっすぐな道は両端だけ残る() {
        val path = (0..100).map { at(it * 10.0, 0.0) }
        assertEquals(listOf(path.first(), path.last()), PathThin.simplify(path, 15.0))
    }

    @Test
    fun 許した幅より外れた角は残し内側の揺れは捨てる() {
        val corner = at(500.0, 400.0)
        val path = listOf(at(0.0, 0.0), at(250.0, 210.0), corner, at(750.0, 410.0), at(1000.0, 400.0))
        assertEquals(listOf(path.first(), corner, path.last()), PathThin.simplify(path, 15.0))
    }

    @Test
    fun 行って戻る道は折り返しを残す() {
        val path = listOf(at(0.0, 0.0), at(500.0, 0.0), at(1000.0, 0.0), at(500.0, 0.0), at(0.0, 0.0))
        assertEquals(listOf(path[0], path[2], path[4]), PathThin.simplify(path, 15.0))
    }

    @Test
    fun 点が2つ以下ならそのまま() {
        assertEquals(listOf(at(0.0, 0.0)), PathThin.simplify(listOf(at(0.0, 0.0)), 15.0))
        assertEquals(emptyList<GeoPoint>(), PathThin.simplify(emptyList(), 15.0))
    }
}

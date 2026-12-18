package io.github.kotaooka.carlog.domain.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapFitTest {
    private val frame = Frame(50f, 100f, 350f, 400f)

    @Test
    fun `赤道の経度 0_01 度を 300 の幅に収める縮尺は 14_364`() {
        val view = MapFit.fit(listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.01)), frame, 0.0, 20.0)
        assertEquals(14.364, view.zoom, 0.001)
        assertEquals(50f, view.place(GeoPoint(0.0, 0.0)).x, 0.1f)
        assertEquals(350f, view.place(GeoPoint(0.0, 0.01)).x, 0.1f)
        assertEquals(250f, view.place(GeoPoint(0.0, 0.01)).y, 0.1f)
    }

    @Test
    fun `北は上、東は右に出る`() {
        val view = MapFit.fit(listOf(GeoPoint(35.0, 139.0)), frame, 0.0, 16.0)
        assertEquals(16.0, view.zoom, 0.0)
        assertTrue(view.place(GeoPoint(35.001, 139.0)).y < 250f)
        assertTrue(view.place(GeoPoint(35.0, 139.001)).x > 200f)
    }

    @Test
    fun `東を上に回すと東の点が上に出る`() {
        val view = MapFit.fit(listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.01)), frame, 90.0, 20.0)
        assertEquals(100f, view.place(GeoPoint(0.0, 0.01)).y, 0.1f)
        assertEquals(200f, view.place(GeoPoint(0.0, 0.01)).x, 0.1f)
    }

    @Test
    fun `傾けない立体の計算は平らな計算と同じで、傾けると奥が縮む`() {
        val flat = Ground.project(100f, -200f, 0.0, 1200f, 200f, 480f)
        assertEquals(300f, flat.x, 0.01f)
        assertEquals(280f, flat.y, 0.01f)
        val far = Ground.project(100f, -200f, 60.0, 1200f, 0f, 0f)
        assertEquals(100f * 1200f / (1200f + 200f * 0.8660254f), far.x, 0.01f)
        assertEquals(-100f * 1200f / (1200f + 200f * 0.8660254f), far.y, 0.01f)
    }

    @Test
    fun `到着の向きは最後の 30 m から出す`() {
        val north = listOf(GeoPoint(35.0, 139.0), GeoPoint(35.001, 139.0))
        assertEquals(0.0, MapFit.heading(north)!!, 0.01)
        val thenEast = north + GeoPoint(35.001, 139.001)
        assertEquals(90.0, MapFit.heading(thenEast)!!, 0.5)
        assertEquals(null, MapFit.heading(north.take(1)))
    }

    @Test
    fun `間引いても始まりと終わりは残る`() {
        val path = (0..999).map { GeoPoint(35.0 + it * 0.0001, 139.0) }
        val thin = MapFit.thin(path, 200)
        assertTrue(thin.size <= 200)
        assertEquals(path.first(), thin.first())
        assertEquals(path.last(), thin.last())
    }
}

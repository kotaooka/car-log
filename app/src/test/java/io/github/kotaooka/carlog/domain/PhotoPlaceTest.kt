package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoPlaceTest {
    private fun assertPlaced(left: Float, top: Float, width: Float, height: Float, p: Placed) {
        assertEquals(left, p.left, 0.01f)
        assertEquals(top, p.top, 0.01f)
        assertEquals(width, p.width, 0.01f)
        assertEquals(height, p.height, 0.01f)
    }

    @Test
    fun `横長の写真は横幅いっぱいで、縦の真ん中に置く`() {
        assertPlaced(0f, 50f, 400f, 200f, PhotoPlace().on(2000, 1000, 400f, 300f))
    }

    @Test
    fun `縦長の写真は横幅いっぱいで、上下の余りを切る`() {
        assertPlaced(0f, -250f, 400f, 800f, PhotoPlace().on(1000, 2000, 400f, 300f))
        assertPlaced(0f, 0f, 400f, 800f, PhotoPlace(y = 0f).on(1000, 2000, 400f, 300f))
        assertPlaced(0f, -500f, 400f, 800f, PhotoPlace(y = 1f).on(1000, 2000, 400f, 300f))
    }

    @Test
    fun `指を右下へ動かすと写真も同じだけ右下へ動く`() {
        val start = PhotoPlace(zoom = 2f)
        val before = start.on(1000, 1000, 400f, 300f)
        val after = start.moved(30f, 20f, 1f, 1000, 1000, 400f, 300f).on(1000, 1000, 400f, 300f)
        assertEquals(before.left + 30f, after.left, 0.01f)
        assertEquals(before.top + 20f, after.top, 0.01f)
    }

    @Test
    fun `端を越えて動かしても、すき間は空かず、戻すとすぐ動く`() {
        val far = PhotoPlace(zoom = 2f).moved(9000f, 0f, 1f, 1000, 1000, 400f, 300f)
        assertEquals(0f, far.on(1000, 1000, 400f, 300f).left, 0.01f)
        assertEquals(-10f, far.moved(-10f, 0f, 1f, 1000, 1000, 400f, 300f).on(1000, 1000, 400f, 300f).left, 0.01f)
    }

    @Test
    fun `拡大は 1 倍から 5 倍まで`() {
        assertEquals(1f, PhotoPlace().moved(0f, 0f, 0.2f, 1000, 1000, 400f, 300f).zoom, 0f)
        assertEquals(5f, PhotoPlace().moved(0f, 0f, 99f, 1000, 1000, 400f, 300f).zoom, 0f)
    }
}

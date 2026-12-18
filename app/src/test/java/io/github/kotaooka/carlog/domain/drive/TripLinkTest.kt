package io.github.kotaooka.carlog.domain.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripLinkTest {
    private fun sec(s: Int) = s * 1000L

    @Test
    fun `つながると始まり 切れて 3 分たつと 切れた時刻で終わる`() {
        val link = TripLink()
        assertEquals(TripLink.Step.Start, link.connected(sec(0)))
        assertEquals(TripLink.Step.Keep, link.disconnected(sec(600)))
        assertEquals(TripLink.Step.Keep, link.tick(sec(779)))
        assertEquals(TripLink.Step.Finish(sec(600)), link.tick(sec(780)))
    }

    @Test
    fun `3 分以内につながり直すと同じ走行のまま続く`() {
        val link = TripLink()
        link.connected(sec(0))
        link.disconnected(sec(600))
        assertEquals(TripLink.Step.Keep, link.connected(sec(700)))
        assertEquals(TripLink.Step.Keep, link.tick(sec(2000)))
    }

    @Test
    fun `つながった知らせが 2 回来ても 2 つ目の走行を始めない`() {
        val link = TripLink()
        link.connected(sec(0))
        assertEquals(TripLink.Step.Keep, link.connected(sec(1)))
    }

    @Test
    fun `切れた知らせが 2 回来ても 終わりの時刻は最初のまま`() {
        val link = TripLink()
        link.connected(sec(0))
        link.disconnected(sec(600))
        link.disconnected(sec(650))
        assertEquals(TripLink.Step.Finish(sec(600)), link.tick(sec(780)))
    }

    @Test
    fun `終わった後につながると新しい走行が始まる`() {
        val link = TripLink()
        link.connected(sec(0))
        link.disconnected(sec(10))
        link.tick(sec(190))
        assertEquals(TripLink.Step.Start, link.connected(sec(300)))
    }

    @Test
    fun `始まっていないときに切れても何も起きない`() {
        val link = TripLink()
        assertEquals(TripLink.Step.Keep, link.disconnected(sec(5)))
        assertEquals(TripLink.Step.Keep, link.tick(sec(500)))
    }

    @Test
    fun `300 m 未満の走行は残さない`() {
        assertFalse(TripLink.worthKeeping(299.9))
        assertTrue(TripLink.worthKeeping(300.0))
    }
}

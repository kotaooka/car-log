package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordHealthTest {
    private val fine = RecordFacts(registered = true, nearby = true, precise = true, always = true, watched = true, locationOn = true, missed = false)

    @Test
    fun すべてそろっていれば何も知らせない() = assertNull(RecordHealth.of(fine))

    @Test
    fun 車を登録していなければ何が足りなくても知らせない() =
        assertNull(RecordHealth.of(RecordFacts(registered = false, nearby = false, precise = false, always = false, watched = false, locationOn = false, missed = true)))

    @Test
    fun 足りないものを1つずつ知らせる() {
        assertEquals(Trouble.NEARBY, RecordHealth.of(fine.copy(nearby = false)))
        assertEquals(Trouble.LOCATION, RecordHealth.of(fine.copy(precise = false)))
        assertEquals(Trouble.ALWAYS, RecordHealth.of(fine.copy(always = false)))
        assertEquals(Trouble.LINK, RecordHealth.of(fine.copy(watched = false)))
        assertEquals(Trouble.LOCATION_OFF, RecordHealth.of(fine.copy(locationOn = false)))
        assertEquals(Trouble.MISSED, RecordHealth.of(fine.copy(missed = true)))
    }

    @Test
    fun 位置情報の許可が無いときは常に許可より先に知らせる() =
        assertEquals(Trouble.LOCATION, RecordHealth.of(fine.copy(precise = false, always = false, missed = true)))

    @Test
    fun 直せる原因があるときは始められなかったことより先に知らせる() =
        assertEquals(Trouble.LOCATION_OFF, RecordHealth.of(fine.copy(locationOn = false, missed = true)))

    @Test
    fun すぐに切れたつながりだけを無かったことにする() {
        assertEquals(true, RecordHealth.brief(linkedAtMs = 1_000_000, lostAtMs = 1_029_999))
        assertEquals(false, RecordHealth.brief(linkedAtMs = 1_000_000, lostAtMs = 1_030_000))
        assertEquals(false, RecordHealth.brief(linkedAtMs = 1_000_000, lostAtMs = null))
    }

    @Test
    fun 直せる原因で始められなかったときは止められたことにしない() {
        assertEquals(false, RecordHealth.blocked(Trouble.ALWAYS))
        assertEquals(false, RecordHealth.blocked(Trouble.LOCATION_OFF))
        assertEquals(true, RecordHealth.blocked(Trouble.MISSED))
        assertEquals(true, RecordHealth.blocked(null))
    }

    @Test
    fun 始められなかった知らせは30秒待ってから出す() {
        assertEquals(false, RecordHealth.missed(missedAtMs = 0, nowMs = 1_000_000, recording = false))
        assertEquals(false, RecordHealth.missed(missedAtMs = 1_000_000, nowMs = 1_029_999, recording = false))
        assertEquals(true, RecordHealth.missed(missedAtMs = 1_000_000, nowMs = 1_030_000, recording = false))
        assertEquals(false, RecordHealth.missed(missedAtMs = 1_000_000, nowMs = 1_030_000, recording = true))
    }
}

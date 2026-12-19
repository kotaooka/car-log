package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NotificationPlannerTest {
    private val today = LocalDate.parse("2026-11-29")

    private fun dueOn(id: Long, name: String, next: String?, nextKm: Int? = null): Due {
        val item = MaintenanceItem(id, name, null, 12, null, null, null, null, null, 0)
        val date = next?.let(LocalDate::parse)
        return Due(item, null, null, date, nextKm, date?.let { java.time.temporal.ChronoUnit.DAYS.between(today, it) }, nextKm?.let { it - 48_000 }, null, false)
    }

    @Test
    fun 次回が7日後なら7日前の通知を出す() {
        val n = NotificationPlanner.plan(listOf(dueOn(1, "車検", "2026-12-06")), today, emptySet())
        assertEquals(1, n.size)
        assertEquals("車検まであと 7 日", n[0].title)
        assertEquals("1:2026-12-06:7", n[0].key)
    }

    @Test
    fun 次回が今日なら当日の通知を出す() {
        val n = NotificationPlanner.plan(listOf(dueOn(2, "タイヤ空気圧", "2026-11-29")), today, emptySet())
        assertEquals("タイヤ空気圧は今日です", n.single().title)
        assertEquals("2:2026-11-29:0", n.single().key)
    }

    @Test
    fun 六日後や八日後や期限切れは出さない() {
        val dues = listOf(dueOn(1, "a", "2026-12-05"), dueOn(2, "b", "2026-12-07"), dueOn(3, "c", "2026-11-20"))
        assertTrue(NotificationPlanner.plan(dues, today, emptySet()).isEmpty())
    }

    @Test
    fun 一度出した通知は出さない() {
        val n = NotificationPlanner.plan(listOf(dueOn(1, "車検", "2026-12-06")), today, setOf("1:2026-12-06:7"))
        assertTrue(n.isEmpty())
    }

    @Test
    fun 距離で決まる項目は残り500kmから一度だけ知らせる() {
        val n = NotificationPlanner.plan(listOf(dueOn(1, "タイヤ", null, 48_300)), today, emptySet()).single()
        assertEquals("タイヤまであと約 300 km", n.title)
        assertEquals("48,300 km が次回の目安です", n.text)
        assertEquals("1:km48300:500", n.key)
        assertTrue(NotificationPlanner.plan(listOf(dueOn(1, "タイヤ", null, 48_300)), today, setOf(n.key)).isEmpty())
        assertTrue(NotificationPlanner.plan(listOf(dueOn(1, "タイヤ", null, 48_501)), today, emptySet()).isEmpty())
    }

    @Test
    fun 走る速さが分かれば時期も書く() {
        val n = NotificationPlanner.plan(listOf(dueOn(1, "タイヤ", null, 48_300)), today, emptySet(), 20.0).single()
        assertEquals("今の走り方だと、12月中旬ごろです", n.text)
    }

    @Test
    fun 次回の距離に着いたら一度だけ知らせる() {
        val n = NotificationPlanner.plan(listOf(dueOn(1, "タイヤ", null, 48_000)), today, setOf("1:km48000:500")).single()
        assertEquals("タイヤの時期になりました", n.title)
        assertEquals("1:km48000:0", n.key)
        assertTrue(NotificationPlanner.plan(listOf(dueOn(1, "タイヤ", null, 47_000)), today, setOf("1:km47000:0")).isEmpty())
    }

    @Test
    fun 間隔の短い項目は間隔の5分の1から知らせる() {
        fun short(nextKm: Int) = dueOn(1, "洗浄", null, nextKm).let { it.copy(item = it.item.copy(intervalKm = 1_000)) }
        assertTrue(NotificationPlanner.plan(listOf(short(48_201)), today, emptySet()).isEmpty())
        assertEquals(1, NotificationPlanner.plan(listOf(short(48_200)), today, emptySet()).size)
    }

    @Test
    fun 日付の通知と重なる日は日付の方だけを出す() {
        val n = NotificationPlanner.plan(listOf(dueOn(1, "エンジンオイル", "2026-12-06", 48_300)), today, emptySet())
        assertEquals("1:2026-12-06:7", n.single().key)
    }

    @Test
    fun 距離の送信済みは同じ次回が続く間だけ残す() {
        val sent = setOf("1:km48300:500", "1:km33300:0", "9:km48300:0")
        assertEquals(setOf("1:km48300:500"), NotificationPlanner.prune(sent, today, listOf(dueOn(1, "タイヤ", null, 48_300))))
    }

    @Test
    fun 古い送信済みの記録は消して溜めない() {
        val kept = NotificationPlanner.prune(setOf("1:2026-12-06:7", "2:2026-09-01:0", "broken"), today)
        assertEquals(setOf("1:2026-12-06:7"), kept)
    }

    @Test
    fun 着いた知らせの後に値が戻っても手前の知らせは出さない() {
        assertTrue(NotificationPlanner.plan(listOf(dueOn(1, "タイヤ", null, 48_100)), today, setOf("1:km48100:0")).isEmpty())
    }

    @Test
    fun 三件以上は一つにまとめる() {
        val three = NotificationPlanner.plan(listOf(dueOn(1, "タイヤ", null, 47_000), dueOn(2, "エンジンオイル", null, 48_100), dueOn(3, "車検", "2026-12-06")), today, emptySet())
        val one = NotificationPlanner.shown(three).single()
        assertEquals("整備の時期のお知らせが 3 件あります", one.title)
        assertEquals("タイヤ、エンジンオイル、車検", one.text)
        assertEquals(null, one.itemId)
        assertEquals(three.take(2), NotificationPlanner.shown(three.take(2)))
    }
}

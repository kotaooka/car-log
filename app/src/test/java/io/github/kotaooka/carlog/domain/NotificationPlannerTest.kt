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
    fun 距離だけで決まる項目は通知しない() {
        assertTrue(NotificationPlanner.plan(listOf(dueOn(1, "タイヤ", null, 48_300)), today, emptySet()).isEmpty())
    }

    @Test
    fun 古い送信済みの記録は消して溜めない() {
        val kept = NotificationPlanner.prune(setOf("1:2026-12-06:7", "2:2026-09-01:0", "broken"), today)
        assertEquals(setOf("1:2026-12-06:7"), kept)
    }
}

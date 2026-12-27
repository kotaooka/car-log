package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.WashKind
import io.github.kotaooka.carlog.domain.model.WashRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WashStatusTest {
    private val today = d("2026-12-27")
    private fun d(s: String) = LocalDate.parse(s)
    private fun kind(id: Long, name: String, months: Int? = null) = WashKind(id, name, months, id.toInt())
    private fun record(id: Long, date: String, vararg kinds: Long) = WashRecord(id, d(date), 0, null, "", kinds.toList())
    private fun one(months: Int?, vararg dates: String) =
        WashStatus.of(listOf(kind(1, "コーティング", months)), dates.mapIndexed { i, date -> record(i + 1L, date, 1) }, today).single()

    @Test
    fun 種類ごとに一番新しい日からの日数を出す() {
        val list = WashStatus.of(
            listOf(kind(1, "洗車"), kind(2, "ワックス"), kind(3, "コーティング")),
            listOf(record(1, "2026-11-12", 1, 2), record(2, "2026-12-15", 1)), today,
        )
        assertEquals(listOf(12L, 45L, null), list.map { it.days })
        assertEquals(listOf("洗車", "ワックス", "コーティング"), list.map { it.kind.name })
    }

    @Test
    fun 先の日付の記録は前回に数えない() {
        assertEquals(d("2026-12-20"), one(null, "2026-12-20", "2027-01-05").last)
        assertNull(one(null, "2027-01-05").last)
    }

    @Test
    fun 三か月までは日数でその先は月数で示す() {
        assertEquals("今日" to "", one(null, "2026-12-27").elapsed)
        assertEquals("12" to "日", one(null, "2026-12-15").elapsed)
        assertEquals("90" to "日", one(null, "2026-09-28").elapsed)
        assertEquals("3" to "か月", one(null, "2026-09-27").elapsed)
        assertEquals("5" to "か月", one(null, "2026-07-20").elapsed)
        assertEquals("36" to "か月", one(null, "2023-12-27").elapsed)
        assertNull(one(null).elapsed)
    }

    @Test
    fun 間隔を決めた種類だけ次の目安が出る() {
        val s = one(12, "2026-01-10")
        assertEquals(d("2027-01-10"), s.next)
        assertEquals(14L, s.remaining)
        assertEquals("あと 14 日", s.note)
        assertNull(one(null, "2026-01-10").next)
        assertNull(one(12).next)
    }

    @Test
    fun 月末の次の目安はその月の最後の日になる() {
        assertEquals(d("2027-02-28"), WashStatus.of(listOf(kind(1, "a", 1)), listOf(record(1, "2027-01-31", 1)), d("2027-02-01")).single().next)
    }

    @Test
    fun 目安の当日と過ぎた後の文と注意() {
        assertEquals("今日が目安です", one(1, "2026-11-27").note)
        assertEquals("目安を 5 日過ぎています", one(1, "2026-11-22").note)
        assertTrue(one(1, "2026-12-03").soon)
        assertEquals(false, one(1, "2026-12-04").soon)
    }

    @Test
    fun 進み具合は0から1の間に収まる() {
        assertEquals(1f, one(1, "2020-01-01").fraction)
        assertEquals(0f, one(1, "2026-12-27").fraction)
        assertNull(one(null, "2026-12-27").fraction)
    }

    @Test
    fun 知らせるのは7日前と当日だけで一度だけ() {
        fun plan(date: String, sent: Set<String> = emptySet()) = NotificationPlanner.wash(listOf(one(1, date)), sent)
        val before = plan("2026-12-03").single()
        assertEquals("コーティングの目安まであと 7 日", before.title)
        assertEquals("wash1:2027-01-03:7", before.key)
        assertEquals("コーティングは今日が目安です", plan("2026-11-27").single().title)
        assertTrue(plan("2026-12-04").isEmpty())
        assertTrue(plan("2026-11-26").isEmpty())
        assertTrue(plan("2026-12-03", setOf(before.key)).isEmpty())
        assertTrue(NotificationPlanner.wash(listOf(one(null, "2026-12-03")), emptySet()).isEmpty())
    }

    @Test
    fun 洗車の通知の印は整備の印と混ざらず古いものだけ消える() {
        val keep = setOf("wash1:2027-01-03:7", "1:2027-01-03:7")
        assertEquals(keep, NotificationPlanner.prune(keep + "wash1:2026-11-01:7", today))
    }

    @Test
    fun 三件以上の洗車の知らせは一つにまとめる() {
        val list = NotificationPlanner.wash((1L..3L).map { id -> one(1, "2026-11-27").copy(kind = kind(id, "種類$id", 1)) }, emptySet())
        val shown = NotificationPlanner.shown(list, "洗車")
        assertEquals("洗車の時期のお知らせが 3 件あります", shown.single().title)
        assertEquals("種類1、種類2、種類3", shown.single().text)
    }

    @Test
    fun はじめの種類は5つで間隔を付けない() {
        val list = DefaultWash.kinds()
        assertEquals(listOf("洗車", "ワックス", "コーティング", "ガラスの撥水", "室内の掃除"), list.map { it.name })
        assertTrue(list.all { it.intervalMonths == null })
    }
}

package io.github.kotaooka.carlog.domain

import java.time.LocalDate
import java.util.Locale

data class PlannedNotice(val key: String, val itemId: Long?, val title: String, val text: String, val name: String = "")

object NotificationPlanner {
    const val DAYS_BEFORE = 7L
    const val KM_BEFORE = Due.WARN_KM
    private const val KEEP_DAYS = 30L
    private const val GROUP = 3
    private const val SHORT_PART = 5

    fun shown(notices: List<PlannedNotice>): List<PlannedNotice> =
        if (notices.size < GROUP) notices
        else listOf(PlannedNotice("group", null, "整備の時期のお知らせが ${notices.size} 件あります", notices.joinToString("、") { it.name }))

    fun plan(dues: List<Due>, today: LocalDate, alreadySent: Set<String>, kmPerDay: Double? = null): List<PlannedNotice> =
        dues.mapNotNull { due ->
            (byDate(due) ?: byDistance(due, today, kmPerDay))?.takeIf { it.key !in alreadySent && "${it.key.substringBeforeLast(":")}:0" !in alreadySent }
                ?.copy(name = due.item.name)
        }

    private fun byDate(due: Due): PlannedNotice? {
        val next = due.nextDate ?: return null
        val name = due.item.name
        return when (due.remainingDays) {
            DAYS_BEFORE -> PlannedNotice("${due.item.id}:$next:7", due.item.id, "${name}まであと 7 日", "${next.monthValue}月${next.dayOfMonth}日が次回の目安です")
            0L -> PlannedNotice("${due.item.id}:$next:0", due.item.id, "${name}は今日です", "済んだら car-log で整備を記録してください")
            else -> null
        }
    }

    private fun byDistance(due: Due, today: LocalDate, kmPerDay: Double?): PlannedNotice? {
        val next = due.nextKm ?: return null
        val left = due.remainingKm ?: return null
        val name = due.item.name
        val near = due.item.intervalKm?.let { minOf(KM_BEFORE, it / SHORT_PART) } ?: KM_BEFORE
        return when {
            left <= 0 -> PlannedNotice("${due.item.id}:km$next:0", due.item.id, "${name}の時期になりました", "${number(next)} km が次回の目安でした。済んだら car-log で整備を記録してください")
            left <= near -> PlannedNotice(
                "${due.item.id}:km$next:500", due.item.id, "${name}まであと約 ${number(left)} km",
                Forecast.dateOf(due, kmPerDay, today)?.let { "今の走り方だと、${Forecast.text(it, today)}ごろです" } ?: "${number(next)} km が次回の目安です",
            )
            else -> null
        }
    }

    private fun number(v: Int) = String.format(Locale.JAPAN, "%,d", v)

    fun prune(sent: Set<String>, today: LocalDate, dues: List<Due> = emptyList()): Set<String> {
        val live = dues.mapNotNull { due -> due.nextKm?.let { "${due.item.id}:km$it" } }.toSet()
        return sent.filter { key ->
            val date = key.split(":").getOrNull(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            key.substringBeforeLast(":") in live || (date != null && !date.isBefore(today.minusDays(KEEP_DAYS)))
        }.toSet()
    }
}

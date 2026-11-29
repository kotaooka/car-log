package io.github.kotaooka.carlog.domain

import java.time.LocalDate

data class PlannedNotice(val key: String, val itemId: Long, val title: String, val text: String)

object NotificationPlanner {
    const val DAYS_BEFORE = 7L
    private const val KEEP_DAYS = 30L

    fun plan(dues: List<Due>, today: LocalDate, alreadySent: Set<String>): List<PlannedNotice> =
        dues.mapNotNull { due ->
            val next = due.nextDate ?: return@mapNotNull null
            val days = due.remainingDays ?: return@mapNotNull null
            val name = due.item.name
            val notice = when (days) {
                DAYS_BEFORE -> PlannedNotice("${due.item.id}:$next:7", due.item.id, "${name}まであと 7 日", "${next.monthValue}月${next.dayOfMonth}日が次回の目安です")
                0L -> PlannedNotice("${due.item.id}:$next:0", due.item.id, "${name}は今日です", "済んだら car-log で整備を記録してください")
                else -> null
            }
            notice?.takeIf { it.key !in alreadySent }
        }

    fun prune(sent: Set<String>, today: LocalDate): Set<String> =
        sent.filter { key ->
            val date = key.split(":").getOrNull(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            date != null && !date.isBefore(today.minusDays(KEEP_DAYS))
        }.toSet()
}

package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.WashKind
import io.github.kotaooka.carlog.domain.model.WashRecord
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class WashStatus(val kind: WashKind, val last: LocalDate?, val today: LocalDate) {
    val days: Long? get() = last?.let { ChronoUnit.DAYS.between(it, today) }
    val next: LocalDate? get() = kind.intervalMonths?.let { last?.plusMonths(it.toLong()) }
    val remaining: Long? get() = next?.let { ChronoUnit.DAYS.between(today, it) }
    val soon: Boolean get() = remaining?.let { it <= NotificationPlanner.DAYS_BEFORE } == true

    val elapsed: Pair<String, String>? get() {
        val from = last ?: return null
        val months = ChronoUnit.MONTHS.between(from, today)
        return when {
            from == today -> "今日" to ""
            months < MONTHS_FROM -> "$days" to "日"
            else -> "$months" to "か月"
        }
    }

    val note: String? get() = remaining?.let {
        when {
            it > 0 -> "あと $it 日"
            it == 0L -> "今日が目安です"
            else -> "目安を ${-it} 日過ぎています"
        }
    }

    val fraction: Float? get() {
        val end = next ?: return null
        val length = ChronoUnit.DAYS.between(last, end).coerceAtLeast(1)
        return (days!!.toFloat() / length).coerceIn(0f, 1f)
    }

    companion object {
        private const val MONTHS_FROM = 3L

        fun of(kinds: List<WashKind>, records: List<WashRecord>, today: LocalDate): List<WashStatus> {
            val done = records.filter { !it.date.isAfter(today) }
            return kinds.map { kind -> WashStatus(kind, done.filter { kind.id in it.kindIds }.maxOfOrNull { it.date }, today) }
        }
    }
}

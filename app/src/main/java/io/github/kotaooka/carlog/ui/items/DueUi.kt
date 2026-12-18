package io.github.kotaooka.carlog.ui.items

import io.github.kotaooka.carlog.domain.Due
import io.github.kotaooka.carlog.domain.MaintenanceDue
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import kotlin.math.abs

fun currentKm(data: AppData): Int? =
    data.odometer?.km

fun dues(data: AppData): List<Due> {
    val km = currentKm(data)
    return data.items.map { MaintenanceDue.compute(it, data.records, data.today, km) }
}

fun daysText(days: Long): String {
    val d = abs(days)
    return if (d >= 180) "${d / 30}か月" else "${d}日"
}

fun remainingText(due: Due): Pair<String, String> {
    if (!due.recorded) return "" to "未記録"
    return if (due.kmIsCloser && due.remainingKm != null) {
        val km = due.remainingKm
        if (km < 0) "" to "${Fmt.km(-km)}km超過" else "あと" to "${Fmt.km(km)}km"
    } else {
        val days = due.remainingDays ?: return "" to "-"
        when {
            days < 0 -> "" to "${daysText(days)}超過"
            days == 0L -> "" to "今日"
            else -> "あと" to daysText(days)
        }
    }
}

package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Due(
    val item: MaintenanceItem,
    val lastDate: LocalDate?,
    val lastKm: Int?,
    val nextDate: LocalDate?,
    val nextKm: Int?,
    val remainingDays: Long?,
    val remainingKm: Int?,
    val fraction: Double?,
    val overridden: Boolean,
    val kmIsCloser: Boolean = false,
) {
    val recorded: Boolean get() = nextDate != null || nextKm != null
    val overdue: Boolean get() = (remainingDays != null && remainingDays < 0) || (remainingKm != null && remainingKm < 0)
    val warn: Boolean get() =
        (remainingDays != null && remainingDays <= WARN_DAYS) || (remainingKm != null && remainingKm <= WARN_KM)

    companion object {
        const val WARN_DAYS = 14L
        const val WARN_KM = 500
    }
}

object MaintenanceDue {

    fun lastDone(itemId: Long, records: List<MaintenanceRecord>): Pair<LocalDate, Int>? =
        records.filter { itemId in it.itemIds }
            .maxWithOrNull(compareBy<MaintenanceRecord>({ it.date }, { it.odometerKm }))
            ?.let { it.date to it.odometerKm }

    fun compute(item: MaintenanceItem, records: List<MaintenanceRecord>, today: LocalDate, currentKm: Int?): Due {
        val fromRecord = lastDone(item.id, records)
        val base = item.baseDate?.let { it to item.baseKm }
        val last: Pair<LocalDate, Int?>? = when {
            fromRecord == null -> base
            base == null -> fromRecord
            base.first.isAfter(fromRecord.first) -> base
            else -> fromRecord
        }
        val overrideValid = item.overrideSetOn != null &&
            (item.overrideDate != null || item.overrideKm != null) &&
            (fromRecord == null || !fromRecord.first.isAfter(item.overrideSetOn))

        val nextDate: LocalDate?
        val nextKm: Int?
        val startDate: LocalDate?
        val spanKm: Int?
        if (overrideValid) {
            nextDate = item.overrideDate
            nextKm = item.overrideKm
            startDate = if (nextDate != null && item.intervalMonths != null) nextDate.minusMonths(item.intervalMonths.toLong()) else item.overrideSetOn
            spanKm = item.intervalKm
        } else {
            nextDate = if (last != null && item.intervalMonths != null) last.first.plusMonths(item.intervalMonths.toLong()) else null
            nextKm = if (last?.second != null && item.intervalKm != null) last.second!! + item.intervalKm else null
            startDate = last?.first
            spanKm = item.intervalKm
        }

        val remainingDays = nextDate?.let { ChronoUnit.DAYS.between(today, it) }
        val remainingKm = if (nextKm != null && currentKm != null) nextKm - currentKm else null
        val dayFraction = if (nextDate != null && startDate != null && remainingDays != null) {
            val total = ChronoUnit.DAYS.between(startDate, nextDate)
            if (total > 0) remainingDays.toDouble() / total else null
        } else null
        val kmFraction = if (remainingKm != null && spanKm != null && spanKm > 0) remainingKm.toDouble() / spanKm else null
        val fraction = listOfNotNull(dayFraction, kmFraction).minOrNull()?.coerceAtMost(1.0)

        val kmIsCloser = remainingKm != null && (remainingDays == null || (kmFraction != null && (dayFraction == null || kmFraction < dayFraction)))
        return Due(item, last?.first, last?.second, nextDate, nextKm, remainingDays, remainingKm, fraction, overrideValid, kmIsCloser)
    }

    fun sortForHome(dues: List<Due>): List<Due> =
        dues.sortedWith(
            compareBy<Due>({ !it.recorded }, { it.fraction ?: Double.MAX_VALUE }, { it.remainingDays ?: Long.MAX_VALUE }, { it.item.sortOrder }),
        )
}

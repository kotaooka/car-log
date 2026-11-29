package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import java.time.LocalDate

object OdometerCheck {
    fun previousKm(
        fuel: List<FuelEntry>,
        records: List<MaintenanceRecord>,
        date: LocalDate,
        excludeFuelId: Long? = null,
        excludeRecordId: Long? = null,
    ): Int? {
        val editing = excludeFuelId != null || excludeRecordId != null
        fun counts(d: LocalDate) = if (editing) d.isBefore(date) else !d.isAfter(date)
        val f = fuel.filter { it.id != excludeFuelId && counts(it.date) }.map { it.odometerKm }
        val r = records.filter { it.id != excludeRecordId && counts(it.date) }.map { it.odometerKm }
        return (f + r).maxOrNull()
    }

    fun isBelowPrevious(km: Int, previous: Int?): Boolean = previous != null && km < previous
}

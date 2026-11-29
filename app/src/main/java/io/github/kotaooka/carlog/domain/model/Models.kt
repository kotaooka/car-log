package io.github.kotaooka.carlog.domain.model

import java.time.LocalDate

data class FuelEntry(
    val id: Long,
    val date: LocalDate,
    val odometerKm: Int,
    val centiliters: Int,
    val priceYen: Int,
    val fullTank: Boolean,
    val memo: String,
)

data class MaintenanceRecord(
    val id: Long,
    val date: LocalDate,
    val odometerKm: Int,
    val costYen: Int,
    val memo: String,
    val itemIds: List<Long>,
)

data class MaintenanceItem(
    val id: Long,
    val name: String,
    val intervalKm: Int?,
    val intervalMonths: Int?,
    val baseDate: LocalDate?,
    val baseKm: Int?,
    val overrideDate: LocalDate?,
    val overrideKm: Int?,
    val overrideSetOn: LocalDate?,
    val sortOrder: Int,
)

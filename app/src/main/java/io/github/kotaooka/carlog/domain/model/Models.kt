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

data class WashKind(val id: Long, val name: String, val intervalMonths: Int?, val sortOrder: Int)

data class WashRecord(
    val id: Long,
    val date: LocalDate,
    val costYen: Int,
    val atShop: Boolean?,
    val memo: String,
    val kindIds: List<Long>,
)

data class WashLog(val kinds: List<WashKind> = emptyList(), val records: List<WashRecord> = emptyList()) {
    val nextOrder: Int get() = (kinds.maxOfOrNull { it.sortOrder } ?: -1) + 1
}

package io.github.kotaooka.carlog.data

import android.content.Context
import android.content.SharedPreferences
import io.github.kotaooka.carlog.domain.DefaultItems
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class Settings(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _carName = MutableStateFlow(prefs.getString(KEY_CAR, "") ?: "")
    val carName: StateFlow<String> = _carName
    private val _intervalsReviewed = MutableStateFlow(prefs.getBoolean(KEY_REVIEWED, false))
    val intervalsReviewed: StateFlow<Boolean> = _intervalsReviewed

    fun setCarName(name: String) {
        prefs.edit().putString(KEY_CAR, name).apply()
        _carName.value = name
    }

    fun setIntervalsReviewed() {
        prefs.edit().putBoolean(KEY_REVIEWED, true).apply()
        _intervalsReviewed.value = true
    }

    var itemsSeeded: Boolean
        get() = prefs.getBoolean(KEY_SEEDED, false)
        set(v) = prefs.edit().putBoolean(KEY_SEEDED, v).apply()

    var notificationAsked: Boolean
        get() = prefs.getBoolean(KEY_ASKED, false)
        set(v) = prefs.edit().putBoolean(KEY_ASKED, v).apply()

    var notifiedKeys: Set<String>
        get() = prefs.getStringSet(KEY_NOTIFIED, emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet(KEY_NOTIFIED, v).apply()

    private companion object {
        const val KEY_CAR = "carName"
        const val KEY_REVIEWED = "intervalsReviewed"
        const val KEY_SEEDED = "itemsSeeded"
        const val KEY_ASKED = "notificationAsked"
        const val KEY_NOTIFIED = "notifiedKeys"
    }
}

class Repository(private val dao: CarDao, val settings: Settings) {

    val fuel: Flow<List<FuelEntry>> = dao.fuel().map { list -> list.map { it.toModel() } }

    val records: Flow<List<MaintenanceRecord>> =
        combine(dao.records(), dao.recordItems()) { r, links -> toRecords(r, links) }

    val items: Flow<List<MaintenanceItem>> = dao.items().map { list -> list.map { it.toModel() } }

    suspend fun seedIfNeeded() {
        if (settings.itemsSeeded) return
        if (dao.itemsNow().isEmpty()) dao.insertItems(DefaultItems.items().map { it.toEntity() })
        settings.itemsSeeded = true
    }

    suspend fun saveFuel(e: FuelEntry) {
        if (e.id == 0L) dao.insertFuel(e.toEntity()) else dao.updateFuel(e.toEntity())
    }

    suspend fun deleteFuel(id: Long) = dao.deleteFuel(id)

    suspend fun saveRecord(r: MaintenanceRecord) {
        dao.saveRecord(RecordEntity(r.id, r.date.toEpochDay(), r.odometerKm, r.costYen, r.memo), r.itemIds)
    }

    suspend fun deleteRecord(id: Long) = dao.deleteRecord(id)

    suspend fun saveItem(i: MaintenanceItem) {
        if (i.id == 0L) dao.insertItem(i.toEntity()) else dao.updateItem(i.toEntity())
    }

    suspend fun deleteItem(id: Long) = dao.deleteItem(id)

    suspend fun snapshot(): Snapshot {
        val fuel = dao.fuelNow().map { it.toModel() }
        val records = toRecords(dao.recordsNow(), dao.recordItemsNow())
        val items = dao.itemsNow().map { it.toModel() }
        return Snapshot(settings.carName.value, fuel, records, items)
    }

    suspend fun replaceAll(s: Snapshot) {
        dao.replaceAll(
            fuel = s.fuel.map { it.toEntity() },
            records = s.records.map { RecordEntity(it.id, it.date.toEpochDay(), it.odometerKm, it.costYen, it.memo) },
            items = s.items.map { it.toEntity() },
            links = s.records.flatMap { r -> r.itemIds.distinct().map { RecordItemEntity(r.id, it) } },
        )
        settings.setCarName(s.carName)
        settings.itemsSeeded = true
        settings.notifiedKeys = emptySet()
    }

    private fun toRecords(r: List<RecordEntity>, links: List<RecordItemEntity>): List<MaintenanceRecord> {
        val byRecord = links.groupBy({ it.recordId }, { it.itemId })
        return r.map {
            MaintenanceRecord(it.id, LocalDate.ofEpochDay(it.epochDay), it.odometerKm, it.costYen, it.memo, byRecord[it.id].orEmpty())
        }
    }
}

data class Snapshot(
    val carName: String,
    val fuel: List<FuelEntry>,
    val records: List<MaintenanceRecord>,
    val items: List<MaintenanceItem>,
)

private fun FuelEntity.toModel() =
    FuelEntry(id, LocalDate.ofEpochDay(epochDay), odometerKm, centiliters, priceYen, fullTank, memo)

private fun FuelEntry.toEntity() =
    FuelEntity(id, date.toEpochDay(), odometerKm, centiliters, priceYen, fullTank, memo)

private fun ItemEntity.toModel() = MaintenanceItem(
    id, name, intervalKm, intervalMonths, baseEpochDay?.let(LocalDate::ofEpochDay), baseKm,
    overrideEpochDay?.let(LocalDate::ofEpochDay), overrideKm, overrideSetOnEpochDay?.let(LocalDate::ofEpochDay), sortOrder,
)

private fun MaintenanceItem.toEntity() = ItemEntity(
    id, name, intervalKm, intervalMonths, baseDate?.toEpochDay(), baseKm,
    overrideDate?.toEpochDay(), overrideKm, overrideSetOn?.toEpochDay(), sortOrder,
)

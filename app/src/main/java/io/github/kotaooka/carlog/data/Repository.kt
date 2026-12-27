package io.github.kotaooka.carlog.data

import io.github.kotaooka.carlog.domain.BackupProblem
import io.github.kotaooka.carlog.domain.AutoBackupState
import android.content.Context
import android.content.SharedPreferences
import io.github.kotaooka.carlog.domain.AppColor
import io.github.kotaooka.carlog.domain.CarPhoto
import io.github.kotaooka.carlog.domain.DefaultItems
import io.github.kotaooka.carlog.domain.DefaultWash
import io.github.kotaooka.carlog.domain.OdometerEstimate
import io.github.kotaooka.carlog.domain.OdometerReading
import io.github.kotaooka.carlog.domain.PhotoPlace
import io.github.kotaooka.carlog.domain.TripSummary
import io.github.kotaooka.carlog.domain.drive.Fix
import io.github.kotaooka.carlog.domain.drive.NamedPlace
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.domain.model.WashKind
import io.github.kotaooka.carlog.domain.model.WashLog
import io.github.kotaooka.carlog.domain.model.WashRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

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

    private val _appColor = MutableStateFlow(AppColor.of(prefs.getString(KEY_PAINT, null)) ?: AppColor.DEFAULT)
    val appColor: StateFlow<AppColor> = _appColor

    fun setAppColor(paint: AppColor) {
        prefs.edit().putString(KEY_PAINT, paint.id).apply()
        _appColor.value = paint
    }

    private val _carPhoto = MutableStateFlow(
        prefs.getString(KEY_PHOTO, null)?.takeIf { File(CarPhotos.folder(context), it).isFile }
            ?.let { CarPhoto(it, PhotoPlace(prefs.getFloat(KEY_PHOTO_X, 0.5f), prefs.getFloat(KEY_PHOTO_Y, 0.5f), prefs.getFloat(KEY_PHOTO_ZOOM, 1f))) },
    )
    val carPhoto: StateFlow<CarPhoto?> = _carPhoto

    fun setCarPhoto(photo: CarPhoto?): Boolean {
        val saved = prefs.edit().apply {
            if (photo == null) listOf(KEY_PHOTO, KEY_PHOTO_X, KEY_PHOTO_Y, KEY_PHOTO_ZOOM).forEach { remove(it) }
            else putString(KEY_PHOTO, photo.file).putFloat(KEY_PHOTO_X, photo.place.x).putFloat(KEY_PHOTO_Y, photo.place.y).putFloat(KEY_PHOTO_ZOOM, photo.place.zoom)
        }.commit()
        if (saved) _carPhoto.value = photo
        return saved
    }

    fun setIntervalsReviewed() {
        prefs.edit().putBoolean(KEY_REVIEWED, true).apply()
        _intervalsReviewed.value = true
    }

    private val _tankLiters = MutableStateFlow(prefs.getInt(KEY_TANK, 0).takeIf { it > 0 })
    val tankLiters: StateFlow<Int?> = _tankLiters
    private val _mapOn = MutableStateFlow(prefs.getBoolean(KEY_MAP, false))
    val mapOn: StateFlow<Boolean> = _mapOn
    private val _placesOn = MutableStateFlow(prefs.getBoolean(KEY_PLACES, false))
    val placesOn: StateFlow<Boolean> = _placesOn
    private val _welcomed = MutableStateFlow(prefs.getBoolean(KEY_WELCOMED, false))
    val welcomed: StateFlow<Boolean> = _welcomed

    fun setTankLiters(liters: Int?) {
        prefs.edit().putInt(KEY_TANK, liters ?: 0).apply()
        _tankLiters.value = liters
    }

    fun setMapOn(on: Boolean) {
        prefs.edit().putBoolean(KEY_MAP, on).apply()
        _mapOn.value = on
    }

    fun setPlacesOn(on: Boolean) {
        prefs.edit().putBoolean(KEY_PLACES, on).apply()
        _placesOn.value = on
    }

    fun setWelcomed() {
        prefs.edit().putBoolean(KEY_WELCOMED, true).apply()
        _welcomed.value = true
    }

    private val _readInsights = MutableStateFlow(prefs.getStringSet(KEY_READ, emptySet())?.toSet() ?: emptySet())
    val readInsights: StateFlow<Set<String>> = _readInsights

    fun setInsightsRead(keys: Set<String>, alive: Set<String>) {
        val next = _readInsights.value.filter { it in alive }.toSet() + keys
        prefs.edit().putStringSet(KEY_READ, next).apply()
        _readInsights.value = next
    }

    private val _autoBackup = MutableStateFlow(
        prefs.getString(KEY_BACKUP, null)?.let { uri ->
            AutoBackupState(
                uri, prefs.getString(KEY_BACKUP_NAME, "") ?: "", prefs.getBoolean(KEY_BACKUP_ALL, false), prefs.getLong(KEY_BACKUP_AT, 0).takeIf { it > 0 },
                if (prefs.contains(KEY_BACKUP_PRINT)) prefs.getInt(KEY_BACKUP_PRINT, 0) else null,
                BackupProblem.entries.firstOrNull { it.name == prefs.getString(KEY_BACKUP_PROBLEM, null) },
            )
        },
    )
    val autoBackup: StateFlow<AutoBackupState?> = _autoBackup

    fun setAutoBackup(state: AutoBackupState?) {
        prefs.edit().apply {
            listOf(KEY_BACKUP, KEY_BACKUP_NAME, KEY_BACKUP_ALL, KEY_BACKUP_AT, KEY_BACKUP_PRINT, KEY_BACKUP_PROBLEM).forEach { remove(it) }
            if (state != null) {
                putString(KEY_BACKUP, state.uri).putString(KEY_BACKUP_NAME, state.name).putBoolean(KEY_BACKUP_ALL, state.everything)
                state.savedAtMs?.let { putLong(KEY_BACKUP_AT, it) }
                state.print?.let { putInt(KEY_BACKUP_PRINT, it) }
                state.problem?.let { putString(KEY_BACKUP_PROBLEM, it.name) }
            }
        }.commit()
        _autoBackup.value = state
    }

    var scanNoticeSeen: Boolean
        get() = prefs.getBoolean(KEY_SCAN_NOTICE, false)
        set(v) = prefs.edit().putBoolean(KEY_SCAN_NOTICE, v).apply()

    var itemsSeeded: Boolean
        get() = prefs.getBoolean(KEY_SEEDED, false)
        set(v) = prefs.edit().putBoolean(KEY_SEEDED, v).apply()

    var washSeeded: Boolean
        get() = prefs.getBoolean(KEY_WASH_SEEDED, false)
        set(v) = prefs.edit().putBoolean(KEY_WASH_SEEDED, v).apply()

    var notificationAsked: Boolean
        get() = prefs.getBoolean(KEY_ASKED, false)
        set(v) = prefs.edit().putBoolean(KEY_ASKED, v).apply()

    var notifiedKeys: Set<String>
        get() = prefs.getStringSet(KEY_NOTIFIED, emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet(KEY_NOTIFIED, v).apply()

    private companion object {
        const val KEY_BACKUP = "autoBackup"
        const val KEY_BACKUP_NAME = "autoBackupName"
        const val KEY_BACKUP_ALL = "autoBackupAll"
        const val KEY_BACKUP_AT = "autoBackupAt"
        const val KEY_BACKUP_PRINT = "autoBackupPrint"
        const val KEY_BACKUP_PROBLEM = "autoBackupProblem"
        const val KEY_CAR = "carName"
        const val KEY_PAINT = "carPaint"
        const val KEY_PHOTO = "carPhoto"
        const val KEY_PHOTO_X = "carPhotoX"
        const val KEY_PHOTO_Y = "carPhotoY"
        const val KEY_PHOTO_ZOOM = "carPhotoZoom"
        const val KEY_REVIEWED = "intervalsReviewed"
        const val KEY_WASH_SEEDED = "washSeeded"
        const val KEY_SEEDED = "itemsSeeded"
        const val KEY_ASKED = "notificationAsked"
        const val KEY_TANK = "tankLiters"
        const val KEY_MAP = "mapOn"
        const val KEY_PLACES = "placesOn"
        const val KEY_WELCOMED = "welcomed"
        const val KEY_SCAN_NOTICE = "scanNoticeSeen"
        const val KEY_READ = "readInsights"
        const val KEY_NOTIFIED = "notifiedKeys"
    }
}

class Repository(private val dao: CarDao, val settings: Settings) {

    val fuel: Flow<List<FuelEntry>> = dao.fuel().map { list -> list.map { it.toModel() } }

    val records: Flow<List<MaintenanceRecord>> =
        combine(dao.records(), dao.recordItems()) { r, links -> toRecords(r, links) }

    val items: Flow<List<MaintenanceItem>> = dao.items().map { list -> list.map { it.toModel() } }

    val wash: Flow<WashLog> = combine(dao.washKinds(), dao.washRecords(), dao.washLinks(), ::toWash)

    private val seeding = Mutex()

    suspend fun seedIfNeeded() = seeding.withLock {
        if (!settings.itemsSeeded) {
            if (dao.itemsNow().isEmpty()) dao.insertItems(DefaultItems.items().map { it.toEntity() })
            settings.itemsSeeded = true
        }
        if (!settings.washSeeded) {
            if (dao.washKindsNow().isEmpty()) dao.insertWashKinds(DefaultWash.kinds().map { it.toEntity() })
            settings.washSeeded = true
        }
    }

    suspend fun saveWash(r: WashRecord) = dao.saveWash(r.toEntity(), r.kindIds)

    suspend fun deleteWash(id: Long) = dao.deleteWashRecord(id)

    suspend fun saveWashKind(k: WashKind): Long {
        if (k.id == 0L) return dao.insertWashKind(k.toEntity())
        dao.updateWashKind(k.toEntity())
        return k.id
    }

    suspend fun deleteWashKind(id: Long) = dao.deleteWashKind(id)

    private fun toWash(kinds: List<WashKindEntity>, records: List<WashRecordEntity>, links: List<WashRecordKindEntity>): WashLog {
        val byRecord = links.groupBy({ it.recordId }, { it.kindId })
        return WashLog(
            kinds.map { WashKind(it.id, it.name, it.intervalMonths, it.sortOrder) },
            records.map { WashRecord(it.id, LocalDate.ofEpochDay(it.epochDay), it.costYen, it.atShop, it.memo, byRecord[it.id].orEmpty()) },
        )
    }

    val trips: Flow<List<TripSummary>> = dao.trips().map { list -> list.map { it.toModel() } }

    val readings: Flow<List<OdometerReading>> = dao.readings().map { list -> list.map { OdometerReading(it.atMs, it.km) } }

    suspend fun addTrips(trips: List<TripSummary>) = dao.addTrips(trips.map { it.toEntity() })

    suspend fun deleteTrip(startedAtMs: Long) = dao.deleteTrip(startedAtMs)

    suspend fun clearTrips() = dao.clearTrips()

    suspend fun addReading(km: Int) = dao.insertReading(ReadingEntity(atMs = System.currentTimeMillis(), km = km))

    private fun readingTime(date: LocalDate) = OdometerEstimate.readingTime(date, System.currentTimeMillis(), ZoneId.systemDefault())

    suspend fun saveFuel(e: FuelEntry, measured: Boolean): Long = dao.saveFuel(e.toEntity(), readingTime(e.date), measured)

    suspend fun deleteFuel(id: Long) = dao.deleteFuel(id)

    suspend fun saveRecord(r: MaintenanceRecord, measured: Boolean): Long =
        dao.saveRecord(RecordEntity(r.id, r.date.toEpochDay(), r.odometerKm, r.costYen, r.memo), r.itemIds, readingTime(r.date), measured)

    suspend fun deleteRecord(id: Long) = dao.deleteRecord(id)

    suspend fun saveItem(i: MaintenanceItem) {
        if (i.id == 0L) dao.insertItem(i.toEntity()) else dao.updateItem(i.toEntity())
    }

    suspend fun deleteItem(id: Long) = dao.deleteItem(id)

    suspend fun snapshot(): Snapshot {
        seedIfNeeded()
        val fuel = dao.fuelNow().map { it.toModel() }
        val records = toRecords(dao.recordsNow(), dao.recordItemsNow())
        val items = dao.itemsNow().map { it.toModel() }
        val meters = dao.readingsNow().filter { it.fuelId == null && it.recordId == null }.map { OdometerReading(it.atMs, it.km) }
        return Snapshot(
            settings.carName.value, fuel, records, items, settings.tankLiters.value, dao.tripsNow().map { it.toModel() }, meters,
            carPaint = settings.appColor.value.id, wash = toWash(dao.washKindsNow(), dao.washRecordsNow(), dao.washLinksNow()),
        )
    }

    suspend fun replaceAll(s: Snapshot) {
        dao.replaceAll(
            fuel = s.fuel.map { it.toEntity() },
            records = s.records.map { RecordEntity(it.id, it.date.toEpochDay(), it.odometerKm, it.costYen, it.memo) },
            items = s.items.map { it.toEntity() },
            links = s.records.flatMap { r -> r.itemIds.distinct().map { RecordItemEntity(r.id, it) } },
            readings = s.fuel.map { ReadingEntity(atMs = readingTime(it.date), km = it.odometerKm, fuelId = it.id) } +
                s.records.map { ReadingEntity(atMs = readingTime(it.date), km = it.odometerKm, recordId = it.id) } +
                s.readings.map { ReadingEntity(atMs = it.atMs, km = it.km) },
            trips = s.trips?.map { it.toEntity() },
            wash = s.wash?.let { w ->
                WashRows(w.kinds.map { it.toEntity() }, w.records.map { it.toEntity() }, w.records.flatMap { r -> r.kindIds.distinct().map { WashRecordKindEntity(r.id, it) } })
            },
        )
        settings.setCarName(s.carName)
        AppColor.of(s.carPaint)?.let(settings::setAppColor)
        if (s.trips != null) settings.setTankLiters(s.tankLiters)
        settings.itemsSeeded = true
        if (s.wash != null) settings.washSeeded = true
        settings.notifiedKeys = if (s.wash != null) emptySet() else settings.notifiedKeys.filter { it.startsWith("wash") }.toSet()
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
    val tankLiters: Int? = null,
    val trips: List<TripSummary>? = null,
    val readings: List<OdometerReading> = emptyList(),
    val drive: DriveSnapshot? = null,
    val carPaint: String? = null,
    val photo: PhotoSnapshot? = null,
    val wash: WashLog? = null,
) {
    val empty: Boolean get() = fuel.isEmpty() && records.isEmpty() && trips.isNullOrEmpty() && readings.isEmpty() && wash?.records.isNullOrEmpty()
}

data class PhotoSnapshot(val data: String, val x: Float, val y: Float, val zoom: Float)

data class DriveSnapshot(val trips: List<DriveTrip>, val places: List<NamedPlace>)

data class DriveTrip(
    val startedAtMs: Long,
    val endedAtMs: Long,
    val meters: Double,
    val startPlace: String?,
    val endPlace: String?,
    val path: List<Fix>,
)

private fun WashKind.toEntity() = WashKindEntity(id, name, intervalMonths, sortOrder)

private fun WashRecord.toEntity() = WashRecordEntity(id, date.toEpochDay(), costYen, atShop, memo)

private fun TripSummaryEntity.toModel() = TripSummary(startedAtMs, endedAtMs, meters)

private fun TripSummary.toEntity() = TripSummaryEntity(startedAtMs = startedAtMs, endedAtMs = endedAtMs, meters = meters)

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

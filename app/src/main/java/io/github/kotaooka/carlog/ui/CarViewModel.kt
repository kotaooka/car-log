package io.github.kotaooka.carlog.ui

import io.github.kotaooka.carlog.domain.AutoBackupState
import io.github.kotaooka.carlog.data.backup.AutoBackup
import android.app.Application
import android.net.Uri
import io.github.kotaooka.carlog.data.Snapshot
import io.github.kotaooka.carlog.data.backup.BackupCodec
import io.github.kotaooka.carlog.data.backup.BackupResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDateTime
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.Open
import io.github.kotaooka.carlog.data.Repository
import io.github.kotaooka.carlog.domain.AppColor
import io.github.kotaooka.carlog.domain.CarPhoto
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.domain.model.WashKind
import io.github.kotaooka.carlog.domain.model.WashLog
import io.github.kotaooka.carlog.domain.model.WashRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import io.github.kotaooka.carlog.data.drive.DriveStore
import io.github.kotaooka.carlog.data.drive.Spot
import io.github.kotaooka.carlog.data.drive.Trip
import io.github.kotaooka.carlog.domain.Forecast
import io.github.kotaooka.carlog.domain.Odometer
import io.github.kotaooka.carlog.domain.OdometerEstimate
import io.github.kotaooka.carlog.domain.OdometerReading
import io.github.kotaooka.carlog.domain.TripSummary
import kotlinx.coroutines.flow.flowOn

data class AppData(
    val loaded: Boolean = false,
    val carName: String = "",
    val fuel: List<FuelEntry> = emptyList(),
    val records: List<MaintenanceRecord> = emptyList(),
    val items: List<MaintenanceItem> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val intervalsReviewed: Boolean = true,
    val odometer: Odometer? = null,
    val readings: List<OdometerReading> = emptyList(),
    val tankLiters: Int? = null,
    val summaries: List<TripSummary> = emptyList(),
    val trips: List<Trip> = emptyList(),
    val mapOn: Boolean = false,
    val placesOn: Boolean = false,
    val welcomed: Boolean = true,
    val kmPerDay: Double? = null,
    val wash: WashLog = WashLog(),
)

private fun withoutPaths(trips: List<Trip>, summaries: List<TripSummary>): List<Trip> {
    val known = trips.map { it.startedAtMs }.toSet()
    val rest = summaries.filter { it.startedAtMs !in known }
    if (rest.isEmpty()) return trips
    return (trips + rest.map { Trip(-it.startedAtMs, it.startedAtMs, it.endedAtMs, it.meters, null, null) }).sortedByDescending { it.startedAtMs }
}

private data class Switches(val car: String, val reviewed: Boolean, val tank: Int?, val map: Boolean, val places: Boolean)

class CarViewModel(app: Application) : AndroidViewModel(app) {
    val repository: Repository = (app as CarLogApp).repository
    val drive: DriveStore = (app as CarLogApp).drive
    private val today = MutableStateFlow(LocalDate.now())

    val data: StateFlow<AppData> = combine(
        combine(combine(repository.fuel, repository.records, repository.items, ::Triple), repository.wash, ::Pair),
        combine(repository.readings, repository.trips, drive.trips, ::Triple),
        repository.settings.run { combine(carName, intervalsReviewed, tankLiters, mapOn, placesOn, ::Switches) },
        repository.settings.welcomed,
        today,
    ) { (book, wash), (readings, summaries, trips), s, welcomed, day ->
        val (fuel, records, items) = book
        AppData(
            true, s.car, fuel, records, items, day, s.reviewed, OdometerEstimate.of(readings, summaries), readings,
            s.tank, summaries, withoutPaths(trips, summaries), s.map, s.places, welcomed, Forecast.kmPerDay(readings, summaries, System.currentTimeMillis()), wash,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppData())

    init {
        viewModelScope.launch { repository.seedIfNeeded() }
    }

    fun refreshToday() {
        today.value = LocalDate.now()
        getApplication<CarLogApp>().catchUp()
    }

    fun saveFuel(e: FuelEntry, measured: Boolean) = viewModelScope.launch { repository.saveFuel(e, measured) }
    fun deleteFuel(id: Long) = viewModelScope.launch { repository.deleteFuel(id) }
    fun saveRecord(r: MaintenanceRecord, measured: Boolean, then: (Long) -> Unit = {}) = viewModelScope.launch { then(repository.saveRecord(r, measured)) }
    fun deleteRecord(id: Long) = viewModelScope.launch { repository.deleteRecord(id) }
    fun saveItem(i: MaintenanceItem) = viewModelScope.launch { repository.saveItem(i) }
    fun deleteItem(id: Long) = viewModelScope.launch { repository.deleteItem(id) }
    fun saveWash(r: WashRecord) = viewModelScope.launch { repository.saveWash(r) }
    fun deleteWash(id: Long) = viewModelScope.launch { repository.deleteWash(id) }
    fun saveWashKind(k: WashKind, then: (Long) -> Unit = {}) = viewModelScope.launch { then(repository.saveWashKind(k)) }
    fun deleteWashKind(id: Long) = viewModelScope.launch { repository.deleteWashKind(id) }
    fun setCarName(name: String) = repository.settings.setCarName(name)
    val color: StateFlow<AppColor> = repository.settings.appColor
    val photo: StateFlow<CarPhoto?> = repository.settings.carPhoto
    fun setAppColor(color: AppColor) = repository.settings.setAppColor(color)
    fun setTankLiters(liters: Int?) = repository.settings.setTankLiters(liters)
    fun setMapOn(on: Boolean) = repository.settings.setMapOn(on)
    fun setWelcomed() = repository.settings.setWelcomed()
    fun setPlacesOn(on: Boolean) {
        repository.settings.setPlacesOn(on)
        if (on) getApplication<CarLogApp>().syncTrips()
    }
    fun addReading(km: Int) = viewModelScope.launch { repository.addReading(km) }
    fun path(tripId: Long) = drive.path(tripId)
    fun namePlace(spot: Spot, name: String) = viewModelScope.launch { drive.name(spot.lat, spot.lon, name) }
    fun deleteTrip(trip: Trip) = viewModelScope.launch {
        drive.delete(trip.id)
        repository.deleteTrip(trip.startedAtMs)
    }
    fun clearTrips() = viewModelScope.launch {
        drive.clear()
        repository.clearTrips()
        message.value = "走行の記録をすべて消しました"
    }
    fun setIntervalsReviewed() = repository.settings.setIntervalsReviewed()

    val readInsights: StateFlow<Set<String>> = repository.settings.readInsights
    fun setInsightsRead(keys: Set<String>, alive: Set<String>) = repository.settings.setInsightsRead(keys, alive)
    suspend fun roads(tripIds: List<Long>) = drive.roads(tripIds)

    val open = MutableStateFlow<Open?>(null)
    val message = MutableStateFlow<String?>(null)
    val pendingImport = MutableStateFlow<Snapshot?>(null)

    fun exportTo(uri: Uri, withPaths: Boolean) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            runCatching {
                val s = getApplication<CarLogApp>().autoBackup.content(withPaths)
                val now = LocalDateTime.now().withNano(0).toString()
                listOf("wt", "w").any { mode ->
                    runCatching { resolver.openOutputStream(uri, mode)!!.buffered().use { BackupCodec.write(s, now, it) } }.isSuccess
                }
            }.getOrDefault(false)
        }
        message.value = if (ok) "書き出しました" else "書き出せませんでした。保存先を選び直してください"
    }

    val backup: StateFlow<AutoBackupState?> = repository.settings.autoBackup
    val backingUp = MutableStateFlow(false)

    private fun keep(work: suspend (AutoBackup) -> AutoBackup.Done?) = viewModelScope.launch {
        if (backingUp.value) return@launch
        backingUp.value = true
        try {
            message.value = when (work(getApplication<CarLogApp>().autoBackup)) {
                AutoBackup.Done.TAKEN -> null
                AutoBackup.Done.SAVED, AutoBackup.Done.SAME -> "控えを残しました"
                AutoBackup.Done.EMPTY -> "まだ記録がありません。記録ができたら残します"
                null -> "この保存先には自動で残せません。別の場所を選んでください"
                else -> "控えを残せませんでした。保存先を確かめてください"
            }
        } finally {
            backingUp.value = false
        }
    }

    val overwriting = MutableStateFlow<Pair<Uri, Boolean>?>(null)

    fun chooseBackup(uri: Uri, everything: Boolean, overwrite: Boolean = false) {
        overwriting.value = null
        keep { it.choose(uri, everything, overwrite).also { done -> if (done == AutoBackup.Done.TAKEN) overwriting.value = uri to everything } }
    }

    fun keepOldBackup() {
        overwriting.value = null
    }

    fun backupNow() = keep { it.run(again = true) }
    fun setBackupEverything(on: Boolean) = keep {
        it.setEverything(on)
        it.run(again = true)
    }
    fun stopBackup() = viewModelScope.launch {
        getApplication<CarLogApp>().autoBackup.stop()
        message.value = "自動の控えをやめました"
    }

    fun readImport(uri: Uri) = viewModelScope.launch {
        val read = withContext(Dispatchers.IO) {
            try {
                BackupCodec.decode { getApplication<Application>().contentResolver.openInputStream(uri) ?: throw IOException("no stream") }
            } catch (e: OutOfMemoryError) {
                BackupResult.Error("ファイルが大きすぎて読み込めませんでした。今のデータはそのままです")
            }
        }
        when (val r = read) {
            is BackupResult.Ok -> pendingImport.value = r.snapshot
            is BackupResult.Error -> message.value = r.message
        }
    }

    fun confirmImport() = viewModelScope.launch {
        val s = pendingImport.value ?: return@launch
        pendingImport.value = null
        message.value = "読み込んでいます。終わるまでアプリを閉じないでください"
        val app = getApplication<CarLogApp>()
        message.value = withContext(NonCancellable + Dispatchers.Default) {
            var lostRoads = false
            val result = app.autoBackup.hold {
                when {
                    runCatching { repository.replaceAll(s) }.isFailure -> "読み込めませんでした。今のデータはそのままです。${BackupCodec.MSG_BROKEN}"
                    runCatching { s.trips?.let { drive.restore(it, s.drive) } }.isFailure -> {
                        lostRoads = true
                        "給油と整備は読み込みましたが、通った道は読み込めませんでした。端末の空き容量を確かめて、もう一度読み込んでください"
                    }
                    runCatching { s.photo?.let { app.carPhotos.unpack(it) } }.isFailure -> "記録は読み込みましたが、車の写真は読み込めませんでした。設定で選び直してください"
                    else -> "読み込みました（給油 ${s.fuel.size} 件・整備 ${s.records.size} 件" + (s.wash?.let { "・洗車 ${it.records.size} 件" } ?: "") + "）"
                }
            }
            if (lostRoads && backup.value != null) {
                app.autoBackup.stop()
                "$result。前の控えを上書きしないよう、自動の控えを止めました"
            } else {
                result
            }
        }
    }

    fun cancelImport() {
        pendingImport.value = null
    }
}

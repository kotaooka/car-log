package io.github.kotaooka.carlog.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.data.Repository
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class AppData(
    val loaded: Boolean = false,
    val carName: String = "",
    val fuel: List<FuelEntry> = emptyList(),
    val records: List<MaintenanceRecord> = emptyList(),
    val items: List<MaintenanceItem> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val intervalsReviewed: Boolean = true,
)

class CarViewModel(app: Application) : AndroidViewModel(app) {
    val repository: Repository = (app as CarLogApp).repository
    private val today = MutableStateFlow(LocalDate.now())

    val data: StateFlow<AppData> = combine(
        combine(repository.fuel, repository.records, repository.items, ::Triple),
        repository.settings.carName,
        repository.settings.intervalsReviewed,
        today,
    ) { (fuel, records, items), car, reviewed, day ->
        AppData(true, car, fuel, records, items, day, reviewed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppData())

    init {
        viewModelScope.launch { repository.seedIfNeeded() }
    }

    fun refreshToday() {
        today.value = LocalDate.now()
    }

    fun saveFuel(e: FuelEntry) = viewModelScope.launch { repository.saveFuel(e) }
    fun deleteFuel(id: Long) = viewModelScope.launch { repository.deleteFuel(id) }
    fun saveRecord(r: MaintenanceRecord) = viewModelScope.launch { repository.saveRecord(r) }
    fun deleteRecord(id: Long) = viewModelScope.launch { repository.deleteRecord(id) }
    fun saveItem(i: MaintenanceItem) = viewModelScope.launch { repository.saveItem(i) }
    fun deleteItem(id: Long) = viewModelScope.launch { repository.deleteItem(id) }
    fun setCarName(name: String) = repository.settings.setCarName(name)
    fun setIntervalsReviewed() = repository.settings.setIntervalsReviewed()
}

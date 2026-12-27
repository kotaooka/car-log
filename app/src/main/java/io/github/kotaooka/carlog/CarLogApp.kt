package io.github.kotaooka.carlog

import io.github.kotaooka.carlog.data.backup.AutoBackup
import android.app.Application
import io.github.kotaooka.carlog.data.AppDatabase
import io.github.kotaooka.carlog.data.CarPhotos
import io.github.kotaooka.carlog.data.Repository
import io.github.kotaooka.carlog.data.Settings
import io.github.kotaooka.carlog.data.drive.DriveDatabase
import io.github.kotaooka.carlog.data.drive.DriveStore
import io.github.kotaooka.carlog.drive.PlaceLookup
import io.github.kotaooka.carlog.drive.TripService
import io.github.kotaooka.carlog.notify.DueNotifications
import io.github.kotaooka.carlog.widget.CarWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CarLogApp : Application() {
    val repository: Repository by lazy {
        Repository(AppDatabase.build(this).dao(), Settings(this))
    }

    val carPhotos: CarPhotos by lazy { CarPhotos(this, repository.settings) }

    val drive: DriveStore by lazy { DriveStore(DriveDatabase.build(this).dao()) }

    val autoBackup: AutoBackup by lazy { AutoBackup(this, repository, drive, carPhotos) }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun syncTrips() {
        scope.launch {
            repository.addTrips(drive.summaries())
            if (repository.settings.placesOn.value) drive.lookUpPlaces(find = PlaceLookup(this@CarLogApp)::find)
        }
    }

    fun catchUp() {
        scope.launch {
            TripService.closeStopped(this@CarLogApp)
            syncTrips()
        }
    }

    override fun onCreate() {
        super.onCreate()
        syncTrips()
        DueNotifications.schedule(this)
        autoBackup.schedule()
        scope.launch { Opens.publishShortcuts(this@CarLogApp) }
        scope.launch { CarWidget.watch(this@CarLogApp, repository) }
    }
}

package io.github.kotaooka.carlog.data.drive

import io.github.kotaooka.carlog.domain.drive.Fix
import io.github.kotaooka.carlog.domain.drive.TripDistance
import io.github.kotaooka.carlog.domain.drive.TripLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DriveStore(private val dao: DriveDao) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    val trips = dao.trips()
    val events = dao.events()

    fun log(text: String, atMs: Long = System.currentTimeMillis()) {
        scope.launch { dao.insertEvent(DriveEventEntity(timeMs = atMs, text = text)) }
    }

    suspend fun open(atMs: Long): Long = dao.insertTrip(TripEntity(startedAtMs = atMs))

    suspend fun addPoint(tripId: Long, fix: Fix, meters: Double) {
        dao.insertPoint(TripPointEntity(tripId = tripId, timeMs = fix.timeMs, lat = fix.lat, lon = fix.lon, accuracyM = fix.accuracyM))
        dao.updateMeters(tripId, meters)
    }

    suspend fun replay(tripId: Long): TripDistance = TripDistance().also { d -> dao.points(tripId).forEach { d.add(it.toFix()) } }

    suspend fun lastOpen(): TripEntity? = dao.openTrips().lastOrNull()

    suspend fun lastPointAt(tripId: Long): Long? = dao.points(tripId).lastOrNull()?.timeMs

    suspend fun close(tripId: Long, endedAtMs: Long): Double? {
        dao.deletePointsAfter(tripId, endedAtMs)
        val meters = replay(tripId).meters
        if (!TripLink.worthKeeping(meters)) {
            dao.deleteTrip(tripId)
            return null
        }
        dao.closeTrip(tripId, endedAtMs, meters)
        return meters
    }

    suspend fun closeLeftovers(except: Long? = null) {
        dao.openTrips().filter { it.id != except }.forEach { trip ->
            val meters = close(trip.id, lastPointAt(trip.id) ?: trip.startedAtMs)
            log(if (meters == null) "途中で止まった短い記録を消しました" else "途中で止まった記録を、最後の位置で終えました")
        }
    }
}

private fun TripPointEntity.toFix() = Fix(timeMs, lat, lon, accuracyM)

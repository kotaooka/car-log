package io.github.kotaooka.carlog.data.drive

import io.github.kotaooka.carlog.data.DriveSnapshot
import io.github.kotaooka.carlog.data.DriveTrip
import io.github.kotaooka.carlog.domain.TripSummary
import io.github.kotaooka.carlog.domain.drive.Fix
import io.github.kotaooka.carlog.domain.drive.GeoPoint
import io.github.kotaooka.carlog.domain.drive.NamedPlace
import io.github.kotaooka.carlog.domain.drive.PathThin
import io.github.kotaooka.carlog.domain.drive.PlaceName
import io.github.kotaooka.carlog.domain.drive.TripDistance
import io.github.kotaooka.carlog.domain.drive.TripLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class Spot(val lat: Double, val lon: Double, val name: String?)

data class Trip(
    val id: Long,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val meters: Double,
    val from: Spot?,
    val to: Spot?,
)

private const val ROAD_TOLERANCE_M = 12.0

class DriveStore(private val dao: DriveDao) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    val events = dao.events()
    val places: Flow<List<NamedPlace>> = dao.places().map { list -> list.map { it.toModel() } }.distinctUntilChanged()
    private val rows = dao.trips().distinctUntilChanged().map { Triple(it, dao.starts(), dao.ends()) }
    val trips: Flow<List<Trip>> = combine(rows, places) { (trips, starts, ends), places ->
        val from = starts.associateBy { it.tripId }
        val to = ends.associateBy { it.tripId }
        fun spot(end: TripEnd?, found: String?) = end?.let {
            Spot(it.lat, it.lon, PlaceName.near(it.lat, it.lon, places)?.name ?: found?.ifBlank { null })
        }
        trips.mapNotNull { t ->
            val endedAt = t.endedAtMs ?: return@mapNotNull null
            Trip(t.id, t.startedAtMs, endedAt, t.meters, spot(from[t.id], t.startPlace), spot(to[t.id], t.endPlace))
        }
    }.distinctUntilChanged()

    fun path(tripId: Long): Flow<List<Fix>> = dao.path(tripId).map { list -> list.map { it.toFix() } }

    fun log(text: String, atMs: Long = System.currentTimeMillis()) {
        scope.launch { dao.insertEvent(DriveEventEntity(timeMs = atMs, text = text)) }
    }

    suspend fun open(atMs: Long): Long = dao.insertTrip(TripEntity(startedAtMs = atMs))

    suspend fun addPoint(tripId: Long, fix: Fix, meters: Double) {
        dao.insertPoint(fix.toEntity(tripId))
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

    suspend fun summaries(): List<TripSummary> = dao.closedTrips().map { TripSummary(it.startedAtMs, it.endedAtMs ?: it.startedAtMs, it.meters) }

    private val thinned = ConcurrentHashMap<Long, List<GeoPoint>>()

    suspend fun roads(tripIds: List<Long>): Map<Long, List<GeoPoint>> = withContext(Dispatchers.IO) {
        tripIds.associateWith { id ->
            thinned[id] ?: PathThin.simplify(dao.ends(id).map { GeoPoint(it.lat, it.lon) }, ROAD_TOLERANCE_M).also { thinned[id] = it }
        }
    }

    suspend fun delete(tripId: Long) = dao.deleteTrip(tripId)

    suspend fun clear() {
        dao.clearTrips()
        dao.clearPlaces()
        dao.clearEvents()
    }

    suspend fun name(lat: Double, lon: Double, name: String) {
        val known = PlaceName.near(lat, lon, dao.placesNow().map { it.toModel() })
        when {
            name.isBlank() -> if (known != null) dao.deletePlace(known.id)
            known != null -> dao.renamePlace(known.id, name.trim())
            else -> dao.insertPlace(NamedPlaceEntity(name = name.trim(), lat = lat, lon = lon))
        }
    }

    suspend fun lookUpPlaces(limit: Int = 10, find: suspend (Double, Double) -> String?) {
        val places = dao.placesNow().map { it.toModel() }
        val starts = dao.starts().associateBy { it.tripId }
        val ends = dao.ends().associateBy { it.tripId }
        fun unknown(end: TripEnd?) = end?.takeIf { PlaceName.near(it.lat, it.lon, places) == null }
        dao.closedTrips().asReversed().asSequence()
            .map { t -> Triple(t.id, if (t.startPlace == null) unknown(starts[t.id]) else null, if (t.endPlace == null) unknown(ends[t.id]) else null) }
            .filter { it.second != null || it.third != null }
            .take(limit).toList()
            .forEach { (id, start, end) ->
                start?.let { at -> find(at.lat, at.lon)?.let { dao.setStartPlace(id, it) } }
                end?.let { at -> find(at.lat, at.lon)?.let { dao.setEndPlace(id, it) } }
            }
    }

    suspend fun snapshot(): DriveSnapshot = DriveSnapshot(
        trips = dao.closedTrips().map { t ->
            DriveTrip(t.startedAtMs, t.endedAtMs ?: t.startedAtMs, t.meters, t.startPlace, t.endPlace, dao.points(t.id).map { it.toFix() })
        },
        places = dao.placesNow().map { it.toModel().copy(id = 0) },
    )

    suspend fun restore(trips: List<TripSummary>, drive: DriveSnapshot?) {
        if (drive == null) {
            val kept = trips.map { it.startedAtMs }.toSet()
            dao.closedTrips().filter { it.startedAtMs !in kept }.forEach { dao.deleteTrip(it.id) }
            return
        }
        dao.replaceAll(
            drive.trips.map { t ->
                TripEntity(startedAtMs = t.startedAtMs, endedAtMs = t.endedAtMs, meters = t.meters, startPlace = t.startPlace, endPlace = t.endPlace) to
                    t.path.map { it.toEntity(0) }
            },
            drive.places.map { NamedPlaceEntity(name = it.name, lat = it.lat, lon = it.lon) },
        )
    }
}

private fun TripPointEntity.toFix() = Fix(timeMs, lat, lon, accuracyM)

private fun Fix.toEntity(tripId: Long) = TripPointEntity(tripId = tripId, timeMs = timeMs, lat = lat, lon = lon, accuracyM = accuracyM)

private fun NamedPlaceEntity.toModel() = NamedPlace(id, name, lat, lon)

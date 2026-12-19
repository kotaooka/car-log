package io.github.kotaooka.carlog.data.drive

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "trip")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val meters: Double = 0.0,
    val startPlace: String? = null,
    val endPlace: String? = null,
)

@Entity(tableName = "named_place")
data class NamedPlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val lat: Double,
    val lon: Double,
)

data class TripEnd(val tripId: Long, val lat: Double, val lon: Double)

@Entity(
    tableName = "trip_point",
    foreignKeys = [ForeignKey(entity = TripEntity::class, parentColumns = ["id"], childColumns = ["tripId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("tripId")],
)
data class TripPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val timeMs: Long,
    val lat: Double,
    val lon: Double,
    val accuracyM: Float,
)

@Entity(tableName = "drive_event")
data class DriveEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timeMs: Long,
    val text: String,
)

@Dao
interface DriveDao {
    @Insert
    suspend fun insertTrip(e: TripEntity): Long

    @Insert
    suspend fun insertPoint(e: TripPointEntity)

    @Insert
    suspend fun insertEvent(e: DriveEventEntity)

    @Query("SELECT * FROM trip WHERE endedAtMs IS NOT NULL ORDER BY startedAtMs DESC")
    fun trips(): Flow<List<TripEntity>>

    @Query("SELECT * FROM drive_event ORDER BY id DESC LIMIT 200")
    fun events(): Flow<List<DriveEventEntity>>

    @Query("SELECT * FROM trip WHERE endedAtMs IS NULL ORDER BY id")
    suspend fun openTrips(): List<TripEntity>

    @Query("SELECT * FROM trip_point WHERE tripId = :tripId ORDER BY id")
    suspend fun points(tripId: Long): List<TripPointEntity>

    @Query("SELECT * FROM trip WHERE endedAtMs IS NOT NULL ORDER BY startedAtMs")
    suspend fun closedTrips(): List<TripEntity>

    @Query("SELECT * FROM trip WHERE id = :id")
    suspend fun trip(id: Long): TripEntity?

    @Query("SELECT * FROM trip_point WHERE tripId = :tripId ORDER BY id")
    fun path(tripId: Long): Flow<List<TripPointEntity>>

    @Query("SELECT tripId, lat, lon FROM trip_point WHERE id IN (SELECT MIN(p.id) FROM trip_point p JOIN trip t ON t.id = p.tripId WHERE t.endedAtMs IS NOT NULL GROUP BY p.tripId)")
    suspend fun starts(): List<TripEnd>

    @Query("SELECT tripId, lat, lon FROM trip_point WHERE id IN (SELECT MAX(p.id) FROM trip_point p JOIN trip t ON t.id = p.tripId WHERE t.endedAtMs IS NOT NULL GROUP BY p.tripId)")
    suspend fun ends(): List<TripEnd>

    @Query("SELECT tripId, lat, lon FROM trip_point WHERE tripId = :tripId ORDER BY id")
    suspend fun ends(tripId: Long): List<TripEnd>

    @Query("UPDATE trip SET startPlace = :name WHERE id = :id")
    suspend fun setStartPlace(id: Long, name: String)

    @Query("UPDATE trip SET endPlace = :name WHERE id = :id")
    suspend fun setEndPlace(id: Long, name: String)

    @Query("SELECT * FROM named_place ORDER BY id")
    fun places(): Flow<List<NamedPlaceEntity>>

    @Query("SELECT * FROM named_place ORDER BY id")
    suspend fun placesNow(): List<NamedPlaceEntity>

    @Insert
    suspend fun insertPlace(e: NamedPlaceEntity): Long

    @Query("UPDATE named_place SET name = :name WHERE id = :id")
    suspend fun renamePlace(id: Long, name: String)

    @Query("DELETE FROM named_place WHERE id = :id")
    suspend fun deletePlace(id: Long)

    @Query("DELETE FROM trip WHERE endedAtMs IS NOT NULL")
    suspend fun clearTrips()

    @Query("DELETE FROM named_place")
    suspend fun clearPlaces()

    @Query("DELETE FROM drive_event")
    suspend fun clearEvents()

    @Insert
    suspend fun insertPoints(e: List<TripPointEntity>)

    @Transaction
    suspend fun replaceAll(trips: List<Pair<TripEntity, List<TripPointEntity>>>, places: List<NamedPlaceEntity>) {
        clearTrips()
        clearPlaces()
        trips.forEach { (trip, points) ->
            val id = insertTrip(trip)
            insertPoints(points.map { it.copy(tripId = id) })
        }
        places.forEach { insertPlace(it) }
    }

    @Query("UPDATE trip SET meters = :meters WHERE id = :id")
    suspend fun updateMeters(id: Long, meters: Double)

    @Query("UPDATE trip SET endedAtMs = :endedAtMs, meters = :meters WHERE id = :id")
    suspend fun closeTrip(id: Long, endedAtMs: Long, meters: Double)

    @Query("DELETE FROM trip_point WHERE tripId = :tripId AND timeMs > :afterMs")
    suspend fun deletePointsAfter(tripId: Long, afterMs: Long)

    @Query("DELETE FROM trip WHERE id = :id")
    suspend fun deleteTrip(id: Long)
}

val DRIVE_MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `trip` ADD COLUMN `startPlace` TEXT")
        db.execSQL("ALTER TABLE `trip` ADD COLUMN `endPlace` TEXT")
        db.execSQL("CREATE TABLE IF NOT EXISTS `named_place` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `lat` REAL NOT NULL, `lon` REAL NOT NULL)")
    }
}

@Database(entities = [TripEntity::class, TripPointEntity::class, DriveEventEntity::class, NamedPlaceEntity::class], version = 2, exportSchema = true)
abstract class DriveDatabase : RoomDatabase() {
    abstract fun dao(): DriveDao

    companion object {
        fun build(context: Context): DriveDatabase =
            Room.databaseBuilder(context, DriveDatabase::class.java, "car-log-drive.db").addMigrations(DRIVE_MIGRATION_1_2).build()
    }
}

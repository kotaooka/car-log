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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "trip")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val meters: Double = 0.0,
)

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

    @Query("SELECT * FROM trip ORDER BY startedAtMs DESC LIMIT 50")
    fun trips(): Flow<List<TripEntity>>

    @Query("SELECT * FROM drive_event ORDER BY id DESC LIMIT 200")
    fun events(): Flow<List<DriveEventEntity>>

    @Query("SELECT * FROM trip WHERE endedAtMs IS NULL ORDER BY id")
    suspend fun openTrips(): List<TripEntity>

    @Query("SELECT * FROM trip_point WHERE tripId = :tripId ORDER BY id")
    suspend fun points(tripId: Long): List<TripPointEntity>

    @Query("UPDATE trip SET meters = :meters WHERE id = :id")
    suspend fun updateMeters(id: Long, meters: Double)

    @Query("UPDATE trip SET endedAtMs = :endedAtMs, meters = :meters WHERE id = :id")
    suspend fun closeTrip(id: Long, endedAtMs: Long, meters: Double)

    @Query("DELETE FROM trip_point WHERE tripId = :tripId AND timeMs > :afterMs")
    suspend fun deletePointsAfter(tripId: Long, afterMs: Long)

    @Query("DELETE FROM trip WHERE id = :id")
    suspend fun deleteTrip(id: Long)
}

@Database(entities = [TripEntity::class, TripPointEntity::class, DriveEventEntity::class], version = 1, exportSchema = true)
abstract class DriveDatabase : RoomDatabase() {
    abstract fun dao(): DriveDao

    companion object {
        fun build(context: Context): DriveDatabase =
            Room.databaseBuilder(context, DriveDatabase::class.java, "car-log-drive.db").build()
    }
}

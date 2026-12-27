package io.github.kotaooka.carlog.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.kotaooka.carlog.domain.OdometerEstimate
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId

class WashRows(val kinds: List<WashKindEntity>, val records: List<WashRecordEntity>, val links: List<WashRecordKindEntity>)

@Dao
interface CarDao {
    @Query("SELECT * FROM fuel")
    fun fuel(): Flow<List<FuelEntity>>

    @Query("SELECT * FROM fuel")
    suspend fun fuelNow(): List<FuelEntity>

    @Insert
    suspend fun insertFuel(e: FuelEntity): Long

    @Update
    suspend fun updateFuel(e: FuelEntity)

    @Query("DELETE FROM fuel WHERE id = :id")
    suspend fun deleteFuel(id: Long)

    @Query("SELECT * FROM maintenance_record")
    fun records(): Flow<List<RecordEntity>>

    @Query("SELECT * FROM maintenance_record")
    suspend fun recordsNow(): List<RecordEntity>

    @Query("SELECT * FROM record_item")
    fun recordItems(): Flow<List<RecordItemEntity>>

    @Query("SELECT * FROM record_item")
    suspend fun recordItemsNow(): List<RecordItemEntity>

    @Insert
    suspend fun insertRecord(e: RecordEntity): Long

    @Update
    suspend fun updateRecord(e: RecordEntity)

    @Query("DELETE FROM maintenance_record WHERE id = :id")
    suspend fun deleteRecord(id: Long)

    @Query("DELETE FROM record_item WHERE recordId = :recordId")
    suspend fun deleteRecordItems(recordId: Long)

    @Insert
    suspend fun insertRecordItems(items: List<RecordItemEntity>)

    @Query("SELECT * FROM maintenance_item ORDER BY sortOrder, id")
    fun items(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM maintenance_item ORDER BY sortOrder, id")
    suspend fun itemsNow(): List<ItemEntity>

    @Insert
    suspend fun insertItem(e: ItemEntity): Long

    @Insert
    suspend fun insertItems(e: List<ItemEntity>)

    @Update
    suspend fun updateItem(e: ItemEntity)

    @Query("DELETE FROM maintenance_item WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("DELETE FROM fuel")
    suspend fun clearFuel()

    @Query("DELETE FROM record_item")
    suspend fun clearRecordItems()

    @Query("DELETE FROM maintenance_record")
    suspend fun clearRecords()

    @Query("DELETE FROM maintenance_item")
    suspend fun clearItems()

    @Insert
    suspend fun insertFuelAll(e: List<FuelEntity>)

    @Insert
    suspend fun insertRecordAll(e: List<RecordEntity>)

    @Query("SELECT * FROM wash_kind ORDER BY sortOrder, id")
    fun washKinds(): Flow<List<WashKindEntity>>

    @Query("SELECT * FROM wash_kind ORDER BY sortOrder, id")
    suspend fun washKindsNow(): List<WashKindEntity>

    @Insert
    suspend fun insertWashKind(e: WashKindEntity): Long

    @Insert
    suspend fun insertWashKinds(e: List<WashKindEntity>)

    @Update
    suspend fun updateWashKind(e: WashKindEntity)

    @Query("DELETE FROM wash_kind WHERE id = :id")
    suspend fun deleteWashKind(id: Long)

    @Query("DELETE FROM wash_kind")
    suspend fun clearWashKinds()

    @Query("SELECT * FROM wash_record")
    fun washRecords(): Flow<List<WashRecordEntity>>

    @Query("SELECT * FROM wash_record")
    suspend fun washRecordsNow(): List<WashRecordEntity>

    @Insert
    suspend fun insertWashRecord(e: WashRecordEntity): Long

    @Insert
    suspend fun insertWashRecords(e: List<WashRecordEntity>)

    @Update
    suspend fun updateWashRecord(e: WashRecordEntity)

    @Query("DELETE FROM wash_record WHERE id = :id")
    suspend fun deleteWashRecord(id: Long)

    @Query("DELETE FROM wash_record")
    suspend fun clearWashRecords()

    @Query("SELECT * FROM wash_record_kind")
    fun washLinks(): Flow<List<WashRecordKindEntity>>

    @Query("SELECT * FROM wash_record_kind")
    suspend fun washLinksNow(): List<WashRecordKindEntity>

    @Insert
    suspend fun insertWashLinks(e: List<WashRecordKindEntity>)

    @Query("DELETE FROM wash_record_kind WHERE recordId = :recordId")
    suspend fun deleteWashLinks(recordId: Long)

    @Transaction
    suspend fun saveWash(record: WashRecordEntity, kindIds: List<Long>) {
        val id = if (record.id == 0L) insertWashRecord(record) else {
            updateWashRecord(record)
            record.id
        }
        deleteWashLinks(id)
        insertWashLinks(kindIds.distinct().map { WashRecordKindEntity(id, it) })
    }

    @Transaction
    suspend fun replaceWash(kinds: List<WashKindEntity>, records: List<WashRecordEntity>, links: List<WashRecordKindEntity>) {
        clearWashRecords()
        clearWashKinds()
        insertWashKinds(kinds)
        insertWashRecords(records)
        insertWashLinks(links)
    }

    @Query("SELECT * FROM trip_summary ORDER BY startedAtMs DESC")
    fun trips(): Flow<List<TripSummaryEntity>>

    @Query("SELECT * FROM trip_summary ORDER BY startedAtMs")
    suspend fun tripsNow(): List<TripSummaryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrips(e: List<TripSummaryEntity>)

    @Query("DELETE FROM trip_summary WHERE startedAtMs = :startedAtMs")
    suspend fun deleteTrip(startedAtMs: Long)

    @Query("DELETE FROM trip_summary")
    suspend fun clearTrips()

    @Query("SELECT * FROM odometer_reading")
    fun readings(): Flow<List<ReadingEntity>>

    @Query("SELECT * FROM odometer_reading ORDER BY atMs, id")
    suspend fun readingsNow(): List<ReadingEntity>

    @Insert
    suspend fun insertReading(e: ReadingEntity)

    @Insert
    suspend fun insertReadings(e: List<ReadingEntity>)

    @Query("DELETE FROM odometer_reading WHERE fuelId = :fuelId")
    suspend fun deleteFuelReading(fuelId: Long)

    @Query("DELETE FROM odometer_reading WHERE recordId = :recordId")
    suspend fun deleteRecordReading(recordId: Long)

    @Query("SELECT * FROM odometer_reading WHERE fuelId = :fuelId")
    suspend fun fuelReading(fuelId: Long): ReadingEntity?

    @Query("SELECT * FROM odometer_reading WHERE recordId = :recordId")
    suspend fun recordReading(recordId: Long): ReadingEntity?

    @Query("SELECT epochDay FROM fuel WHERE id = :id")
    suspend fun fuelDay(id: Long): Long?

    @Query("SELECT epochDay FROM maintenance_record WHERE id = :id")
    suspend fun recordDay(id: Long): Long?

    @Query("DELETE FROM odometer_reading")
    suspend fun clearReadings()

    @Transaction
    suspend fun saveFuel(fuel: FuelEntity, readingAtMs: Long, measured: Boolean = true): Long {
        val before = if (fuel.id != 0L) fuelReading(fuel.id) else null
        val kept = if (fuel.id != 0L && fuelDay(fuel.id) == fuel.epochDay) before?.atMs else null
        val id = if (fuel.id == 0L) insertFuel(fuel) else {
            updateFuel(fuel)
            fuel.id
        }
        deleteFuelReading(id)
        if (measured || before != null) insertReading(ReadingEntity(atMs = kept ?: readingAtMs, km = fuel.odometerKm, fuelId = id))
        return id
    }

    @Transaction
    suspend fun saveRecord(record: RecordEntity, itemIds: List<Long>, readingAtMs: Long, measured: Boolean = true): Long {
        val before = if (record.id != 0L) recordReading(record.id) else null
        val kept = if (record.id != 0L && recordDay(record.id) == record.epochDay) before?.atMs else null
        val id = if (record.id == 0L) insertRecord(record) else {
            updateRecord(record)
            record.id
        }
        deleteRecordReading(id)
        if (measured || before != null) insertReading(ReadingEntity(atMs = kept ?: readingAtMs, km = record.odometerKm, recordId = id))
        deleteRecordItems(id)
        insertRecordItems(itemIds.distinct().map { RecordItemEntity(id, it) })
        return id
    }

    @Transaction
    suspend fun replaceAll(
        fuel: List<FuelEntity>,
        records: List<RecordEntity>,
        items: List<ItemEntity>,
        links: List<RecordItemEntity>,
        readings: List<ReadingEntity>,
        trips: List<TripSummaryEntity>?,
        wash: WashRows? = null,
    ) {
        clearReadings()
        clearRecordItems()
        clearRecords()
        clearItems()
        clearFuel()
        insertFuelAll(fuel)
        insertItems(items)
        insertRecordAll(records)
        insertRecordItems(links)
        insertReadings(readings)
        if (trips != null) {
            clearTrips()
            addTrips(trips)
        }
        if (wash != null) replaceWash(wash.kinds, wash.records, wash.links)
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `trip_summary` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startedAtMs` INTEGER NOT NULL, `endedAtMs` INTEGER NOT NULL, `meters` REAL NOT NULL)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_trip_summary_startedAtMs` ON `trip_summary` (`startedAtMs`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `odometer_reading` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `atMs` INTEGER NOT NULL, `km` INTEGER NOT NULL, `fuelId` INTEGER, `recordId` INTEGER, FOREIGN KEY(`fuelId`) REFERENCES `fuel`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`recordId`) REFERENCES `maintenance_record`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_odometer_reading_fuelId` ON `odometer_reading` (`fuelId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_odometer_reading_recordId` ON `odometer_reading` (`recordId`)")
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        listOf("fuel" to "fuelId", "maintenance_record" to "recordId").forEach { (table, column) ->
            db.query("SELECT id, epochDay, odometerKm FROM $table").use { c ->
                while (c.moveToNext()) {
                    val at = OdometerEstimate.readingTime(LocalDate.ofEpochDay(c.getLong(1)), now, zone)
                    db.execSQL("INSERT INTO odometer_reading (atMs, km, $column) VALUES (?, ?, ?)", arrayOf<Any>(at, c.getInt(2), c.getLong(0)))
                }
            }
        }
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `wash_kind` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `intervalMonths` INTEGER, `sortOrder` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `wash_record` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `costYen` INTEGER NOT NULL, `atShop` INTEGER, `memo` TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `wash_record_kind` (`recordId` INTEGER NOT NULL, `kindId` INTEGER NOT NULL, PRIMARY KEY(`recordId`, `kindId`), FOREIGN KEY(`recordId`) REFERENCES `wash_record`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`kindId`) REFERENCES `wash_kind`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_wash_record_kind_kindId` ON `wash_record_kind` (`kindId`)")
    }
}

@Database(
    entities = [FuelEntity::class, RecordEntity::class, ItemEntity::class, RecordItemEntity::class, TripSummaryEntity::class, ReadingEntity::class, WashKindEntity::class, WashRecordEntity::class, WashRecordKindEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): CarDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "car-log.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
    }
}

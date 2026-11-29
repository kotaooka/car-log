package io.github.kotaooka.carlog.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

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

    @Transaction
    suspend fun saveRecord(record: RecordEntity, itemIds: List<Long>): Long {
        val id = if (record.id == 0L) insertRecord(record) else {
            updateRecord(record)
            record.id
        }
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
    ) {
        clearRecordItems()
        clearRecords()
        clearItems()
        clearFuel()
        insertFuelAll(fuel)
        insertItems(items)
        insertRecordAll(records)
        insertRecordItems(links)
    }
}

@Database(
    entities = [FuelEntity::class, RecordEntity::class, ItemEntity::class, RecordItemEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): CarDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "car-log.db").build()
    }
}

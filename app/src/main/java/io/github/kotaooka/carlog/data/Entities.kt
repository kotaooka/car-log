package io.github.kotaooka.carlog.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "fuel")
data class FuelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val odometerKm: Int,
    val centiliters: Int,
    val priceYen: Int,
    val fullTank: Boolean,
    val memo: String,
)

@Entity(tableName = "maintenance_record")
data class RecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val odometerKm: Int,
    val costYen: Int,
    val memo: String,
)

@Entity(tableName = "maintenance_item")
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val intervalKm: Int?,
    val intervalMonths: Int?,
    val baseEpochDay: Long?,
    val baseKm: Int?,
    val overrideEpochDay: Long?,
    val overrideKm: Int?,
    val overrideSetOnEpochDay: Long?,
    val sortOrder: Int,
)

@Entity(
    tableName = "record_item",
    primaryKeys = ["recordId", "itemId"],
    foreignKeys = [
        ForeignKey(entity = RecordEntity::class, parentColumns = ["id"], childColumns = ["recordId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ItemEntity::class, parentColumns = ["id"], childColumns = ["itemId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("itemId")],
)
data class RecordItemEntity(
    val recordId: Long,
    val itemId: Long,
)

@Entity(tableName = "wash_kind")
data class WashKindEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val intervalMonths: Int?,
    val sortOrder: Int,
)

@Entity(tableName = "wash_record")
data class WashRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val costYen: Int,
    val atShop: Boolean?,
    val memo: String,
)

@Entity(
    tableName = "wash_record_kind",
    primaryKeys = ["recordId", "kindId"],
    foreignKeys = [
        ForeignKey(entity = WashRecordEntity::class, parentColumns = ["id"], childColumns = ["recordId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = WashKindEntity::class, parentColumns = ["id"], childColumns = ["kindId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("kindId")],
)
data class WashRecordKindEntity(
    val recordId: Long,
    val kindId: Long,
)

@Entity(tableName = "trip_summary", indices = [Index("startedAtMs", unique = true)])
data class TripSummaryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val meters: Double,
)

@Entity(
    tableName = "odometer_reading",
    foreignKeys = [
        ForeignKey(entity = FuelEntity::class, parentColumns = ["id"], childColumns = ["fuelId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = RecordEntity::class, parentColumns = ["id"], childColumns = ["recordId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("fuelId", unique = true), Index("recordId", unique = true)],
)
data class ReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val atMs: Long,
    val km: Int,
    val fuelId: Long? = null,
    val recordId: Long? = null,
)

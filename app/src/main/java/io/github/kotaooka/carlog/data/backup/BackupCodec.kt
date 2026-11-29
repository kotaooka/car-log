package io.github.kotaooka.carlog.data.backup

import io.github.kotaooka.carlog.data.Snapshot
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import kotlin.math.roundToInt

sealed interface BackupResult {
    data class Ok(val snapshot: Snapshot) : BackupResult
    data class Error(val message: String) : BackupResult
}

@Serializable
private data class BackupFile(
    val app: String,
    val formatVersion: Int,
    val exportedAt: String = "",
    val carName: String = "",
    val items: List<ItemDto> = emptyList(),
    val fuel: List<FuelDto> = emptyList(),
    val maintenanceRecords: List<RecordDto> = emptyList(),
)

@Serializable
private data class FuelDto(
    val id: Long,
    val date: String,
    val odometerKm: Int,
    val liters: Double,
    val priceYen: Int,
    val fullTank: Boolean,
    val memo: String = "",
)

@Serializable
private data class RecordDto(
    val id: Long,
    val date: String,
    val odometerKm: Int,
    val costYen: Int,
    val memo: String = "",
    val itemIds: List<Long> = emptyList(),
)

@Serializable
private data class ItemDto(
    val id: Long,
    val name: String,
    val intervalKm: Int? = null,
    val intervalMonths: Int? = null,
    val lastDate: String? = null,
    val lastKm: Int? = null,
    val nextDate: String? = null,
    val nextKm: Int? = null,
    val nextSetOn: String? = null,
    val sortOrder: Int = 0,
)

object BackupCodec {
    const val APP = "io.github.kotaooka.carlog"
    const val FORMAT_VERSION = 1
    const val MSG_OTHER_APP = "このアプリで書き出したファイルではありません。car-log で書き出した .json を選んでください"
    const val MSG_NEWER = "新しい版の car-log で書き出したファイルです。アプリを更新してから読み込んでください"
    const val MSG_BROKEN = "ファイルの形式が違います。car-log で書き出した .json を選んでください"

    private val json = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    fun encode(s: Snapshot, exportedAt: String): String {
        val file = BackupFile(
            app = APP,
            formatVersion = FORMAT_VERSION,
            exportedAt = exportedAt,
            carName = s.carName,
            items = s.items.map {
                ItemDto(
                    it.id, it.name, it.intervalKm, it.intervalMonths, it.baseDate?.toString(), it.baseKm,
                    it.overrideDate?.toString(), it.overrideKm, it.overrideSetOn?.toString(), it.sortOrder,
                )
            },
            fuel = s.fuel.map { FuelDto(it.id, it.date.toString(), it.odometerKm, it.centiliters / 100.0, it.priceYen, it.fullTank, it.memo) },
            maintenanceRecords = s.records.map { RecordDto(it.id, it.date.toString(), it.odometerKm, it.costYen, it.memo, it.itemIds) },
        )
        return json.encodeToString(BackupFile.serializer(), file)
    }

    fun decode(text: String): BackupResult {
        val header = try {
            json.parseToJsonElement(text).jsonObject
        } catch (e: Exception) {
            return BackupResult.Error(MSG_BROKEN)
        }
        val app = runCatching { header["app"]?.jsonPrimitive?.content }.getOrNull()
        if (app != APP) return BackupResult.Error(if (app == null) MSG_BROKEN else MSG_OTHER_APP)
        val version = runCatching { header["formatVersion"]?.jsonPrimitive?.int }.getOrNull() ?: return BackupResult.Error(MSG_BROKEN)
        if (version > FORMAT_VERSION) return BackupResult.Error(MSG_NEWER)
        return try {
            val f = json.decodeFromString(BackupFile.serializer(), text)
            fun unique(ids: List<Long>) = ids.all { it > 0 } && ids.toSet().size == ids.size
            if (!unique(f.items.map { it.id }) || !unique(f.fuel.map { it.id }) || !unique(f.maintenanceRecords.map { it.id })) {
                return BackupResult.Error(MSG_BROKEN)
            }
            val itemIds = f.items.map { it.id }.toSet()
            BackupResult.Ok(
                Snapshot(
                    carName = f.carName,
                    items = f.items.map {
                        MaintenanceItem(
                            it.id, it.name, it.intervalKm, it.intervalMonths, it.lastDate?.let(LocalDate::parse), it.lastKm,
                            it.nextDate?.let(LocalDate::parse), it.nextKm, it.nextSetOn?.let(LocalDate::parse), it.sortOrder,
                        )
                    },
                    fuel = f.fuel.map {
                        FuelEntry(it.id, LocalDate.parse(it.date), it.odometerKm, (it.liters * 100).roundToInt(), it.priceYen, it.fullTank, it.memo)
                    },
                    records = f.maintenanceRecords.map {
                        MaintenanceRecord(it.id, LocalDate.parse(it.date), it.odometerKm, it.costYen, it.memo, it.itemIds.filter { id -> id in itemIds })
                    },
                ),
            )
        } catch (e: Exception) {
            BackupResult.Error(MSG_BROKEN)
        }
    }
}

package io.github.kotaooka.carlog.data.backup

import io.github.kotaooka.carlog.data.PhotoSnapshot
import io.github.kotaooka.carlog.data.DriveSnapshot
import io.github.kotaooka.carlog.data.DriveTrip
import io.github.kotaooka.carlog.data.Snapshot
import io.github.kotaooka.carlog.domain.OdometerReading
import io.github.kotaooka.carlog.domain.TripSummary
import io.github.kotaooka.carlog.domain.drive.Fix
import io.github.kotaooka.carlog.domain.drive.NamedPlace
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.domain.model.WashKind
import io.github.kotaooka.carlog.domain.model.WashLog
import io.github.kotaooka.carlog.domain.model.WashRecord
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import kotlin.math.roundToInt

sealed interface BackupResult {
    data class Ok(val snapshot: Snapshot) : BackupResult
    data class Error(val message: String) : BackupResult
}

@Serializable
private data class Header(val app: JsonElement? = null, val formatVersion: JsonElement? = null)

@Serializable
private data class BackupFile(
    val app: String,
    val formatVersion: Int,
    val exportedAt: String = "",
    val carName: String = "",
    val items: List<ItemDto> = emptyList(),
    val fuel: List<FuelDto> = emptyList(),
    val maintenanceRecords: List<RecordDto> = emptyList(),
    val tankLiters: Int? = null,
    val carPaint: String? = null,
    val trips: List<TripDto>? = null,
    val odometerReadings: List<ReadingDto> = emptyList(),
    val drive: DriveDto? = null,
    val carPhoto: PhotoDto? = null,
    val wash: WashDto? = null,
)

@Serializable
private data class WashDto(val kinds: List<WashKindDto> = emptyList(), val records: List<WashRecordDto> = emptyList())

@Serializable
private data class WashKindDto(val id: Long, val name: String, val intervalMonths: Int? = null, val sortOrder: Int = 0)

@Serializable
private data class WashRecordDto(
    val id: Long,
    val date: String,
    val costYen: Int = 0,
    val atShop: Boolean? = null,
    val memo: String = "",
    val kindIds: List<Long> = emptyList(),
)

@Serializable
private data class PhotoDto(val data: String, val x: Float = 0.5f, val y: Float = 0.5f, val zoom: Float = 1f)

@Serializable
private data class TripDto(val startedAtMs: Long, val endedAtMs: Long, val meters: Double)

@Serializable
private data class ReadingDto(val atMs: Long, val km: Int)

@Serializable
private data class DriveDto(val trips: List<DriveTripDto> = emptyList(), val places: List<PlaceDto> = emptyList())

@Serializable
private data class DriveTripDto(
    val startedAtMs: Long,
    val endedAtMs: Long,
    val meters: Double,
    val startPlace: String? = null,
    val endPlace: String? = null,
    val path: List<PointDto> = emptyList(),
)

@Serializable
private data class PointDto(val t: Long, val lat: Double, val lon: Double, val acc: Float)

@Serializable
private data class PlaceDto(val name: String, val lat: Double, val lon: Double)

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
    const val FORMAT_VERSION = 2
    const val MSG_OTHER_APP = "このアプリで書き出したファイルではありません。car-log で書き出した .json を選んでください"
    const val MSG_NEWER = "新しい版の car-log で書き出したファイルです。アプリを更新してから読み込んでください"
    const val MSG_BROKEN = "ファイルの形式が違います。car-log で書き出した .json を選んでください"

    private val compact = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }
    private val json = Json(compact) {
        prettyPrint = true
        prettyPrintIndent = "  "
    }


    fun encode(s: Snapshot, exportedAt: String): String = json.encodeToString(BackupFile.serializer(), file(s, exportedAt))

    @OptIn(ExperimentalSerializationApi::class)
    fun write(s: Snapshot, exportedAt: String, to: OutputStream) =
        (if (s.drive == null) json else compact).encodeToStream(BackupFile.serializer(), file(s, exportedAt), to)

    private fun file(s: Snapshot, exportedAt: String) =
        BackupFile(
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
            tankLiters = s.tankLiters,
            carPaint = s.carPaint,
            trips = s.trips?.map { TripDto(it.startedAtMs, it.endedAtMs, it.meters) },
            odometerReadings = s.readings.map { ReadingDto(it.atMs, it.km) },
            drive = s.drive?.let { d ->
                DriveDto(
                    d.trips.map { t -> DriveTripDto(t.startedAtMs, t.endedAtMs, t.meters, t.startPlace, t.endPlace, t.path.map { PointDto(it.timeMs, it.lat, it.lon, it.accuracyM) }) },
                    d.places.map { PlaceDto(it.name, it.lat, it.lon) },
                )
            },
            carPhoto = s.photo?.let { PhotoDto(it.data, it.x, it.y, it.zoom) },
            wash = s.wash?.let { w ->
                WashDto(w.kinds.map { WashKindDto(it.id, it.name, it.intervalMonths, it.sortOrder) }, w.records.map { WashRecordDto(it.id, it.date.toString(), it.costYen, it.atShop, it.memo, it.kindIds) })
            },
        )

    fun decode(text: String): BackupResult = decode { text.byteInputStream() }

    @OptIn(ExperimentalSerializationApi::class)
    fun decode(open: () -> InputStream): BackupResult {
        val header = try {
            open().buffered().use { json.decodeFromStream(Header.serializer(), it) }
        } catch (e: Exception) {
            return BackupResult.Error(MSG_BROKEN)
        }
        val app = runCatching { header.app?.jsonPrimitive?.content }.getOrNull()
        if (app != APP) return BackupResult.Error(if (app == null) MSG_BROKEN else MSG_OTHER_APP)
        val version = runCatching { header.formatVersion?.jsonPrimitive?.int }.getOrNull() ?: return BackupResult.Error(MSG_BROKEN)
        if (version > FORMAT_VERSION) return BackupResult.Error(MSG_NEWER)
        return try {
            val f = open().buffered().use { json.decodeFromStream(BackupFile.serializer(), it) }
            fun unique(ids: List<Long>) = ids.all { it > 0 } && ids.toSet().size == ids.size
            if (!unique(f.items.map { it.id }) || !unique(f.fuel.map { it.id }) || !unique(f.maintenanceRecords.map { it.id }) ||
                f.wash != null && (!unique(f.wash.kinds.map { it.id }) || !unique(f.wash.records.map { it.id }))
            ) {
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
                    tankLiters = f.tankLiters?.takeIf { it > 0 },
                    carPaint = f.carPaint,
                    trips = f.trips?.map { TripSummary(it.startedAtMs, it.endedAtMs, it.meters) },
                    readings = f.odometerReadings.map { OdometerReading(it.atMs, it.km) },
                    drive = f.drive?.let { d ->
                        DriveSnapshot(
                            d.trips.map { t -> DriveTrip(t.startedAtMs, t.endedAtMs, t.meters, t.startPlace, t.endPlace, t.path.map { Fix(it.t, it.lat, it.lon, it.acc) }) },
                            d.places.map { NamedPlace(0, it.name, it.lat, it.lon) },
                        )
                    },
                    photo = f.carPhoto?.let { PhotoSnapshot(it.data, it.x, it.y, it.zoom) },
                    wash = f.wash?.let { w ->
                        val kindIds = w.kinds.map { it.id }.toSet()
                        WashLog(
                            w.kinds.map { WashKind(it.id, it.name, it.intervalMonths?.takeIf { m -> m in 1..240 }, it.sortOrder) },
                            w.records.map { WashRecord(it.id, LocalDate.parse(it.date), it.costYen, it.atShop, it.memo, it.kindIds.filter { id -> id in kindIds }) },
                        )
                    },
                ),
            )
        } catch (e: Exception) {
            BackupResult.Error(MSG_BROKEN)
        }
    }
}

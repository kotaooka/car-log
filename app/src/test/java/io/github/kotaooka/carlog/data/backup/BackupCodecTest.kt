package io.github.kotaooka.carlog.data.backup

import io.github.kotaooka.carlog.data.Snapshot
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupCodecTest {
    private fun d(s: String) = LocalDate.parse(s)

    private val snapshot = Snapshot(
        carName = "CLA180",
        fuel = listOf(
            FuelEntry(1, d("2026-11-12"), 48_000, 1_800, 3_150, false, "途中"),
            FuelEntry(2, d("2026-11-26"), 48_312, 3_240, 5_670, true, "ENEOS"),
        ),
        records = listOf(MaintenanceRecord(5, d("2026-11-02"), 47_900, 12_800, "ディーラー", listOf(10, 11))),
        items = listOf(
            MaintenanceItem(10, "エンジンオイル", 10_000, 12, null, null, null, null, null, 0),
            MaintenanceItem(11, "車検", null, 24, d("2025-03-14"), 30_000, d("2027-03-14"), null, d("2026-11-29"), 1),
        ),
    )

    @Test
    fun 書き出して読み込むと同じ内容に戻る() {
        val text = BackupCodec.encode(snapshot, "2026-11-29T09:00:00")
        val result = BackupCodec.decode(text)
        assertTrue(result is BackupResult.Ok)
        assertEquals(snapshot, (result as BackupResult.Ok).snapshot)
    }

    @Test
    fun 書き出したファイルにアプリ名と形式の版が入る() {
        val text = BackupCodec.encode(snapshot, "2026-11-29T09:00:00")
        assertTrue(text.contains("\"app\": \"io.github.kotaooka.carlog\""))
        assertTrue(text.contains("\"formatVersion\": 1"))
        assertTrue(text.contains("\"liters\": 32.4"))
    }

    @Test
    fun 別のアプリのファイルは読み込まない() {
        val text = BackupCodec.encode(snapshot, "2026-11-29T09:00:00").replace("io.github.kotaooka.carlog", "com.example.other")
        val r = BackupCodec.decode(text)
        assertEquals(BackupResult.Error(BackupCodec.MSG_OTHER_APP), r)
    }

    @Test
    fun 新しい版の形式は更新を促す() {
        val text = BackupCodec.encode(snapshot, "2026-11-29T09:00:00").replace("\"formatVersion\": 1", "\"formatVersion\": 2")
        assertEquals(BackupResult.Error(BackupCodec.MSG_NEWER), BackupCodec.decode(text))
    }

    @Test
    fun 壊れたファイルは形式が違うと伝える() {
        assertEquals(BackupResult.Error(BackupCodec.MSG_BROKEN), BackupCodec.decode("{ not json"))
        assertEquals(BackupResult.Error(BackupCodec.MSG_BROKEN), BackupCodec.decode("{\"app\":\"io.github.kotaooka.carlog\",\"formatVersion\":1,\"fuel\":[{\"date\":\"x\"}]}"))
    }

    @Test
    fun 同じidが重なったファイルは形式が違うと伝える() {
        val dup = snapshot.copy(fuel = snapshot.fuel.map { it.copy(id = 1) })
        assertEquals(BackupResult.Error(BackupCodec.MSG_BROKEN), BackupCodec.decode(BackupCodec.encode(dup, "2026-11-29T09:00:00")))
        val dupItems = snapshot.copy(items = snapshot.items.map { it.copy(id = 10) })
        assertEquals(BackupResult.Error(BackupCodec.MSG_BROKEN), BackupCodec.decode(BackupCodec.encode(dupItems, "2026-11-29T09:00:00")))
    }

    @Test
    fun 存在しない項目への参照は外して読み込む() {
        val broken = snapshot.copy(records = listOf(snapshot.records[0].copy(itemIds = listOf(10, 99))))
        val r = BackupCodec.decode(BackupCodec.encode(broken, "2026-11-29T09:00:00")) as BackupResult.Ok
        assertEquals(listOf(10L), r.snapshot.records[0].itemIds)
    }
}

package io.github.kotaooka.carlog.data.backup

import io.github.kotaooka.carlog.data.DriveSnapshot
import io.github.kotaooka.carlog.data.DriveTrip
import io.github.kotaooka.carlog.data.PhotoSnapshot
import io.github.kotaooka.carlog.data.Snapshot
import io.github.kotaooka.carlog.domain.OdometerReading
import io.github.kotaooka.carlog.domain.TripSummary
import io.github.kotaooka.carlog.domain.drive.Fix
import io.github.kotaooka.carlog.domain.drive.NamedPlace
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.domain.model.WashLog
import io.github.kotaooka.carlog.domain.model.WashRecord
import io.github.kotaooka.carlog.domain.model.WashKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupCodecTest {
    private fun d(s: String) = LocalDate.parse(s)

    private val snapshot = Snapshot(
        carName = "マイカー",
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
        assertTrue(text.contains("\"formatVersion\": 2"))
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
        val text = BackupCodec.encode(snapshot, "2026-11-29T09:00:00").replace("\"formatVersion\": 2", "\"formatVersion\": 3")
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

    private val drive = DriveSnapshot(
        trips = listOf(DriveTrip(1_000, 61_000, 889.6, "港区芝", null, listOf(Fix(1_000, 35.1, 139.2, 5f), Fix(61_000, 35.108, 139.2, 8f)))),
        places = listOf(NamedPlace(0, "家", 35.1, 139.2)),
    )
    private val second = snapshot.copy(
        tankLiters = 43,
        carPaint = "green",
        trips = listOf(TripSummary(1_000, 61_000, 889.6)),
        readings = listOf(OdometerReading(500, 47_000)),
    )

    @Test
    fun `2 版は走行の距離とタンクの容量とメーターの値も元に戻る`() {
        val back = (BackupCodec.decode(BackupCodec.encode(second, "")) as BackupResult.Ok).snapshot
        assertEquals(second, back)
    }

    @Test
    fun `既定の書き出しには道と場所の名前が入らない`() {
        val text = BackupCodec.encode(second, "")
        listOf("139.2", "35.1", "港区芝", "家").forEach { assertFalse(it, text.contains(it)) }
    }

    @Test
    fun `選んだときは道と場所も元に戻る`() {
        val back = (BackupCodec.decode(BackupCodec.encode(second.copy(drive = drive), "")) as BackupResult.Ok).snapshot
        assertEquals(drive, back.drive)
    }

    @Test
    fun `ファイルへ書き出した内容も、道の有り無しのどちらでも元に戻る`() {
        for (s in listOf(second, second.copy(drive = drive))) {
            val out = java.io.ByteArrayOutputStream()
            BackupCodec.write(s, "2026-12-19T09:00:00", out)
            assertEquals(s, (BackupCodec.decode(out.toString("UTF-8")) as BackupResult.Ok).snapshot)
        }
    }

    @Test
    fun `v1 のファイルでは走行を無しではなく不明として読む`() {
        val v1 = """{"app":"io.github.kotaooka.carlog","formatVersion":1,"carName":"a","fuel":[{"id":1,"date":"2026-01-02","odometerKm":100,"liters":30.5,"priceYen":5000,"fullTank":true}]}"""
        val back = (BackupCodec.decode(v1) as BackupResult.Ok).snapshot
        assertEquals(3050, back.fuel.single().centiliters)
        assertNull(back.trips)
        assertNull(back.drive)
    }

    @Test
    fun `流しながら読んでも同じ内容になり、途中で切れたファイルは断る`() {
        val bytes = BackupCodec.encode(second.copy(drive = drive), "").toByteArray()
        assertEquals(second.copy(drive = drive), (BackupCodec.decode { bytes.inputStream() } as BackupResult.Ok).snapshot)
        assertEquals(BackupResult.Error(BackupCodec.MSG_BROKEN), BackupCodec.decode { bytes.copyOf(bytes.size - 20).inputStream() })
        assertEquals(BackupResult.Error(BackupCodec.MSG_BROKEN), BackupCodec.decode { ByteArray(0).inputStream() })
    }

    @Test
    fun `3 版は新しい版として断る`() {
        assertEquals(BackupResult.Error(BackupCodec.MSG_NEWER), BackupCodec.decode("""{"app":"io.github.kotaooka.carlog","formatVersion":3}"""))
    }

    @Test
    fun `車の写真を含めた書き出しは写真と位置が元に戻る`() {
        val with = second.copy(photo = PhotoSnapshot("AQIDBA==", 0.25f, 0.75f, 1.5f))
        assertEquals(with, (BackupCodec.decode(BackupCodec.encode(with, "")) as BackupResult.Ok).snapshot)
    }

    @Test
    fun `写真を含めない書き出しには写真の欄が無い`() = assertFalse(BackupCodec.encode(second, "").contains("carPhoto"))

    @Test
    fun `同じ中身の指紋は同じで、変わると変わる`() {
        assertEquals(second.hashCode(), (BackupCodec.decode(BackupCodec.encode(second, "")) as BackupResult.Ok).snapshot.hashCode())
        assertFalse(second.hashCode() == second.copy(tankLiters = 44).hashCode())
    }

    @Test
    fun `記録が何も無いことを見分ける`() {
        assertFalse(second.empty)
        assertTrue(second.copy(fuel = emptyList(), records = emptyList(), trips = emptyList(), readings = emptyList()).empty)
    }

    private val wash = WashLog(
        listOf(WashKind(1, "洗車", null, 0), WashKind(4, "コーティング", 12, 1)),
        listOf(
            WashRecord(2, d("2026-12-01"), 6_600, true, "3 年持つもの", listOf(1, 4)),
            WashRecord(3, d("2026-12-15"), 0, false, "", listOf(1)),
            WashRecord(5, d("2026-12-20"), 0, null, "", listOf(1)),
        ),
    )

    @Test
    fun 洗車の記録と種類が書き出しと読み込みで変わらない() {
        val r = BackupCodec.decode(BackupCodec.encode(snapshot.copy(wash = wash), "2026-12-27T09:00:00"))
        assertEquals(wash, (r as BackupResult.Ok).snapshot.wash)
    }

    @Test
    fun 洗車の欄が無いファイルは洗車なしとして読む() {
        val text = BackupCodec.encode(snapshot, "2026-12-27T09:00:00")
        assertTrue(!text.contains("wash"))
        assertEquals(null, (BackupCodec.decode(text) as BackupResult.Ok).snapshot.wash)
    }

    @Test
    fun 洗車の番号が重なったファイルは形式が違うと伝える() {
        listOf(
            wash.copy(records = wash.records.map { it.copy(id = 2) }),
            wash.copy(kinds = wash.kinds.map { it.copy(id = 1) }),
        ).forEach {
            assertEquals(BackupResult.Error(BackupCodec.MSG_BROKEN), BackupCodec.decode(BackupCodec.encode(snapshot.copy(wash = it), "2026-12-27T09:00:00")))
        }
    }

    @Test
    fun 無い種類を指す洗車の記録はその種類だけを外す() {
        val r = BackupCodec.decode(BackupCodec.encode(snapshot.copy(wash = wash.copy(kinds = wash.kinds.take(1))), "2026-12-27T09:00:00"))
        assertEquals(listOf(listOf(1L), listOf(1L), listOf(1L)), (r as BackupResult.Ok).snapshot.wash!!.records.map { it.kindIds })
    }

    @Test
    fun 洗車の記録だけでも空とはみなさない() {
        val none = snapshot.copy(fuel = emptyList(), records = emptyList(), trips = null, readings = emptyList())
        assertTrue(none.copy(wash = WashLog(wash.kinds, emptyList())).empty)
        assertTrue(!none.copy(wash = wash).empty)
    }
}

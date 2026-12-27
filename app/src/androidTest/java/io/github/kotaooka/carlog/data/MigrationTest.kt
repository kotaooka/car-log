package io.github.kotaooka.carlog.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kotaooka.carlog.data.drive.DRIVE_MIGRATION_1_2
import io.github.kotaooka.carlog.data.drive.DriveDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val app = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @get:Rule
    val drive = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), DriveDatabase::class.java)

    @Test
    fun v1の給油と整備と項目が変わらず残りメーターの値に写る() {
        app.createDatabase("migration-app.db", 1).use { db ->
            db.execSQL("INSERT INTO fuel VALUES (3, 20600, 48000, 3460, 5640, 1, 'メモ')")
            db.execSQL("INSERT INTO fuel VALUES (4, 20610, 48300, 3000, 4890, 0, '')")
            db.execSQL("INSERT INTO maintenance_item VALUES (7, 'エンジンオイル', 15000, 12, NULL, NULL, NULL, NULL, NULL, 0)")
            db.execSQL("INSERT INTO maintenance_record VALUES (5, 20605, 48100, 8800, '店')")
            db.execSQL("INSERT INTO record_item VALUES (5, 7)")
        }
        val db = app.runMigrationsAndValidate("migration-app.db", 2, true, MIGRATION_1_2)
        fun rows(sql: String) = db.query(sql).use { c ->
            buildList { while (c.moveToNext()) add((0 until c.columnCount).map { c.getString(it) }) }
        }
        assertEquals(
            listOf(listOf("3", "20600", "48000", "3460", "5640", "1", "メモ"), listOf("4", "20610", "48300", "3000", "4890", "0", "")),
            rows("SELECT * FROM fuel ORDER BY id"),
        )
        assertEquals(listOf(listOf("5", "20605", "48100", "8800", "店")), rows("SELECT * FROM maintenance_record"))
        assertEquals(listOf(listOf("5", "7")), rows("SELECT * FROM record_item"))
        assertEquals(listOf(listOf("7", "エンジンオイル", "15000", "12", null, null, null, null, null, "0")), rows("SELECT * FROM maintenance_item"))
        assertEquals(
            listOf(listOf("48000", "3", null), listOf("48100", null, "5"), listOf("48300", "4", null)),
            rows("SELECT km, fuelId, recordId FROM odometer_reading ORDER BY atMs"),
        )
        assertTrue(rows("SELECT * FROM trip_summary").isEmpty())
    }

    @Test
    fun v2の記録が変わらず残り洗車を記録できる() {
        app.createDatabase("migration-wash.db", 2).use { db ->
            db.execSQL("INSERT INTO fuel VALUES (3, 20600, 48000, 3460, 5640, 1, 'メモ')")
            db.execSQL("INSERT INTO maintenance_item VALUES (7, 'エンジンオイル', 15000, 12, NULL, NULL, NULL, NULL, NULL, 0)")
            db.execSQL("INSERT INTO maintenance_record VALUES (5, 20605, 48100, 8800, '店')")
            db.execSQL("INSERT INTO record_item VALUES (5, 7)")
            db.execSQL("INSERT INTO odometer_reading VALUES (1, 1000, 48000, 3, NULL)")
            db.execSQL("INSERT INTO trip_summary VALUES (1, 100, 200, 5000.0)")
        }
        val db = app.runMigrationsAndValidate("migration-wash.db", 3, true, MIGRATION_2_3)
        fun rows(sql: String) = db.query(sql).use { c ->
            buildList { while (c.moveToNext()) add((0 until c.columnCount).map { c.getString(it) }) }
        }
        assertEquals(listOf(listOf("3", "20600", "48000", "3460", "5640", "1", "メモ")), rows("SELECT * FROM fuel"))
        assertEquals(listOf(listOf("5", "20605", "48100", "8800", "店")), rows("SELECT * FROM maintenance_record"))
        assertEquals(listOf(listOf("5", "7")), rows("SELECT * FROM record_item"))
        assertEquals(listOf(listOf("48000", "3", null)), rows("SELECT km, fuelId, recordId FROM odometer_reading"))
        assertEquals(1, rows("SELECT * FROM trip_summary").size)
        db.execSQL("PRAGMA foreign_keys=ON")
        db.execSQL("INSERT INTO wash_kind VALUES (1, 'コーティング', 12, 0)")
        db.execSQL("INSERT INTO wash_record VALUES (2, 20700, 6600, 1, '')")
        db.execSQL("INSERT INTO wash_record_kind VALUES (2, 1)")
        db.execSQL("DELETE FROM wash_kind")
        assertEquals(1, rows("SELECT * FROM wash_record").size)
        assertTrue(rows("SELECT * FROM wash_record_kind").isEmpty())
    }

    @Test
    fun 試作で記録した走行が変わらず残る() {
        drive.createDatabase("migration-drive.db", 1).use { db ->
            db.execSQL("INSERT INTO trip VALUES (1, 1000, 61000, 889.6)")
            db.execSQL("INSERT INTO trip_point VALUES (1, 1, 1000, 35.1, 139.2, 5.0)")
        }
        val db = drive.runMigrationsAndValidate("migration-drive.db", 2, true, DRIVE_MIGRATION_1_2)
        db.query("SELECT meters, startPlace, (SELECT COUNT(*) FROM trip_point) FROM trip").use { c ->
            c.moveToFirst()
            assertEquals(889.6, c.getDouble(0), 0.0)
            assertTrue(c.isNull(1))
            assertEquals(1, c.getInt(2))
        }
    }
}

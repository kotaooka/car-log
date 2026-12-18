package io.github.kotaooka.carlog.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kotaooka.carlog.data.drive.DriveDatabase
import io.github.kotaooka.carlog.data.drive.DriveStore
import io.github.kotaooka.carlog.domain.drive.Fix
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DriveStoreTest {
    private val dao = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, DriveDatabase::class.java).build().dao()
    private val store = DriveStore(dao)

    private suspend fun drive(startMs: Long, lat: Double, close: Boolean = true): Long {
        val id = store.open(startMs)
        var meters = 0.0
        for (i in 0..60) {
            meters = i * 22.2
            store.addPoint(id, Fix(startMs + i * 2000L, lat + i * 0.0002, 139.0, 5f, 11f), meters)
        }
        if (close) store.close(id, startMs + 120_000)
        return id
    }

    @Test
    fun 名前を付けた場所の走行が続いても古い走行の地名を取りに行く() = runBlocking {
        drive(0, 36.0)
        store.name(35.0, 139.0, "家")
        store.name(35.012, 139.0, "会社")
        for (n in 1..12) drive(n * 1_000_000L, 35.0)
        val asked = mutableListOf<Double>()
        store.lookUpPlaces { lat, _ -> asked += lat; "町" }
        assertEquals(listOf(36.0, 36.012), asked.map { Math.round(it * 1000) / 1000.0 })
    }

    @Test
    fun 途中で止まった走行は最後の位置の時刻で終わり一覧に出る() = runBlocking {
        val id = drive(5_000, 35.0, close = false)
        assertEquals(emptyList<Long>(), store.trips.first().map { it.id })
        store.closeLeftovers()
        assertEquals(listOf(id to 125_000L), store.trips.first().map { it.id to it.endedAtMs })
        assertNull(store.lastOpen())
    }
}

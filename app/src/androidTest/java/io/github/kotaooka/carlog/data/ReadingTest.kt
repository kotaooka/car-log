package io.github.kotaooka.carlog.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReadingTest {
    private val dao = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java).build().dao()

    private fun record(id: Long, km: Int) = RecordEntity(id, 20600, km, 0, "")

    @Test
    fun 推定のまま保存した値はメーターの値に数えず直すと数える() = runBlocking {
        val id = dao.saveRecord(record(0, 48000), emptyList(), 1000, measured = false)
        assertEquals(emptyList<Int>(), dao.readingsNow().map { it.km })
        dao.saveRecord(record(id, 48000), emptyList(), 2000, measured = false)
        assertEquals(emptyList<Int>(), dao.readingsNow().map { it.km })
        dao.saveRecord(record(id, 48010), emptyList(), 3000, measured = true)
        assertEquals(listOf(48010), dao.readingsNow().map { it.km })
        dao.saveRecord(record(id, 48010), emptyList(), 4000, measured = false)
        assertEquals(listOf(3000L), dao.readingsNow().map { it.atMs })
    }
}

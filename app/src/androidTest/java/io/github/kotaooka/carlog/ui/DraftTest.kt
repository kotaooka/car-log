package io.github.kotaooka.carlog.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.kotaooka.carlog.domain.Odometer
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.ui.fuel.FuelEditScreen
import io.github.kotaooka.carlog.ui.maintenance.MaintenanceEditScreen
import io.github.kotaooka.carlog.ui.theme.CarLogTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class DraftTest {
    @get:Rule
    val rule = createComposeRule()

    private val yesterday = LocalDate.of(2026, 12, 26)
    private val oil = MaintenanceItem(1, "オイル", 5000, 6, null, null, null, null, null, 0)
    private val tire = MaintenanceItem(2, "タイヤ", null, null, null, null, null, null, null, 1)
    private var data by mutableStateOf(AppData(loaded = true, items = listOf(oil, tire), today = yesterday, odometer = Odometer(48_000, false)))
    private val records = mutableListOf<MaintenanceRecord>()
    private val fuel = mutableListOf<FuelEntry>()

    private fun care(editId: Long? = null, itemId: Long? = null) = rule.setContent {
        CarLogTheme { MaintenanceEditScreen(data, editId, itemId, { r, _ -> records += r }, {}, {}) }
    }

    private fun refuel(editId: Long? = null) = rule.setContent {
        CarLogTheme { FuelEditScreen(data, editId, false, null, { e, _ -> fuel += e }, {}, {}) }
    }

    private fun change(next: AppData) = rule.runOnIdle { data = next }

    @Test
    fun 消した項目だけを選んでいたら保存せずに選び直してもらう() {
        care(itemId = oil.id)
        change(data.copy(items = listOf(tire)))
        rule.onNodeWithText("整備を保存する").performClick()
        rule.onNodeWithText("1 つ以上選んでください").assertIsDisplayed()
        assertEquals(emptyList<MaintenanceRecord>(), records)
    }

    @Test
    fun 消した項目を除いて残りの項目を保存する() {
        care(itemId = oil.id)
        rule.onNodeWithText("タイヤ").performClick()
        change(data.copy(items = listOf(tire)))
        rule.onNodeWithText("整備を保存する").performClick()
        assertEquals(listOf(listOf(tire.id)), records.map { it.itemIds })
    }

    @Test
    fun 日付に触っていない整備は開いている間に変わった今日で保存する() {
        care(itemId = oil.id)
        change(data.copy(today = yesterday.plusDays(1)))
        rule.onNodeWithText("整備を保存する").performClick()
        assertEquals(listOf(LocalDate.of(2026, 12, 27)), records.map { it.date })
    }

    @Test
    fun 日付に触っていない給油は開いている間に変わった今日を出す() {
        refuel()
        change(data.copy(today = yesterday.plusDays(1)))
        rule.onNodeWithText("今日").assertIsDisplayed()
    }

    @Test
    fun 直している記録の日付は今日が変わっても動かない() {
        val old = MaintenanceRecord(7, LocalDate.of(2026, 11, 3), 47_000, 0, "", listOf(oil.id))
        data = data.copy(records = listOf(old))
        care(editId = 7)
        change(data.copy(today = yesterday.plusDays(1)))
        rule.onNodeWithText("保存する").performClick()
        assertEquals(listOf(old), records)
    }
}

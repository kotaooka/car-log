package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultItemsTest {
    private val items = DefaultItems.items()
    private fun interval(name: String) = items.single { it.name == name }.let { it.intervalKm to it.intervalMonths }

    @Test
    fun 既定の間隔はトヨタ公式のガソリン車の標準の目安() {
        assertEquals(15_000 to 12, interval("エンジンオイル"))
        assertEquals(15_000 to null, interval("オイルフィルター"))
        assertEquals(null to 24, interval("ブレーキ液"))
        assertEquals(15_000 to null, interval("エアコンフィルター"))
        assertEquals(50_000 to null, interval("エアクリーナー"))
        assertEquals(160_000 to 84, interval("エンジン冷却水"))
        assertEquals(null to 24, interval("バッテリー"))
        assertEquals(null to 1, interval("タイヤ空気圧"))
    }

    @Test
    fun トヨタが数値を出していない項目と法令の項目() {
        assertEquals(null to 12, interval("ワイパーブレード"))
        assertEquals(40_000 to 48, interval("タイヤ"))
        assertEquals(null to 12, interval("法定 1 年点検"))
        assertEquals(null to 24, interval("車検"))
    }

    @Test
    fun 一部の車だけの部品は既定に入れず項目は12個で並び順が付く() {
        assertFalse(items.any { it.name == "サブバッテリー" })
        assertEquals(12, items.size)
        assertEquals((0 until 12).toList(), items.map { it.sortOrder })
        assertTrue(items.all { it.id == 0L && it.baseDate == null && it.overrideDate == null })
    }
}

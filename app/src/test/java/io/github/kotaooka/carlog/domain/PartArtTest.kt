package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PartArtTest {
    @Test
    fun `既定の項目がそれぞれの部品の絵になる`() {
        val expected = mapOf(
            "エンジンオイル" to PartArt.OIL, "オイルフィルター" to PartArt.OIL_FILTER, "ブレーキ液" to PartArt.BRAKE_FLUID,
            "エアコンフィルター" to PartArt.CABIN_FILTER, "エアクリーナー" to PartArt.AIR_FILTER, "エンジン冷却水" to PartArt.COOLANT,
            "バッテリー" to PartArt.BATTERY, "ワイパーブレード" to PartArt.WIPER, "タイヤ" to PartArt.TIRE, "タイヤ空気圧" to PartArt.PRESSURE,
        )
        assertEquals(expected, DefaultItems.items().filter { CarPart.of(it.name) != null }.associate { it.name to PartArt.of(it.name) })
    }

    @Test
    fun `利用者が付けた名前からも部品の絵を選ぶ`() {
        val expected = mapOf(
            "エアコン用ダストフィルター" to PartArt.CABIN_FILTER, "エアフィルター" to PartArt.AIR_FILTER, "オイルエレメント" to PartArt.OIL_FILTER,
            "ブレーキフルード" to PartArt.BRAKE_FLUID, "ブレーキオイル" to PartArt.BRAKE_FLUID, "ブレーキパッド" to PartArt.BRAKE,
            "ウォッシャー液" to PartArt.WASHER, "スパークプラグ" to PartArt.PLUG, "ファンベルト" to PartArt.BELT, "クーラント" to PartArt.COOLANT,
            "タイヤローテーション" to PartArt.TIRE, "ミッションオイル" to PartArt.OIL,
            "室内フィルター" to PartArt.CABIN_FILTER, "室内エアフィルター" to PartArt.CABIN_FILTER, "ラジエーター液" to PartArt.COOLANT,
        )
        assertEquals(expected, expected.keys.associateWith { PartArt.of(it) })
    }

    @Test
    fun `部品が決まらない項目は工具の絵にする`() {
        listOf("エアコン ガス", "ラジエーター", "シート", "ガラスコーティング", "シートベルト", "ドレンプラグ").forEach { assertEquals(it, PartArt.TOOL, PartArt.of(it)) }
    }
}

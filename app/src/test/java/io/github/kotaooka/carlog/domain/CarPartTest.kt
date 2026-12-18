package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarPartTest {
    @Test
    fun `既定の項目が車の部位に対応する`() {
        val expected = mapOf(
            "エンジンオイル" to CarPart.ENGINE, "オイルフィルター" to CarPart.ENGINE, "ブレーキ液" to CarPart.TIRE,
            "エアコンフィルター" to CarPart.CABIN, "エアクリーナー" to CarPart.ENGINE, "エンジン冷却水" to CarPart.ENGINE,
            "バッテリー" to CarPart.BATTERY, "ワイパーブレード" to CarPart.WIPER, "タイヤ" to CarPart.TIRE,
            "タイヤ空気圧" to CarPart.TIRE, "法定 1 年点検" to null, "車検" to null,
        )
        assertEquals(expected, DefaultItems.items().associate { it.name to CarPart.of(it.name) })
    }

    @Test
    fun `利用者が足した項目も名前から部位を当て、分からなければ無しにする`() {
        assertEquals(CarPart.TIRE, CarPart.of("ブレーキパッド"))
        assertEquals(CarPart.BATTERY, CarPart.of("サブバッテリー"))
        assertEquals(CarPart.CABIN, CarPart.of("エアコン ガス"))
        assertEquals(CarPart.ENGINE, CarPart.of("スパークプラグ"))
        assertEquals(CarPart.WIPER, CarPart.of("ウォッシャー液"))
        assertNull(CarPart.of("洗車"))
        assertNull(CarPart.of("自動車税"))
    }
}

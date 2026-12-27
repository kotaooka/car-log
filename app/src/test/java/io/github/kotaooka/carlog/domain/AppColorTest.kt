package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppColorTest {
    @Test
    fun 保存した名前から同じ色に戻る() = AppColor.entries.forEach { assertEquals(it, AppColor.of(it.id)) }

    @Test
    fun 以前の無彩色の4色はブルーとして読む() =
        listOf("white", "silver", "gray", "black").forEach { assertEquals(AppColor.BLUE, AppColor.of(it)) }

    @Test
    fun 知らない名前は読まない() {
        assertNull(AppColor.of("pink"))
        assertNull(AppColor.of(null))
    }
}

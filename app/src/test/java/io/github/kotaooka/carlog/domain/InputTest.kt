package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InputTest {
    @Test
    fun 給油量の文字を0_01L単位の整数に直す() {
        assertEquals(2960, Input.centiliters("29.6"))
        assertEquals(2965, Input.centiliters("29.65"))
        assertEquals(3000, Input.centiliters("30"))
        assertEquals(3000, Input.centiliters("30."))
    }

    @Test
    fun 給油量に数字以外や小数第3位があれば受け付けない() {
        assertNull(Input.centiliters(""))
        assertNull(Input.centiliters("29.655"))
        assertNull(Input.centiliters("abc"))
        assertNull(Input.centiliters("-3"))
    }

    @Test
    fun 整数の欄はカンマを許して数字以外は受け付けない() {
        assertEquals(48312, Input.wholeNumber("48,312"))
        assertNull(Input.wholeNumber("48.3"))
        assertNull(Input.wholeNumber(""))
    }

    @Test
    fun 給油量を表示用の文字に戻す() {
        assertEquals("29.6", Input.litersText(2960))
        assertEquals("29.65", Input.litersText(2965))
        assertEquals("30", Input.litersText(3000))
        assertEquals("0.05", Input.litersText(5))
    }
}

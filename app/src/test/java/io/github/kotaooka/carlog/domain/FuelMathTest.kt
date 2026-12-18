package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelMathTest {
    @Test
    fun `34_60 L を 163_0 円で入れると 5640 円`() {
        assertEquals(5640, FuelMath.totalYen(3460, 1630))
        assertEquals(1630, FuelMath.deciYen(3460, 5640))
        assertNull(FuelMath.deciYen(0, 5640))
    }

    @Test
    fun `端数の切り捨てと切り上げは合うとみなし、それより離れたら合わない`() {
        assertTrue(FuelMath.matches(2537, 1590, 4033))
        assertTrue(FuelMath.matches(2537, 1590, 4034))
        assertFalse(FuelMath.matches(3460, 1630, 5540))
    }

    @Test
    fun `単価の文字を 0_1 円の単位で読む`() {
        assertEquals(1630, Input.deciYen("163"))
        assertEquals(1635, Input.deciYen("163.5"))
        assertNull(Input.deciYen(""))
        assertNull(Input.deciYen("163.55"))
        assertEquals("163", Input.deciYenText(1630))
        assertEquals("163.5", Input.deciYenText(1635))
    }
}

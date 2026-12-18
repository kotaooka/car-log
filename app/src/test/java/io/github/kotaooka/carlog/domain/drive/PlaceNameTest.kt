package io.github.kotaooka.carlog.domain.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaceNameTest {
    @Test
    fun `区と町名をつなぎ丁目と番地は出さない`() {
        assertEquals("千代田区丸の内", PlaceName.of("千代田区", null, "丸の内１丁目"))
        assertEquals("千代田区丸の内", PlaceName.of("千代田区", "丸の内", "1"))
        assertEquals("千代田区丸の内", PlaceName.of("千代田区", "丸の内一丁目", null))
    }

    @Test
    fun `政令指定都市は市と区と町名をつなぐ`() {
        assertEquals("横浜市西区みなとみらい", PlaceName.of("横浜市", "西区", "みなとみらい2丁目3-1"))
    }

    @Test
    fun `漢数字で始まる町名は残す`() {
        assertEquals("千代田区一番町", PlaceName.of("千代田区", null, "一番町"))
        assertEquals("仙台市青葉区二日町", PlaceName.of("仙台市", "青葉区", "二日町12"))
    }

    @Test
    fun `番地だけの値や同じ名前の繰り返しは足さない`() {
        assertEquals("つくば市", PlaceName.of("つくば市", "つくば市", "1234番地"))
    }

    @Test
    fun `何も無ければ名前を出さない`() {
        assertNull(PlaceName.of(null, null, null))
        assertNull(PlaceName.of("", null, "12-3"))
    }

    @Test
    fun `名前を付けた場所は 150 m 以内で一番近いものを使う`() {
        val home = NamedPlace(1, "家", 35.0, 139.0)
        val shop = NamedPlace(2, "店", 35.001, 139.0)
        val places = listOf(home, shop)
        assertEquals(home, PlaceName.near(35.0004, 139.0, places))
        assertEquals(shop, PlaceName.near(35.0007, 139.0, places))
        assertNull(PlaceName.near(35.0030, 139.0, places))
    }
}

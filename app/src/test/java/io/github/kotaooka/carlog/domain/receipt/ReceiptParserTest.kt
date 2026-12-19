package io.github.kotaooka.carlog.domain.receipt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReceiptParserTest {
    private val today = LocalDate.of(2026, 12, 19)

    private fun parse(vararg rows: String, slope: Float = 0f) = ReceiptParser.parse(paper(*rows, slope = slope), today)

    private fun ReceiptResult.assertValues(centiliters: Int?, unitPriceDeciYen: Int?, totalYen: Int?) {
        assertEquals(listOf(centiliters, unitPriceDeciYen, totalYen), listOf(this.centiliters?.value, this.unitPriceDeciYen?.value, this.totalYen?.value))
    }

    private fun ReceiptResult.assertSure(centiliters: Boolean, unitPrice: Boolean, total: Boolean) {
        assertEquals(listOf(centiliters, unitPrice, total), listOf(this.centiliters?.sure, this.unitPriceDeciYen?.sure, this.totalYen?.sure))
    }

    private fun ReceiptResult.assertDate(date: String, sure: Boolean = true) {
        assertEquals(LocalDate.parse(date), this.date?.value)
        assertEquals(sure, this.date?.sure)
    }

    @Test
    fun 項目名と値が左右に分かれたレシートを読む() {
        val r = parse(
            "ひなた石油 みどり台SS",
            "TEL 000-123-4567",
            "2026年12月18日(金) 14:32",
            "伝票番号|004512",
            "レギュラー",
            "数量|34.60L",
            "単価|163円",
            "金額|¥5,640",
            "合計|¥5,640",
            "(内消費税等 10%|¥513)",
            "お預り|¥10,000",
            "お釣り|¥4,360",
        )
        r.assertValues(3460, 1630, 5640)
        r.assertSure(true, true, true)
        r.assertDate("2026-12-18")
        assertTrue(r.readable)
    }

    @Test
    fun 全角で一行に並んだハイオクを読む() {
        val r = parse(
            "あおぞら燃料　港町給油所",
            "２０２６／１２／１０　０９：０５",
            "ハイオク　２８．１５Ｌ　＠１７８．０　￥５，０１１",
            "ご請求額　　￥５，０１１",
            "カード番号　＊＊＊＊－＊＊＊＊－＊＊＊＊－１２３４",
            "承認番号　５６７８９０",
        )
        r.assertValues(2815, 1780, 5011)
        r.assertSure(true, true, true)
        r.assertDate("2026-12-10")
    }

    @Test
    fun 軽油税の数字を量や単価や金額と取り違えない() {
        val r = parse(
            "つばさエネルギー",
            "26/12/18 18:20 レーン 3",
            "軽油|45.20ℓ",
            "@142.0|6,418円",
            "(内軽油税 32.1円×45.20L|1,451円)",
            "お買上額|6,418円",
            "内消費税等(10%)|452円",
            "ポイント残高|12,345P",
        )
        r.assertValues(4520, 1420, 6418)
        r.assertSure(true, true, true)
        r.assertDate("2026-12-18")
    }

    @Test
    fun 灯油と洗車が一緒でも車の燃料の行を選ぶ() {
        val r = parse(
            "こだま商会 南SS",
            "2026-12-18 10:11",
            "灯油|18.00L|@118.0|¥2,124",
            "レギュラー|40.00L|@165.0|¥6,600",
            "洗車|1回|¥500",
            "合計|¥9,224",
            "現金|¥9,224",
        )
        r.assertValues(4000, 1650, 6600)
        r.assertSure(true, true, true)
        r.assertDate("2026-12-18")
    }

    @Test
    fun 値引のあとの合計を金額にする() {
        val r = parse(
            "みさき石油",
            "令和8年12月18日 07:45",
            "レギュラーガソリン",
            "  30.00L x 170.0|¥5,100",
            "アプリ値引|-¥100",
            "合計|¥5,000",
            "お預り合計|¥5,000",
            "お釣り|¥0",
        )
        r.assertValues(3000, 1700, 5000)
        r.assertSure(true, true, true)
        r.assertDate("2026-12-18")
    }

    @Test
    fun 一リットルあたりの値引も検算に使う() {
        val r = parse(
            "レギュラー|35.00L|166.0円/L|5,810円",
            "会員割引 2円/L引|",
            "お支払額|5,740円",
        )
        r.assertValues(3500, 1660, 5740)
        r.assertSure(true, true, true)
    }

    @Test
    fun 値引の行で説明できない差は金額を確かめる() {
        val r = parse(
            "レギュラー|30.00L|@170.0",
            "値引|-¥100",
            "合計|¥4,720",
        )
        r.assertValues(3000, 1700, 4720)
        assertFalse(r.totalYen!!.sure)
    }

    @Test
    fun 見出しの下に数字が並ぶ表を読む() {
        val r = parse(
            "はるかぜSS",
            "2026年 1月 8日",
            "商品名 レギュラー",
            "数量|単価|金額",
            "32.50|168.0|5,460",
            "合 計|5,460",
        )
        r.assertValues(3250, 1680, 5460)
        r.assertSure(true, true, true)
        r.assertDate("2026-01-08")
    }

    @Test
    fun 小数点の抜けを検算で直す() {
        val r = parse(
            "レギュラー",
            "数量|3460 L",
            "単価|1630",
            "合計|¥5,640",
        )
        r.assertValues(3460, 1630, 5640)
        r.assertSure(true, true, true)
    }

    @Test
    fun オーとエルとカンマとピリオドの取り違えを直す() {
        val r = parse(
            "2O26/l2/18 l4:32",
            "レギュラー",
            "数量|34,6OL",
            "単価|@l63,O",
            "合計|¥5.64O",
        )
        r.assertValues(3460, 1630, 5640)
        r.assertSure(true, true, true)
        r.assertDate("2026-12-18")
    }

    @Test
    fun 傾いた写真でも左右の行を結び付ける() {
        for (slope in listOf(-0.07f, -0.05f, 0.03f, 0.05f, 0.07f)) {
            val r = parse(
                "さくら燃料店",
                "2026/12/17 12:00",
                "レギュラー",
                "数量|36.12L",
                "単価|171.0円",
                "合計|6,177円",
                "消費税|562円",
                "お預り|10,000円",
                "お釣り|3,823円",
                slope = slope,
            )
            r.assertValues(3612, 1710, 6177)
            r.assertSure(true, true, true)
            r.assertDate("2026-12-17")
        }
    }

    @Test
    fun 端数を切り捨てた金額でも検算が合う() {
        val r = parse("ﾚｷﾞｭﾗｰ 25.37L @159.0", "領収金額 4,033円")
        r.assertValues(2537, 1590, 4033)
        r.assertSure(true, true, true)
    }

    @Test
    fun 合計と消費税が同じ行にあるとき合計を選ぶ() {
        val r = parse(
            "No.3 レギュラー 20.00L",
            "単価 164円(税込)",
            "合計 1点 ¥3,280(内消費税10% ¥298)",
        )
        r.assertValues(2000, 1640, 3280)
        r.assertSure(true, true, true)
    }

    @Test
    fun 外税のレシートは単価だけ確かめる() {
        val r = parse(
            "レギュラー 30.00L @150.0 ¥4,500",
            "小計|¥4,500",
            "消費税(10%)|¥450",
            "合計|¥4,950",
        )
        r.assertValues(3000, 1500, 4950)
        r.assertSure(true, false, true)
    }

    @Test
    fun 単価が無ければ量と金額から補う() {
        val r = parse("レギュラー|34.60L", "合計|¥5,640")
        r.assertValues(3460, 1630, 5640)
        r.assertSure(true, false, true)
        assertNull(r.unitPriceDeciYen!!.line)
    }

    @Test
    fun 量が無ければ単価と金額から補う() {
        val r = parse("レギュラー", "単価|@163.0", "合計|¥5,640")
        r.assertValues(3460, 1630, 5640)
        r.assertSure(false, true, true)
    }

    @Test
    fun 金額が無ければ量と単価から補う() {
        val r = parse("レギュラー|34.60L|@163.0", "ポイント|28P")
        r.assertValues(3460, 1630, 5640)
        r.assertSure(true, true, false)
    }

    @Test
    fun 他の商品を含む合計しか無ければ燃料の分を計算する() {
        val r = parse("ハイオク|20.00L|@180.0", "エンジンオイル 4.0L|¥4,800", "合計|¥8,400")
        r.assertValues(2000, 1800, 3600)
        r.assertSure(true, true, false)
    }

    @Test
    fun 金額の一桁だけが合わないときは金額を確かめる() {
        val r = parse("レギュラー|34.60L|@163.0", "合計|¥5,840")
        r.assertValues(3460, 1630, 5840)
        r.assertSure(true, true, false)
    }

    @Test
    fun どの欄が違うか決められなければ全部を確かめる() {
        val r = parse("レギュラー|34.60L|@163.0", "合計|¥7,215")
        r.assertValues(3460, 1630, 7215)
        r.assertSure(false, false, false)
    }

    @Test
    fun 金額だけのレシートは金額を確かめる() {
        val r = parse("クレジット売上票", "2026/12/18", "伝票番号 00123", "合計金額|¥5,640")
        r.assertValues(null, null, 5640)
        assertFalse(r.totalYen!!.sure)
        assertTrue(r.readable)
    }

    @Test
    fun 読んだ値がどの行にあったかを返す() {
        val lines = paper("2026/12/18", "レギュラー", "数量|34.60L", "単価|@163.0", "合計|¥5,640")
        val r = ReceiptParser.parse(lines, today)
        assertEquals("2026/12/18", r.date?.line?.text)
        assertEquals("34.60L", r.centiliters?.line?.text)
        assertEquals("@163.0", r.unitPriceDeciYen?.line?.text)
        assertEquals("¥5,640", r.totalYen?.line?.text)
    }

    @Test
    fun いろいろな書き方の日付を読む() {
        val expected = mapOf(
            "2026年12月18日" to "2026-12-18",
            "2026/12/18" to "2026-12-18",
            "26/12/18" to "2026-12-18",
            "'26.12.18 08:15" to "2026-12-18",
            "2026-12-18" to "2026-12-18",
            "令和8年12月18日" to "2026-12-18",
            "令和 8年 1月 5日" to "2026-01-05",
            "R8.12.18" to "2026-12-18",
            "26年12月18日" to "2026-12-18",
            "給油日時：2026年02月28日 23時59分" to "2026-02-28",
            "08年12月18日" to "2026-12-18",
            "2025/12/19" to "2025-12-19",
        )
        for ((text, date) in expected) {
            val r = parse("ひばり石油", text, "合計|¥5,640")
            assertEquals(text, LocalDate.parse(date), r.date?.value)
            assertEquals(text, true, r.date?.sure)
        }
    }

    @Test
    fun 今日より後と一年より前の日付は確かめる() {
        parse("2026/12/20").assertDate("2026-12-20", sure = false)
        parse("2025/12/18").assertDate("2025-12-18", sure = false)
        parse("2026/12/19").assertDate("2026-12-19", sure = true)
    }

    @Test
    fun 有効期限や無い日付を給油日にしない() {
        val r = parse("ポイント有効期限 2027/03/31", "2026/12/18 09:00", "次回点検 2026/12/01")
        r.assertDate("2026-12-18")
        assertNull(parse("ポイント有効期限 2027/03/31", "2026/13/45").date)
    }

    @Test
    fun 給油と関係ない文字だけなら全部空になる() {
        val r = parse("ようこそ", "TEL 000-123-4567", "営業時間 7:00~22:00", "会員番号 12345678", "お客様番号 5640")
        assertNull(r.date)
        r.assertValues(null, null, null)
        assertFalse(r.readable)
        assertEquals(ReceiptResult(null, null, null, null), ReceiptParser.parse(emptyList(), today))
    }

    @Test
    fun 書き方の組み合わせを変えても同じ値になる() {
        val volumes = listOf("数量|34.60L", "数量|34.60", "給油量 34.60 L", "数量 34.60ℓ", "数 量|３４．６０Ｌ", "数量|34.60リットル", "数量|34.60l")
        val prices = listOf("単価|163円", "単価 @163.0", "単価|163.0円/L", "単 価|¥163.0", "@163.0", "単価|１６３．０")
        val totals = listOf("合計|¥5,640", "ご請求額 5,640円", "お買上額|￥5,640", "合 計|5640円", "お支払金額|¥5,640-", "総合計 ¥ 5,640", "合計(消費税込)|¥5,640", "お買い上げ計|\\5,640")
        for (fuel in listOf("レギュラー", "ハイオク", "軽油", "無鉛プレミアム")) for (v in volumes) for (p in prices) for (t in totals) {
            val r = parse("つきみ石油", "2026/12/18 9:41", "端末番号 0312|伝票 1234", fuel, v, p, t, "内消費税|¥513", "お預り|¥6,000", "お釣|¥360", "今回ポイント|34", "累計ポイント|1,634")
            val name = listOf(fuel, v, p, t).joinToString(" / ")
            assertNotNull(name, r.centiliters)
            assertEquals(name, listOf(3460, 1630, 5640), listOf(r.centiliters?.value, r.unitPriceDeciYen?.value, r.totalYen?.value))
            assertTrue(name, r.centiliters!!.sure && r.unitPriceDeciYen!!.sure && r.totalYen!!.sure)
        }
    }

    @Test
    fun 税や走行距離の多い売上票を読む() {
        val r = parse(
            "ほしぞら石油 売上票(お客様控え)",
            "2026年12月15日 08時12分",
            "車番 12-34|会員カード",
            "油種|レギュラー",
            "給油量|41.23 L",
            "単価(税込)|165.0",
            "金額|6,803円",
            "10%対象|6,803円",
            "消費税|618円",
            "合計|6,803円",
            "走行距離 48,312km",
        )
        r.assertValues(4123, 1650, 6803)
        r.assertSure(true, true, true)
        r.assertDate("2026-12-15")
    }

    @Test
    fun 単価が量より先に並び単位も無い行を読む() {
        val r = parse("かもめSS 2026/11/03", "01 レギュラー 163.0 34.60 5,640", "合計 5,640", "お預り 5,700", "釣銭 60")
        r.assertValues(3460, 1630, 5640)
        r.assertSure(true, true, true)
    }

    @Test
    fun 項目名の下に値がある並びを読む() {
        val r = parse("ハイオク", "数量", "34.60L", "単価", "163.0円", "合計", "¥5,640", "お預り", "¥10,000", "お釣り", "¥4,360")
        r.assertValues(3460, 1630, 5640)
        r.assertSure(true, true, true)
    }

    @Test
    fun プリペイドの残高を金額にしない() {
        val r = parse("プリカ利用前残高 ¥12,000", "レギュラー 163円x34.60L", "ご利用額 ¥5,640", "プリカ残高 ¥6,360")
        r.assertValues(3460, 1630, 5640)
        r.assertSure(true, true, true)
    }

    @Test
    fun 単価の値引とその金額が並ぶクーポンを読む() {
        val r = parse("レギュラー 34.60L @163.0 5,640", "クーポン値引 @-2.0 -69", "値引後金額 5,571")
        r.assertValues(3460, 1630, 5571)
        r.assertSure(true, true, true)
    }

    @Test
    fun 値引後の単価で計算された金額を読む() {
        val r = parse("レギュラー", "店頭単価|165.0", "値引|-2.0", "値引後単価|163.0", "数量|34.60L", "金額|5,640")
        assertEquals(listOf(3460, 1630, 5640), listOf(r.centiliters?.value, r.unitPriceDeciYen?.value, r.totalYen?.value))
    }

    @Test
    fun 軽油の本体と軽油税と消費税が分かれたレシートを読む() {
        val r = parse("軽油(本体) 40.00L @112.9 ¥4,516", "軽油税 @32.1 ¥1,284", "消費税(本体分) ¥452", "合計 ¥6,252")
        r.assertValues(4000, 1129, 6252)
        r.assertSure(true, false, true)
    }

    @Test
    fun 複数の商品が表に並ぶとき燃料の行を選ぶ() {
        val r = parse(
            "品名|数量|単価|金額",
            "灯油|18.00|118.0|2,124",
            "レギュラー|40.00|165.0|6,600",
            "合計|||8,724",
        )
        r.assertValues(4000, 1650, 6600)
        r.assertSure(true, true, true)
    }

    @Test
    fun 広告の洗車やオイルの値段に惑わされない() {
        val r = parse(
            "本日 洗車 500円引き!",
            "オイル交換 3,980円から",
            "すずらん石油 2026/12/18",
            "数量|61.35L",
            "単価|163.0",
            "お支払合計|10,000円",
            "次回使える灯油 100円引券",
        )
        r.assertValues(6135, 1630, 10000)
        r.assertSure(true, true, true)
        r.assertDate("2026-12-18")
    }

    @Test
    fun 商品名の無い管理用の数字を給油の値にしない() {
        val r = parse("取引番号 5640", "処理通番 3460", "0120-000-163", "端末 1630", "合計 5,640円")
        r.assertValues(null, null, 5640)
        assertFalse(r.totalYen!!.sure)
    }
}

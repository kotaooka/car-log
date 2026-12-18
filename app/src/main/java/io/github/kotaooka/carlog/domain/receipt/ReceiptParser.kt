package io.github.kotaooka.carlog.domain.receipt

import java.text.Normalizer
import java.time.DateTimeException
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

data class TextLine(val text: String, val left: Float, val top: Float, val right: Float, val bottom: Float)

data class Read<T>(val value: T, val sure: Boolean, val line: TextLine?)

data class ReceiptResult(
    val date: Read<LocalDate>?,
    val centiliters: Read<Int>?,
    val unitPriceDeciYen: Read<Int>?,
    val totalYen: Read<Int>?,
) {
    val readable: Boolean get() = centiliters != null || totalYen != null
}

object ReceiptParser {
    fun parse(lines: List<TextLine>, today: LocalDate): ReceiptResult {
        val rows = TextRows.build(lines, TextRows::normalize)
        val amounts = AmountSolver(ReceiptReader(rows)).solve()
        return ReceiptResult(ReceiptDates.find(rows, today), amounts.volume, amounts.price, amounts.total)
    }
}

internal fun blank(match: MatchResult) = " ".repeat(match.value.length)

internal class TextRow(val text: String, private val spans: List<Pair<IntRange, TextLine>>) {
    private fun spanAt(index: Int) = spans.first { index <= it.first.last || it === spans.last() }

    fun lineAt(index: Int): TextLine = spanAt(index).second

    fun xAt(index: Int): Float {
        val (range, line) = spanAt(index)
        val ratio = (index - range.first + 0.5f) / (range.last - range.first + 1)
        return line.left + (line.right - line.left) * ratio.coerceIn(0f, 1f)
    }
}

internal object TextRows {
    private const val MAX_SLOPE_STEPS = 20
    private const val SLOPE_STEP = 0.005f

    private class Item(val text: String, val line: TextLine) {
        val x = (line.left + line.right) / 2
        val y = (line.top + line.bottom) / 2
    }

    private val digitRun = Regex("""(?<![A-Za-z])[0-9OoQlI][0-9OoQlI.,]*""")
    private val literTail = Regex("""[0-9]+[.,][0-9]{1,2}[lI]|[0-9]{2}[lI]""")
    private val spacedDigits = Regex("""(?<![0-9.,])[0-9](?: [0-9.,](?![0-9])){2,}""")
    private val dashes = Regex("[\u2010-\u2015\u2212]")
    private val longVowelMinus = Regex("""(?<![^ ])ー(?=¥?[0-9])""")
    private val border = Regex("""(?<![0-9])\|+|\|+(?![0-9])""")
    private val misreadYen = Regex("""(?<![A-Za-z])[\\Y](?= ?[0-9OolI])""")
    private val brokenGroup = Regex("""([0-9]) ?, ?([0-9]{3})(?![0-9.,])""")
    private val brokenPoint = Regex("""([0-9]) ?\. ?([0-9]{1,2})(?![0-9.,])""")

    fun normalize(raw: String): String {
        val plain = Normalizer.normalize(raw.replace('ℓ', 'L').replace("㍑", "L"), Normalizer.Form.NFKC)
            .replace(dashes, "-")
            .replace(longVowelMinus, "-")
            .replace('×', 'x')
            .replace(border, " ")
            .replace('|', '1')
            .replace(misreadYen) { "¥" }
            .replace("言十", "計")
        return digitRun.replace(plain) { fixRun(plain, it) }
            .replace(brokenGroup) { it.groupValues[1] + "," + it.groupValues[2] }
            .replace(brokenPoint) { it.groupValues[1] + "." + it.groupValues[2] }
            .replace(spacedDigits) { it.value.replace(" ", "") }
    }

    private fun fixRun(text: String, match: MatchResult): String {
        val run = match.value
        if (run.none { it in '0'..'9' }) return run
        val before = text.getOrNull(match.range.first - 1)
        val after = text.getOrNull(match.range.last + 1)
        val liter = literTail.matches(run) && (before == null || before !in "¥@/:") && (after == null || after !in "年月日時分円:/")
        return if (liter) fixDigits(run.dropLast(1)) + "L" else fixDigits(run)
    }

    private fun fixDigits(run: String) = run.map {
        when (it) {
            'O', 'o', 'Q' -> '0'
            'l', 'I' -> '1'
            else -> it
        }
    }.joinToString("")

    fun build(lines: List<TextLine>, normalize: (String) -> String): List<TextRow> {
        val items = lines.map { Item(normalize(it.text).trim(), it) }.filter { it.text.isNotEmpty() }
        if (items.isEmpty()) return emptyList()
        val heights = items.map { it.line.bottom - it.line.top }.sorted()
        val height = heights[heights.size / 2].coerceAtLeast(1f)
        val slope = slopeOf(items, height)
        val groups = mutableListOf<MutableList<Item>>()
        for (item in items.sortedBy { it.y - slope * it.x }) {
            val y = item.y - slope * item.x
            val group = groups.lastOrNull()?.takeIf { g ->
                abs(y - g.map { it.y - slope * it.x }.average()) < height * 0.6f && g.none { overlaps(it, item) }
            }
            if (group != null) group += item else groups += mutableListOf(item)
        }
        return groups.map { group -> rowOf(group.sortedBy { it.line.left }) }
    }

    private fun overlaps(a: Item, b: Item): Boolean {
        val shared = minOf(a.line.right, b.line.right) - maxOf(a.line.left, b.line.left)
        return shared > 0.3f * minOf(a.line.right - a.line.left, b.line.right - b.line.left)
    }

    private fun slopeOf(items: List<Item>, height: Float): Float {
        val pairs = items.flatMap { a ->
            items.filter { b -> b !== a && b.line.left >= a.line.right - height * 0.2f }.map { b -> (b.x - a.x) to (b.y - a.y) }
        }
        return (-MAX_SLOPE_STEPS..MAX_SLOPE_STEPS).map { it * SLOPE_STEP }.maxByOrNull { slope ->
            pairs.sumOf { (dx, dy) -> maxOf(0f, 1 - abs(dy - slope * dx) / (height * 0.4f)).toDouble() } - abs(slope) * 2
        } ?: 0f
    }

    private fun rowOf(items: List<Item>): TextRow {
        val text = StringBuilder()
        val spans = items.map { item ->
            if (text.isNotEmpty()) text.append(' ')
            val start = text.length
            text.append(item.text)
            (start until text.length) to item.line
        }
        return TextRow(text.toString(), spans)
    }
}

internal object ReceiptDates {
    private const val REIWA_OFFSET = 2018

    private class Pattern(val regex: Regex, val date: (List<String>, LocalDate) -> LocalDate?, val hasYear: Boolean = true)

    private val patterns = listOf(
        Pattern(
            Regex("""(?<![0-9])(20[0-9]{2}) ?[年/.\-] ?([0-9]{1,2}) ?[月/.\-] ?([0-9]{1,2})(?![0-9]|-[0-9])"""),
            { g, _ -> dateOrNull(g[1].toInt(), g[2], g[3]) },
        ),
        Pattern(
            Regex("""(?:令和|(?<![A-Za-z])R) ?([0-9]{1,2}|元) ?[年/.\-] ?([0-9]{1,2}) ?[月/.\-] ?([0-9]{1,2})(?![0-9]|-[0-9])"""),
            { g, _ -> dateOrNull(REIWA_OFFSET + (g[1].toIntOrNull() ?: 1), g[2], g[3]) },
        ),
        Pattern(
            Regex("""(?<![0-9.,])([0-9]{1,2}) ?年 ?([0-9]{1,2}) ?月 ?([0-9]{1,2})(?![0-9])"""),
            { g, today -> shortYear(g[1].toInt(), g[2], g[3], today) },
        ),
        Pattern(
            Regex("""(?<![0-9.,/\-])([0-9]{2})([/.\-]) ?([0-9]{1,2})\2 ?([0-9]{1,2})(?![0-9]|[/.\-][0-9])"""),
            { g, today -> shortYear(g[1].toInt(), g[3], g[4], today) },
        ),
        Pattern(
            Regex("""(?<![0-9])([0-9]{1,2}) ?月 ?([0-9]{1,2}) ?日"""),
            { g, today -> listOf(today.year, today.year - 1).mapNotNull { dateOrNull(it, g[1], g[2]) }.firstOrNull { !it.isAfter(today) } },
            hasYear = false,
        ),
    )

    private val notPurchase = Regex("期限|次回|まで|迄|有効|予定|満了|車検|失効|誕生|キャンペーン")
    private val purchase = Regex("給油|取引|日時|売上|利用|発行|年月日")
    private val time = Regex("""[0-9]{1,2} ?[:時] ?[0-9]{2}""")

    private class Found(val date: LocalDate, val rank: Int, val usable: Boolean, val line: TextLine)

    fun mask(text: String): String = patterns.fold(text) { s, p -> p.regex.replace(s, ::blank) }

    fun find(rows: List<TextRow>, today: LocalDate): Read<LocalDate>? {
        val found = rows.flatMapIndexed { index, row ->
            val alone = row.text.none { it.isLetter() && it !in "年月日" }
            val above = rows.getOrNull(index - 1)?.text?.takeIf { alone && it.none(Char::isDigit) }.orEmpty()
            if (notPurchase.containsMatchIn(row.text) || notPurchase.containsMatchIn(above)) emptyList() else inRow(row, today)
        }
        val best = found.maxByOrNull { it.rank } ?: return null
        val rival = found.any { it.rank == best.rank && it.date != best.date }
        return Read(best.date, best.usable && !rival, best.line)
    }

    private fun inRow(row: TextRow, today: LocalDate): List<Found> {
        val hint = (if (time.containsMatchIn(row.text)) 1 else 0) + (if (purchase.containsMatchIn(row.text)) 1 else 0)
        var text = row.text
        return patterns.flatMap { pattern ->
            val found = pattern.regex.findAll(text).toList().mapNotNull { m ->
                pattern.date(m.groupValues, today)?.let { date ->
                    val inRange = inRange(date, today)
                    val rank = hint + (if (inRange) 10 else 0) + (if (pattern.hasYear) 4 else 0)
                    Found(date, rank, inRange && pattern.hasYear, row.lineAt(m.range.first))
                }
            }
            text = pattern.regex.replace(text, ::blank)
            found
        }
    }

    private fun inRange(date: LocalDate, today: LocalDate) = !date.isAfter(today) && !date.isBefore(today.minusYears(1))

    private fun shortYear(year: Int, month: String, day: String, today: LocalDate): LocalDate? {
        val choices = listOfNotNull(dateOrNull(2000 + year, month, day), dateOrNull(REIWA_OFFSET + year, month, day))
        return choices.firstOrNull { inRange(it, today) } ?: choices.firstOrNull { abs(it.year - today.year) <= 5 }
    }

    private fun dateOrNull(year: Int, month: String, day: String): LocalDate? =
        try {
            LocalDate.of(year, month.toInt(), day.toInt())
        } catch (_: DateTimeException) {
            null
        }
}

internal enum class Measure { NONE, YEN, LITER, YEN_PER_LITER, OTHER }

internal enum class Section { NONE, FUEL, OTHER_PRODUCT }

internal object Words {
    val fuel = Regex("レギュラー|レギユラー|ハイオク|軽油|プレミアム|ガソリン|無鉛")
    val notFuelName = Regex("軽油(引取)?税|ガソリン税|ガソリンスタンド")
    val otherProduct = Regex(
        "灯油|洗車|オイル|ワイパー|撥水|コーティング|添加剤|水抜|バッテリー|タイヤ|エレメント|フィルター|尿素|アドブルー|AdBlue|" +
            "パンク|工賃|点検|車検|ウォッシャー|ウオッシャー|タオル|飲料|コーヒー|お茶",
        RegexOption.IGNORE_CASE,
    )
    val volume = Regex("数量|給油量|給油数|油量")
    val price = Regex("単価")
    val grand = Regex("合計|総計|会計|請求|買い?上|支払|領収|現計|総額")
    val amount = Regex("金額|小計|対象|税込|価格|代金")
    val payment = Regex("現金|クレジット|売上|掛売")
    val afterDiscount = Regex("(値引|割引)(き|適用)?後")
    val discount = Regex("値引|割引|引き|値下|クーポン|優待")
    val tax = Regex("消費税(?!等?込)|内税|外税|税額|軽油税|引取税|地方税")
    val excluded = Regex(
        "税抜|税率|本体(価格|金額|合計|額)|対象外|(値引|割引)前|預|釣|つり|ポイント|残高|会員(番号|No|ID|証|コード)|番号|伝票|承認|端末|車番|車両|登録|" +
            "レーン|ポンプ|給油機|前回|累計|今月|次回|走行|燃費|キロ|期限|カード(?!.*(支払|利用|合計|金額))|TEL|FAX|電話|No|ID|レシート",
        RegexOption.IGNORE_CASE,
    )
    private val field = listOf(volume, price, grand, amount, payment, discount, tax, excluded)

    fun fieldsIn(text: String): List<MatchResult> = field.flatMap { it.findAll(text).toList() }

    fun isField(text: String) = field.any { it.containsMatchIn(text) }

    fun withoutFields(text: String) = field.fold(text) { s, p -> p.replace(s, "") }

    fun lettersOf(text: String) = text.filter { it.isLetter() && it !in "xXL円" }
}

internal class Num(
    val row: Int,
    val raw: String,
    val label: String,
    val measure: Measure,
    val yenSign: Boolean,
    val at: Boolean,
    val times: Boolean,
    reduced: Boolean,
    val section: Section,
    val line: TextLine,
) {
    val digits: String = raw.filter(Char::isDigit)
    val fraction: String? = raw.indexOfLast { it == '.' || it == ',' }.takeIf { it >= 0 }?.let { raw.substring(it + 1) }
    val whole: String = fraction?.let { raw.dropLast(it.length + 1).filter(Char::isDigit) } ?: raw
    val grouped: Boolean = Regex("""[0-9]{1,3}([.,][0-9]{3})+""").matches(raw)
    val integer: Int? = if (fraction == null || grouped) digits.toIntOrNull() else null
    val decimal: Double? = integer?.toDouble() ?: "$whole.$fraction".toDoubleOrNull()
    val money = yenSign || measure == Measure.YEN || grouped
    val afterDiscount = has(Words.afterDiscount)
    val isDiscount = !afterDiscount && (reduced || has(Words.discount))
    val isTax = has(Words.tax)
    val isExcluded = isTax || has(Words.excluded)

    fun has(words: Regex) = words.containsMatchIn(label)
}

internal class ReceiptReader(private val rows: List<TextRow>) {
    private class Token(val start: Int, val end: Int, val raw: String, val measure: Measure, val reduction: Boolean)

    private val number = Regex("""[0-9]+(?:[.,][0-9]+)*""")
    private val masks = listOf(
        Regex("""[0-9]{1,2} ?[:時] ?[0-9]{2}(?: ?[:分] ?[0-9]{2})?"""),
        Regex("""(?<![0-9.,])[0-9*]+(?:-[0-9*]+)+"""),
        Regex("""\*+[0-9]*\*+[0-9]*"""),
        Regex("""(?<![0-9.,])[0-9]{7,}(?![.,]?[0-9])"""),
    )
    private val measures = listOf(
        Regex("""^ ?円? ?/ ?1? ?(L|l|リットル)""") to Measure.YEN_PER_LITER,
        Regex("""^ ?(L|l|リットル|リッター)(?![A-Za-z])(?! ?(当|あた|につ|引))""") to Measure.LITER,
        Regex("""^ ?円""") to Measure.YEN,
        Regex(
            """^ ?(%|P(?![A-Za-z])|pt|ポイント|点|個|台|番|号|回|枚|名|人|時|分|秒|年|月|日|km|度|か月|ヶ月|倍|代|本)""",
            RegexOption.IGNORE_CASE,
        ) to Measure.OTHER,
    )
    private val minus = Regex("""(?:[ ¥(]-|[▲△]) ?¥? ?$""")
    private val multiplied = Regex("""[xX*]$""")

    private val texts = rows.map { row -> masks.fold(ReceiptDates.mask(row.text)) { s, p -> p.replace(s, ::blank) } }
    private val tokens = texts.map(::tokensOf)
    private val sections = sectionsOf()
    private val firstGrandRow = texts.indexOfFirst { Words.grand.containsMatchIn(compact(it)) }.let { if (it < 0) rows.size else it }

    val numbers: List<Num> = rows.indices.flatMap(::numbersOf)

    val othersPresent: Boolean = numbers.any {
        it.section == Section.OTHER_PRODUCT && it.row < firstGrandRow && it.money && !it.isExcluded && !it.at && !it.times && (it.integer ?: 0) >= 50
    }

    private fun compact(text: String) = text.replace(" ", "")

    private fun tokensOf(text: String): List<Token> = number.findAll(text).map { m ->
        val rest = text.substring(m.range.last + 1)
        val unit = measures.firstNotNullOfOrNull { (pattern, measure) -> pattern.find(rest)?.let { it.value.length to measure } }
        val end = m.range.last + 1 + (unit?.first ?: 0)
        Token(m.range.first, end, m.value, unit?.second ?: Measure.NONE, text.substring(end).trimStart().startsWith("引"))
    }.toList()

    private fun sectionsOf(): List<Section> {
        var current = Section.NONE
        return texts.mapIndexed { index, text ->
            val words = Words.notFuelName.replace(compact(text), "")
            val unknown = Words.lettersOf(Words.withoutFields(words).replace("給油", ""))
            val numbers = tokens[index]
            current = when {
                Words.fuel.containsMatchIn(words) -> Section.FUEL
                Words.otherProduct.containsMatchIn(words) -> Section.OTHER_PRODUCT
                Words.grand.containsMatchIn(words) || text != rows[index].text -> Section.NONE
                numbers.isNotEmpty() && unknown.length >= 2 && numbers.none { it.measure == Measure.LITER } -> Section.NONE
                else -> current
            }
            current
        }
    }

    private fun numbersOf(index: Int): List<Num> {
        val text = texts[index]
        val rowHasWords = Words.lettersOf(tokens[index].fold(text) { s, t -> s.replaceRange(t.start, t.end, " ".repeat(t.end - t.start)) }).isNotEmpty()
        var labelStart = 0
        var previousLabel = ""
        return tokens[index].map { token ->
            val between = text.substring(labelStart, token.start)
            val own = compact(between)
            val hasWords = Words.lettersOf(own).isNotEmpty()
            val label = when {
                Words.isField(own) -> own
                else -> headerFor(index, token, rowHasWords) ?: if (hasWords) own else previousLabel.takeIf(::spreads).orEmpty()
            }
            val signed = if (labelStart == 0) " $between" else between
            if (token.measure != Measure.OTHER) {
                labelStart = token.end
                if (hasWords) previousLabel = own
            }
            val mark = between.trimEnd()
            Num(
                row = index,
                raw = token.raw,
                label = label,
                measure = token.measure,
                yenSign = mark.endsWith("¥"),
                at = mark.trimEnd('¥', ' ').endsWith("@"),
                times = multiplied.containsMatchIn(mark),
                reduced = token.reduction || minus.containsMatchIn(signed),
                section = sections[index],
                line = rows[index].lineAt(token.start),
            )
        }
    }

    private fun spreads(label: String) = listOf(Words.excluded, Words.tax, Words.discount).any { it.containsMatchIn(label) }

    private fun headerFor(index: Int, token: Token, rowHasWords: Boolean): String? {
        for (above in index - 1 downTo maxOf(0, index - 4)) {
            if (above >= firstGrandRow && above < index - 1) return null
            if (tokens[above].isNotEmpty() || texts[above] != rows[above].text) continue
            val keywords = Words.fieldsIn(texts[above])
            if (keywords.map { it.range.first }.distinct().size >= 2) {
                val x = rows[index].xAt((token.start + token.end - 1) / 2)
                return keywords.minByOrNull { abs(rows[above].xAt((it.range.first + it.range.last) / 2) - x) }?.value
            }
            return compact(texts[above]).takeIf { above == index - 1 && !rowHasWords && Words.isField(it) }
        }
        return null
    }
}

internal class Amounts(val volume: Read<Int>?, val price: Read<Int>?, val total: Read<Int>?)

internal class AmountSolver(private val reader: ReceiptReader) {
    private class Candidate(val num: Num, val value: Int, val evidence: Double, val repaired: Boolean) {
        val isGrand = num.has(Words.grand) || num.afterDiscount

        fun read(sure: Boolean) = Read(value, sure, num.line)
    }

    private class Variant(val value: Int, val penalty: Double = 0.0, val repaired: Boolean = false)

    private enum class Match(val bonus: Double) { DIRECT(20.0), DISCOUNT(23.0), TAX(23.0), NONE(0.0) }

    private class Choice(val volume: Candidate?, val price: Candidate?, val total: Candidate?, val match: Match, val score: Double)

    private val volumeRange = 100..20_000
    private val priceRange = 800..3_000
    private val totalRange = 100..300_000
    private val tolerance = 2.0
    private val enough = 3.0
    private val certain = 4.0

    private val numbers = reader.numbers.filter { it.section != Section.OTHER_PRODUCT }
    private val plain = numbers.filter { !it.isDiscount && !it.isExcluded && it.measure != Measure.OTHER }
    private val volumes = plain.flatMap(::volumeCandidates)
    private val prices = plain.flatMap(::priceCandidates)
    private val totals = plain.mapNotNull(::totalCandidate)
    private val discounts = numbers.filter { it.isDiscount && it.measure != Measure.LITER && it.measure != Measure.OTHER }
    private val taxes = numbers.filter { it.isTax && !it.isDiscount && it.measure in listOf(Measure.NONE, Measure.YEN) }
        .mapNotNull { it.integer }.distinct()

    fun solve(): Amounts {
        val best = best()
        val v = best.volume
        val p = best.price
        val t = best.total
        return when {
            v != null && p != null && t != null -> if (best.match == Match.NONE) unmatched(v, p, t) else matched(v, p, t, best.match)
            v != null && p != null -> Amounts(alone(v), alone(p), Read(gross(v.value, p.value).roundToInt(), false, null))
            v != null && t != null -> {
                val price = (t.value * 1000.0 / v.value).roundToInt()
                when {
                    mixed(t) -> Amounts(alone(v), null, t.read(false))
                    price in priceRange -> Amounts(alone(v), Read(price, false, null), alone(t))
                    else -> Amounts(v.read(false), null, t.read(false))
                }
            }
            p != null && t != null -> {
                val volume = (t.value * 1000.0 / p.value).roundToInt()
                when {
                    mixed(t) -> Amounts(null, alone(p), t.read(false))
                    volume in volumeRange -> Amounts(Read(volume, false, null), alone(p), alone(t))
                    else -> Amounts(null, p.read(false), t.read(false))
                }
            }
            else -> Amounts(v?.read(false), p?.read(false), t?.read(false))
        }
    }

    private fun alone(c: Candidate) = c.read(!c.repaired && c.evidence >= certain)

    private fun gross(centiliters: Int, deciYen: Int) = centiliters.toDouble() * deciYen / 1000

    private fun mixed(total: Candidate) = reader.othersPresent && total.isGrand

    private fun best(): Choice {
        var best = Choice(null, null, null, Match.NONE, 0.0)
        for (v in volumes + null) for (p in prices + null) {
            if (v != null && v.num === p?.num) continue
            for (t in totals + null) {
                if (t != null && (t.num === v?.num || t.num === p?.num)) continue
                val complete = v != null && p != null && t != null
                val match = if (v != null && p != null && t != null) matchOf(v, p, t) else Match.NONE
                val parts = listOfNotNull(v, p, t)
                if (match == Match.NONE && (parts.any { it.evidence < enough } || complete && t != null && mixed(t))) continue
                val score = parts.sumOf { it.evidence } + match.bonus
                if (score > best.score) best = Choice(v, p, t, match, score)
            }
        }
        return best
    }

    private fun matchOf(v: Candidate, p: Candidate, t: Candidate): Match {
        val gross = gross(v.value, p.value)
        if (abs(gross - t.value) <= tolerance) return Match.DIRECT
        if (!t.isGrand) return Match.NONE
        if (t.value < gross && reductions(v.value).any { abs(gross - it - t.value) <= tolerance }) return Match.DISCOUNT
        val additions = taxes.flatMapIndexed { i, a -> taxes.drop(i + 1).map { a + it } + a }
        if (additions.any { abs(gross + it - t.value) <= tolerance }) return Match.TAX
        return Match.NONE
    }

    private fun reductions(centiliters: Int): List<Double> {
        val each = discounts.mapNotNull { d ->
            val value = d.decimal ?: return@mapNotNull null
            val perLiter = value * centiliters / 100
            when {
                d.measure == Measure.YEN_PER_LITER -> listOf(perLiter)
                value < 20 -> listOf(value, perLiter)
                else -> listOf(value)
            }
        }
        return each.flatten() + each.sumOf { it.first() } + each.sumOf { it.last() }
    }

    private fun matched(v: Candidate, p: Candidate, t: Candidate, match: Match): Amounts {
        if (match == Match.DIRECT && discounts.isNotEmpty() && !t.isGrand) {
            val paid = totals.filter { it.isGrand && it.value < t.value && !reader.othersPresent }.maxByOrNull { it.evidence }
            return Amounts(v.read(true), p.read(true), (paid ?: t).read(false))
        }
        return Amounts(v.read(true), p.read(match != Match.TAX), t.read(true))
    }

    private fun unmatched(v: Candidate, p: Candidate, t: Candidate): Amounts {
        if (discounts.isNotEmpty()) return Amounts(v.read(false), p.read(false), t.read(false))
        val repeated = totals.any { it.num !== t.num && it.value == t.value && it.evidence >= enough }
        val volumeFits = oneDigitAway(v.value).any { fits(it, p.value, t.value) }
        val priceFits = oneDigitAway(p.value).any { fits(v.value, it, t.value) }
        val totalFits = !repeated && oneDigitAway(t.value).any { fits(v.value, p.value, it) }
        val single = listOf(volumeFits, priceFits, totalFits).count { it } == 1
        return Amounts(
            v.read(single && !volumeFits && !v.repaired),
            p.read(single && !priceFits && !p.repaired),
            t.read(repeated || single && !totalFits),
        )
    }

    private fun fits(centiliters: Int, deciYen: Int, yen: Int) = abs(gross(centiliters, deciYen) - yen) <= tolerance

    private fun oneDigitAway(value: Int): List<Int> {
        val text = value.toString()
        return text.indices.flatMap { i -> ('0'..'9').filter { it != text[i] }.map { text.replaceRange(i, i + 1, it.toString()).toInt() } }
    }

    private fun volumeCandidates(n: Num): List<Candidate> {
        val liter = n.measure == Measure.LITER
        if (!liter && (n.measure != Measure.NONE || n.yenSign || n.at)) return emptyList()
        val labeled = n.has(Words.volume)
        if (!liter && !labeled && (n.has(Words.price) || n.has(Words.grand) || n.has(Words.amount))) return emptyList()
        val fuel = n.section == Section.FUEL
        val evidence = when {
            liter && labeled -> 6.0
            liter || labeled -> 5.0
            n.fraction?.length == 2 -> if (fuel) 3.0 else 2.0
            n.fraction?.length == 1 && fuel -> 2.0
            else -> return emptyList()
        }
        return volumeVariants(n).filter { it.value in volumeRange }.map { Candidate(n, it.value, evidence - it.penalty, it.repaired) }
    }

    private fun volumeVariants(n: Num): List<Variant> {
        val digits = n.digits.toIntOrNull()?.takeIf { it < 1_000_000 } ?: return emptyList()
        val pointLost = listOf(Variant(digits, 1.5, true), Variant(digits * 10, 2.5, true))
        val fraction = n.fraction ?: return (if (digits <= 200) listOf(Variant(digits * 100)) else emptyList()) + pointLost
        if (n.whole.toInt() > 200) return pointLost
        return when (fraction.length) {
            1 -> listOf(Variant(digits * 10))
            2 -> listOf(Variant(digits))
            3 -> listOf(Variant((digits / 10.0).roundToInt(), 0.5))
            else -> emptyList()
        }
    }

    private fun priceCandidates(n: Num): List<Candidate> {
        if (n.measure == Measure.LITER) return emptyList()
        val labeled = n.has(Words.price)
        val marked = n.at || n.measure == Measure.YEN_PER_LITER
        if (!labeled && !marked && (n.has(Words.volume) || n.has(Words.grand))) return emptyList()
        val fuel = n.section == Section.FUEL
        val evidence = when {
            labeled && marked -> 6.0
            labeled || marked -> 5.0
            n.times -> 4.0
            n.fraction?.length == 1 -> if (fuel) 3.0 else 2.0
            n.fraction == null && fuel -> 2.0
            else -> return emptyList()
        }
        return priceVariants(n).filter { it.value in priceRange }.map { Candidate(n, it.value, evidence - it.penalty, it.repaired) }
    }

    private fun priceVariants(n: Num): List<Variant> {
        val digits = n.digits.toIntOrNull()?.takeIf { it < 1_000_000 } ?: return emptyList()
        val pointLost = listOf(Variant(digits, 1.5, true)) + if (digits % 10 == 0) listOf(Variant(digits / 10, 2.0, true)) else emptyList()
        val fraction = n.fraction ?: return (if (digits < 1_000) listOf(Variant(digits * 10)) else emptyList()) + pointLost
        if (n.whole.toInt() * 10 !in priceRange) return pointLost
        return when (fraction.length) {
            1 -> listOf(Variant(digits))
            2 -> listOf(Variant((digits / 10.0).roundToInt(), if (digits % 10 == 0) 0.0 else 1.0))
            else -> emptyList()
        }
    }

    private fun totalCandidate(n: Num): Candidate? {
        val value = n.integer?.takeIf { it in totalRange } ?: return null
        if (n.at || n.times || n.measure != Measure.NONE && n.measure != Measure.YEN) return null
        val grand = n.has(Words.grand) || n.afterDiscount
        if (!grand && (value < 300 || n.has(Words.volume) || n.has(Words.price))) return null
        val evidence = when {
            n.afterDiscount -> 7.0
            grand -> if (reader.othersPresent) 4.0 else 6.0
            n.has(Words.amount) -> 5.0
            n.section == Section.FUEL -> if (n.money) 5.0 else 3.0
            n.has(Words.payment) -> 3.0
            n.money -> 2.0
            else -> return null
        }
        return Candidate(n, value, evidence, false)
    }
}

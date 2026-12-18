package io.github.kotaooka.carlog.domain.receipt

import kotlin.math.abs

object OdometerParser {
    private const val NEAR_KM = 1_500
    private const val FAR_KM = 10_000
    private const val MAX_KM = 999_999

    private val misreadOdo = Regex("[O0o]D[O0o]")
    private val odo = Regex("ODO|オド|総走行|積算|TOTAL", RegexOption.IGNORE_CASE)
    private val notOdo = Regex(
        "TRIP|トリップ|区間|RANGE|航続|走行可能|残|AVG|AVE|平均|燃費|次回|まで|点検|交換|オイル|OIL|SERVICE|外気|TEMP|RPM|速度|(?<![A-Z])[AB](?![A-Z])",
        RegexOption.IGNORE_CASE,
    )
    private val number = Regex("""(?<![0-9.,])[0-9](?: [0-9](?![0-9.,]))+|[0-9]+(?:[.,][0-9]+)*""")
    private val otherUnit = Regex("""^ ?(km ?/|kmh|mph|°|度|%|L(?![A-Za-z])|rpm|r/|V(?![A-Za-z])|時|分|日|月|年)""", RegexOption.IGNORE_CASE)
    private val kilometers = Regex("""^ ?km""", RegexOption.IGNORE_CASE)
    private val clock = Regex("""[0-9]{1,2} ?: ?[0-9]{2}""")
    private val grouped = Regex("""[0-9]{1,3}[.,][0-9]{3}""")
    private val tenths = Regex("""[0-9]{5,6}[.,][0-9]""")

    private class Candidate(val km: Int, val labeled: Boolean, val exact: Boolean, val score: Double, val line: TextLine)

    fun parse(lines: List<TextLine>, expectedKm: Int?): Read<Int>? {
        val rows = TextRows.build(lines) { TextRows.normalize(it.replace(misreadOdo, "ODO ")) }
        val texts = rows.map { clock.replace(ReceiptDates.mask(it.text), ::blank) }
        val found = rows.indices.flatMap { candidatesOf(it, rows, texts, expectedKm) }
        val best = found.maxByOrNull { it.score } ?: return null
        return Read(best.km, best.exact && isSure(best, found, expectedKm), best.line)
    }

    private fun isSure(best: Candidate, found: List<Candidate>, expectedKm: Int?): Boolean {
        val rivals = found.filter { it.km != best.km && it.labeled == best.labeled }
        if (best.labeled && rivals.isNotEmpty()) return false
        if (expectedKm == null) return best.labeled
        if (abs(best.km - expectedKm) > NEAR_KM) return false
        return best.labeled || best.km >= 1_000 && rivals.none { abs(it.km - expectedKm) <= NEAR_KM }
    }

    private fun candidatesOf(index: Int, rows: List<TextRow>, texts: List<String>, expectedKm: Int?): List<Candidate> {
        val text = texts[index]
        val matches = number.findAll(text).toList()
        var labelStart = 0
        return matches.mapNotNull { m ->
            val before = text.substring(labelStart, m.range.first)
            val rest = text.substring(m.range.last + 1)
            labelStart = m.range.last + 1
            val kind = kindOf(if (matches.size == 1) "$before $rest" else before) ?: neighborKind(index, texts)
            val km = kilometersOf(m.value)
            if (kind == false || km == null || otherUnit.containsMatchIn(rest)) return@mapNotNull null
            val labeled = kind == true
            val least = if (labeled) 1 else if (expectedKm != null) 100 else 1_000
            if (km !in least..MAX_KM) return@mapNotNull null
            val closeness = when (val gap = expectedKm?.let { abs(km - it) }) {
                null -> 0.0
                in 0..NEAR_KM -> 8 - 2.0 * gap / NEAR_KM
                in 0..FAR_KM -> 3.0
                else -> 0.0
            }
            val score = km.toString().length + closeness + (if (labeled) 6 else 0) + (if (kilometers.containsMatchIn(rest)) 1 else 0)
            Candidate(km, labeled, !tenths.matches(m.value), score, rows[index].lineAt(m.range.first))
        }
    }

    private fun kilometersOf(raw: String): Int? {
        val text = raw.replace(" ", "")
        return when {
            grouped.matches(text) -> text.filter(Char::isDigit).toIntOrNull()
            tenths.matches(text) -> text.dropLast(2).toIntOrNull()
            text.all(Char::isDigit) && text.length <= 7 -> text.toIntOrNull()
            else -> null
        }
    }

    private fun kindOf(label: String): Boolean? {
        val good = odo.findAll(label).lastOrNull()?.range?.last ?: -1
        val bad = notOdo.findAll(label).lastOrNull()?.range?.last ?: -1
        return if (good < 0 && bad < 0) null else good > bad
    }

    private fun neighborKind(index: Int, texts: List<String>): Boolean? {
        val above = texts.getOrNull(index - 1)?.takeIf { !number.containsMatchIn(it) }?.let(::kindOf)
        if (above != null) return above
        val below = texts.getOrNull(index + 1)?.takeIf { !number.containsMatchIn(it) }?.let(::kindOf)
        val nextHasNumber = texts.getOrNull(index + 2)?.let(number::containsMatchIn) ?: false
        return if (below == true && !nextHasNumber) true else null
    }
}

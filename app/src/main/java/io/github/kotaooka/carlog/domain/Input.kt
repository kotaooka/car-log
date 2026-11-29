package io.github.kotaooka.carlog.domain

object Input {
    private val decimal = Regex("""^\d{1,4}(\.\d{0,2})?$""")

    fun centiliters(text: String): Int? {
        val t = text.trim()
        if (!decimal.matches(t)) return null
        val parts = t.split(".")
        val whole = parts[0].toInt()
        val frac = parts.getOrNull(1).orEmpty().padEnd(2, '0').ifEmpty { "00" }.toInt()
        return whole * 100 + frac
    }

    fun wholeNumber(text: String, max: Int = 9_999_999): Int? {
        val t = text.trim().replace(",", "")
        if (t.isEmpty() || t.length > 7 || !t.all { it.isDigit() }) return null
        return t.toInt().takeIf { it <= max }
    }

    fun litersText(centiliters: Int): String {
        val whole = centiliters / 100
        val frac = centiliters % 100
        return when {
            frac == 0 -> "$whole"
            frac % 10 == 0 -> "$whole.${frac / 10}"
            else -> "$whole.${frac.toString().padStart(2, '0')}"
        }
    }
}

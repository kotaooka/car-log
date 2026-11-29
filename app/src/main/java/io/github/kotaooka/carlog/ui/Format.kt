package io.github.kotaooka.carlog.ui

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object Fmt {
    private val grouping = NumberFormat.getIntegerInstance(Locale.JAPAN)
    private val ymd = DateTimeFormatter.ofPattern("yyyy/MM/dd")
    private val md = DateTimeFormatter.ofPattern("M/d")

    fun km(v: Int): String = grouping.format(v)
    fun yen(v: Int): String = "¥" + grouping.format(v)
    fun yen(v: Double): String = "¥" + String.format(Locale.JAPAN, "%.1f", v)
    fun one(v: Double): String = String.format(Locale.JAPAN, "%.1f", v)
    fun whole(v: Double): String = grouping.format(v.roundToInt())
    fun date(d: LocalDate): String = d.format(ymd)
    fun shortDate(d: LocalDate): String = d.format(md)
}

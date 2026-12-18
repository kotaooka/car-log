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

private val clock = DateTimeFormatter.ofPattern("H:mm")
private val monthDay = DateTimeFormatter.ofPattern("M月d日（E）", Locale.JAPAN)

fun clockText(ms: Long): String = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).format(clock)

fun dayOf(ms: Long): LocalDate = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

private val full = DateTimeFormatter.ofPattern("yyyy年M月d日")

fun dateText(day: LocalDate): String = day.format(full)

fun dayText(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "今日"
    today.minusDays(1) -> "昨日"
    else -> if (day.year == today.year) day.format(monthDay) else "${day.year}年" + day.format(monthDay)
}

fun minutesText(minutes: Int): String = if (minutes < 60) "${minutes}分" else "${minutes / 60}時間" + if (minutes % 60 == 0) "" else "${minutes % 60}分"

fun kmText(meters: Double): String = String.format(Locale.JAPAN, "%,.1f", meters / 1000)

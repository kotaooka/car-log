package io.github.kotaooka.carlog.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kotaooka.carlog.domain.CostSummary
import io.github.kotaooka.carlog.domain.FuelEconomy
import io.github.kotaooka.carlog.domain.FuelSegment
import io.github.kotaooka.carlog.domain.MonthCost
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.Card
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.NumFont
import io.github.kotaooka.carlog.ui.theme.numStyle
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor

@Composable
fun ChartsScreen(data: AppData) {
    val c = CarTheme.colors
    val end = YearMonth.from(data.today)
    val start = end.minusMonths(11).atDay(1)
    val segments = FuelEconomy.segments(data.fuel).filter { !it.endDate.isBefore(start) }.sortedBy { it.endDate }
    val avg = FuelEconomy.averageKmPerL(data.fuel)
    val months = CostSummary.monthly(data.fuel, data.records, end)

    Column(Modifier.fillMaxSize().background(c.bg).verticalScroll(rememberScrollState())) {
        Text("グラフ", style = MaterialTheme.typography.titleLarge, color = c.ink, modifier = Modifier.padding(start = 20.dp, top = 16.dp))
        Text("直近 12 か月", style = MaterialTheme.typography.labelMedium, color = c.sub, modifier = Modifier.padding(horizontal = 20.dp))

        Card(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("燃費の推移（km/L）", style = MaterialTheme.typography.titleMedium, color = c.ink)
            if (segments.size < 2) {
                Text("満タンの給油を 3 回以上記録すると推移が出ます", style = MaterialTheme.typography.bodyMedium, color = c.sub, modifier = Modifier.padding(vertical = 24.dp))
            } else {
                EconomyChart(segments, avg, start, data.today)
            }
        }

        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text("月ごとの費用", style = MaterialTheme.typography.titleMedium, color = c.ink)
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendSwatch(c.chartFuel, "燃料費")
                LegendSwatch(c.chartMaint, "整備費")
            }
            if (months.all { it.totalYen == 0 }) {
                Text("まだ費用の記録がありません", style = MaterialTheme.typography.bodyMedium, color = c.sub, modifier = Modifier.padding(vertical = 24.dp))
            } else {
                CostChart(months)
                CostTable(months)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).background(color, RoundedCornerShape(3.dp)))
        Text(label, style = MaterialTheme.typography.labelMedium, color = CarTheme.colors.sub, modifier = Modifier.padding(start = 6.dp))
    }
}

private fun niceStep(range: Double, targetLines: Int): Double {
    val raw = range / targetLines
    val mag = Math.pow(10.0, floor(Math.log10(raw)))
    val n = raw / mag
    val step = when {
        n <= 1 -> 1.0
        n <= 2 -> 2.0
        n <= 5 -> 5.0
        else -> 10.0
    }
    return step * mag
}

@Composable
private fun EconomyChart(segments: List<FuelSegment>, avg: Double?, start: java.time.LocalDate, today: java.time.LocalDate) {
    val c = CarTheme.colors
    val measurer = rememberTextMeasurer()
    var selected by remember(segments) { mutableIntStateOf(segments.lastIndex) }
    val values = segments.map { it.kmPerL }
    val lo0 = (values + listOfNotNull(avg)).min()
    val hi0 = (values + listOfNotNull(avg)).max()
    val step = niceStep(maxOf(hi0 - lo0, 2.0), 3)
    val lo = floor(lo0 / step) * step
    val hi = ceil(hi0 / step) * step
    val totalDays = ChronoUnit.DAYS.between(start, today).toDouble().coerceAtLeast(1.0)
    val labelStyle = TextStyle(fontFamily = NumFont, fontSize = 11.sp, color = c.sub)
    val sel = segments.getOrNull(selected)
    val desc = "燃費の推移。" + segments.joinToString("、") { "${Fmt.shortDate(it.endDate)} ${Fmt.one(it.kmPerL)}" }

    Column {
        Text(
            sel?.let { "${Fmt.date(it.endDate)}　${Fmt.one(it.kmPerL)} km/L（${Fmt.km(it.distanceKm)} km）" } ?: "",
            style = numStyle(14), color = c.ink, modifier = Modifier.padding(top = 8.dp),
        )
        if (avg != null) {
            Text("点線は平均 ${Fmt.one(avg)} km/L", style = MaterialTheme.typography.labelMedium, color = c.sub)
        }
        Canvas(
            Modifier.fillMaxWidth().height(200.dp).padding(top = 8.dp)
                .semantics { contentDescription = desc }
                .pointerInput(segments) {
                    detectTapGestures { pos ->
                        val left = 36.dp.toPx()
                        val w = size.width - left - 8.dp.toPx()
                        val xs = segments.map { left + (ChronoUnit.DAYS.between(start, it.endDate) / totalDays * w).toFloat() }
                        selected = xs.indices.minBy { kotlin.math.abs(xs[it] - pos.x) }
                    }
                },
        ) {
            val left = 36.dp.toPx()
            val bottom = size.height - 20.dp.toPx()
            val top = 8.dp.toPx()
            val w = size.width - left - 8.dp.toPx()
            fun y(v: Double) = (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFloat()
            fun x(d: java.time.LocalDate) = left + (ChronoUnit.DAYS.between(start, d) / totalDays * w).toFloat()
            var g = lo
            while (g <= hi + 1e-9) {
                drawLine(c.track, Offset(left, y(g)), Offset(size.width, y(g)), 1.dp.toPx())
                drawLabel(measurer, Fmt.one(g), labelStyle, Offset(0f, y(g) - 7.sp.toPx()))
                g += step
            }
            for (i in 0..11 step 3) {
                val m = YearMonth.from(start).plusMonths(i.toLong())
                drawLabel(measurer, "${m.monthValue}月", labelStyle, Offset(x(m.atDay(1)), bottom + 4.dp.toPx()))
            }
            if (avg != null) {
                drawLine(c.sub, Offset(left, y(avg)), Offset(size.width, y(avg)), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            }
            val path = Path()
            segments.forEachIndexed { i, s -> if (i == 0) path.moveTo(x(s.endDate), y(s.kmPerL)) else path.lineTo(x(s.endDate), y(s.kmPerL)) }
            drawPath(path, c.ink, style = Stroke(2.dp.toPx()))
            segments.forEachIndexed { i, s ->
                val p = Offset(x(s.endDate), y(s.kmPerL))
                drawCircle(c.dial, if (i == selected) 7.dp.toPx() else 6.dp.toPx(), p)
                drawCircle(if (i == selected) c.needle else c.ink, if (i == selected) 5.dp.toPx() else 4.dp.toPx(), p)
            }
        }
    }
}

@Composable
private fun CostChart(months: List<MonthCost>) {
    val c = CarTheme.colors
    val measurer = rememberTextMeasurer()
    var selected by remember(months) { mutableIntStateOf(months.lastIndex) }
    val maxTotal = months.maxOf { it.totalYen }.toDouble().coerceAtLeast(1.0)
    val step = niceStep(maxTotal, 3)
    val top = ceil(maxTotal / step) * step
    val labelStyle = TextStyle(fontFamily = NumFont, fontSize = 11.sp, color = c.sub)
    val sel = months[selected]
    val desc = "月ごとの費用。" + months.joinToString("、") { "${it.month.monthValue}月 ${it.totalYen}円" }

    Column {
        Text(
            "${sel.month.year}年${sel.month.monthValue}月　${Fmt.yen(sel.totalYen)}（燃料 ${Fmt.yen(sel.fuelYen)}・整備 ${Fmt.yen(sel.maintenanceYen)}）",
            style = numStyle(14), color = c.ink, modifier = Modifier.padding(top = 8.dp),
        )
        Canvas(
            Modifier.fillMaxWidth().height(200.dp).padding(top = 8.dp)
                .semantics { contentDescription = desc }
                .pointerInput(months) {
                    detectTapGestures { pos ->
                        val left = 44.dp.toPx()
                        val slot = (size.width - left) / months.size
                        selected = ((pos.x - left) / slot).toInt().coerceIn(0, months.lastIndex)
                    }
                },
        ) {
            val left = 44.dp.toPx()
            val bottom = size.height - 20.dp.toPx()
            val topY = 8.dp.toPx()
            val slot = (size.width - left) / months.size
            val barW = slot * 0.6f
            fun y(v: Double) = (bottom - v / top * (bottom - topY)).toFloat()
            var g = 0.0
            while (g <= top + 1e-9) {
                drawLine(c.track, Offset(left, y(g)), Offset(size.width, y(g)), 1.dp.toPx())
                drawLabel(measurer, axisYen(g), labelStyle, Offset(0f, y(g) - 7.sp.toPx()))
                g += step
            }
            val gap = 2.dp.toPx()
            val r = 4.dp.toPx()
            months.forEachIndexed { i, m ->
                val x = left + slot * i + (slot - barW) / 2
                if (i == selected) drawRect(c.track.copy(alpha = 0.5f), Offset(left + slot * i, topY), Size(slot, bottom - topY))
                val fuelTop = y(m.fuelYen.toDouble())
                val totalTop = y(m.totalYen.toDouble())
                if (m.fuelYen > 0) {
                    val h = bottom - fuelTop
                    if (m.maintenanceYen > 0) drawRect(c.chartFuel, Offset(x, fuelTop), Size(barW, h))
                    else drawRoundTop(c.chartFuel, x, fuelTop, barW, h, r)
                }
                if (m.maintenanceYen > 0) {
                    val h = (fuelTop - totalTop - if (m.fuelYen > 0) gap else 0f).coerceAtLeast(1f)
                    drawRoundTop(c.chartMaint, x, totalTop, barW, h, r)
                }
                if (i % 2 == (months.size - 1) % 2) {
                    val label = "${m.month.monthValue}"
                    val lw = measurer.measure(label, labelStyle).size.width
                    drawLabel(measurer, label, labelStyle, Offset(x + barW / 2 - lw / 2, bottom + 4.dp.toPx()))
                }
            }
        }
    }
}

private fun axisYen(v: Double): String {
    if (v < 10_000) return Fmt.whole(v)
    val man = Math.round(v / 1_000.0) / 10.0
    return (if (man % 1.0 == 0.0) man.toInt().toString() else man.toString()) + "万"
}

private fun DrawScope.drawRoundTop(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) {
    val rr = minOf(r, h, w / 2)
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(rr, rr))
    if (h > rr) drawRect(color, Offset(x, y + h - rr), Size(w, rr))
}

private fun DrawScope.drawLabel(measurer: TextMeasurer, text: String, style: TextStyle, at: Offset) {
    drawText(measurer, text, at, style)
}

@Composable
private fun CostTable(months: List<MonthCost>) {
    val c = CarTheme.colors
    Column(Modifier.padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text("月", style = MaterialTheme.typography.labelMedium, color = c.sub, modifier = Modifier.width(72.dp))
            Text("燃料費", style = MaterialTheme.typography.labelMedium, color = c.sub, modifier = Modifier.weight(1f))
            Text("整備費", style = MaterialTheme.typography.labelMedium, color = c.sub, modifier = Modifier.weight(1f))
            Text("合計", style = MaterialTheme.typography.labelMedium, color = c.sub, modifier = Modifier.weight(1f))
        }
        HorizontalDivider(color = c.track)
        months.reversed().filter { it.totalYen > 0 }.forEach { m ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text("${m.month.year % 100}/${m.month.monthValue.toString().padStart(2, '0')}", style = numStyle(14), color = c.ink, modifier = Modifier.width(72.dp))
                Text(Fmt.yen(m.fuelYen), style = numStyle(14), color = c.ink, modifier = Modifier.weight(1f))
                Text(Fmt.yen(m.maintenanceYen), style = numStyle(14), color = c.ink, modifier = Modifier.weight(1f))
                Text(Fmt.yen(m.totalYen), style = numStyle(14), color = c.ink, modifier = Modifier.weight(1f))
            }
        }
    }
}

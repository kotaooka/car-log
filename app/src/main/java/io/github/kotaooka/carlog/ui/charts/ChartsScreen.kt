package io.github.kotaooka.carlog.ui.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.domain.CostSummary
import io.github.kotaooka.carlog.domain.FuelEconomy
import io.github.kotaooka.carlog.domain.FuelSegment
import io.github.kotaooka.carlog.domain.Insight
import io.github.kotaooka.carlog.domain.MonthCost
import io.github.kotaooka.carlog.domain.TripStats
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.StopEasing
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.dateText
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.home.iconOf
import io.github.kotaooka.carlog.ui.home.insights
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun ChartsScreen(data: AppData, onBack: () -> Unit) {
    val end = YearMonth.from(data.today)
    val start = end.minusMonths(11).atDay(1)
    val segments = remember(data.fuel, start) { FuelEconomy.segments(data.fuel).filter { !it.endDate.isBefore(start) }.sortedBy { it.endDate } }
    val average = remember(data.fuel) { FuelEconomy.averageKmPerL(data.fuel) }
    val costs = remember(data.fuel, data.records, data.wash, end) { CostSummary.monthly(data.fuel, data.records, end, wash = data.wash.records) }
    val driven = remember(data.summaries, end) { TripStats.monthlyKm(data.summaries, end, ZoneId.systemDefault()) }
    val found = remember(data) { insights(data) }
    FormPage("グラフ", onBack, close = false) {
        Text("直近の 12 か月。グラフを押すと、その月の値が出ます", style = textStyle(13), color = CarTheme.colors.sub, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
        if (found.isNotEmpty()) {
            Section("気づき") { found.forEach { Found(it) } }
        }
        Section("燃費") {
            if (segments.size < 2) Empty("満タンの給油を 3 回記録すると、燃費の移り変わりが出ます") else Economy(segments, average, start, data.today)
        }
        Section("走行距離") {
            if (driven.all { it.second == 0.0 }) Empty("走行を記録すると、月ごとの距離が出ます") else Distance(driven)
        }
        Section("費用") {
            if (costs.all { it.totalYen == 0 }) Empty("給油・整備・洗車を記録すると、月ごとの費用が出ます") else Cost(costs)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val c = CarTheme.colors
    Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) {
        Text(title, style = textStyle(16, FontWeight.Bold), color = c.ink, modifier = Modifier.semantics { heading() })
        content()
    }
}

@Composable
private fun Found(insight: Insight) {
    val c = CarTheme.colors
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp).semantics(mergeDescendants = true) { }) {
        Glyph(iconOf(insight.kind), 22.dp, c.accent)
        Column(Modifier.padding(start = 12.dp)) {
            Text(insight.title, style = textStyle(15, FontWeight.Bold), color = c.ink)
            Text(insight.detail, style = textStyle(13, line = 1.6f), color = c.sub, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun Empty(text: String) {
    val c = CarTheme.colors
    Text(text, style = textStyle(14, line = 1.6f), color = c.sub, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
}

@Composable
private fun Headline(value: String, unit: String, note: String) {
    val c = CarTheme.colors
    Row(Modifier.padding(top = 2.dp).semantics(mergeDescendants = true) { }) {
        Text(value, Modifier.alignByBaseline(), style = numStyle(32), color = c.ink)
        Text(unit, Modifier.alignByBaseline().padding(start = 4.dp, end = 14.dp), style = numStyle(15), color = c.ink)
        Text(note, Modifier.alignByBaseline(), style = textStyle(13), color = c.sub)
    }
}

@Composable
private fun Table(head: List<String>, rows: List<List<String>>) {
    val c = CarTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    Text(
        if (open) "表を閉じる" else "表で見る", style = textStyle(14, FontWeight.Bold), color = c.accent,
        modifier = Modifier.clickable(role = Role.Button) { open = !open }.heightIn(min = 48.dp).padding(vertical = 14.dp),
    )
    if (open) {
        (listOf(head) + rows).forEachIndexed { r, cells ->
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp).semantics(mergeDescendants = true) { }) {
                cells.forEachIndexed { i, text ->
                    Text(
                        text, Modifier.weight(if (i == 0) 1.2f else 1f), style = if (r == 0) textStyle(12) else numStyle(14),
                        color = if (r == 0 || i == 0) c.sub else c.ink, textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                    )
                }
            }
            if (r == 0) HorizontalDivider(color = c.track)
        }
    }
    if (open) Spacer(Modifier.height(10.dp))
}

private fun niceStep(range: Double): Double {
    val raw = range / 3
    val mag = 10.0.pow(floor(log10(raw)))
    val n = raw / mag
    return mag * if (n <= 1) 1.0 else if (n <= 2) 2.0 else if (n <= 5) 5.0 else 10.0
}

@Composable
private fun rise(key: Any): Float {
    val grow = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { grow.animateTo(1f, tween(620, easing = StopEasing)) }
    return grow.value
}

@Composable
private fun Plot(description: String, left: Float, count: Int, at: (Float, Float) -> Int, onPick: (Int) -> Unit, draw: DrawScope.(left: Float, top: Float, bottom: Float) -> Unit) {
    val pick by rememberUpdatedState(onPick)
    val index by rememberUpdatedState(at)
    Canvas(
        Modifier.fillMaxWidth().height(190.dp).padding(top = 12.dp).semantics { contentDescription = description }
            .pointerInput(count) {
                val edge = left.dp.toPx()
                detectTapGestures { pick(index((it.x - edge), size.width - edge)) }
            }
            .pointerInput(count) {
                val edge = left.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                    if (drag != null) {
                        pick(index(drag.position.x - edge, size.width - edge))
                        horizontalDrag(drag.id) {
                            pick(index(it.position.x - edge, size.width - edge))
                            it.consume()
                        }
                    }
                }
            },
    ) { draw(left.dp.toPx(), 8.dp.toPx(), size.height - 22.dp.toPx()) }
}

private fun DrawScope.label(measurer: TextMeasurer, text: String, style: TextStyle, x: Float, y: Float, align: Float) {
    val m = measurer.measure(text, style)
    drawText(m, topLeft = Offset((x - m.size.width * align).coerceIn(0f, maxOf(0f, size.width - m.size.width)), y - m.size.height / 2f))
}

private fun slot(x: Float, width: Float, count: Int) = (x / width * count).toInt().coerceIn(0, count - 1)

@Composable
private fun Economy(segments: List<FuelSegment>, average: Double?, start: LocalDate, today: LocalDate) {
    val c = CarTheme.colors
    val measurer = rememberTextMeasurer()
    val style = numStyle(11).copy(color = c.sub)
    var picked by remember(segments) { mutableIntStateOf(segments.lastIndex) }
    val values = segments.map { it.kmPerL } + listOfNotNull(average)
    val step = niceStep(maxOf(values.max() - values.min(), 2.0))
    val lo = floor(values.min() / step) * step
    val hi = ceil(values.max() / step) * step
    val days = ChronoUnit.DAYS.between(start, today).toFloat().coerceAtLeast(1f)
    fun part(d: LocalDate) = ChronoUnit.DAYS.between(start, d) / days
    val grow = rise(segments)
    val s = segments[picked]
    Headline(Fmt.one(s.kmPerL), "km/L", "${dateText(s.endDate)}、${Fmt.km(s.distanceKm)} km 走行")
    Plot(
        "燃費の折れ線グラフ。平均 ${average?.let { Fmt.one(it) } ?: "なし"}、最新 ${Fmt.one(segments.last().kmPerL)} km/L", 34f, segments.size,
        { x, w -> segments.indices.minBy { abs(part(segments[it].endDate) * (w - 10) - x) } }, { picked = it },
    ) { left, top, bottom ->
        val w = size.width - left - 8.dp.toPx()
        fun x(d: LocalDate) = left + part(d) * w
        fun y(v: Double) = (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFloat()
        var g = lo
        while (g <= hi + 1e-9) {
            drawLine(c.track, Offset(left, y(g)), Offset(size.width, y(g)), 1.dp.toPx())
            label(measurer, if (step >= 1) Fmt.whole(g) else Fmt.one(g), style, left - 8.dp.toPx(), y(g), 1f)
            g += step
        }
        for (i in 0..11 step 3) {
            val m = YearMonth.from(start).plusMonths(i.toLong())
            label(measurer, "${m.monthValue}月", style, x(m.atDay(1)), bottom + 14.dp.toPx(), 0f)
        }
        if (average != null) drawLine(c.sub, Offset(left, y(average)), Offset(size.width, y(average)), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
        drawLine(c.lead, Offset(x(s.endDate), top), Offset(x(s.endDate), bottom), 1.dp.toPx())
        val path = Path()
        segments.forEachIndexed { i, e -> if (i == 0) path.moveTo(x(e.endDate), y(e.kmPerL)) else path.lineTo(x(e.endDate), y(e.kmPerL)) }
        clipRect(right = left - 10.dp.toPx() + (size.width - left + 20.dp.toPx()) * grow) {
            drawPath(path, c.accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            segments.forEachIndexed { i, e ->
                val p = Offset(x(e.endDate), y(e.kmPerL))
                drawCircle(c.surface, (if (i == picked) 8 else 6).dp.toPx(), p)
                drawCircle(c.accent, (if (i == picked) 6 else 4).dp.toPx(), p)
            }
        }
    }
    if (average != null) Text("点線は平均の ${Fmt.one(average)} km/L", style = textStyle(13), color = c.sub, modifier = Modifier.padding(top = 4.dp))
    Table(listOf("満タンの日", "距離", "km/L"), segments.reversed().map { listOf(Fmt.date(it.endDate), "${Fmt.km(it.distanceKm)} km", Fmt.one(it.kmPerL)) })
}

private fun DrawScope.bar(color: Color, x: Float, y: Float, w: Float, h: Float, round: Boolean) {
    if (h <= 0f) return
    val r = if (round) CornerRadius(minOf(4.dp.toPx(), h)) else CornerRadius.Zero
    drawPath(Path().apply { addRoundRect(RoundRect(Rect(Offset(x, y), Size(w, h)), topLeft = r, topRight = r)) }, color)
}

@Composable
private fun Bars(description: String, months: List<YearMonth>, totals: List<Double>, axis: (Double) -> String, picked: Int, onPick: (Int) -> Unit, left: Float, mark: DrawScope.(i: Int, x: Float, w: Float, y: (Double) -> Float) -> Unit) {
    val c = CarTheme.colors
    val measurer = rememberTextMeasurer()
    val style = numStyle(11).copy(color = c.sub)
    val step = niceStep(totals.max().coerceAtLeast(3.0))
    val hi = ceil(totals.max().coerceAtLeast(3.0) / step) * step
    val grow = rise(totals)
    Plot(description, left, months.size, { x, w -> slot(x, w, months.size) }, onPick) { edge, top, bottom ->
        val each = (size.width - edge) / months.size
        val w = minOf(each * 0.58f, 22.dp.toPx())
        fun y(v: Double) = (bottom - v / hi * (bottom - top)).toFloat()
        var g = 0.0
        while (g <= hi + 1e-9) {
            drawLine(if (g == 0.0) c.lead else c.track, Offset(edge, y(g)), Offset(size.width, y(g)), 1.dp.toPx())
            label(measurer, axis(g), style, edge - 8.dp.toPx(), y(g), 1f)
            g += step
        }
        drawRoundRect(c.track.copy(alpha = 0.6f), Offset(edge + each * picked, top), Size(each, bottom - top), CornerRadius(6.dp.toPx()))
        months.forEachIndexed { i, m ->
            mark(i, edge + each * i + (each - w) / 2, w) { v -> y(v * grow) }
            if ((months.size - 1 - i) % 2 == 0) label(measurer, if (i == months.lastIndex) "${m.monthValue}月" else "${m.monthValue}", style, edge + each * (i + 0.5f), bottom + 14.dp.toPx(), 0.5f)
        }
    }
}

private fun monthText(m: YearMonth) = "${m.year}年${m.monthValue}月"

@Composable
private fun Distance(months: List<Pair<YearMonth, Double>>) {
    val c = CarTheme.colors
    var picked by remember(months.size) { mutableIntStateOf(months.lastIndex) }
    val (month, km) = months[picked]
    Headline(Fmt.whole(km), "km", monthText(month))
    Bars(
        "月ごとの走行距離の棒グラフ。12 か月の合計 ${Fmt.whole(months.sumOf { it.second })} km", months.map { it.first }, months.map { it.second }, { Fmt.whole(it) }, picked, { picked = it }, 42f,
    ) { i, x, w, y -> bar(if (i == picked) c.accent else lerp(c.surface, c.accent, 0.45f), x, y(months[i].second), w, y(0.0) - y(months[i].second), true) }
    Text("自動と手動で記録した走行の合計です", style = textStyle(13), color = c.sub, modifier = Modifier.padding(top = 4.dp))
    Table(listOf("月", "距離"), months.reversed().filter { it.second > 0 }.map { listOf(monthText(it.first), "${Fmt.one(it.second)} km") })
}

private fun axisYen(v: Double): String {
    if (v < 10_000) return Fmt.whole(v)
    val man = Math.round(v / 1_000.0) / 10.0
    return (if (man % 1.0 == 0.0) man.toInt().toString() else man.toString()) + "万"
}

@Composable
private fun Cost(months: List<MonthCost>) {
    val c = CarTheme.colors
    var picked by remember(months.size) { mutableIntStateOf(months.lastIndex) }
    val m = months[picked]
    Headline(Fmt.km(m.totalYen), "円", monthText(m.month))
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Key(c.chartFuel, "燃料 ${Fmt.km(m.fuelYen)} 円")
        Key(c.chartMaint, "整備・洗車 ${Fmt.km(m.maintenanceYen)} 円")
    }
    Bars(
        "月ごとの費用の積み上げ棒グラフ。12 か月の合計 ${Fmt.km(months.sumOf { it.totalYen })} 円", months.map { it.month }, months.map { it.totalYen.toDouble() }, ::axisYen, picked, { picked = it }, 46f,
    ) { i, x, w, y ->
        val e = months[i]
        val mid = y(e.fuelYen.toDouble())
        val gap = if (e.fuelYen > 0 && e.maintenanceYen > 0) 2.dp.toPx() else 0f
        bar(c.chartFuel, x, mid, w, y(0.0) - mid, e.maintenanceYen == 0)
        bar(c.chartMaint, x, y(e.totalYen.toDouble()), w, mid - y(e.totalYen.toDouble()) - gap, true)
    }
    Table(
        listOf("月", "燃料", "整備・洗車", "合計"),
        months.reversed().filter { it.totalYen > 0 }.map { listOf("${it.month.year}/${it.month.monthValue}", Fmt.km(it.fuelYen), Fmt.km(it.maintenanceYen), Fmt.km(it.totalYen)) },
    )
}

@Composable
private fun Key(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).background(color, RoundedCornerShape(3.dp)))
        Text(text, style = textStyle(13), color = CarTheme.colors.ink, modifier = Modifier.padding(start = 7.dp))
    }
}

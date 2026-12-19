package io.github.kotaooka.carlog.ui.drive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.TripStats
import io.github.kotaooka.carlog.domain.TripSummary
import io.github.kotaooka.carlog.domain.drive.Frame
import io.github.kotaooka.carlog.domain.drive.GeoPoint
import io.github.kotaooka.carlog.domain.drive.MapFit
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.components.RoundButton
import io.github.kotaooka.carlog.ui.dateText
import io.github.kotaooka.carlog.ui.dayOf
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.kmText
import io.github.kotaooka.carlog.ui.map.MAP_CREDIT
import io.github.kotaooka.carlog.ui.map.RouteMap
import io.github.kotaooka.carlog.ui.map.mapStyle
import io.github.kotaooka.carlog.ui.minutesText
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.capped
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

private class Roads(val lines: List<List<GeoPoint>>, val all: List<GeoPoint>, val style: String)

@Composable
fun RoadsScreen(data: AppData, load: suspend (List<Long>) -> Map<Long, List<GeoPoint>>, onTrip: (Long) -> Unit, onBack: () -> Unit) {
    val c = CarTheme.colors
    val d = LocalDensity.current.density
    val zone = remember { ZoneId.systemDefault() }
    val sums = remember(data.trips) { data.trips.map { TripSummary(it.startedAtMs, it.endedAtMs, it.meters) } }
    val years = remember(sums) { TripStats.years(sums, zone) }
    var year by rememberSaveable { mutableStateOf<Int?>(null) }
    val review = remember(sums, year) { TripStats.review(sums, year, zone) }
    val shown = remember(data.trips, year) { data.trips.filter { it.from != null && (year == null || dayOf(it.startedAtMs).year == year) }.map { it.id } }
    val roads by produceState<Roads?>(null, shown, c) {
        value = withContext(Dispatchers.Default) {
            val lines = load(shown).values.filter { it.size >= 2 }
            Roads(lines, lines.flatten(), mapStyle(c, roads = lines))
        }
    }
    var bottomPx by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize().background(c.land)) {
        val w = maxWidth.value
        val h = maxHeight.value
        val r = roads
        if (r != null && r.lines.isNotEmpty() && bottomPx > 0) {
            val frame = Frame(36f, 120f, w - 36f, maxOf(240f, h - bottomPx / d - 40f))
            if (data.mapOn) RouteMap(r.style, r.all, frame, w, h, "走った道の地図") else RoadsPlain(r, frame)
        }
        Box(Modifier.fillMaxWidth().height(148.dp).background(Brush.verticalGradient(0f to c.land, 0.55f to c.land.copy(alpha = 0.9f), 1f to Color.Transparent)))
        Row(Modifier.statusBarsPadding().padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundButton("戻る", onBack) { Glyph(R.drawable.ic_back) }
            Text(
                "走った道", style = textStyle(18, FontWeight.Bold), color = c.ink,
                modifier = Modifier.padding(start = 14.dp).semantics { heading() },
            )
        }
        if (r == null || r.lines.isEmpty()) {
            Text(
                if (r == null) "走った道を集めています" else if (data.trips.isEmpty()) "走行を記録すると、走った道がここに重なります" else "この期間には、通った道の記録がありません",
                style = textStyle(14), color = c.sub, modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { bottomPx = it.height }) {
            if (r != null && r.lines.isNotEmpty()) {
                if (data.mapOn) {
                    Text(MAP_CREDIT, maxLines = 1, style = textStyle(10).capped(1.2f), color = c.sub, modifier = Modifier.align(Alignment.End).background(c.land.copy(alpha = 0.7f)).padding(horizontal = 12.dp, vertical = 4.dp))
                } else {
                    Text("地図は出していません。設定で出せます", style = textStyle(12), color = c.sub, modifier = Modifier.align(Alignment.CenterHorizontally).padding(6.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().shadow(18.dp, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), ambientColor = c.shadow, spotColor = c.shadow)
                    .background(c.surface).navigationBarsPadding().padding(top = 16.dp, bottom = 12.dp),
            ) {
                if (years.size > 1 || year != null) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (listOf<Int?>(null) + years).forEach { y ->
                            val on = y == year
                            Box(
                                Modifier.clip(CircleShape).background(if (on) c.ink else c.raised).then(if (on) Modifier else Modifier.border(1.dp, c.edge, CircleShape))
                                    .selectable(on, role = Role.Tab) { year = y }.heightIn(min = 48.dp).padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text(y?.let { "${it}年" } ?: "すべて", style = textStyle(14, if (on) FontWeight.Bold else FontWeight.Medium), color = if (on) c.bg else c.ink) }
                        }
                    }
                }
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).semantics(mergeDescendants = true) { }) {
                    Text(kmText(review.total.meters), Modifier.alignByBaseline(), style = numStyle(40), color = c.ink)
                    Text("km", Modifier.alignByBaseline().padding(start = 5.dp), style = numStyle(18), color = c.ink)
                }
                Text(
                    "${review.days} 日に ${review.total.count} 回、合わせて ${minutesText(review.total.minutes)}" +
                        if (r != null && r.lines.isNotEmpty() && r.lines.size < review.total.count) "。道の記録がある ${r.lines.size} 回を重ねています" else "",
                    style = textStyle(14), color = c.sub, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                )
                val longest = review.longest
                val trip = longest?.let { l -> data.trips.firstOrNull { it.startedAtMs == l.startedAtMs } }
                if (longest != null && trip != null) {
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "この走行を見る") { onTrip(trip.id) }.heightIn(min = 56.dp).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("一番長い走行", style = textStyle(15, FontWeight.Bold), color = c.ink)
                            Text(dateText(dayOf(longest.startedAtMs)), style = textStyle(13), color = c.sub)
                        }
                        Text("${kmText(longest.meters)} km", style = numStyle(18), color = c.ink, modifier = Modifier.padding(end = 8.dp))
                        Glyph(R.drawable.ic_go, 18.dp, c.sub)
                    }
                }
            }
        }
    }
}

@Composable
private fun RoadsPlain(roads: Roads, frame: Frame) {
    val c = CarTheme.colors
    val view = remember(roads, frame) { MapFit.fit(roads.all, frame, 0.0, 17.0) }
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "走った道" }) {
        roads.lines.forEach { line ->
            val path = Path()
            line.forEachIndexed { i, p ->
                val at = view.place(p)
                if (i == 0) path.moveTo(at.x * density, at.y * density) else path.lineTo(at.x * density, at.y * density)
            }
            drawPath(path, c.accent, alpha = 0.55f, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

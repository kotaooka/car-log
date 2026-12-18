package io.github.kotaooka.carlog.ui.drive

import io.github.kotaooka.carlog.ui.theme.capped
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.data.drive.Spot
import io.github.kotaooka.carlog.data.drive.Trip
import io.github.kotaooka.carlog.domain.drive.Fix
import io.github.kotaooka.carlog.domain.drive.Frame
import io.github.kotaooka.carlog.domain.drive.GeoPoint
import io.github.kotaooka.carlog.domain.drive.MapFit
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.clockText
import io.github.kotaooka.carlog.ui.components.Ask
import io.github.kotaooka.carlog.ui.components.RoundButton
import io.github.kotaooka.carlog.ui.dayOf
import io.github.kotaooka.carlog.ui.dayText
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.kmText
import io.github.kotaooka.carlog.ui.map.MAP_CREDIT
import io.github.kotaooka.carlog.ui.map.mapStyle
import io.github.kotaooka.carlog.ui.map.rememberMapView
import io.github.kotaooka.carlog.ui.minutesText
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle
import kotlinx.coroutines.flow.Flow
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import kotlin.math.atan
import kotlin.math.exp

@Composable
fun TripScreen(data: AppData, trip: Trip, path: Flow<List<Fix>>, onName: (Spot, String) -> Unit, onDelete: () -> Unit, onBack: () -> Unit) {
    val c = CarTheme.colors
    val d = LocalDensity.current.density
    val fixes by path.collectAsStateWithLifecycle(emptyList())
    val points = remember(fixes) { MapFit.thin(fixes.map { GeoPoint(it.lat, it.lon) }, 2000) }
    var bottomPx by remember { mutableIntStateOf(0) }
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize().background(c.land)) {
        val w = maxWidth.value
        val h = maxHeight.value
        if (points.isNotEmpty() && bottomPx > 0) {
            val frame = Frame(48f, 120f, w - 48f, maxOf(240f, h - bottomPx / d - 40f))
            if (data.mapOn) RouteMap(points, frame, w, h) else RoutePlain(points, frame)
        }
        Row(Modifier.statusBarsPadding().padding(16.dp).fillMaxWidth()) {
            RoundButton("戻る", onBack) { Glyph(R.drawable.ic_back) }
            Box(Modifier.weight(1f))
            RoundButton("この走行を消す", { deleting = true }) { Glyph(R.drawable.ic_trash) }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { bottomPx = it.height }) {
            if (trip.from == null) {
                Text("この走行には、通った道の記録がありません", style = textStyle(13), color = c.sub, modifier = Modifier.align(Alignment.CenterHorizontally).padding(12.dp))
            } else if (data.mapOn) {
                Text(MAP_CREDIT, maxLines = 1, style = textStyle(10).capped(1.2f), color = c.sub, modifier = Modifier.align(Alignment.End).background(c.land.copy(alpha = 0.7f)).padding(horizontal = 12.dp, vertical = 4.dp))
            } else {
                Text("地図は出していません。設定で出せます", style = textStyle(12), color = c.sub, modifier = Modifier.align(Alignment.CenterHorizontally).padding(6.dp))
            }
            Column(
                Modifier.fillMaxWidth().shadow(18.dp, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), ambientColor = c.shadow, spotColor = c.shadow)
                    .background(c.surface).navigationBarsPadding().padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 12.dp),
            ) {
                val minutes = ((trip.endedAtMs - trip.startedAtMs) / 60_000).toInt()
                Text(dayText(dayOf(trip.startedAtMs), data.today), style = textStyle(16, FontWeight.Bold), color = c.ink, modifier = Modifier.semantics { heading() })
                Row(Modifier.padding(top = 2.dp, bottom = 10.dp).semantics(mergeDescendants = true) { }) {
                    Text(kmText(trip.meters), Modifier.alignByBaseline(), style = numStyle(40), color = c.ink)
                    Text("km", Modifier.alignByBaseline().padding(start = 5.dp, end = 18.dp), style = numStyle(18), color = c.ink)
                    Text(minutesText(minutes), Modifier.alignByBaseline(), style = textStyle(18, FontWeight.Bold), color = c.ink)
                    if (minutes > 0) {
                        Text("平均 ${Math.round(trip.meters / 1000 / (minutes / 60.0))} km/h", Modifier.alignByBaseline().padding(start = 14.dp), style = textStyle(13), color = c.sub, maxLines = 1)
                    }
                }
                trip.from?.let { End("出発", trip.startedAtMs, it, false) { naming = "from" } }
                if (trip.from != null) HorizontalDivider(color = c.track, modifier = Modifier.padding(start = 34.dp))
                trip.to?.let { End("到着", trip.endedAtMs, it, true) { naming = "to" } }
            }
        }
    }
    val spot = if (naming == "from") trip.from else if (naming == "to") trip.to else null
    if (spot != null) {
        NameDialog(spot.name ?: "", { naming = null }) {
            onName(spot, it)
            naming = null
        }
    }
    if (deleting) {
        Ask("この走行を消しますか", "${dayText(dayOf(trip.startedAtMs), data.today)} ${clockText(trip.startedAtMs)} からの ${kmText(trip.meters)} km と、通った道を消します。推定の総走行距離も、その分減ります。元に戻せません。", "消す", "残す", { deleting = false }) {
            deleting = false
            onDelete()
        }
    }
}

@Composable
private fun End(label: String, atMs: Long, spot: Spot, filled: Boolean, onName: () -> Unit) {
    val c = CarTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "この場所に名前を付ける", onClick = onName).heightIn(min = 58.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(18.dp)) {
            if (filled) drawCircle(c.ink, 7.dp.toPx()) else drawCircle(c.accent, 6.dp.toPx(), style = Stroke(4.dp.toPx()))
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text("$label ${clockText(atMs)}", style = textStyle(13), color = c.sub)
            Text(spot.name ?: "名前のない場所", style = textStyle(15, FontWeight.Bold), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("名前を付ける", style = textStyle(13, FontWeight.Bold), color = c.accent, modifier = Modifier.padding(end = 8.dp))
    }
}

@Composable
private fun NameDialog(current: String, onClose: () -> Unit, onName: (String) -> Unit) {
    val c = CarTheme.colors
    var text by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = c.surface,
        title = { Text("この場所の名前", style = textStyle(19, FontWeight.Bold)) },
        text = {
            Column {
                Text("近く（150 m 以内）では、次からこの名前を出します。空にすると、付けた名前を消します。", style = textStyle(14, line = 1.65f))
                OutlinedTextField(
                    text, { text = it.take(20) }, singleLine = true, label = { Text("例：家、会社") }, textStyle = textStyle(16), shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.ink, focusedLabelColor = c.ink, cursorColor = c.accent),
                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onName(text) }) { Text("付ける", style = textStyle(15, FontWeight.Bold), color = c.accent) } },
        dismissButton = { TextButton(onClick = onClose) { Text("やめる", style = textStyle(15, FontWeight.Bold), color = c.ink) } },
    )
}

@Composable
private fun RoutePlain(points: List<GeoPoint>, frame: Frame) {
    val c = CarTheme.colors
    val view = remember(points, frame) { MapFit.fit(points, frame, 0.0, 17.0) }
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "通った道" }) {
        val path = Path()
        points.forEachIndexed { i, p ->
            val at = view.place(p)
            if (i == 0) path.moveTo(at.x * density, at.y * density) else path.lineTo(at.x * density, at.y * density)
        }
        drawPath(path, c.bg, style = Stroke(8.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, c.accent, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        val start = view.place(points.first()).let { Offset(it.x * density, it.y * density) }
        val end = view.place(points.last()).let { Offset(it.x * density, it.y * density) }
        drawCircle(c.surface, 8.dp.toPx(), start)
        drawCircle(c.accent, 6.dp.toPx(), start, style = Stroke(4.dp.toPx()))
        drawCircle(c.surface, 9.dp.toPx(), end)
        drawCircle(c.ink, 6.5.dp.toPx(), end)
    }
}

@Composable
private fun RouteMap(points: List<GeoPoint>, frame: Frame, width: Float, height: Float) {
    val c = CarTheme.colors
    val d = LocalDensity.current.density
    val view = rememberMapView(interactive = true)
    val style = remember(c, points) { mapStyle(c, points) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var failed by remember { mutableStateOf(false) }
    DisposableEffect(view) {
        val fail = MapView.OnDidFailLoadingMapListener { failed = true }
        val done = MapView.OnDidFinishRenderingMapListener { if (it) failed = false }
        view.addOnDidFailLoadingMapListener(fail)
        view.addOnDidFinishRenderingMapListener(done)
        view.getMapAsync { map = it }
        onDispose {
            view.removeOnDidFailLoadingMapListener(fail)
            view.removeOnDidFinishRenderingMapListener(done)
        }
    }
    LaunchedEffect(map, style) { map?.setStyle(Style.Builder().fromJson(style)) }
    LaunchedEffect(map, frame) {
        val flat = MapFit.fit(points, frame, 0.0, 16.5)
        map?.moveCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(Math.toDegrees(2 * atan(exp(Math.PI * (1 - 2 * flat.centerY))) - Math.PI / 2), flat.centerX * 360 - 180))
                    .zoom(flat.zoom).bearing(0.0).tilt(0.0)
                    .padding(
                        maxOf(0.0, (2 * frame.centerX - width) * d.toDouble()), maxOf(0.0, (2 * frame.centerY - height) * d.toDouble()),
                        maxOf(0.0, (width - 2 * frame.centerX) * d.toDouble()), maxOf(0.0, (height - 2 * frame.centerY) * d.toDouble()),
                    ).build(),
            ),
        )
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView({ view }, Modifier.fillMaxSize().semantics { contentDescription = "通った道の地図" })
        if (failed) {
            Text(
                "通信できないため、地図を出せません", style = textStyle(13), color = c.ink,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 76.dp).clip(CircleShape).background(c.surface).padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

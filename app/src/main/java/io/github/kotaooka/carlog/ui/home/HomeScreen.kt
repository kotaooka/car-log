package io.github.kotaooka.carlog.ui.home

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.data.drive.Spot
import io.github.kotaooka.carlog.data.drive.Trip
import io.github.kotaooka.carlog.domain.CarPhoto
import io.github.kotaooka.carlog.domain.Insight
import io.github.kotaooka.carlog.domain.MaintenanceDue
import io.github.kotaooka.carlog.domain.drive.FlatView
import io.github.kotaooka.carlog.domain.drive.Frame
import io.github.kotaooka.carlog.domain.drive.GeoPoint
import io.github.kotaooka.carlog.domain.drive.Ground
import io.github.kotaooka.carlog.domain.drive.MapFit
import io.github.kotaooka.carlog.domain.drive.Mercator
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.StopEasing
import io.github.kotaooka.carlog.ui.car.CAR_TOP
import io.github.kotaooka.carlog.ui.car.CarPicture
import io.github.kotaooka.carlog.ui.car.ENGINE_OPEN
import io.github.kotaooka.carlog.ui.car.PhotoFrame
import io.github.kotaooka.carlog.ui.car.WarmFrames
import io.github.kotaooka.carlog.ui.car.rememberCarPhoto
import io.github.kotaooka.carlog.ui.clockText
import io.github.kotaooka.carlog.ui.components.RoundButton
import io.github.kotaooka.carlog.ui.dayOf
import io.github.kotaooka.carlog.ui.dayText
import io.github.kotaooka.carlog.ui.items.dues
import io.github.kotaooka.carlog.ui.kmText
import io.github.kotaooka.carlog.ui.map.MAP_CREDIT
import io.github.kotaooka.carlog.ui.map.MapCamera
import io.github.kotaooka.carlog.ui.map.MapGround
import io.github.kotaooka.carlog.ui.map.MapState
import io.github.kotaooka.carlog.ui.mix
import io.github.kotaooka.carlog.ui.smooth
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.capped
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HomeActions(
    val scan: () -> Unit,
    val fuel: (Long) -> Unit,
    val record: (Long) -> Unit,
    val care: (Long?) -> Unit,
    val item: (Long) -> Unit,
    val trip: (Long) -> Unit,
    val charts: () -> Unit,
    val roads: () -> Unit,
    val insight: (Insight) -> Unit,
    val guide: (Spot) -> Unit,
    val items: () -> Unit,
    val settings: () -> Unit,
    val meter: () -> Unit,
    val photo: () -> Unit,
    val startTrip: () -> Unit,
    val stopTrip: () -> Unit,
    val tell: (String) -> Unit,
)

private data class Scene(val tripId: Long, val points: List<GeoPoint>, val flat: FlatView) {
    val car: GeoPoint get() = points.last()
}

private class Pull {
    var range = 1f
}

internal fun Modifier.placedWhile(shown: () -> Boolean) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { if (shown()) placeable.place(0, 0) }
}

private const val LOW_BAND = 64f
private const val AWAY_TILT = 34.0
private const val AWAY_ZOOM = 0.35

@Composable
fun HomeScreen(data: AppData, photo: CarPhoto?, pathOf: (Long) -> Flow<List<io.github.kotaooka.carlog.domain.drive.Fix>>, live: io.github.kotaooka.carlog.drive.LiveTrip?, read: Set<String>, park: Boolean, onParked: () -> Unit, actions: HomeActions) {
    val c = CarTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var wasOpen by rememberSaveable { mutableStateOf(false) }
    val startOpen = remember { wasOpen }
    val p = remember { Animatable(if (startOpen) 1f else 0f).apply { updateBounds(0f, 1f) } }
    val pull = remember { Pull() }
    val opening by remember { derivedStateOf { p.targetValue > 0f } }
    val isOpen = remember { derivedStateOf { p.targetValue > 0.5f } }
    val swap = remember { Animatable(1f) }
    val drawn = remember { Animatable(1f) }
    var chosen by rememberSaveable { mutableStateOf<Long?>(null) }
    var parked by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var headerPx by remember { mutableFloatStateOf(0f) }
    var footPx by remember { mutableFloatStateOf(0f) }
    var grabPx by remember { mutableFloatStateOf(0f) }
    var mapState by remember { mutableStateOf(MapState.LOADING) }
    val picture by rememberCarPhoto(photo)
    val pictured by animateFloatAsState(if (picture == null) 0f else 1f, tween(260), label = "photo")
    WarmFrames(AFTER_HOME)

    val trip = data.trips.firstOrNull { it.id == chosen } ?: data.trips.firstOrNull()
    val dueList = remember(data) { MaintenanceDue.sortForHome(dues(data)) }
    val nearest = dueList.firstOrNull { it.recorded }
    val insight = remember(data, read) { insights(data).firstOrNull { it.key !in read } }

    suspend fun settle(target: Float, velocity: Float = 0f) {
        val changed = wasOpen != (target == 1f)
        if (changed) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        wasOpen = target == 1f
        p.animateTo(target, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 95f, visibilityThreshold = 0.0006f), velocity)
        if (target == 0f && parked) parked = false
    }
    fun toggle() = scope.launch { settle(if (p.targetValue > 0.5f) 0f else 1f) }
    fun dragBy(px: Float) = scope.launch(start = CoroutineStart.UNDISPATCHED) { p.snapTo((p.value - px / pull.range).coerceIn(0f, 1f)) }
    suspend fun release(velocityPx: Float) {
        val v = -velocityPx / pull.range
        settle(if (p.value + v * 0.18f > 0.5f) 1f else 0f, v)
    }

    val drag = rememberDraggableState { dragBy(it) }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(c.bg).clip(RoundedCornerShape(0.dp)).draggable(drag, Orientation.Vertical, onDragStopped = { release(it) }),
    ) {
        val w = maxWidth.value
        val h = maxHeight.value
        val d = density.density
        val bottomBar = with(density) { WindowInsets.navigationBars.getBottom(this) } / d
        val topBar = with(density) { WindowInsets.statusBars.getTop(this) } / d
        val peek = h - (if (grabPx > 0) grabPx / d else 130f) - maxOf(bottomBar, 12f)
        val open = minOf(430f, h * 0.47f)
        val header = if (headerPx > 0) headerPx / d else topBar + 150f
        val foot = if (footPx > 0) footPx / d else 212f
        val free = (peek - foot - header).coerceAtLeast(80f)
        val footTop = peek - foot - (free * 0.12f).coerceIn(10f, 48f)
        pull.range = (peek - open) * d

        var scene by remember { mutableStateOf<Scene?>(null) }
        var before by remember { mutableStateOf<Scene?>(null) }
        LaunchedEffect(trip?.id, parked, w, h, topBar) {
            val t = trip
            if (t == null) {
                scene = null
                return@LaunchedEffect
            }
            if (t.from == null) {
                scene = null
                return@LaunchedEffect
            }
            val full = pathOf(t.id).first { it.isNotEmpty() }.map { GeoPoint(it.lat, it.lon) }
            val points = MapFit.thin(full, 300)
            val frame = Frame(44f, topBar + 132f, w - 44f, open - 46f)
            val next = Scene(t.id, points, MapFit.fit(if (parked) listOf(points.last()) else points, frame, 0.0, 16.0))
            val old = scene
            if (old != null && (old.tripId != next.tripId || old.flat.zoom != next.flat.zoom)) {
                before = old
                drawn.snapTo(0f)
                swap.snapTo(0f)
                scene = next
                launch { swap.animateTo(1f, tween(620, easing = StopEasing)) }
                drawn.animateTo(1f, tween(1100, delayMillis = 260))
            } else {
                scene = next
            }
        }

        val camera: () -> MapCamera? = {
            scene?.let { s ->
                val e = smooth(0f, 1f, p.value)
                val from = before ?: s
                val k = swap.value.toDouble()
                val x = mix(Mercator.x(from.car.lon), Mercator.x(s.car.lon), k)
                val y = mix(Mercator.y(from.car.lat), Mercator.y(s.car.lat), k)
                val a = from.flat.place(from.car)
                val b = s.flat.place(s.car)
                MapCamera(
                    lat = Math.toDegrees(2 * kotlin.math.atan(kotlin.math.exp(Math.PI * (1 - 2 * y))) - Math.PI / 2),
                    lon = x * 360 - 180,
                    zoom = mix(from.flat.zoom, s.flat.zoom, k) + AWAY_ZOOM * (1 - e),
                    tilt = AWAY_TILT * (1 - e),
                    bearing = 0.0,
                    focusX = mix(a.x, b.x, k.toFloat()) * d,
                    focusY = mix(a.y, b.y, k.toFloat()) * d,
                )
            }
        }

        fun showParking() {
            if (data.trips.none { it.to != null }) actions.tell("走行を記録すると、停めた場所がここに出ます")
            else {
                chosen = data.trips.first { it.to != null }.id
                parked = true
                scope.launch { settle(1f) }
            }
        }
        LaunchedEffect(park) {
            if (park) {
                onParked()
                showParking()
            }
        }

        LaunchedEffect(Unit) {
            snapshotFlow { p.value > 0.3f }.drop(1).collect { if (it && drawn.value == 1f && !drawn.isRunning && !wasOpen) drawn.snapTo(1f) }
        }

        PredictiveBackHandler(enabled = opening) { progress ->
            try {
                progress.collect { p.snapTo(1f - it.progress * 0.22f) }
                settle(0f)
            } catch (e: CancellationException) {
                scope.launch { settle(1f) }
                throw e
            }
        }

        val mapped = data.mapOn && scene != null
        val away = { smooth(0.12f, 0.6f, p.value) }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = away() }.background(c.land))
        if (mapped) {
            val seen by animateFloatAsState(if (mapState == MapState.SHOWN) 1f else 0f, tween(500), label = "map")
            MapGround(camera, { mapState = it }, Modifier.fillMaxSize().graphicsLayer { alpha = seen * away() })
        }
        TopVeil { p.value }

        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val s = scene ?: return@Canvas
            val v = p.value
            val show = smooth(0.35f, 0.75f, v)
            if (show <= 0f) return@Canvas
            val cam = camera() ?: return@Canvas
            val view = FlatView(Mercator.x(cam.lon), Mercator.y(cam.lat), cam.zoom, cam.bearing, 0f, 0f)
            val depth = size.height * 1.5f
            fun at(g: GeoPoint) = view.offset(g).let { Ground.project(it.x * d, it.y * d, cam.tilt, depth, cam.focusX, cam.focusY) }.let { Offset(it.x, it.y) }
            val path = Path()
            s.points.forEachIndexed { i, g -> at(g).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
            val measure = PathMeasure().apply { setPath(path, false) }
            val end = measure.length * minOf(drawn.value, smooth(0.3f, 1f, v))
            val part = Path()
            measure.getSegment(measure.length - end, measure.length, part, true)
            drawPath(part, c.bg, alpha = show, style = Stroke(8.5f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(part, c.accent, alpha = show, style = Stroke(5f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
            val start = if (measure.length > 0) measure.getPosition(measure.length - end) else at(s.points.first())
            drawCircle(c.surface, 9f * d, start, alpha = show)
            drawCircle(c.accent, 6.5f * d, start, alpha = show, style = Stroke(5f * d))
            val stop = at(s.car)
            drawCircle(c.surface, 13f * d, stop, alpha = show)
            drawCircle(c.accent, 9f * d, stop, alpha = show)
        }

        val homeShown by remember { derivedStateOf { p.value < 0.4f } }
        val homeAlpha by remember { derivedStateOf { 1f - smooth(0.04f, 0.4f, p.value) } }
        Box(Modifier.fillMaxSize().placedWhile { homeShown }) {
            val roomy = footTop - header >= LOW_BAND
            SideEffect { PhotoFrame.height = if (roomy) footTop - header else 0f }
            val band = Modifier.offset(y = header.dp).fillMaxWidth().height((footTop - header).dp)
                .graphicsLayer { alpha = homeAlpha; translationY = -10f * d * p.value }
            val image = picture
            if (roomy && image != null && photo != null) {
                Box(
                    band.clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "写真を変える", role = Role.Button, onClick = actions.photo)
                        .semantics { contentDescription = "自分の車の写真" }.graphicsLayer { alpha = pictured },
                ) { CarPicture(image, photo.place, Modifier.fillMaxSize()) }
            } else if (roomy && photo == null) {
                Box(band, contentAlignment = Alignment.Center) {
                    PhotoInvite(actions.photo, footTop - header >= 120f, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = if (footTop - header >= 120f) 12.dp else 4.dp).heightIn(max = 190.dp).fillMaxHeight())
                }
            }
            HomeTop(data, live, insight, actions, Modifier.graphicsLayer { alpha = homeAlpha; translationY = -18f * d * p.value }.onSizeChanged { headerPx = it.height.toFloat() })
            HomeFoot(
                data, nearest, actions,
                onParking = ::showParking,
                modifier = Modifier.offset(y = footTop.dp).graphicsLayer { alpha = homeAlpha; translationY = 26f * d * p.value }.onSizeChanged { footPx = it.height.toFloat() },
            )
        }
        val tripShown by remember { derivedStateOf { p.value > 0.55f } }
        val tripAlpha by remember { derivedStateOf { smooth(0.55f, 0.95f, p.value) } }
        Box(Modifier.fillMaxSize().placedWhile { tripShown }) {
            TripTop(trip, parked, data, { scope.launch { settle(0f) } }, actions, Modifier.padding(top = (topBar + 8f).dp).graphicsLayer { alpha = tripAlpha; translationY = 12f * d * (1 - p.value) })
            scene?.let { s ->
                val name = if (parked) trip?.to?.name else trip?.from?.name
                if (name != null) PlaceTag(name, { alpha -> alpha * tripAlpha * if (swap.isRunning) swap.value else 1f }, if (parked) s.flat.place(s.car) else s.flat.place(s.points.first()), w, 22f)
            }
            val note = when {
                data.trips.isEmpty() -> "走行を記録すると、通った道がここに出ます"
                trip != null && trip.from == null -> "この走行には、通った道の記録がありません"
                !data.mapOn -> "地図は出していません。設定で出せます"
                mapState == MapState.FAILED -> "通信できないため、地図を出せません"
                else -> null
            }
            if (note != null) {
                Text(note, style = textStyle(12), color = c.sub, modifier = Modifier.align(Alignment.TopCenter).offset(y = (if (scene != null) open - 34f else (topBar + 90f + open) / 2 - 10f).dp).graphicsLayer { alpha = tripAlpha }.background(c.land, CircleShape).padding(horizontal = 10.dp))
            }
        }
        if (mapped && mapState == MapState.SHOWN) {
            Text(
                MAP_CREDIT, style = textStyle(9).capped(1.2f), color = c.sub, maxLines = 1,
                modifier = Modifier.align(Alignment.TopEnd).graphicsLayer {
                    translationY = (open - 22f) * d
                    alpha = smooth(0.4f, 0.8f, p.value)
                }.drawBehind {
                    drawRoundRect(c.bg, cornerRadius = CornerRadius(6f * d), alpha = 0.8f)
                }.padding(start = 8.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
            )
        }

        Box(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, (mix(peek, open, p.value) * d).toInt()) }
                .padding(bottom = 0.dp)
                .shadow(18.dp, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), ambientColor = c.shadow, spotColor = c.shadow)
                .background(c.surface),
        ) {
            HomePanel(
                data = data, dues = dueList, height = (h - open).dp, progress = { p.value }, isOpen = { isOpen.value }, tab = tab, onTab = { tab = it },
                chosen = trip?.id, parked = parked,
                onTrip = {
                    if (it == trip?.id && !parked) actions.trip(it) else {
                        parked = false
                        chosen = it
                    }
                },
                onToggle = { toggle() }, onDrag = { dragBy(it) }, onRelease = { release(it) }, onGrabHeight = { grabPx = it }, actions = actions,
            )
        }
    }
}

private val AFTER_HOME = listOf(CAR_TOP, ENGINE_OPEN)

@Composable
private fun TopVeil(progress: () -> Float) {
    val c = CarTheme.colors
    Canvas(Modifier.fillMaxSize()) {
        val open = smooth(0.3f, 0.9f, progress())
        if (open > 0f) {
            drawRect(Brush.verticalGradient(0f to c.bg, 0.095f to c.bg.copy(alpha = 0.92f), 0.125f to c.bg.copy(alpha = 0.5f), 0.16f to Color.Transparent), alpha = open)
        }
    }
}

@Composable
private fun PlaceTag(name: String, fade: (Float) -> Float, at: io.github.kotaooka.carlog.domain.drive.Spot2, width: Float, above: Float) {
    val c = CarTheme.colors
    var size by remember { mutableStateOf(IntSize.Zero) }
    val d = LocalDensity.current.density
    Text(
        name, style = textStyle(13, androidx.compose.ui.text.font.FontWeight.Bold).capped(1.3f), color = c.ink, maxLines = 1,
        modifier = Modifier
            .onSizeChanged { size = it }
            .graphicsLayer {
                val half = size.width / 2f
                translationX = (at.x * d).coerceIn(half + 14 * d, maxOf(half + 14 * d, width * d - half - 14 * d)) - half
                translationY = (at.y - above) * d - size.height
                alpha = if (size == IntSize.Zero) 0f else fade(1f)
            }
            .shadow(6.dp, RoundedCornerShape(8.dp), ambientColor = c.shadow, spotColor = c.shadow)
            .background(c.raised)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun TripTop(trip: Trip?, parked: Boolean, data: AppData, onClose: () -> Unit, actions: HomeActions, modifier: Modifier) {
    val c = CarTheme.colors
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton("車の画面に戻る", onClose) { Icon(ImageVector.vectorResource(R.drawable.ic_back), contentDescription = null) }
        AnimatedContent(trip to parked, Modifier.weight(1f).padding(start = 14.dp), transitionSpec = { fadeIn(tween(220, 90)) togetherWith fadeOut(tween(90)) }, label = "trip") { (t, stopped) ->
            when {
                t == null -> Text("まだ走行がありません", style = textStyle(16, androidx.compose.ui.text.font.FontWeight.Bold), color = c.ink)
                stopped -> Column {
                    Text("停めた場所", style = textStyle(18, androidx.compose.ui.text.font.FontWeight.Bold), color = c.ink)
                    Text("${dayText(dayOf(t.endedAtMs), data.today)} ${clockText(t.endedAtMs)}", style = textStyle(13), color = c.sub)
                }
                else -> Column {
                    val minutes = ((t.endedAtMs - t.startedAtMs) / 60_000).toInt()
                    Row {
                        Text(kmText(t.meters), Modifier.alignByBaseline(), style = numStyle(30), color = c.ink)
                        Text("km", Modifier.alignByBaseline().padding(start = 4.dp, end = 12.dp), style = numStyle(16), color = c.ink)
                        if (minutes >= 60) {
                            Text("${minutes / 60}", Modifier.alignByBaseline(), style = numStyle(30), color = c.ink)
                            Text("時間", Modifier.alignByBaseline().padding(start = 3.dp, end = 4.dp), style = textStyle(14), color = c.ink)
                        }
                        Text("${minutes % 60}", Modifier.alignByBaseline(), style = numStyle(30), color = c.ink)
                        Text("分", Modifier.alignByBaseline().padding(start = 3.dp), style = textStyle(14), color = c.ink)
                    }
                    Text("${dayText(dayOf(t.startedAtMs), data.today)} ${clockText(t.startedAtMs)} から ${clockText(t.endedAtMs)}", style = textStyle(13), color = c.sub)
                }
            }
        }
        val spot = trip?.to
        if (parked && spot != null) {
            RoundButton("地図アプリで開く", { actions.guide(spot) }) { Icon(ImageVector.vectorResource(R.drawable.ic_open), contentDescription = null) }
        } else if (trip != null) {
            RoundButton("この走行の詳細", { actions.trip(trip.id) }) { Icon(ImageVector.vectorResource(R.drawable.ic_map), contentDescription = null) }
        }
    }
}

package io.github.kotaooka.carlog.ui.care

import io.github.kotaooka.carlog.ui.theme.capped
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.CarPart
import io.github.kotaooka.carlog.domain.Due
import io.github.kotaooka.carlog.domain.Forecast
import io.github.kotaooka.carlog.domain.MaintenanceDue
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.StopEasing
import io.github.kotaooka.carlog.ui.car.CAR_TOP
import io.github.kotaooka.carlog.ui.car.CarShots
import io.github.kotaooka.carlog.ui.car.ENGINE_OPEN
import io.github.kotaooka.carlog.ui.car.rememberFrames
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.RoundButton
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.home.CareRow
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.items.daysText
import io.github.kotaooka.carlog.ui.items.dues
import io.github.kotaooka.carlog.ui.items.remainingText
import io.github.kotaooka.carlog.ui.mix
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

class CareActions(
    val back: () -> Unit,
    val record: (Due) -> Unit,
    val detail: (Long) -> Unit,
    val write: () -> Unit,
    val item: (Long) -> Unit,
    val add: () -> Unit,
)

private class Geo(val at: Offset, val scale: Float, val left: Boolean, val dot: Offset, val line: Float)

private val GEO = mapOf(
    CarPart.ENGINE to Geo(Offset(-4f, -140f), 1.95f, true, Offset(-20f, -150f), -168f),
    CarPart.CABIN to Geo(Offset(0f, -20f), 2.1f, true, Offset(-38f, -22f), -56f),
    CarPart.BATTERY to Geo(Offset(30f, -140f), 2.1f, false, Offset(50f, -150f), -168f),
    CarPart.WIPER to Geo(Offset(4f, -50f), 1.8f, false, Offset(62f, -56f), -80f),
    CarPart.TIRE to Geo(Offset(72f, 140f), 2.2f, false, Offset(99f, 144f), 144f),
)
private val STILLS = mapOf(
    CarPart.BATTERY to CarShots(intArrayOf(R.drawable.part_battery), intArrayOf(R.drawable.glow_part_battery)),
    CarPart.TIRE to CarShots(intArrayOf(R.drawable.part_tire), intArrayOf(R.drawable.glow_part_tire)),
    CarPart.WIPER to CarShots(intArrayOf(R.drawable.part_wiper), intArrayOf(R.drawable.glow_part_wiper)),
    CarPart.CABIN to CarShots(intArrayOf(R.drawable.part_cabin), intArrayOf(R.drawable.glow_part_cabin)),
)
private const val SWEEP = 269.3f
private const val HALF_SWEEP = 2.35f
private val GLOW = Color(0xFFFF9A2E)

private fun verb(name: String): String = if (name.endsWith("点検") || name == "車検" || name.endsWith("交換")) "${name}を記録する" else when (name) {
    "タイヤ空気圧" -> "空気圧の点検を記録する"
    else -> "${name}の交換を記録する"
}

@Composable
fun CareScreen(data: AppData, first: Long?, actions: CareActions) {
    val c = CarTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val list = remember(data) { MaintenanceDue.sortForHome(dues(data)) }
    val byPart = remember(list) { list.groupBy { CarPart.of(it.item.name) } }
    var chosen by rememberSaveable { mutableStateOf<Long?>(null) }
    var opened by rememberSaveable { mutableStateOf<Long?>(null) }
    var done by rememberSaveable { mutableStateOf<Long?>(null) }
    val focused = list.firstOrNull { it.item.id == chosen }
    val part = focused?.let { CarPart.of(it.item.name) }
    val written = done?.let { id -> data.records.filter { it.date == data.today && id in it.itemIds }.maxByOrNull { it.id } }
    val finished = focused != null && done == focused.item.id && written != null

    val zoom = remember { Animatable(if (chosen != null) 1f else 0f) }
    val sheet = remember { Animatable(0f) }
    val angle = remember { Animatable(0f) }
    val arc = remember { Animatable(0f) }
    val hood = remember { Animatable(0f) }

    val topImage = rememberFrames(CAR_TOP)
    val engine = rememberFrames(ENGINE_OPEN)
    val still = STILLS[part]?.let { rememberFrames(it) }

    suspend fun setSheet(open: Boolean, velocity: Float = 0f) {
        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        if (!open) opened = null
        sheet.animateTo(if (open) 1f else 0f, spring(0.9f, 340f, 0.001f), velocity)
    }

    fun focusOn(due: Due) {
        val same = part != null && part == CarPart.of(due.item.name) && zoom.targetValue == 1f
        chosen = due.item.id
        done = null
        scope.launch { sheet.animateTo(0f, spring(0.9f, 340f, 0.001f)) }
        scope.launch { angle.animateTo(0f, spring(0.76f, 190f)) }
        scope.launch { zoom.animateTo(1f, spring(0.84f, 300f, 0.001f)) }
        if (!same) scope.launch {
            hood.snapTo(0f)
            hood.animateTo(1f, spring(0.96f, 46f, 0.001f))
        }
    }

    fun unfocus() = scope.launch {
        zoom.animateTo(0f, spring(0.84f, 300f, 0.001f))
        chosen = null
        done = null
    }

    LaunchedEffect(first, data.loaded) {
        if (first == null || !data.loaded || chosen != null) return@LaunchedEffect
        val due = list.firstOrNull { it.item.id == first } ?: return@LaunchedEffect
        if (CarPart.of(due.item.name) != null) focusOn(due) else {
            opened = first
            setSheet(true)
        }
    }
    LaunchedEffect(focused?.item?.id, focused?.fraction) {
        val due = focused ?: return@LaunchedEffect
        arc.animateTo((due.fraction ?: 0.0).toFloat().coerceIn(0f, 1f), spring(0.83f, 130f, 0.001f))
    }
    BackHandler(enabled = chosen != null || sheet.targetValue > 0f) {
        if (chosen != null) unfocus() else scope.launch { setSheet(false) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(c.bg)) {
        val w = maxWidth.value
        val h = maxHeight.value
        val d = density.density
        val top = with(density) { WindowInsets.statusBars.getTop(this) } / d
        val bottom = with(density) { WindowInsets.navigationBars.getBottom(this) } / d
        val peek = h - min(196f, h * 0.215f) - bottom
        val open = top + 72f
        val main = peek - 72f
        val areaTop = top + 66f
        val areaBottom = main - 12f
        val s = min((areaBottom - areaTop) / 486f, (w / 2 - 128f) / 97f)
        val cx = w / 2
        val cy = (areaTop + areaBottom) / 2
        val room = main - areaTop
        val r = min(min(156f, w / 2 - 46f), (room - 204f * density.fontScale.coerceAtMost(1.4f)) / 2).coerceAtLeast(60f)
        val ly = areaTop + r + 26f
        val run = (peek - open) * d

        Ground(cy / h)
        Canvas(
            Modifier.fillMaxSize().clearAndSetSemantics { },
        ) {
            val z = zoom.value
            val geo = part?.let { GEO[it] }
            var scale = s * mix(1f, 0.83f, abs(sin(Math.toRadians(angle.value.toDouble()))).toFloat())
            var x = cx
            var y = cy
            if (geo != null) {
                val near = geo.scale * r / 156f
                x = mix(x, cx - geo.at.x * near, z)
                y = mix(y, ly - geo.at.y * near, z)
                scale = mix(scale, near, z)
            }
            withTransform({
                translate(x * d, y * d)
                rotate(angle.value, Offset.Zero)
                scale(scale * d, scale * d, Offset.Zero)
            }) {
                topImage[0]?.let {
                    withTransform({ scale(270f / it.width, 560f / it.height, Offset.Zero) }) {
                        drawImage(it, dstOffset = IntOffset(-it.width / 2, -it.height / 2), dstSize = IntSize(it.width, it.height), filterQuality = FilterQuality.High)
                    }
                }
                val warm = (1f - z * 1.5f).coerceIn(0f, 1f)
                if (warm > 0f) {
                    if (byPart[CarPart.ENGINE]?.any { it.warn } == true) {
                        drawCircle(
                            Brush.radialGradient(0f to Color(0xF2FFB95C), 0.45f to GLOW.copy(alpha = 0.42f), 1f to Color.Transparent, center = Offset(-20f, -150f), radius = 44f),
                            44f, Offset(-20f, -150f), alpha = 0.75f * warm, blendMode = BlendMode.Screen,
                        )
                    }
                    if (byPart[CarPart.TIRE]?.any { it.warn } == true) {
                        for (side in listOf(-1f, 1f)) {
                            for ((a, b) in listOf(Offset(96.5f, -162f) to Offset(96.5f, -112f), Offset(100f, 119f) to Offset(100f, 169f))) {
                                val from = Offset(a.x * side, a.y)
                                val to = Offset(b.x * side, b.y)
                                for ((width, alpha) in listOf(13f to 0.14f, 9f to 0.2f, 5.5f to 0.3f)) drawLine(GLOW, from, to, width, StrokeCap.Round, alpha = alpha * warm)
                                drawLine(Color(0xFFFFB04D), from, to, 2.4f, StrokeCap.Round, alpha = warm)
                            }
                        }
                    }
                }
            }
        }

        val callsAlpha by remember {
            derivedStateOf { ((1.2f - abs(angle.value) / 10f).coerceIn(0f, 1f) * (1f - sheet.value * 4f).coerceIn(0f, 1f) * (1f - zoom.value * 3f).coerceIn(0f, 1f)) }
        }
        if (callsAlpha > 0.01f) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = callsAlpha }.clearAndSetSemantics { }) {
                GEO.forEach { (p, g) ->
                    val due = byPart[p]?.firstOrNull() ?: return@forEach
                    val side = if (g.left) -1f else 1f
                    val y = (cy + g.line * s) * d
                    val dot = Offset((cx + g.dot.x * s) * d, (cy + g.dot.y * s) * d)
                    val edge = (cx + side * 97f * s) * d
                    val far = (if (g.left) 14f else w - 14f) * d
                    val line = (if (due.warn) 1.8f else 1f) * d
                    val outside = if (due.warn) c.warn else c.lead
                    val inside = if (due.warn) Color(0xFFFFC271) else Color(0xFFF4F8F8)
                    if (p == CarPart.TIRE) {
                        drawLine(outside, Offset(far, y), Offset(dot.x + 5f * d, y), line)
                    } else {
                        drawLine(outside, Offset(far, y), Offset(edge, y), line)
                        val knee = dot.x + side * abs(y - dot.y)
                        val path = Path().apply {
                            moveTo(edge, y)
                            lineTo(knee, y)
                            lineTo(dot.x, dot.y)
                        }
                        drawPath(path, inside, alpha = if (due.warn) 1f else 0.8f, style = Stroke(line))
                    }
                    drawCircle(inside, (if (due.warn) 5.5f else 3.2f) * d, dot)
                    drawCircle(Color(0xFF14191B), (if (due.warn) 5.5f else 3.2f) * d, dot, style = Stroke((if (due.warn) 2f else 1.2f) * d))
                }
            }
        }

        if (zoom.value < 0.05f && sheet.value < 0.05f) {
            val turning = rememberDraggableState { px -> scope.launch { angle.snapTo(angle.value + px / d * 0.62f) } }
            Box(
                Modifier.offset((cx - 92f).dp, (cy - 225f * s).dp).size(184.dp, (450f * s).dp)
                    .semantics { contentDescription = "真上から見た車。左右になぞると回ります" }
                    .draggable(
                        turning, Orientation.Horizontal,
                        onDragStopped = {
                            angle.snapTo(angle.value - Math.round(angle.value / 360f) * 360f)
                            angle.animateTo(0f, spring(0.76f, 190f), it / d * 0.62f)
                        },
                    )
                    .pointerInput(byPart, s) {
                        detectTapGestures { at ->
                            val x = (at.x / d - 92f) / s
                            val y = (at.y / d - 225f * s) / s
                            val near = GEO.filterKeys { byPart[it] != null }.map { (p, g) ->
                                p to if (p == CarPart.TIRE) listOf(-158f, 144f).minOf { hypot(abs(x) - 88f, y - it) } else hypot(x - g.dot.x, y - g.dot.y)
                            }.minByOrNull { it.second }
                            if (near != null && near.second < 60f) focusOn(byPart.getValue(near.first).first())
                        }
                    },
            )
        }
        if (callsAlpha > 0.01f) {
            GEO.forEach { (p, g) ->
                val due = byPart[p]?.firstOrNull() ?: return@forEach
                Call(
                    due, byPart.getValue(p).size, g.left, callsAlpha, (cx - 97f * s - 14f).coerceAtLeast(80f), { focusOn(due) },
                    Modifier.align(if (g.left) Alignment.TopStart else Alignment.TopEnd).offset(y = (cy + g.line * s - 34f).dp),
                )
            }
        }

        val detail by remember { derivedStateOf { (zoom.value * 1.6f - 0.4f).coerceIn(0f, 1f) } }
        if (detail > 0f && focused != null && part != null) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = detail }.clearAndSetSemantics { }) {
                val z = zoom.value
                val center = Offset(cx * d, ly * d)
                val radius = r * d
                val hole = Path().apply { addOval(Rect(center, radius)) }
                drawPath(
                    Path().apply {
                        addRect(Rect(Offset.Zero, size))
                        addOval(Rect(center, radius))
                        fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                    },
                    c.bg,
                )
                clipPath(hole) {
                    val image = if (part == CarPart.ENGINE) engine[Math.round(hood.value * (engine.count - 1))] else still?.get(0)
                    val side = radius * 2 * mix(1.22f, 1f, z.coerceIn(0f, 1f))
                    if (image != null) {
                        drawImage(
                            image, dstOffset = IntOffset((center.x - side / 2).toInt(), (center.y - side / 2).toInt()),
                            dstSize = IntSize(side.toInt(), side.toInt()), filterQuality = FilterQuality.High,
                        )
                    }
                    drawCircle(Brush.radialGradient(0.86f to Color.Transparent, 1f to Color(0x520B1012), center = center, radius = radius), radius, center)
                }
                withTransform({
                    rotate((1 - z) * -70f, center)
                    val k = mix(1.5f, 1f, z)
                    scale(k, k, center)
                }) {
                    val ring = (r + 12f) * d
                    for (i in 0..40) {
                        val a = -HALF_SWEEP + 2 * HALF_SWEEP * i / 40
                        val long = if (i % 10 == 0) 10f else 5f
                        fun at(q: Float) = Offset(center.x + sin(a) * q, center.y - cos(a) * q)
                        drawLine(c.lead, at(ring + 8 * d), at(ring + (8 + long) * d), 1.2f * d)
                    }
                    val box = Size(ring * 2, ring * 2)
                    val corner = Offset(center.x - ring, center.y - ring)
                    drawArc(c.track, 270f - SWEEP / 2, SWEEP, false, corner, box, style = Stroke(7f * d, cap = StrokeCap.Round))
                    if (focused.recorded) {
                        drawArc(
                            if (focused.warn) c.warn else c.accent, 270f - SWEEP / 2, SWEEP * arc.value.coerceIn(0.004f, 1f), false, corner, box,
                            style = Stroke(7f * d, cap = StrokeCap.Round),
                        )
                    }
                }
            }
            Detail(
                data, focused, byPart.getValue(part), if (finished) written else null, { focusOn(it) }, actions,
                Modifier.offset(y = (ly + r + 14f).dp).graphicsLayer {
                    alpha = detail
                    translationY = (1 - zoom.value) * 26f * d
                },
            )
        }

        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = (top + 8f).dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(if (chosen != null) "車全体に戻る" else "戻る", { if (chosen != null) unfocus() else if (sheet.targetValue > 0f) scope.launch { setSheet(false) } else actions.back() }) {
                Glyph(R.drawable.ic_back)
            }
            Text("整備", style = textStyle(20, FontWeight.Bold), color = c.ink, modifier = Modifier.padding(start = 14.dp).semantics { heading() })
        }

        val mainAlpha by remember { derivedStateOf { (1f - sheet.value * 3f).coerceIn(0f, 1f) } }
        if (mainAlpha > 0f) {
            PrimaryButton(
                when {
                    focused == null -> "整備を記録する"
                    finished -> "車全体に戻る"
                    else -> verb(focused.item.name)
                },
                {
                    when {
                        focused == null -> actions.write()
                        finished -> unfocus()
                        else -> {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            if (data.odometer != null) done = focused.item.id
                            actions.record(focused)
                        }
                    }
                },
                Modifier.offset(y = main.dp).padding(horizontal = 20.dp).fillMaxWidth().graphicsLayer { alpha = mainAlpha },
            )
        }

        val pull = rememberDraggableState { scope.launch { sheet.snapTo((sheet.value - it / run).coerceIn(0f, 1f)) } }
        Column(
            Modifier.fillMaxWidth().offset { IntOffset(0, (mix(peek, open, sheet.value) * d).toInt()) }
                .shadow(18.dp, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), ambientColor = c.shadow, spotColor = c.shadow)
                .background(c.surface).height((h - open).dp),
        ) {
            val isOpen = sheet.targetValue > 0.5f
            Column(
                Modifier.fillMaxWidth().draggable(
                    pull, Orientation.Vertical,
                    onDragStarted = { if (chosen != null) unfocus() },
                    onDragStopped = { setSheet(sheet.value - it / run * 0.18f > 0.5f, -it / run) },
                ).clickable(interactionSource = null, indication = null, role = Role.Button, onClickLabel = if (isOpen) "一覧を閉じる" else "一覧を開く") {
                    if (chosen != null) unfocus()
                    scope.launch { setSheet(!isOpen) }
                }.padding(start = 20.dp, end = 20.dp),
            ) {
                Box(Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally).size(44.dp, 5.dp).clip(CircleShape).background(c.track))
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("時期の近い順", style = textStyle(15, FontWeight.Bold), color = c.ink, modifier = Modifier.weight(1f))
                    Box(Modifier.graphicsLayer { rotationZ = 180f * sheet.value }) { Glyph(R.drawable.ic_up, 24.dp, c.sub) }
                }
            }
            val rows = rememberLazyListState()
            LaunchedEffect(list, isOpen) { if (!isOpen) rows.scrollToItem(0) }
            LazyColumn(
                Modifier.weight(1f), rows, userScrollEnabled = isOpen,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
            ) {
                items(list, key = { it.item.id }) { due ->
                    val here = CarPart.of(due.item.name) != null
                    Column(Modifier.animateItem()) {
                        CareRow(
                            due,
                            {
                                if (here) focusOn(due) else {
                                    opened = if (opened == due.item.id) null else due.item.id
                                    if (!isOpen) scope.launch { setSheet(true) }
                                }
                            },
                            label = if (here) "車の部位を見る" else "記録と時期",
                        )
                        if (opened == due.item.id) {
                            Row(Modifier.padding(start = 42.dp, end = 8.dp, top = 4.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SecondaryButton("記録する", {
                                    opened = null
                                    actions.record(due)
                                }, Modifier.weight(1f))
                                SecondaryButton("時期を直す", { actions.item(due.item.id) }, Modifier.weight(1f), c.sub)
                            }
                        }
                    }
                }
                item(key = "add") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = actions.add).heightIn(min = 52.dp).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(R.drawable.ic_pick, 22.dp, c.accent)
                        Text("項目を足す", style = textStyle(15, FontWeight.Bold), color = c.accent, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Ground(center: Float) {
    val c = CarTheme.colors
    Canvas(Modifier.fillMaxSize()) {
        drawRect(c.bg)
        val light = if (c.dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.85f)
        drawRect(Brush.radialGradient(listOf(light, Color.Transparent), Offset(size.width / 2, size.height * center), size.width * 0.72f))
    }
}

@Composable
private fun Call(due: Due, count: Int, left: Boolean, fade: Float, width: Float, onClick: () -> Unit, modifier: Modifier) {
    val c = CarTheme.colors
    val (prefix, value) = remainingText(due)
    val k = minOf(1f, 1.15f / LocalDensity.current.fontScale)
    Column(
        modifier.padding(horizontal = 10.dp).width(width.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { }.graphicsLayer { alpha = fade },
        horizontalAlignment = if (left) Alignment.Start else Alignment.End,
    ) {
        Box(Modifier.height(32.dp).padding(horizontal = 4.dp), contentAlignment = if (left) Alignment.BottomStart else Alignment.BottomEnd) {
            Text(
                due.item.name, style = textStyle(if (due.warn) 14 else 13, if (due.warn) FontWeight.Bold else FontWeight.Medium, 1.15f).capped(1.15f),
                color = if (due.warn) c.ink else c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(10.sp * k, (if (due.warn) 14.sp else 13.sp) * k, 0.5.sp),
            )
        }
        Row(Modifier.heightIn(min = 28.dp).padding(start = 4.dp, end = 4.dp, top = 5.dp)) {
            if (prefix.isNotEmpty()) Text(prefix, Modifier.alignByBaseline().padding(end = 3.dp), style = textStyle(13).capped(1f), color = if (due.warn) c.ink else c.sub, maxLines = 1)
            if (due.recorded) {
                val number = value.takeWhile { it.isDigit() || it == ',' }
                Text(number, Modifier.alignByBaseline(), style = numStyle(if (due.warn) 20 else 15).capped(1f), color = if (due.warn) c.ink else c.sub, maxLines = 1)
                Text(value.drop(number.length), Modifier.alignByBaseline().padding(start = 1.dp), style = textStyle(13).capped(1f), color = if (due.warn) c.ink else c.sub, maxLines = 1)
            } else {
                Text(value, Modifier.alignByBaseline(), style = textStyle(13).capped(1f), color = c.sub, maxLines = 1)
            }
        }
        if (count > 1) Text("ほか ${count - 1} 項目", Modifier.padding(horizontal = 4.dp), style = textStyle(12).capped(1.15f), color = c.sub, maxLines = 1)
    }
}

@Composable
private fun Detail(data: AppData, due: Due, mates: List<Due>, written: MaintenanceRecord?, onPick: (Due) -> Unit, actions: CareActions, modifier: Modifier) {
    val c = CarTheme.colors
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val (prefix, value) = remainingText(due)
        if (mates.size == 1) {
            Text(due.item.name, style = textStyle(18, FontWeight.Bold), color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() })
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                mates.forEach { m ->
                    val on = m.item.id == due.item.id
                    Box(
                        Modifier.clip(CircleShape).background(if (on) c.ink else c.raised).then(if (on) Modifier else Modifier.border(1.dp, c.edge, CircleShape))
                            .selectable(on, role = Role.Tab) { onPick(m) }.heightIn(min = 48.dp).padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(m.item.name, style = textStyle(14, if (on) FontWeight.Bold else FontWeight.Medium), color = if (on) c.bg else c.ink, maxLines = 1) }
                }
            }
        }
        Row(Modifier.padding(top = 4.dp).semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.Center) {
            val number = value.takeWhile { it.isDigit() || it == ',' }
            if (number.isEmpty()) {
                Text(value, style = textStyle(30, FontWeight.Bold), color = c.ink)
            } else {
                Text(prefix, Modifier.alignByBaseline(), style = textStyle(18, FontWeight.Bold), color = c.ink)
                Text(number, Modifier.alignByBaseline().padding(horizontal = 7.dp), style = numStyle(50), color = c.ink)
                Text(value.drop(number.length), Modifier.alignByBaseline(), style = textStyle(18, FontWeight.Bold), color = c.ink)
            }
        }
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = if (written != null) "費用やメモを足す" else "時期を直す") { if (written != null) actions.detail(written.id) else actions.item(due.item.id) }.heightIn(min = 48.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(if (due.warn) R.drawable.ic_warn else if (due.recorded) R.drawable.ic_ok else R.drawable.ic_none, 20.dp, if (due.warn) c.warn else c.sub)
            Text(status(due, written != null, data), style = textStyle(14), color = c.ink, modifier = Modifier.weight(1f, fill = false).padding(horizontal = 7.dp))
            Glyph(R.drawable.ic_pen, 18.dp, c.sub)
        }
    }
}

private fun status(due: Due, done: Boolean, data: AppData): String {
    if (done) return "今日の記録に、費用やメモを足せます"
    if (!due.recorded) return "前回か次回を入れると、時期を出します"
    val soon = if (due.kmIsCloser) Forecast.dateOf(due, data.kmPerDay, data.today) else null
    val other = if (soon != null) "今の走り方だと ${Forecast.text(soon, data.today)}ごろ" else if (due.kmIsCloser) due.remainingDays?.let { if (it >= 0) "日数ではあと ${daysText(it)}" else "日数では過ぎています" }
    else due.remainingKm?.let { if (it >= 0) "距離ではあと ${Fmt.km(it)} km" else "距離では過ぎています" }
    val head = when {
        due.overdue -> "時期を過ぎています"
        due.warn -> "時期が近いです"
        else -> "まだ余裕があります"
    }
    return if (other == null) head else if (due.warn || due.overdue) "$head。$other" else other
}

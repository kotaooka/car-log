package io.github.kotaooka.carlog.ui.fuel

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.FuelEconomy
import io.github.kotaooka.carlog.domain.FuelMath
import io.github.kotaooka.carlog.domain.Input
import io.github.kotaooka.carlog.domain.OdometerCheck
import io.github.kotaooka.carlog.domain.OdometerEstimate
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.receipt.OdometerParser
import io.github.kotaooka.carlog.domain.receipt.ReceiptParser
import io.github.kotaooka.carlog.domain.receipt.ReceiptResult
import io.github.kotaooka.carlog.domain.receipt.TextLine
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.Ask
import io.github.kotaooka.carlog.ui.components.DateLine
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.InputLine
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.RoundButton
import io.github.kotaooka.carlog.ui.components.SwitchLine
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.mix
import io.github.kotaooka.carlog.ui.scan.CameraScreen
import io.github.kotaooka.carlog.ui.scan.ScanTarget
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

private class Scan(val photo: Bitmap, val result: ReceiptResult)

private enum class Cell { PHOTO, DATE, LITERS, UNIT, TOTAL, ODOMETER }

private fun digits(text: String) = text.filter { it.isDigit() || it == ',' }

private fun decimals(text: String) = text.filter { it.isDigit() || it == '.' }

@Composable
fun FuelEditScreen(
    data: AppData,
    editId: Long?,
    startWithCamera: Boolean,
    photo: Uri?,
    onSave: (FuelEntry, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val c = CarTheme.colors
    val original = editId?.let { id -> data.fuel.firstOrNull { it.id == id } }
    var shooting by rememberSaveable { mutableStateOf(if (startWithCamera) ScanTarget.RECEIPT else null) }
    var shared by rememberSaveable { mutableStateOf(photo) }
    var scan by remember { mutableStateOf<Scan?>(null) }
    var epochDay by rememberSaveable { mutableLongStateOf(original?.date?.toEpochDay() ?: data.today.toEpochDay()) }
    var odo by rememberSaveable { mutableStateOf(original?.odometerKm?.let { Fmt.km(it) } ?: "") }
    var odoTouched by rememberSaveable { mutableStateOf(false) }
    var liters by rememberSaveable { mutableStateOf(original?.let { Input.litersText(it.centiliters) } ?: "") }
    var unit by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf(original?.priceYen?.let { Fmt.km(it) } ?: "") }
    var full by rememberSaveable { mutableStateOf(original?.fullTank ?: true) }
    var memo by rememberSaveable { mutableStateOf(original?.memo ?: "") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var doubts by rememberSaveable { mutableStateOf(emptySet<Cell>()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }

    val date = LocalDate.ofEpochDay(epochDay)
    val estimate = remember(epochDay, data.today, data.readings, data.summaries) {
        if (date >= data.today) data.odometer else OdometerEstimate.of(data.readings, data.summaries, date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
    }
    val guess = estimate?.km
    if (original == null && !odoTouched) odo = guess?.let { Fmt.km(it) } ?: ""
    val km = Input.wholeNumber(odo)
    val cl = Input.centiliters(liters)?.takeIf { it > 0 }
    val deci = Input.deciYen(unit)?.takeIf { it > 0 }
    val typedYen = Input.wholeNumber(price)
    val yen = typedYen ?: if (cl != null && deci != null && price.isBlank()) FuelMath.totalYen(cl, deci) else null
    val previous = OdometerCheck.previousKm(data.fuel, data.records, date, excludeFuelId = original?.id)
    val below = km != null && OdometerCheck.isBelowPrevious(km, previous)
    val behind = original == null && odoTouched && km != null && !below && estimate?.estimated == true && km < estimate.km - 5
    val draft = if (km != null && cl != null && yen != null) FuelEntry(original?.id ?: 0, date, km, cl, yen, full, memo.trim()) else null
    val economy = draft?.let { FuelEconomy.kmPerLIfSaved(data.fuel, it) }
    val changed = if (original != null) {
        draft != original || unit.isNotBlank()
    } else {
        scan != null || odoTouched || liters.isNotBlank() || unit.isNotBlank() || price.isNotBlank() || memo.isNotBlank()
    }
    val leave = { if (changed) leaving = true else onClose() }
    BackHandler(changed && shooting == null) { leaving = true }

    shooting?.let { target ->
        CameraScreen(
            target,
            given = if (target == ScanTarget.RECEIPT) shared else null,
            onGiven = { shared = null },
            onClose = { if (target == ScanTarget.RECEIPT && startWithCamera && !changed) onClose() else shooting = null },
            onManual = { shooting = null },
            onRead = { photo, lines ->
                if (target == ScanTarget.METER) {
                    val read = OdometerParser.parse(lines, guess)
                    if (read != null) {
                        odo = Fmt.km(read.value)
                        odoTouched = true
                        doubts = if (read.sure) doubts - Cell.ODOMETER else doubts + Cell.ODOMETER
                        shooting = null
                    }
                    read != null
                } else {
                    val r = ReceiptParser.parse(lines, data.today)
                    if (r.readable) {
                        r.date?.let { epochDay = it.value.toEpochDay() }
                        liters = r.centiliters?.let { Input.litersText(it.value) } ?: ""
                        unit = r.unitPriceDeciYen?.let { Input.deciYenText(it.value) } ?: ""
                        price = r.totalYen?.let { Fmt.km(it.value) } ?: ""
                        doubts = buildSet {
                            if (r.date?.sure != true) add(Cell.DATE)
                            if (r.centiliters?.sure != true) add(Cell.LITERS)
                            if (r.unitPriceDeciYen?.sure != true) add(Cell.UNIT)
                            if (r.totalYen?.sure != true) add(Cell.TOTAL)
                            if (Cell.ODOMETER in doubts) add(Cell.ODOMETER)
                        }
                        scan = Scan(photo, r)
                        shooting = null
                    }
                    r.readable
                }
            },
        )
        return
    }

    val places = remember { mutableStateMapOf<Cell, Rect>() }
    val landed = remember { mutableStateMapOf<Cell, Boolean>() }
    var root by remember { mutableStateOf(Offset.Zero) }
    val flying = scan != null
    fun Modifier.cell(cell: Cell) = onGloballyPositioned { places[cell] = it.boundsInRoot() }
        .graphicsLayer { alpha = if (flying && landed[cell] == false) 0f else 1f }

    fun doubt(cell: Cell, value: Any?): String? = when {
        cell !in doubts -> null
        value == null -> "読めませんでした。入れてください"
        else -> "自信がありません。レシートと見比べてください"
    }

    Box(Modifier.fillMaxSize().background(c.bg).onGloballyPositioned { root = it.boundsInRoot().topLeft }) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            TopBar(
                when {
                    original != null -> "給油を直す"
                    scan != null -> "読み取った内容を確認"
                    else -> "給油を記録"
                },
                onBack = leave, close = true,
            ) {
                if (original != null) {
                    RoundButton("この給油を削除する", { confirmDelete = true }) { Glyph(R.drawable.ic_trash) }
                } else {
                    RoundButton(if (scan == null) "レシートを撮る" else "レシートを撮り直す", { shooting = ScanTarget.RECEIPT }) { Glyph(R.drawable.ic_fuel_camera) }
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                scan?.let { Receipt(it, Modifier.padding(bottom = 10.dp).onGloballyPositioned { at -> places[Cell.PHOTO] = at.boundsInRoot() }) }
                Group {
                    DateLine("日付", date, data.today, doubt(Cell.DATE, date), field = Modifier.cell(Cell.DATE)) {
                        epochDay = it.toEpochDay()
                        doubts = doubts - Cell.DATE
                    }
                    InputLine(
                        "給油量", liters, { liters = decimals(it); doubts = doubts - Cell.LITERS }, "L", field = Modifier.cell(Cell.LITERS), keyboard = KeyboardType.Decimal,
                        warning = doubt(Cell.LITERS, cl), error = if (tried && cl == null) "数字で入れてください（例：34.6）" else null,
                    )
                    InputLine(
                        "単価", unit, { unit = decimals(it); doubts = doubts - Cell.UNIT }, "円/L", field = Modifier.cell(Cell.UNIT), keyboard = KeyboardType.Decimal,
                        placeholder = if (cl != null && typedYen != null) FuelMath.deciYen(cl, typedYen)?.let { Input.deciYenText(it) } ?: "" else "",
                        warning = doubt(Cell.UNIT, deci),
                    )
                    InputLine(
                        "金額", price, { price = digits(it); doubts = doubts - Cell.TOTAL }, "円", field = Modifier.cell(Cell.TOTAL),
                        placeholder = if (typedYen == null && yen != null) Fmt.km(yen) else "",
                        warning = doubt(Cell.TOTAL, yen) ?: if (doubts.isEmpty() && cl != null && deci != null && typedYen != null && scan?.result?.totalYen?.sure != true && !FuelMath.matches(cl, deci, typedYen)) {
                            "給油量 × 単価は ${Fmt.km(FuelMath.totalYen(cl, deci))} 円です。値引きがあれば、このままで構いません"
                        } else null,
                        error = if (tried && yen == null) "数字で入れてください（例：5,640）" else null,
                    )
                }
                Group(Modifier.padding(top = 14.dp)) {
                    InputLine(
                        "総走行距離", odo, { odo = digits(it); odoTouched = true; doubts = doubts - Cell.ODOMETER }, "km",
                        hint = when {
                            km != null && previous != null && !below -> "前回から ${Fmt.km(km - previous)} km" + if (!odoTouched && original == null && estimate?.estimated == true) "（推定の値）" else ""
                            previous != null -> "前回は ${Fmt.km(previous)} km です"
                            else -> "メーターの値を入れてください"
                        },
                        warning = when {
                            below -> "前回の ${Fmt.km(previous!!)} km より小さい値です。合っているか確かめてください"
                            Cell.ODOMETER in doubts -> "自信がありません。メーターと見比べてください"
                            behind -> "推定の ${Fmt.km(estimate!!.km)} km より小さい値です。合っているか確かめてください"
                            else -> null
                        },
                        error = if (tried && km == null) "数字で入れてください（例：48,746）" else null,
                        action = { RoundButton("メーターを撮る", { shooting = ScanTarget.METER }) { Glyph(R.drawable.ic_gauge) } },
                    )
                    SwitchLine("満タンにした", if (full) "前回の満タンからの燃費を出します" else "燃費は、次の満タンでまとめて出します", full) { full = it }
                    InputLine("メモ", memo, { memo = it }, "", keyboard = KeyboardType.Text, numeric = false, placeholder = "スタンドの名前など")
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp).semantics(mergeDescendants = true) { }) {
                    Text("この給油の燃費", Modifier.weight(1f).alignByBaseline(), style = textStyle(15), color = c.ink)
                    Text(economy?.let { Fmt.one(it) } ?: "--", Modifier.alignByBaseline(), style = numStyle(30), color = c.ink)
                    Text("km/L", Modifier.alignByBaseline().padding(start = 5.dp), style = numStyle(14), color = c.sub)
                }
            }
            PrimaryButton(
                if (original == null) "給油を保存する" else "保存する",
                {
                    tried = true
                    if (draft != null) {
                        onSave(draft, odoTouched || original == null && estimate?.estimated == false)
                        onClose()
                    }
                },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        scan?.let { Flight(it, places, root, landed) }
    }

    if (leaving) Ask("入力した内容を捨てますか", "この給油は、まだ保存していません。", "捨てる", "入力に戻る", { leaving = false }, onClose)
    if (confirmDelete && original != null) {
        Ask("この給油を削除しますか", "${Fmt.date(original.date)} の記録を削除します。元に戻せません。", "削除する", "残す", { confirmDelete = false }) {
            onDelete(original.id)
            onClose()
        }
    }
}

private fun Scan.reads(): List<Pair<Cell, Pair<TextLine, Boolean>>> = listOfNotNull(
    result.date?.let { r -> r.line?.let { Cell.DATE to (it to r.sure) } },
    result.centiliters?.let { r -> r.line?.let { Cell.LITERS to (it to r.sure) } },
    result.unitPriceDeciYen?.let { r -> r.line?.let { Cell.UNIT to (it to r.sure) } },
    result.totalYen?.let { r -> r.line?.let { Cell.TOTAL to (it to r.sure) } },
)

private fun Scan.crop(view: Size): Rect {
    val lines = reads().map { it.second.first }
    if (lines.isEmpty()) return Rect(0f, 0f, photo.width.toFloat(), photo.width * view.height / view.width)
    val pad = lines.maxOf { it.bottom - it.top } * 1.2f
    val box = Rect(lines.minOf { it.left } - pad, lines.minOf { it.top } - pad, lines.maxOf { it.right } + pad, lines.maxOf { it.bottom } + pad)
    val scale = minOf(view.width / box.width, view.height / box.height).coerceAtLeast(view.width / photo.width)
    val w = view.width / scale
    val h = view.height / scale
    val left = (box.center.x - w / 2).coerceIn(0f, maxOf(0f, photo.width - w))
    val top = (box.center.y - h / 2).coerceIn(0f, maxOf(0f, photo.height - h))
    return Rect(left, top, left + w, top + h)
}

private fun onPhoto(line: TextLine, crop: Rect, view: Rect): Rect {
    val k = view.width / crop.width
    return Rect(view.left + (line.left - crop.left) * k, view.top + (line.top - crop.top) * k, view.left + (line.right - crop.left) * k, view.top + (line.bottom - crop.top) * k)
}

@Composable
private fun Receipt(scan: Scan, modifier: Modifier) {
    val c = CarTheme.colors
    val image = remember(scan) { scan.photo.asImageBitmap() }
    val light = remember(scan) { Animatable(0f) }
    LaunchedEffect(scan) { light.animateTo(1f, tween(760, 120, CubicBezierEasing(0.4f, 0f, 0.4f, 1f))) }
    val count = scan.reads().size
    Canvas(
        modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF5C6876)).border(1.dp, c.edge, RoundedCornerShape(22.dp))
            .semantics { contentDescription = "撮ったレシート。$count か所を読み取りました" },
    ) {
        val crop = scan.crop(size)
        val k = size.width / crop.width
        drawImage(
            image, IntOffset.Zero, IntSize(image.width, image.height),
            IntOffset((-crop.left * k).toInt(), (-crop.top * k).toInt()), IntSize((image.width * k).toInt(), (image.height * k).toInt()), filterQuality = FilterQuality.Medium,
        )
        val y = size.height * (light.value * 1.3f - 0.1f)
        scan.reads().forEach { (_, read) ->
            val (line, sure) = read
            val box = onPhoto(line, crop, Rect(Offset.Zero, size)).inflate(3.dp.toPx())
            val shown = ((y - box.top) / box.height).coerceIn(0f, 1f)
            val round = CornerRadius(4.dp.toPx())
            if (sure) drawRoundRect(Color(0xFF1B57CC), box.topLeft, Size(box.width * shown, box.height), round, alpha = 0.24f)
            else drawRoundRect(Color(0xFFB85C00), box.topLeft, Size(box.width * shown, box.height), round, style = Stroke(2.dp.toPx()))
        }
        if (light.value < 1f) {
            val tall = 90.dp.toPx()
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.6f)), y - tall, y), Offset(0f, y - tall), Size(size.width, tall))
        }
    }
}

@Composable
private fun Flight(scan: Scan, places: Map<Cell, Rect>, root: Offset, landed: MutableMap<Cell, Boolean>) {
    val c = CarTheme.colors
    val reads = remember(scan) { scan.reads() }
    val image = remember(scan) { scan.photo.asImageBitmap() }
    val moves = remember(scan) { reads.map { Animatable(0f) } }
    LaunchedEffect(scan) {
        reads.forEach { landed[it.first] = false }
        delay(620)
        reads.forEachIndexed { i, (cell, _) ->
            launch {
                delay(i * 110L)
                moves[i].animateTo(1f, tween(560, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
                landed[cell] = true
            }
        }
    }
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val photo = places[Cell.PHOTO]?.translate(-root) ?: return@Canvas
        if (photo.isEmpty) return@Canvas
        val crop = scan.crop(photo.size)
        reads.forEachIndexed { i, (cell, read) ->
            val t = moves[i].value
            val goal = places[cell] ?: return@forEachIndexed
            if (t <= 0f || t >= 1f) return@forEachIndexed
            val from = onPhoto(read.first, crop, photo)
            val end = Offset(goal.right - root.x - 13.dp.toPx() * from.width / from.height, goal.center.y - root.y)
            val x = mix(from.center.x, end.x, t)
            val y = mix(from.center.y, end.y, t) - kotlin.math.sin(t * Math.PI).toFloat() * 14.dp.toPx()
            val h = mix(from.height, 26.dp.toPx(), t)
            val w = h * from.width / from.height
            val line = read.first
            val left = line.left.toInt().coerceIn(0, image.width - 1)
            val top = line.top.toInt().coerceIn(0, image.height - 1)
            val part = IntSize((line.right - line.left).toInt().coerceIn(1, image.width - left), (line.bottom - line.top).toInt().coerceIn(1, image.height - top))
            val fade = 1f - ((t - 0.75f) / 0.25f).coerceIn(0f, 1f)
            val edge = 3.dp.toPx()
            drawRoundRect(c.accent, Offset(x - w / 2 - edge, y - h / 2 - edge), Size(w + edge * 2, h + edge * 2), CornerRadius(6.dp.toPx()), alpha = fade)
            drawImage(image, IntOffset(left, top), part, IntOffset((x - w / 2).toInt(), (y - h / 2).toInt()), IntSize(w.toInt(), h.toInt()), alpha = fade, filterQuality = FilterQuality.Medium)
        }
    }
}

package io.github.kotaooka.carlog.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.data.drive.Trip
import io.github.kotaooka.carlog.domain.Due
import io.github.kotaooka.carlog.domain.FuelEconomy
import io.github.kotaooka.carlog.domain.Input
import io.github.kotaooka.carlog.domain.TripStats
import io.github.kotaooka.carlog.domain.TripTotal
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.clockText
import io.github.kotaooka.carlog.ui.dayOf
import io.github.kotaooka.carlog.ui.dayText
import io.github.kotaooka.carlog.ui.items.remainingText
import io.github.kotaooka.carlog.ui.kmText
import io.github.kotaooka.carlog.ui.minutesText
import io.github.kotaooka.carlog.ui.smooth
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle
import kotlinx.coroutines.delay
import java.time.ZoneId

private const val READY_MS = 500L
private val TABS = listOf("走行", "給油", "整備")

@Composable
internal fun HomePanel(
    data: AppData,
    dues: List<Due>,
    height: Dp,
    progress: () -> Float,
    isOpen: () -> Boolean,
    tab: Int,
    onTab: (Int) -> Unit,
    chosen: Long?,
    parked: Boolean,
    onTrip: (Long) -> Unit,
    onToggle: () -> Unit,
    onDrag: (Float) -> Unit,
    onRelease: suspend (Float) -> Unit,
    onGrabHeight: (Float) -> Unit,
    actions: HomeActions,
) {
    val c = CarTheme.colors
    val shown by remember { derivedStateOf { progress() > 0.05f } }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(READY_MS)
        ready = true
    }
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    val nested = remember {
        object : NestedScrollConnection {
            private var pulling = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!pulling || source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y < 0 && progress() >= 1f) {
                    pulling = false
                    return Offset.Zero
                }
                drag(available.y)
                return Offset(0f, available.y)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0 || source != NestedScrollSource.UserInput) return Offset.Zero
                pulling = true
                drag(available.y)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!pulling) return Velocity.Zero
                pulling = false
                release(available.y)
                return available
            }
        }
    }
    Column(Modifier.fillMaxWidth().height(height)) {
        Grip(isOpen, onToggle, onGrabHeight) {
            Box(Modifier.padding(top = 10.dp, bottom = 12.dp).align(Alignment.CenterHorizontally).size(44.dp, 5.dp).clip(CircleShape).background(c.track))
            Summary(data)
        }
        if (ready || shown) {
            Column(Modifier.weight(1f).placedWhile { shown }.graphicsLayer { alpha = smooth(0.05f, 0.5f, progress()) }.nestedScroll(nested)) {
                Row(Modifier.padding(horizontal = 12.dp).selectableGroup()) {
                    TABS.forEachIndexed { i, label -> PanelTab(label, i == tab) { onTab(i) } }
                }
                Crossfade(tab, animationSpec = tween(180), label = "tab") { current ->
                    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = bottom + 24.dp)) {
                        when (current) {
                            0 -> trips(data, if (parked) null else chosen, onTrip, actions)
                            1 -> fuels(data, actions)
                            else -> cares(data, dues, actions)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Grip(isOpen: () -> Boolean, onToggle: () -> Unit, onHeight: (Float) -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val open = isOpen()
    Column(
        Modifier.fillMaxWidth()
            .clickable(interactionSource = null, indication = null, onClickLabel = if (open) "記録を閉じる" else "記録を開く", role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = if (open) "開いています" else "閉じています" }
            .onSizeChanged { onHeight(it.height.toFloat()) }
            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
        content = content,
    )
}

@Composable
private fun Summary(data: AppData) {
    val zone = remember { ZoneId.systemDefault() }
    val week = TripStats.weekStart(data.today)
    val day = remember(data.summaries, data.today) { TripStats.between(data.summaries, data.today, data.today, zone) }
    val total = remember(data.summaries, data.today) { TripStats.between(data.summaries, week, data.today, zone) }
    val paid = data.fuel.filter { it.date in week..data.today }.sumOf { it.priceYen }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Total("今日の走行", day, if (day.count == 0) "まだ走っていません" else "${day.count}回、${minutesText(day.minutes)}", Modifier.weight(1f))
        Total("今週の走行", total, if (paid > 0) "${total.count}回、給油 ${Fmt.km(paid)}円" else "${total.count}回、${minutesText(total.minutes)}", Modifier.weight(1f))
    }
}

@Composable
private fun Total(label: String, total: TripTotal, detail: String, modifier: Modifier) {
    val c = CarTheme.colors
    Column(modifier) {
        Text(label, style = textStyle(14, FontWeight.Bold, 1.35f), color = c.ink)
        Row {
            Text(kmText(total.meters), Modifier.alignByBaseline(), style = numStyle(30), color = c.ink)
            Text("km", Modifier.alignByBaseline().padding(start = 4.dp), style = numStyle(16), color = c.ink)
        }
        Text(detail, style = textStyle(13, line = 1.35f), color = c.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PanelTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = CarTheme.colors
    val line by animateFloatAsState(if (selected) 1f else 0f, tween(170), label = "tab")
    Box(
        Modifier.widthIn(min = 72.dp).height(48.dp).clip(RoundedCornerShape(12.dp)).selectable(selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, style = textStyle(16, if (selected) FontWeight.Bold else FontWeight.Medium), color = if (selected) c.ink else c.sub,
            modifier = Modifier.padding(horizontal = 8.dp), maxLines = 1,
        )
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(40.dp, 3.dp).graphicsLayer { scaleX = line }.clip(CircleShape).background(c.ink))
    }
}

private fun LazyListScope.heading(key: String, text: String) = item(key = key, contentType = "heading") {
    Text(
        text, style = textStyle(13, FontWeight.Bold), color = CarTheme.colors.sub,
        modifier = Modifier.padding(start = 8.dp, top = 10.dp, bottom = 2.dp).semantics { heading() },
    )
}

private fun LazyListScope.empty(key: String, text: String) = item(key = key) {
    Text(text, style = textStyle(14, line = 1.6f), color = CarTheme.colors.sub, modifier = Modifier.padding(8.dp))
}

private fun LazyListScope.addRow(key: String, icon: Int, label: String, onClick: () -> Unit) = item(key = key, contentType = "add") {
    val c = CarTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon, 22.dp, c.accent)
        Text(label, style = textStyle(15, FontWeight.Bold), color = c.accent, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun Line(title: String, value: String, unit: String, detail: String, side: String, selected: Boolean, label: String, onClick: () -> Unit) {
    val c = CarTheme.colors
    val fill by animateFloatAsState(if (selected) (if (c.dark) 0.2f else 0.1f) else 0f, tween(150), label = "pick")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.accent.copy(alpha = fill))
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics(mergeDescendants = true) { if (selected) stateDescription = "地図に出しています" }
            .heightIn(min = 64.dp).padding(8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row {
            Text(
                title, Modifier.weight(1f).alignByBaseline(), style = textStyle(15, if (selected) FontWeight.Bold else FontWeight.Medium, 1.35f),
                color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(value, Modifier.alignByBaseline().padding(start = 12.dp), style = numStyle(20), color = c.ink)
            Text(unit, Modifier.alignByBaseline().padding(start = 3.dp), style = textStyle(14), color = c.ink)
        }
        Row {
            Text(detail, Modifier.weight(1f), style = textStyle(13, line = 1.3f), color = c.sub)
            Text(side, style = textStyle(13, line = 1.3f), color = c.sub)
        }
    }
}

fun tripTitle(trip: Trip): String {
    val from = trip.from?.name
    val to = trip.to?.name
    return when {
        from != null && from == to -> "${from}の周辺"
        from != null && to != null -> "${from}から$to"
        to != null -> "${to}まで"
        from != null -> "${from}から"
        else -> "${clockText(trip.startedAtMs)} の走行"
    }
}

private fun LazyListScope.trips(data: AppData, chosen: Long?, onTrip: (Long) -> Unit, actions: HomeActions) {
    if (data.trips.isEmpty()) {
        empty("none", "車と Bluetooth でつながると、走行を自動で記録します。設定で車を選んでください。")
        addRow("link", R.drawable.ic_car_bt, "車を選ぶ", actions.settings)
        addRow("start", R.drawable.ic_record, "今すぐ記録を始める", actions.startTrip)
        return
    }
    data.trips.groupBy { dayOf(it.startedAtMs) }.forEach { (day, list) ->
        heading("d$day", dayText(day, data.today))
        items(list, key = { it.id }, contentType = { "trip" }) { t ->
            val on = t.id == chosen
            Line(
                tripTitle(t), kmText(t.meters), "km", "${clockText(t.startedAtMs)} から ${clockText(t.endedAtMs)}",
                minutesText(((t.endedAtMs - t.startedAtMs) / 60_000).toInt()), on, if (on) "詳細を開く" else "地図に出す",
            ) { onTrip(t.id) }
        }
    }
    addRow("start", R.drawable.ic_record, "今すぐ記録を始める", actions.startTrip)
}

private fun LazyListScope.fuels(data: AppData, actions: HomeActions) {
    addRow("add", R.drawable.ic_fuel_camera, "給油を記録する", actions.scan)
    if (data.fuel.isEmpty()) {
        empty("none", "レシートを撮るだけで、量と金額を読み取ります。満タンの給油が 2 回たまると燃費が出ます。")
        return
    }
    val economy = FuelEconomy.segments(data.fuel).associate { it.endEntryId to it.kmPerL }
    val sorted = data.fuel.sortedWith(compareByDescending<FuelEntry> { it.date }.thenByDescending { it.odometerKm })
    sorted.groupBy { it.date.withDayOfMonth(1) }.forEach { (month, list) ->
        heading("m$month", "${month.year}年${month.monthValue}月")
        items(list, key = { it.id }, contentType = { "fuel" }) { e ->
            val unit = FuelEconomy.unitPrice(e.centiliters, e.priceYen)
            Line(
                e.memo.ifBlank { "給油" }, Fmt.km(e.priceYen), "円",
                "${Fmt.shortDate(e.date)}　${Input.litersText(e.centiliters)} L" + (unit?.let { "　${Fmt.whole(it)} 円/L" } ?: ""),
                economy[e.id]?.let { "${Fmt.one(it)} km/L" } ?: if (e.fullTank) "" else "途中まで", false, "給油の記録を開く",
            ) { actions.fuel(e.id) }
        }
    }
}

private fun LazyListScope.cares(data: AppData, dues: List<Due>, actions: HomeActions) {
    if (!data.intervalsReviewed) {
        item(key = "note") {
            val c = CarTheme.colors
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("間隔は目安の値です。車の取扱説明書に合わせて直してください", style = textStyle(13), color = c.sub, modifier = Modifier.weight(1f))
                TextButton(onClick = actions.items) { Text("確かめる", style = textStyle(14, FontWeight.Bold), color = c.accent) }
            }
        }
    }
    items(dues, key = { "i${it.item.id}" }, contentType = { "due" }) { due -> CareRow(due, { actions.care(due.item.id) }) }
    heading("done", "行った整備")
    if (data.records.isEmpty()) empty("none", "まだ整備の記録がありません。")
    val names = data.items.associate { it.id to it.name }
    val sorted = data.records.sortedWith(compareByDescending<MaintenanceRecord> { it.date }.thenByDescending { it.id })
    items(sorted, key = { "r${it.id}" }, contentType = { "record" }) { r ->
        Line(
            r.itemIds.mapNotNull { names[it] }.joinToString("・").ifEmpty { "整備" }, Fmt.km(r.costYen), "円",
            "${Fmt.date(r.date)}　${Fmt.km(r.odometerKm)} km", "", false, "整備の記録を開く",
        ) { actions.record(r.id) }
    }
}

@Composable
fun CareRow(due: Due, onClick: () -> Unit, modifier: Modifier = Modifier, label: String = "整備の画面を開く") {
    val c = CarTheme.colors
    val (prefix, value) = remainingText(due)
    val color = if (due.warn) c.warn else c.sub
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = label, onClick = onClick)
            .semantics(mergeDescendants = true) { if (due.warn) stateDescription = "まもなく" }
            .heightIn(min = 60.dp).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(if (due.warn) R.drawable.ic_warn else if (due.recorded) R.drawable.ic_ok else R.drawable.ic_none, 22.dp, color)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(Modifier.padding(bottom = 5.dp)) {
                Text(
                    due.item.name, Modifier.weight(1f).alignByBaseline(),
                    style = textStyle(15, if (due.warn) FontWeight.Bold else FontWeight.Medium, 1.35f), color = c.ink,
                )
                Text("$prefix $value".trim(), Modifier.alignByBaseline().padding(start = 8.dp), style = textStyle(15, line = 1.35f), color = if (due.recorded) c.ink else c.sub)
            }
            Meter((due.fraction ?: 0.0).toFloat(), color)
        }
    }
}

package io.github.kotaooka.carlog.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.Due
import io.github.kotaooka.carlog.domain.FuelEconomy
import io.github.kotaooka.carlog.domain.Insight
import io.github.kotaooka.carlog.domain.RangeEstimate
import io.github.kotaooka.carlog.drive.LiveTrip
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.RoundButton
import io.github.kotaooka.carlog.ui.items.remainingText
import io.github.kotaooka.carlog.ui.kmText
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle
import kotlin.math.abs

@Composable
fun Glyph(id: Int, size: Dp = 24.dp, tint: Color = CarTheme.colors.ink) {
    Icon(ImageVector.vectorResource(id), contentDescription = null, modifier = Modifier.size(size), tint = tint)
}

@Composable
internal fun HomeTop(data: AppData, live: LiveTrip?, alert: HomeAlert?, insight: Insight?, actions: HomeActions, modifier: Modifier) {
    val c = CarTheme.colors
    val odometer = data.odometer
    val shown by animateIntAsState(odometer?.km ?: 0, tween(900, easing = FastOutSlowInEasing), label = "odometer")
    val latest = remember(data.fuel) { FuelEconomy.segments(data.fuel).maxByOrNull { it.endDate }?.kmPerL }
    val average = remember(data.fuel) { FuelEconomy.averageKmPerL(data.fuel) }
    Column(modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                data.carName.ifBlank { "マイカー" }, style = textStyle(18, FontWeight.Bold), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            HomeMenu(actions)
        }
        Column(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "メーターの値を入れる", onClick = actions.meter).semantics(mergeDescendants = true) { },
        ) {
            if (odometer == null) {
                Text("総走行距離が未登録です", style = textStyle(20, FontWeight.Bold), color = c.ink, modifier = Modifier.padding(top = 4.dp))
                Text("メーターの値を入れると、整備の時期を出せます", style = textStyle(13), color = c.sub, modifier = Modifier.padding(vertical = 4.dp))
            } else {
                Row {
                    Text(Fmt.km(shown), Modifier.alignByBaseline(), style = numStyle(54), color = c.ink, maxLines = 1)
                    Text("km", Modifier.alignByBaseline().padding(start = 8.dp), style = numStyle(20), color = c.ink)
                    Text(if (odometer.estimated) "推定の総走行距離" else "総走行距離", Modifier.alignByBaseline().padding(start = 8.dp), style = textStyle(13), color = c.sub)
                }
                Row(Modifier.padding(top = 2.dp, bottom = 4.dp)) {
                    if (latest == null) {
                        Text("満タンの給油を 2 回記録すると、燃費が出ます", style = textStyle(13), color = c.sub)
                    } else {
                        Text("燃費", Modifier.alignByBaseline(), style = textStyle(14), color = c.sub)
                        Text(Fmt.one(latest), Modifier.alignByBaseline().padding(horizontal = 6.dp), style = numStyle(20), color = c.ink)
                        Text("km/L", Modifier.alignByBaseline(), style = numStyle(14), color = c.sub)
                        if (average != null) {
                            val gap = latest - average
                            Text(
                                if (abs(gap) < 0.05) "平均と同じ" else "平均より ${Fmt.one(abs(gap))} ${if (gap > 0) "良い" else "低い"}",
                                Modifier.alignByBaseline().padding(start = 12.dp), style = textStyle(14), color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = TextAutoSize.StepBased(8.sp, 14.sp, 0.5.sp),
                            )
                        }
                    }
                }
            }
        }
        if (alert != null) AlertLine(alert, Modifier.padding(top = 4.dp)) else if (insight != null && live == null) InsightLine(insight, { actions.insight(insight) }, Modifier.padding(top = 4.dp))
        AnimatedVisibility(live != null) {
            Row(
                Modifier.padding(top = 4.dp).clip(RoundedCornerShape(24.dp)).background(c.ink)
                    .clickable(role = Role.Button, onClickLabel = "記録を終える", onClick = actions.stopTrip)
                    .heightIn(min = 48.dp).padding(start = 14.dp, end = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(R.drawable.ic_record, 20.dp, c.bg)
                Text("記録中", style = textStyle(14, FontWeight.Bold), color = c.bg, modifier = Modifier.padding(start = 8.dp, end = 10.dp))
                Text(kmText(live?.meters ?: 0.0), style = numStyle(18), color = c.bg)
                Text("km", style = numStyle(13), color = c.bg, modifier = Modifier.padding(start = 3.dp, end = 16.dp))
                Text("終える", style = textStyle(14, FontWeight.Bold), color = c.bg)
            }
        }
    }
}

@Composable
internal fun PhotoInvite(onClick: () -> Unit, tall: Boolean, modifier: Modifier) {
    val c = CarTheme.colors
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).border(1.dp, c.edge, RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        if (tall) Glyph(R.drawable.ic_photo, 28.dp, c.sub)
        Text("自分の車の写真を入れる", style = textStyle(15, FontWeight.Bold), color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = if (tall) 8.dp else 0.dp))
    }
}

@Composable
private fun HomeMenu(actions: HomeActions) {
    val c = CarTheme.colors
    var open by remember { mutableStateOf(false) }
    Box {
        RoundButton("メニュー", { open = true }) { Glyph(R.drawable.ic_menu) }
        DropdownMenu(open, { open = false }, shape = RoundedCornerShape(18.dp), containerColor = c.raised, modifier = Modifier.widthIn(min = 208.dp)) {
            listOf(
                Triple(R.drawable.ic_chart, "グラフ", actions.charts),
                Triple(R.drawable.ic_map, "走った道", actions.roads),
                Triple(R.drawable.ic_wash, "洗車", actions.wash),
                Triple(R.drawable.ic_wrench, "整備の項目", actions.items),
                Triple(R.drawable.ic_gauge, "メーターの値を入れる", actions.meter),
                Triple(R.drawable.ic_sliders, "設定", actions.settings),
            ).forEach { (icon, label, go) ->
                DropdownMenuItem(
                    text = { Text(label, style = textStyle(15), color = c.ink) },
                    leadingIcon = { Glyph(icon, 22.dp, c.sub) },
                    onClick = {
                        open = false
                        go()
                    },
                )
            }
        }
    }
}

@Composable
internal fun HomeFoot(data: AppData, nearest: Due?, actions: HomeActions, onParking: () -> Unit, modifier: Modifier) {
    val c = CarTheme.colors
    val range = remember(data.tankLiters, data.fuel, data.odometer) { RangeEstimate.of(data.tankLiters, data.fuel, data.odometer?.km) }
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Reminder(nearest, actions)
        Column(
            Modifier.padding(top = 10.dp)
                .then(if (data.tankLiters == null) Modifier.clickable(onClickLabel = "設定を開く", onClick = actions.settings) else Modifier)
                .semantics(mergeDescendants = true) { },
        ) {
            if (range != null) {
                val shownKm by animateIntAsState(range.km, tween(1300, easing = FastOutSlowInEasing), label = "range")
                Row {
                    Text(Fmt.km(shownKm), Modifier.alignByBaseline(), style = numStyle(30), color = c.ink)
                    Text("km", Modifier.alignByBaseline().padding(start = 5.dp), style = numStyle(16), color = c.ink)
                    Text("走れる距離（推定）", Modifier.alignByBaseline().padding(start = 12.dp), style = textStyle(13), color = c.sub)
                }
            } else {
                Text("走れる距離", style = textStyle(14, FontWeight.Bold), color = c.ink)
                Text(
                    if (data.tankLiters == null) "設定でタンクの容量を入れると出ます" else "満タンの給油を 2 回記録すると出ます",
                    style = textStyle(13), color = c.sub,
                )
            }
            val f by animateFloatAsState((range?.fraction ?: 0.0).toFloat(), tween(1300, easing = FastOutSlowInEasing), label = "bar")
            Meter(f, c.accent, Modifier.padding(top = 6.dp), 4.dp)
        }
        Row(Modifier.fillMaxWidth().padding(top = 20.dp)) {
            Act("給油を撮る", R.drawable.ic_fuel_camera, true, actions.scan, Modifier.weight(1f))
            Act("整備を見る", R.drawable.ic_wrench, false, { actions.care(null) }, Modifier.weight(1f))
            Act("駐車位置", R.drawable.ic_parking, false, onParking, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Reminder(nearest: Due?, actions: HomeActions) {
    val c = CarTheme.colors
    val warn = nearest?.warn == true
    val left = nearest?.let { remainingText(it) }?.let { (prefix, value) -> "$prefix $value".trim() }
    val go = Modifier.clip(RoundedCornerShape(12.dp))
        .clickable(role = Role.Button, onClickLabel = "整備を見る") { if (nearest == null) actions.items() else actions.care(nearest.item.id) }
        .semantics(mergeDescendants = true) { if (warn) stateDescription = "まもなく" }
        .heightIn(min = 48.dp)
    Row(go.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Glyph(if (warn) R.drawable.ic_warn else R.drawable.ic_wrench, 24.dp, if (warn) c.warn else c.sub)
        Row(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(
                nearest?.item?.name ?: "整備の前回を入れると、時期を出します", Modifier.weight(1f, fill = false).alignByBaseline(),
                style = textStyle(15, FontWeight.Bold), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(11.sp, 15.sp, 0.5.sp),
            )
            if (left != null) Text(left, Modifier.alignByBaseline().padding(start = 6.dp), style = textStyle(15), color = c.ink, maxLines = 1)
        }
    }
}

@Composable
fun Meter(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 3.dp) {
    val c = CarTheme.colors
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(c.track).clearAndSetSemantics { }) {
        Box(
            Modifier.fillMaxWidth().fillMaxHeight()
                .graphicsLayer {
                    scaleX = fraction.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(color),
        )
    }
}

@Composable
private fun Act(label: String, icon: Int, main: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = CarTheme.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, tween(150), label = "press")
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).clickable(source, indication = null, role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .size(60.dp)
                .then(if (main) Modifier.shadow(10.dp, CircleShape, ambientColor = c.accent, spotColor = c.accent) else Modifier)
                .clip(CircleShape)
                .background(if (main) c.fill else c.raised)
                .then(if (main) Modifier else Modifier.border(1.dp, c.edge, CircleShape)),
            contentAlignment = Alignment.Center,
        ) { Glyph(icon, 28.dp, if (main) c.onFill else c.ink) }
        Text(label, style = textStyle(14, FontWeight.Bold, 1.25f), maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 14.sp, 0.5.sp), color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 7.dp))
    }
}

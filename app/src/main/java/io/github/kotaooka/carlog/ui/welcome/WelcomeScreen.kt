package io.github.kotaooka.carlog.ui.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.Input
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.StopEasing
import io.github.kotaooka.carlog.domain.CarPaint
import io.github.kotaooka.carlog.ui.car.CarStage
import io.github.kotaooka.carlog.ui.car.PaintSwatches
import io.github.kotaooka.carlog.ui.theme.LocalCarPaint
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.InputLine
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SwitchLine
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.settings.MAP_NOTE
import io.github.kotaooka.carlog.ui.settings.PLACE_NOTE
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle

private const val STEPS = 4

@Composable
fun WelcomeScreen(data: AppData, onPaint: (CarPaint) -> Unit, onCar: (name: String, km: Int?, tank: Int?) -> Unit, onMap: (map: Boolean, places: Boolean) -> Unit, onDone: (linkCar: Boolean) -> Unit) {
    val c = CarTheme.colors
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(data.carName) }
    var km by rememberSaveable { mutableStateOf("") }
    var tank by rememberSaveable { mutableStateOf(data.tankLiters?.toString() ?: "") }
    var map by rememberSaveable { mutableStateOf(true) }
    var places by rememberSaveable { mutableStateOf(true) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val kmValue = Input.wholeNumber(km)
    val tankValue = Input.wholeNumber(tank, 200)?.takeIf { it > 0 }
    val kmBad = km.isNotBlank() && kmValue == null
    val tankBad = tank.isNotBlank() && tankValue == null
    BackHandler(step > 0) { step-- }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).semantics { contentDescription = "$STEPS つのうち ${step + 1} つ目" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(STEPS) { i ->
                    val long by animateDpAsState(if (i == step) 26.dp else 8.dp, tween(260, easing = StopEasing), label = "step")
                    Box(Modifier.width(long).height(8.dp).clip(CircleShape).background(if (i == step) c.ink else c.track))
                }
            }
            if (step == 1) TextButton(onClick = { step++ }) { Text("飛ばす", style = textStyle(14, FontWeight.Bold), color = c.sub) }
        }
        AnimatedContent(
            step, Modifier.weight(1f),
            transitionSpec = {
                val way = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(420, easing = StopEasing)) { it / 6 * way } + fadeIn(tween(260, 60))) togetherWith fadeOut(tween(120))
            },
            label = "welcome",
        ) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                when (s) {
                    0 -> {
                        CarStage(LocalCarPaint.current, Modifier.fillMaxWidth().height(250.dp))
                        Title("乗れば残り、\n撮れば記録になる", "car-log は、車の走行・給油・整備を手間なく残すアプリです。")
                        Point(R.drawable.ic_map, "走行を自動で記録", "車の Bluetooth とつながっている間、距離と道を残します")
                        Point(R.drawable.ic_fuel_camera, "レシートを撮って給油を記録", "量と金額を読み取り、燃費を出します")
                        Point(R.drawable.ic_wrench, "整備の時期をお知らせ", "走った距離と日数から、次の時期を数えます")
                    }
                    1 -> {
                        Title("車のことを教えてください", "どれも後から変えられます。")
                        CarStage(LocalCarPaint.current, Modifier.fillMaxWidth().height(170.dp))
                        PaintSwatches(LocalCarPaint.current, onPaint, Modifier.padding(bottom = 8.dp))
                        Group {
                            InputLine("車の名前", name, { name = it.take(30) }, "", keyboard = KeyboardType.Text, numeric = false, placeholder = "例：マイカー")
                            InputLine(
                                "今の総走行距離", km, { km = it.filter { ch -> ch.isDigit() || ch == ',' } }, "km", placeholder = data.odometer?.let { Fmt.km(it.km) } ?: "",
                                hint = "メーターの ODO の値", error = if (tried && kmBad) "数字で入れてください（例：48,746）" else null,
                            )
                            InputLine("タンクの容量", tank, { tank = it.filter(Char::isDigit) }, "L", hint = "走れる距離の計算に使用", error = if (tried && tankBad) "1 から 200 までの数字で入れてください" else null)
                        }
                    }
                    2 -> {
                        Title("地図と地名を出しますか", "走った道を地図の上に出します。通信するので、出さないことも選べます。")
                        Group {
                            SwitchLine("地図を出す", MAP_NOTE, map) { map = it }
                            SwitchLine("地名を自動で出す", PLACE_NOTE, places) { places = it }
                        }
                        Text("通った道は端末の中だけに残し、Google のバックアップにも入れません。", style = textStyle(13, line = 1.65f), color = c.sub, modifier = Modifier.padding(vertical = 14.dp, horizontal = 4.dp))
                    }
                    else -> {
                        Title("車とつなぐ", "車の Bluetooth を選ぶと、次から乗るだけで記録が始まります。")
                        Point(R.drawable.ic_car_bt, "車を 1 回選ぶだけ", "ペアリングした機器の中から選びます")
                        Point(R.drawable.ic_parking, "位置は走行中だけ使います", "「常に許可」が要りますが、測るのは車とつながっている間だけです")
                        Point(R.drawable.ic_record, "Bluetooth の無い車でも", "記録の一覧の「今すぐ記録を始める」から、手で始められます")
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
            PrimaryButton(
                when (step) {
                    0 -> "はじめる"
                    STEPS - 1 -> "車を選ぶ"
                    else -> "次へ"
                },
                {
                    when (step) {
                        1 -> {
                            tried = true
                            if (!kmBad && !tankBad) {
                                onCar(name.trim(), kmValue, tankValue)
                                step++
                            }
                        }
                        2 -> {
                            onMap(map, places)
                            step++
                        }
                        STEPS - 1 -> onDone(true)
                        else -> step++
                    }
                },
                Modifier.fillMaxWidth(),
            )
            if (step == STEPS - 1) {
                TextButton(onClick = { onDone(false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("あとで選ぶ", style = textStyle(15, FontWeight.Bold), color = c.ink) }
            }
        }
    }
}

@Composable
private fun Title(title: String, text: String) {
    val c = CarTheme.colors
    Text(title, style = textStyle(28, FontWeight.Bold, 1.35f), color = c.ink, modifier = Modifier.padding(top = 20.dp).semantics { heading() })
    Text(text, style = textStyle(15, line = 1.7f), color = c.sub, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
}

@Composable
private fun Point(icon: Int, title: String, text: String) {
    val c = CarTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp).semantics(mergeDescendants = true) { }) {
        Glyph(icon, 28.dp, c.accent)
        Column(Modifier.padding(start = 18.dp)) {
            Text(title, style = textStyle(16, FontWeight.Bold), color = c.ink)
            Text(text, style = textStyle(14, line = 1.6f), color = c.sub)
        }
    }
}

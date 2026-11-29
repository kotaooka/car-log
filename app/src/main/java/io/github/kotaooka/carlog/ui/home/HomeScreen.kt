package io.github.kotaooka.carlog.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.domain.FuelEconomy
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.DisplayWindow
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.components.SegmentText
import io.github.kotaooka.carlog.ui.components.WindowLabel
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle

@Composable
fun HomeScreen(
    data: AppData,
    onAddFuel: () -> Unit,
    onAddMaintenance: () -> Unit,
    onSettings: () -> Unit,
    belowWindow: @Composable ColumnScope.() -> Unit = {},
) {
    val c = CarTheme.colors
    val segments = FuelEconomy.segments(data.fuel)
    val last = segments.lastOrNull()
    val prev = segments.getOrNull(segments.size - 2)
    val avg = FuelEconomy.averageKmPerL(data.fuel)
    val odo = (data.fuel.map { it.odometerKm } + data.records.map { it.odometerKm }).maxOrNull()

    Column(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(data.carName.ifBlank { "総走行距離" }.let { if (data.carName.isBlank()) it else "${data.carName}・総走行距離" }, style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(odo?.let { Fmt.km(it) } ?: "-", style = numStyle(32), color = c.ink)
                        Text(" km", color = c.sub, modifier = Modifier.padding(bottom = 6.dp))
                    }
                }
                IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, contentDescription = "設定", tint = c.sub) }
            }
            DisplayWindow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    WindowLabel("直近の燃費", Modifier.weight(1f))
                    if (last != null) WindowLabel("${Fmt.shortDate(last.endDate)} 満タン")
                }
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                    SegmentText(last?.let { Fmt.one(it.kmPerL) } ?: "--.-", 64)
                    WindowLabel("  km/L", Modifier.padding(bottom = 6.dp))
                }
                HorizontalDivider(color = c.seg.copy(alpha = 0.3f))
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                    WindowLabel("平均 ")
                    SegmentText(avg?.let { Fmt.one(it) } ?: "--.-", 20)
                    Spacer(Modifier.weight(1f))
                    WindowLabel("前回 ")
                    SegmentText(prev?.let { Fmt.one(it.kmPerL) } ?: "--.-", 20)
                }
                if (last == null) {
                    WindowLabel("満タンの給油を 2 回記録すると燃費が出ます", Modifier.padding(top = 8.dp))
                }
            }
            belowWindow()
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton("＋ 給油", onAddFuel, Modifier.weight(1f))
            SecondaryButton("＋ 整備", onAddMaintenance, Modifier.weight(1f))
        }
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, unit: String = "") {
    val c = CarTheme.colors
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.sub)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = numStyle(22), color = c.ink)
            if (unit.isNotEmpty()) Text(unit, style = MaterialTheme.typography.labelMedium, color = c.sub, modifier = Modifier.padding(bottom = 4.dp, start = 2.dp))
        }
    }
}

@Composable
fun Placeholder(text: String) {
    Box(Modifier.fillMaxSize().background(CarTheme.colors.bg), contentAlignment = Alignment.Center) {
        Text(text, color = CarTheme.colors.sub)
    }
}

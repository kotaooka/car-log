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
    onOpenItems: () -> Unit,
    onOpenItem: (Long) -> Unit,
    onReviewed: () -> Unit,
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
            val month = io.github.kotaooka.carlog.domain.CostSummary.monthly(data.fuel, data.records, java.time.YearMonth.from(data.today), 1).first()
            val perKm = FuelEconomy.fuelCostPerKm(data.fuel)
            val since = io.github.kotaooka.carlog.domain.CostSummary.daysSinceLastFuel(data.fuel, data.today)
            val stats: @Composable (Modifier) -> Unit = { m ->
                Stat("今月の費用", Fmt.yen(month.totalYen), m)
                Stat("1 km あたり", perKm?.let { Fmt.yen(it) } ?: "-", m, unit = if (perKm != null) "燃料" else "")
                Stat("前回の給油", since?.toString() ?: "-", m, unit = if (since != null) "日前" else "")
            }
            if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { stats(Modifier) }
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) { stats(Modifier.weight(1f)) }
            }
            if (!data.intervalsReviewed) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(c.dial, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                        .padding(16.dp),
                ) {
                    Text("整備の間隔を見直してください", style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Text(
                        "最初の間隔は、トヨタのガソリン車（ターボなし）の標準的な使い方の目安です。悪路や山道が多い使い方では短くなります。お乗りの車の取扱説明書や整備手帳に合わせて「整備項目」で直してください。",
                        style = MaterialTheme.typography.bodyMedium, color = c.sub, modifier = Modifier.padding(top = 4.dp),
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                        androidx.compose.material3.TextButton(onClick = onReviewed) { Text("あとで", color = c.sub) }
                        androidx.compose.material3.TextButton(onClick = { onReviewed(); onOpenItems() }) { Text("整備項目を開く", color = c.ink) }
                    }
                }
            }
            val dues = io.github.kotaooka.carlog.domain.MaintenanceDue.sortForHome(io.github.kotaooka.carlog.ui.items.dues(data)).take(4)
            io.github.kotaooka.carlog.ui.components.SectionTitle("次の整備", Modifier.padding(start = 20.dp, end = 8.dp, top = 16.dp)) {
                androidx.compose.material3.TextButton(onClick = onOpenItems) { Text("すべて見る", color = c.sub) }
            }
            if (dues.none { it.recorded }) {
                Text(
                    "まだ整備の記録がありません。「＋ 整備」で記録するか、「整備項目」で前回の実施日や次回を入れてください。",
                    style = MaterialTheme.typography.bodyMedium, color = c.sub, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            dues.filter { it.recorded }.forEach { due ->
                io.github.kotaooka.carlog.ui.items.DueBar(due, onClick = { onOpenItem(due.item.id) })
            }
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

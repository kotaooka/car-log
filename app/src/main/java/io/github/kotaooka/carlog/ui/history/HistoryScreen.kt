package io.github.kotaooka.carlog.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.domain.FuelEconomy
import io.github.kotaooka.carlog.domain.Input
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import java.time.LocalDate

private sealed interface Row {
    val key: String
    val date: LocalDate
    val order: Long
}

private data class FuelRow(override val key: String, override val date: LocalDate, override val order: Long, val id: Long, val liters: String, val yen: Int, val kmPerL: Double?, val full: Boolean) : Row
private data class MaintRow(override val key: String, override val date: LocalDate, override val order: Long, val id: Long, val names: String, val yen: Int) : Row

@Composable
fun HistoryScreen(data: AppData, onOpenFuel: (Long) -> Unit, onOpenMaintenance: (Long) -> Unit) {
    val c = CarTheme.colors
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val economy = FuelEconomy.segments(data.fuel).associate { it.endEntryId to it.kmPerL }
    val names = data.items.associate { it.id to it.name }
    val rows: List<Row> = buildList {
        if (filter != 2) data.fuel.forEach { addFuel(it.id, it.date, it.odometerKm, Input.litersText(it.centiliters), it.priceYen, economy[it.id], it.fullTank) }
        if (filter != 1) data.records.forEach { r ->
            add(MaintRow("m${r.id}", r.date, r.odometerKm.toLong(), r.id, r.itemIds.mapNotNull { names[it] }.joinToString("・").ifEmpty { "（項目なし）" }, r.costYen))
        }
    }.sortedWith(compareByDescending<Row> { it.date }.thenByDescending { it.order })

    Column(Modifier.fillMaxSize().background(c.bg)) {
        Text("履歴", style = MaterialTheme.typography.titleLarge, color = c.ink, modifier = Modifier.padding(start = 20.dp, top = 16.dp))
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("すべて", "給油", "整備").forEachIndexed { i, label ->
                FilterChip(
                    selected = filter == i,
                    onClick = { filter = i },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.ink, selectedLabelColor = c.bg, containerColor = c.dial, labelColor = c.ink),
                )
            }
        }
        if (rows.isEmpty()) {
            Text(
                "まだ記録がありません。ホームの「＋ 給油」「＋ 整備」から最初の記録を入れてください。",
                style = MaterialTheme.typography.bodyMedium, color = c.sub, modifier = Modifier.padding(20.dp),
            )
        }
        LazyColumn(Modifier.weight(1f)) {
            items(rows, key = { it.key }) { row ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .clickable { if (row is FuelRow) onOpenFuel(row.id) else if (row is MaintRow) onOpenMaintenance(row.id) }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(Fmt.shortDate(row.date), style = numStyle(16), color = c.ink, modifier = Modifier.width(56.dp))
                    when (row) {
                        is FuelRow -> {
                            Tag("給油", c.sub)
                            Text("${row.liters} L" + if (!row.full) "（途中）" else "", style = numStyle(16), color = c.ink, modifier = Modifier.weight(1f).padding(start = 8.dp))
                            Text(Fmt.yen(row.yen), style = numStyle(16), color = c.ink)
                            Text(row.kmPerL?.let { Fmt.one(it) } ?: "―", style = numStyle(16), color = if (row.kmPerL != null) c.ink else c.sub, modifier = Modifier.width(64.dp).padding(start = 12.dp))
                        }
                        is MaintRow -> {
                            Tag("整備", c.needle)
                            Text(row.names, style = MaterialTheme.typography.bodyMedium, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 8.dp))
                            Text(Fmt.yen(row.yen), style = numStyle(16), color = c.ink)
                            Text("", modifier = Modifier.width(64.dp))
                        }
                    }
                }
                HorizontalDivider(color = c.track, modifier = Modifier.padding(horizontal = 20.dp))
            }
        }
    }
}

private fun MutableList<Row>.addFuel(id: Long, date: LocalDate, odo: Int, liters: String, yen: Int, kmPerL: Double?, full: Boolean) {
    add(FuelRow("f$id", date, odo.toLong(), id, liters, yen, kmPerL, full))
}

@Composable
private fun Tag(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = Modifier.border(1.dp, color, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

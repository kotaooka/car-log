package io.github.kotaooka.carlog.ui.items

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.theme.CarTheme

@Composable
fun ItemsScreen(data: AppData, onOpen: (Long) -> Unit, onAdd: () -> Unit) {
    val c = CarTheme.colors
    val list = dues(data)
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Text("整備項目", style = MaterialTheme.typography.titleLarge, color = c.ink, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
        Text("押すと間隔・前回・次回を直せます", style = MaterialTheme.typography.labelMedium, color = c.sub, modifier = Modifier.padding(horizontal = 20.dp))
        LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
            items(list, key = { it.item.id }) { due ->
                Column(Modifier.fillMaxWidth()) {
                    DueBar(due, onClick = { onOpen(due.item.id) })
                    Text(
                        detailText(due),
                        style = MaterialTheme.typography.labelMedium,
                        color = c.sub,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                    )
                    HorizontalDivider(color = c.track, modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            SecondaryButton("＋ 項目を追加", onAdd, Modifier.fillMaxWidth())
        }
    }
}

private fun detailText(due: io.github.kotaooka.carlog.domain.Due): String {
    val i = due.item
    val interval = listOfNotNull(i.intervalKm?.let { "${Fmt.km(it)} km" }, i.intervalMonths?.let { "${it} か月" })
        .joinToString(" または ").let { if (it.isEmpty()) "間隔なし" else "${it}ごと" }
    val next = listOfNotNull(due.nextDate?.let { Fmt.date(it) }, due.nextKm?.let { "${Fmt.km(it)} km" }).joinToString("・")
    val last = due.lastDate?.let { "前回 ${Fmt.date(it)}" } ?: "前回 未記録"
    return buildString {
        append(interval)
        append("　")
        append(last)
        if (next.isNotEmpty()) append("　次回 ").append(next)
        if (due.overridden) append("（直接入力）")
    }
}

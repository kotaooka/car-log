package io.github.kotaooka.carlog.ui.wash

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.WashStatus
import io.github.kotaooka.carlog.domain.model.WashRecord
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.Heading
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.home.Meter
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle

fun placeText(atShop: Boolean?): String? = when (atShop) {
    true -> "お店で"
    false -> "自分で"
    null -> null
}

@Composable
fun WashScreen(data: AppData, onRecord: () -> Unit, onOpen: (Long) -> Unit, onKind: (Long) -> Unit, onAddKind: () -> Unit, onBack: () -> Unit) {
    val c = CarTheme.colors
    val list = remember(data.wash, data.today) { WashStatus.of(data.wash.kinds, data.wash.records, data.today) }
    val names = remember(data.wash) { data.wash.kinds.associate { it.id to it.name } }
    val sorted = remember(data.wash) { data.wash.records.sortedWith(compareByDescending<WashRecord> { it.date }.thenByDescending { it.id }) }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        TopBar("洗車", onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            item(key = "kinds") {
                Group {
                    list.forEach { s -> KindRow(s) { onKind(s.kind.id) } }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onAddKind).heightIn(min = 56.dp).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(R.drawable.ic_pick, 22.dp, c.accent)
                        Text("種類を足す", style = textStyle(15, FontWeight.Bold), color = c.accent, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
            item(key = "heading") { Heading("履歴") }
            if (sorted.isEmpty()) {
                item(key = "none") {
                    Text("まだ記録がありません。洗車やワックスをした日に「記録する」を押すと、種類ごとに前回からの日数が出ます。", style = textStyle(14, line = 1.6f), color = c.sub, modifier = Modifier.padding(horizontal = 8.dp))
                }
            }
            items(sorted, key = { it.id }) { r ->
                History(r, r.kindIds.let { ids -> data.wash.kinds.filter { it.id in ids } }.joinToString("・") { names.getValue(it.id) }) { onOpen(r.id) }
            }
        }
        PrimaryButton("記録する", onRecord, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp))
    }
}

@Composable
private fun KindRow(s: WashStatus, onClick: () -> Unit) {
    val c = CarTheme.colors
    val elapsed = s.elapsed
    val under = listOfNotNull(s.last?.let { "前回 ${Fmt.date(it)}" }, s.kind.intervalMonths?.let { "$it か月ごと" })
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "名前とお知らせを直す", role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { }.heightIn(min = 72.dp).padding(horizontal = 4.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(s.kind.name, style = textStyle(16, FontWeight.Bold, 1.35f), color = c.ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { under.forEach { Text(it, style = textStyle(13, line = 1.35f), color = c.sub) } }
            }
            if (elapsed == null) {
                Text("まだ", style = textStyle(15), color = c.sub)
            } else {
                Row {
                    val (value, unit) = elapsed
                    Text(value, Modifier.alignByBaseline(), style = if (unit.isEmpty()) textStyle(22, FontWeight.Bold) else numStyle(32), color = c.ink)
                    if (unit.isNotEmpty()) Text(unit, Modifier.alignByBaseline().padding(start = 4.dp), style = textStyle(14), color = c.ink)
                }
            }
            Box(Modifier.padding(start = 10.dp)) { Glyph(R.drawable.ic_go, 18.dp, c.lead) }
        }
        s.fraction?.let { Meter(it, if (s.soon) c.warn else c.accent, Modifier.padding(top = 8.dp)) }
        s.note?.let {
            Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (s.soon) Box(Modifier.padding(end = 6.dp)) { Glyph(R.drawable.ic_warn, 16.dp, c.warn) }
                Text(it, style = textStyle(13, if (s.soon) FontWeight.Bold else FontWeight.Medium, 1.35f), color = if (s.soon) c.ink else c.sub)
            }
        }
    }
    HorizontalDivider(color = c.track)
}

@Composable
private fun History(r: WashRecord, title: String, onClick: () -> Unit) {
    val c = CarTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "洗車の記録を開く", onClick = onClick)
            .semantics(mergeDescendants = true) { }.heightIn(min = 64.dp).padding(8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row {
            Text(title.ifEmpty { "種類なし" }, Modifier.weight(1f).alignByBaseline(), style = textStyle(15, line = 1.35f), color = if (title.isEmpty()) c.sub else c.ink)
            if (r.costYen > 0) {
                Text(Fmt.km(r.costYen), Modifier.alignByBaseline().padding(start = 12.dp), style = numStyle(20), color = c.ink)
                Text("円", Modifier.alignByBaseline().padding(start = 3.dp), style = textStyle(14), color = c.ink)
            }
        }
        Text(listOfNotNull(Fmt.date(r.date), placeText(r.atShop)).joinToString("　"), style = textStyle(13, line = 1.3f), color = c.sub)
        if (r.memo.isNotEmpty()) Text(r.memo, style = textStyle(13, line = 1.35f), color = c.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

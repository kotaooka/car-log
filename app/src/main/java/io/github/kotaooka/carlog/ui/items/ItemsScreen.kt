package io.github.kotaooka.carlog.ui.items

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.CarPart
import io.github.kotaooka.carlog.domain.Due
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.LinkLine
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle

@Composable
fun ItemsScreen(data: AppData, onOpen: (Long) -> Unit, onAdd: () -> Unit, onReviewed: () -> Unit, onBack: () -> Unit) {
    val c = CarTheme.colors
    val list = remember(data) { dues(data) }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        TopBar("整備の項目", onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp)) {
            if (!data.intervalsReviewed) {
                item(key = "note") {
                    Column(Modifier.padding(bottom = 14.dp)) {
                        Text(
                            "はじめの間隔は、ガソリン車の一般的な目安です。車の取扱説明書やメンテナンスノートに合わせて直してください。",
                            style = textStyle(14, line = 1.6f), color = c.ink, modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
                        )
                        SecondaryButton("確かめました", onReviewed, Modifier.fillMaxWidth())
                    }
                }
            }
            item(key = "list") {
                Group {
                    list.forEach { due ->
                        LinkLine(if (CarPart.of(due.item.name) != null) R.drawable.ic_wrench else R.drawable.ic_info, due.item.name, detail(due)) { onOpen(due.item.id) }
                    }
                }
            }
        }
        PrimaryButton("項目を足す", onAdd, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp))
    }
}

private fun detail(due: Due): String {
    val i = due.item
    val interval = listOfNotNull(i.intervalKm?.let { "${Fmt.km(it)} km" }, i.intervalMonths?.let { "$it か月" }).joinToString(" または ")
    val next = listOfNotNull(due.nextDate?.let { Fmt.date(it) }, due.nextKm?.let { "${Fmt.km(it)} km" }).joinToString(" か ")
    return (if (interval.isEmpty()) "間隔なし" else "$interval ごと") + "\n" +
        if (next.isEmpty()) "前回が未記録です" else "次回 $next" + if (due.overridden) "（直接入力）" else ""
}

package io.github.kotaooka.carlog.ui.items

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.domain.Due
import io.github.kotaooka.carlog.domain.MaintenanceDue
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import kotlin.math.abs

fun currentKm(data: AppData): Int? =
    (data.fuel.map { it.odometerKm } + data.records.map { it.odometerKm }).maxOrNull()

fun dues(data: AppData): List<Due> {
    val km = currentKm(data)
    return data.items.map { MaintenanceDue.compute(it, data.records, data.today, km) }
}

fun daysText(days: Long): String {
    val d = abs(days)
    return if (d >= 180) "${d / 30}か月" else "${d}日"
}

fun remainingText(due: Due): Pair<String, String> {
    if (!due.recorded) return "" to "未記録"
    return if (due.kmIsCloser && due.remainingKm != null) {
        val km = due.remainingKm
        if (km < 0) "超過" to "${Fmt.km(-km)}km" else "あと" to "${Fmt.km(km)}km"
    } else {
        val days = due.remainingDays ?: return "" to "-"
        when {
            days < 0 -> "期限切れ" to daysText(days)
            days == 0L -> "" to "今日"
            else -> "あと" to daysText(days)
        }
    }
}

@Composable
fun DueBar(due: Due, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = CarTheme.colors
    val (prefix, value) = remainingText(due)
    val color = if (due.warn) c.warn else c.ink
    val desc = "${due.item.name}、${prefix}${value}" + if (due.warn) "、まもなく" else ""
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .semantics(mergeDescendants = true) { contentDescription = desc }
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text((if (due.warn) "! " else "") + due.item.name, style = MaterialTheme.typography.bodyMedium, color = if (due.warn) c.warn else c.ink, modifier = Modifier.weight(1f))
                Text("$prefix $value", style = numStyle(17), color = if (due.recorded) color else c.sub)
            }
            Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(c.track)) {
                val f = (due.fraction ?: 0.0).coerceIn(0.0, 1.0).toFloat()
                if (due.recorded) Box(Modifier.fillMaxHeight().fillMaxWidth(maxOf(f, 0.03f)).background(color))
            }
        }
        return
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = desc }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            (if (due.warn) "! " else "") + due.item.name,
            modifier = Modifier.width(120.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (due.warn) c.warn else c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(c.track)) {
            val f = (due.fraction ?: 0.0).coerceIn(0.0, 1.0).toFloat()
            if (due.recorded) Box(Modifier.fillMaxHeight().fillMaxWidth(maxOf(f, 0.03f)).background(color))
        }
        Row(Modifier.width(112.dp), verticalAlignment = Alignment.Bottom) {
            Text(prefix, style = MaterialTheme.typography.labelMedium, color = if (due.warn) c.warn else c.sub, modifier = Modifier.weight(1f).padding(bottom = 2.dp), textAlign = TextAlign.End)
            Text(value, style = numStyle(17), color = if (due.recorded) color else c.sub, modifier = Modifier.padding(start = 3.dp))
        }
    }
}

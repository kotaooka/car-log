package io.github.kotaooka.carlog.ui.home

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.CostSummary
import io.github.kotaooka.carlog.domain.Insight
import io.github.kotaooka.carlog.domain.InsightFacts
import io.github.kotaooka.carlog.domain.InsightKind
import io.github.kotaooka.carlog.domain.Insights
import io.github.kotaooka.carlog.domain.RangeEstimate
import io.github.kotaooka.carlog.domain.TripStats
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.items.dues
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle
import java.time.YearMonth
import java.time.ZoneId

fun insights(data: AppData): List<Insight> {
    val last = YearMonth.from(data.today).minusMonths(1)
    return Insights.of(
        InsightFacts(
            data.today, data.fuel, dues(data), data.odometer, data.readings.maxWithOrNull(compareBy({ it.atMs }, { it.km }))?.km,
            RangeEstimate.of(data.tankLiters, data.fuel, data.odometer?.km), data.kmPerDay,
            CostSummary.monthly(data.fuel, data.records, last, 1, data.wash.records).single(),
            TripStats.monthlyKm(data.summaries, last, ZoneId.systemDefault(), 1).single().second,
        ),
    )
}

fun iconOf(kind: InsightKind): Int = when (kind) {
    InsightKind.REFUEL -> R.drawable.ic_fuel_camera
    InsightKind.CARE_SOON -> R.drawable.ic_wrench
    InsightKind.METER -> R.drawable.ic_gauge
    InsightKind.ECONOMY_DROP, InsightKind.ECONOMY_BEST, InsightKind.MONTH -> R.drawable.ic_chart
    InsightKind.MILESTONE -> R.drawable.ic_ok
}

class HomeAlert(val title: String, val open: () -> Unit)

@Composable
internal fun AlertLine(alert: HomeAlert, modifier: Modifier = Modifier) {
    val c = CarTheme.colors
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.5.dp, c.warn, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = "直し方を見る", onClick = alert.open).heightIn(min = 48.dp).padding(start = 12.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(R.drawable.ic_warn, 20.dp, c.warn)
        Text(alert.title, style = textStyle(13, FontWeight.Bold), color = c.ink, modifier = Modifier.weight(1f, fill = false).padding(horizontal = 9.dp))
        Glyph(R.drawable.ic_go, 16.dp, c.sub)
    }
}

@Composable
internal fun InsightLine(insight: Insight, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = CarTheme.colors
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(c.accent.copy(alpha = if (c.dark) 0.2f else 0.1f).compositeOver(c.bg))
            .clickable(role = Role.Button, onClickLabel = "詳しく見る", onClick = onClick).heightIn(min = 48.dp).padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(iconOf(insight.kind), 20.dp, c.accent)
        Text(insight.title, style = textStyle(13, FontWeight.Bold), color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).padding(horizontal = 9.dp))
        Glyph(R.drawable.ic_go, 16.dp, c.sub)
    }
}

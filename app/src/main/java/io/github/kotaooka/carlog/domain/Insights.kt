package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.FuelEntry
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

enum class InsightKind { REFUEL, ECONOMY_DROP, CARE_SOON, METER, ECONOMY_BEST, MILESTONE, MONTH }

data class Insight(val kind: InsightKind, val key: String, val title: String, val detail: String, val itemId: Long? = null)

data class InsightFacts(
    val today: LocalDate,
    val fuel: List<FuelEntry>,
    val dues: List<Due>,
    val odometer: Odometer?,
    val lastReadingKm: Int?,
    val range: Range?,
    val kmPerDay: Double?,
    val lastMonth: MonthCost?,
    val lastMonthKm: Double,
)

object Insights {
    const val LOW_FUEL = 0.15
    const val DROP = 0.15
    const val DROP_BASE = 3
    const val BEST_OF = 5
    const val SOON_DAYS = 30L
    const val METER_KM = 1_500
    const val MILESTONE_KM = 10_000
    const val MILESTONE_NEAR = 100
    const val MONTH_DAYS = 7

    fun of(f: InsightFacts): List<Insight> =
        listOfNotNull(refuel(f), economyDrop(f), careSoon(f), meter(f), economyBest(f), milestone(f), month(f)).sortedBy { it.kind }

    private fun number(v: Int) = String.format(Locale.JAPAN, "%,d", v)

    private fun refuel(f: InsightFacts): Insight? {
        val range = f.range ?: return null
        if (range.fraction > LOW_FUEL) return null
        val last = FuelEconomy.sorted(f.fuel).lastOrNull()?.id
        return Insight(InsightKind.REFUEL, "refuel:$last", "あと約 ${number(range.km)} km で燃料が無くなりそうです", "タンクの容量と平均の燃費からの推定です。車の燃料計も確かめてください")
    }

    private fun economyDrop(f: InsightFacts): Insight? {
        val segments = FuelEconomy.segments(f.fuel)
        val recent = segments.takeLast(2)
        val last = recent.lastOrNull() ?: return null
        val base = segments.dropLast(2).filter { ChronoUnit.DAYS.between(it.endDate, last.endDate) <= 365 }
        if (base.size < DROP_BASE) return null
        fun economy(s: List<FuelSegment>) = s.sumOf { it.distanceKm } * 100.0 / s.sumOf { it.centiliters }
        val drop = 1 - economy(recent) / economy(base)
        if (drop < DROP) return null
        return Insight(
            InsightKind.ECONOMY_DROP, "economy:${last.endEntryId}", "直近 2 回の燃費が、いつもより ${(drop * 100).roundToInt()}% 低めです",
            "冬の暖機や短い距離の運転、エアコンでも下がります。続くようなら、タイヤの空気圧とエアクリーナーを確かめてください",
        )
    }

    private fun careSoon(f: InsightFacts): Insight? {
        val (due, date) = f.dues.filter { !it.warn && !it.overdue }
            .mapNotNull { due -> Forecast.dateOf(due, f.kmPerDay, f.today)?.let { due to it } }
            .minByOrNull { it.second } ?: return null
        if (ChronoUnit.DAYS.between(f.today, date) > SOON_DAYS) return null
        return Insight(
            InsightKind.CARE_SOON, "care:${due.item.id}:${due.nextKm}", "${due.item.name}は ${Forecast.text(date, f.today)}ごろに時期が来そうです",
            "残り ${number(due.remainingKm ?: 0)} km を、最近の 1 日あたり約 ${number((f.kmPerDay ?: 0.0).roundToInt())} km で割った見込みです", due.item.id,
        )
    }

    private fun meter(f: InsightFacts): Insight? {
        val now = f.odometer ?: return null
        val last = f.lastReadingKm ?: return null
        if (!now.estimated || now.km - last < METER_KM) return null
        return Insight(
            InsightKind.METER, "meter:$last", "メーターの値を入れ直すと、推定が正確になります",
            "最後に入れた ${number(last)} km から、走行の記録だけで ${number(now.km - last)} km 進めています",
        )
    }

    private fun economyBest(f: InsightFacts): Insight? {
        val segments = FuelEconomy.segments(f.fuel)
        val last = segments.lastOrNull() ?: return null
        if (segments.size < BEST_OF || segments.dropLast(1).any { it.kmPerL >= last.kmPerL }) return null
        return Insight(
            InsightKind.ECONOMY_BEST, "best:${last.endEntryId}", "燃費が、これまでで一番の ${String.format(Locale.JAPAN, "%.1f", last.kmPerL)} km/L でした",
            "${segments.size} 回の記録の中で一番です",
        )
    }

    private fun milestone(f: InsightFacts): Insight? {
        val km = f.odometer?.km ?: return null
        val mark = (km + MILESTONE_NEAR) / MILESTONE_KM * MILESTONE_KM
        if (mark == 0 || km - mark > MILESTONE_NEAR) return null
        val note = if (f.odometer.estimated) "推定の総走行距離で数えています" else "総走行距離で数えています"
        return if (km < mark) {
            Insight(InsightKind.MILESTONE, "near:$mark", "あと ${number(mark - km)} km で ${number(mark)} km です", note)
        } else {
            Insight(InsightKind.MILESTONE, "mark:$mark", "${number(mark)} km を走りました", note)
        }
    }

    private fun month(f: InsightFacts): Insight? {
        val m = f.lastMonth ?: return null
        if (f.today.dayOfMonth > MONTH_DAYS) return null
        val km = f.lastMonthKm.roundToInt()
        val name = "${m.month.monthValue}月"
        val title = when {
            km > 0 && m.totalYen > 0 -> "${name}は ${number(km)} km 走り、${number(m.totalYen)} 円かかりました"
            km > 0 -> "${name}は ${number(km)} km 走りました"
            m.totalYen > 0 -> "${name}の費用は ${number(m.totalYen)} 円でした"
            else -> return null
        }
        return Insight(InsightKind.MONTH, "month:${m.month}", title, "燃料 ${number(m.fuelYen)} 円、整備・洗車 ${number(m.maintenanceYen)} 円。距離は記録した走行の合計です")
    }
}

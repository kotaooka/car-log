package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.MaintenanceItem

object DefaultItems {
    private data class Preset(val name: String, val km: Int?, val months: Int?)

    private val presets = listOf(
        Preset("エンジンオイル", 15_000, 12),
        Preset("オイルフィルター", 15_000, null),
        Preset("ブレーキ液", null, 24),
        Preset("エアコンフィルター", 15_000, null),
        Preset("エアクリーナー", 50_000, null),
        Preset("エンジン冷却水", 160_000, 84),
        Preset("バッテリー", null, 24),
        Preset("ワイパーブレード", null, 12),
        Preset("タイヤ", 40_000, 48),
        Preset("タイヤ空気圧", null, 1),
        Preset("法定 1 年点検", null, 12),
        Preset("車検", null, 24),
    )

    fun items(): List<MaintenanceItem> = presets.mapIndexed { i, p ->
        MaintenanceItem(
            id = 0, name = p.name, intervalKm = p.km, intervalMonths = p.months,
            baseDate = null, baseKm = null, overrideDate = null, overrideKm = null, overrideSetOn = null,
            sortOrder = i,
        )
    }
}

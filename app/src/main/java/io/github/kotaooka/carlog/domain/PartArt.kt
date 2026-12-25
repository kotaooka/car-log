package io.github.kotaooka.carlog.domain

enum class PartArt {
    TIRE, PRESSURE, BRAKE, BRAKE_FLUID, BATTERY, WIPER, WASHER, CABIN_FILTER, AIR_FILTER, OIL_FILTER, OIL, COOLANT, PLUG, BELT, TOOL;

    companion object {
        private val filter = listOf("フィルター", "フィルタ", "エレメント", "クリーナー")

        fun of(name: String): PartArt {
            fun has(vararg words: String) = words.any { it in name }
            val filtered = filter.any { it in name }
            return when {
                has("空気圧") -> PRESSURE
                has("ブレーキ") -> if (has("液", "フルード", "オイル")) BRAKE_FLUID else BRAKE
                has("タイヤ", "ホイール") -> TIRE
                has("バッテリー") -> BATTERY
                has("ウォッシャー") -> WASHER
                has("ワイパー") -> WIPER
                filtered && has("エアコン", "キャビン", "室内") -> CABIN_FILTER
                filtered && has("オイル") -> OIL_FILTER
                filtered && has("エア") -> AIR_FILTER
                has("オイル") -> OIL
                has("冷却水", "クーラント", "ラジエーター液") -> COOLANT
                has("シートベルト", "ドレン") -> TOOL
                has("プラグ") -> PLUG
                has("ベルト") -> BELT
                else -> TOOL
            }
        }
    }
}

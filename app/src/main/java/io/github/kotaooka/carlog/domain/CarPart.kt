package io.github.kotaooka.carlog.domain

enum class CarPart(private val words: List<String>) {
    CABIN(listOf("エアコン", "キャビン", "室内", "シート")),
    BATTERY(listOf("バッテリー")),
    WIPER(listOf("ワイパー", "ウォッシャー", "ウインドウ", "ガラス")),
    TIRE(listOf("タイヤ", "ブレーキ", "ホイール", "空気圧")),
    ENGINE(listOf("エンジン", "オイル", "エアクリーナー", "エアフィルター", "冷却水", "クーラント", "プラグ", "ベルト", "ラジエーター")),
    ;

    companion object {
        fun of(name: String): CarPart? = entries.firstOrNull { part -> part.words.any { it in name } }
    }
}

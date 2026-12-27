package io.github.kotaooka.carlog.domain

enum class AppColor(val id: String, val label: String) {
    BLUE("blue", "ブルー"),
    NAVY("navy", "ネイビー"),
    GREEN("green", "グリーン"),
    BROWN("brown", "ブラウン"),
    RED("red", "レッド"),
    YELLOW("yellow", "イエロー"),
    ;

    companion object {
        val DEFAULT = BLUE
        private val PLAIN = setOf("white", "silver", "gray", "black")

        fun of(id: String?): AppColor? = if (id in PLAIN) BLUE else entries.firstOrNull { it.id == id }
    }
}

package io.github.kotaooka.carlog.domain

data class Rgb(val r: Float, val g: Float, val b: Float)

enum class CarPaint(val id: String, val label: String, val light: Rgb, val dark: Rgb) {
    WHITE("white", "ホワイト", Rgb(1.24f, 1.25f, 1.27f), Rgb(1.05f, 1.06f, 1.08f)),
    SILVER("silver", "シルバー", Rgb(0.8f, 0.83f, 0.86f), Rgb(0.6f, 0.63f, 0.66f)),
    GRAY("gray", "グレー", Rgb(0.27f, 0.3f, 0.33f), Rgb(0.26f, 0.29f, 0.32f)),
    BLACK("black", "ブラック", Rgb(0.03f, 0.035f, 0.045f), Rgb(0.03f, 0.04f, 0.05f)),
    NAVY("navy", "ネイビー", Rgb(0.04f, 0.13f, 0.36f), Rgb(0.02f, 0.12f, 0.36f)),
    BLUE("blue", "ブルー", Rgb(0.03f, 0.31f, 0.8f), Rgb(0f, 0.27f, 0.72f)),
    GREEN("green", "グリーン", Rgb(0.03f, 0.36f, 0.22f), Rgb(0f, 0.31f, 0.18f)),
    BROWN("brown", "ブラウン", Rgb(0.46f, 0.29f, 0.19f), Rgb(0.42f, 0.25f, 0.15f)),
    RED("red", "レッド", Rgb(0.82f, 0.04f, 0.06f), Rgb(0.72f, 0f, 0.02f)),
    YELLOW("yellow", "イエロー", Rgb(1.14f, 0.85f, 0.08f), Rgb(1.1f, 0.76f, 0.04f)),
    ;

    companion object {
        val DEFAULT = BLUE

        fun of(id: String?): CarPaint? = entries.firstOrNull { it.id == id }
    }
}

object PaintMix {
    fun blend(base: IntArray, glow: IntArray, paint: Rgb) {
        val r = (paint.r * 256).toInt()
        val g = (paint.g * 256).toInt()
        val b = (paint.b * 256).toInt()
        for (i in base.indices) {
            val light = glow[i] and 0xFF
            if (light == 0) continue
            val p = base[i]
            val a = p ushr 24
            base[i] = (a shl 24) or
                (minOf(a, (p ushr 16 and 0xFF) + (light * b shr 8)) shl 16) or
                (minOf(a, (p ushr 8 and 0xFF) + (light * g shr 8)) shl 8) or
                minOf(a, (p and 0xFF) + (light * r shr 8))
        }
    }
}

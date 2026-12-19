package io.github.kotaooka.carlog.domain.receipt

import kotlin.random.Random

private const val PAPER_WIDTH = 640f
private const val CHAR_WIDTH = 18f
private const val LINE_HEIGHT = 30f
private const val ROW_PITCH = 42f

internal fun widthOf(text: String): Float = text.sumOf { if (it.code < 0x80) 10 else CHAR_WIDTH.toInt() }.toFloat()

internal fun textAt(text: String, left: Float, top: Float, height: Float = LINE_HEIGHT) =
    TextLine(text, left, top, left + widthOf(text), top + height)

internal fun paper(vararg rows: String, slope: Float = 0f, shuffleSeed: Int? = 7): List<TextLine> {
    val lines = rows.flatMapIndexed { index, row ->
        val cells = row.split("|")
        cells.mapIndexedNotNull { column, cell ->
            if (cell.isBlank()) return@mapIndexedNotNull null
            val width = widthOf(cell)
            val left = if (cells.size == 1) 20f else 20f + (PAPER_WIDTH - 40f - width) * column / (cells.size - 1)
            val center = index * ROW_PITCH + (left + width / 2) * slope + 100f
            val half = (LINE_HEIGHT + width * kotlin.math.abs(slope)) / 2
            TextLine(cell, left, center - half, left + width, center + half)
        }
    }
    return if (shuffleSeed == null) lines else lines.shuffled(Random(shuffleSeed))
}

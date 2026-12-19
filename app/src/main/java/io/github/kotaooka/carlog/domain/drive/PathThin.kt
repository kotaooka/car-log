package io.github.kotaooka.carlog.domain.drive

import kotlin.math.cos
import kotlin.math.hypot

object PathThin {
    private const val METERS_PER_DEGREE = 111_195.0

    fun simplify(path: List<GeoPoint>, toleranceM: Double): List<GeoPoint> {
        if (path.size <= 2) return path
        val scale = cos(Math.toRadians(path.first().lat))
        val x = DoubleArray(path.size) { (path[it].lon - path[0].lon) * METERS_PER_DEGREE * scale }
        val y = DoubleArray(path.size) { (path[it].lat - path[0].lat) * METERS_PER_DEGREE }
        val keep = BooleanArray(path.size)
        keep[0] = true
        keep[path.lastIndex] = true
        val left = ArrayDeque(listOf(0 to path.lastIndex))
        while (left.isNotEmpty()) {
            val (from, to) = left.removeLast()
            var far = -1
            var most = toleranceM
            for (i in from + 1 until to) {
                val off = distance(x[i], y[i], x[from], y[from], x[to], y[to])
                if (off > most) {
                    most = off
                    far = i
                }
            }
            if (far > 0) {
                keep[far] = true
                left.addLast(from to far)
                left.addLast(far to to)
            }
        }
        return path.filterIndexed { i, _ -> keep[i] }
    }

    private fun distance(px: Double, py: Double, ax: Double, ay: Double, bx: Double, by: Double): Double {
        val dx = bx - ax
        val dy = by - ay
        val length = dx * dx + dy * dy
        val t = if (length == 0.0) 0.0 else (((px - ax) * dx + (py - ay) * dy) / length).coerceIn(0.0, 1.0)
        return hypot(px - ax - t * dx, py - ay - t * dy)
    }
}

package io.github.kotaooka.carlog.domain.drive

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

data class GeoPoint(val lat: Double, val lon: Double)

data class Spot2(val x: Float, val y: Float)

data class Frame(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val centerX get() = (left + right) / 2
    val centerY get() = (top + bottom) / 2
}

object Mercator {
    const val TILE = 512.0
    fun x(lon: Double) = (lon + 180) / 360
    fun y(lat: Double) = (1 - ln(tan(PI / 4 + Math.toRadians(lat) / 2)) / PI) / 2
    fun size(zoom: Double) = TILE * 2.0.pow(zoom)
}

data class FlatView(val centerX: Double, val centerY: Double, val zoom: Double, val bearing: Double, val screenX: Float, val screenY: Float) {
    fun offset(p: GeoPoint): Spot2 {
        val size = Mercator.size(zoom)
        val dx = (Mercator.x(p.lon) - centerX) * size
        val dy = (Mercator.y(p.lat) - centerY) * size
        val a = Math.toRadians(-bearing)
        return Spot2((dx * cos(a) - dy * sin(a)).toFloat(), (dx * sin(a) + dy * cos(a)).toFloat())
    }

    fun place(p: GeoPoint): Spot2 = offset(p).let { Spot2(screenX + it.x, screenY + it.y) }
}

object Ground {
    fun project(x: Float, y: Float, tilt: Double, depth: Float, centerX: Float, centerY: Float): Spot2 {
        val a = Math.toRadians(tilt)
        val f = depth / max(depth * 0.05, depth - y * sin(a))
        return Spot2((centerX + x * f).toFloat(), (centerY + y * cos(a) * f).toFloat())
    }
}

object MapFit {
    private const val HEADING_M = 30.0

    fun fit(points: List<GeoPoint>, frame: Frame, bearing: Double, maxZoom: Double): FlatView {
        val origin = points.first()
        val unit = FlatView(Mercator.x(origin.lon), Mercator.y(origin.lat), 0.0, bearing, 0f, 0f)
        val size = Mercator.size(0.0)
        val a = Math.toRadians(-bearing)
        var left = 0.0
        var right = 0.0
        var top = 0.0
        var bottom = 0.0
        points.forEach {
            val dx = Mercator.x(it.lon) - unit.centerX
            val dy = Mercator.y(it.lat) - unit.centerY
            val x = dx * cos(a) - dy * sin(a)
            val y = dx * sin(a) + dy * cos(a)
            left = minOf(left, x)
            right = maxOf(right, x)
            top = minOf(top, y)
            bottom = maxOf(bottom, y)
        }
        val scale = minOf((frame.right - frame.left) / max((right - left) * size, 1e-12), (frame.bottom - frame.top) / max((bottom - top) * size, 1e-12))
        val midX = (left + right) / 2
        val midY = (top + bottom) / 2
        return unit.copy(
            centerX = unit.centerX + midX * cos(-a) - midY * sin(-a),
            centerY = unit.centerY + midX * sin(-a) + midY * cos(-a),
            zoom = log2(scale).coerceIn(0.0, maxZoom),
            screenX = frame.centerX,
            screenY = frame.centerY,
        )
    }

    fun heading(path: List<GeoPoint>): Double? {
        val end = path.lastOrNull() ?: return null
        val from = path.asReversed().firstOrNull { metersBetween(it.lat, it.lon, end.lat, end.lon) >= HEADING_M } ?: return null
        val east = Math.toRadians(end.lon - from.lon) * cos(Math.toRadians(end.lat))
        val north = Math.toRadians(end.lat - from.lat)
        return (Math.toDegrees(atan2(east, north)) + 360) % 360
    }

    fun thin(path: List<GeoPoint>, limit: Int): List<GeoPoint> {
        if (path.size <= limit) return path
        val step = (path.size - 1).toDouble() / (limit - 1)
        return (0 until limit).map { path[Math.round(it * step).toInt().coerceAtMost(path.lastIndex)] }
    }
}

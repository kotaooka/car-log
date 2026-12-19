package io.github.kotaooka.carlog.domain.drive

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class Fix(
    val timeMs: Long,
    val lat: Double,
    val lon: Double,
    val accuracyM: Float,
    val speedMps: Float? = null,
)

fun metersBetween(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

private const val EARTH_RADIUS_M = 6_371_008.8

class TripDistance {
    var meters: Double = 0.0
        private set
    private var anchor: Fix? = null

    fun add(fix: Fix): Boolean {
        if (fix.accuracyM > MAX_ACCURACY_M) return false
        val from = anchor
        if (from == null) {
            anchor = fix
            return true
        }
        val seconds = (fix.timeMs - from.timeMs) / 1000.0
        if (seconds <= 0) return false
        if (fix.speedMps != null && fix.speedMps < STANDING_MPS) return false
        val moved = metersBetween(from.lat, from.lon, fix.lat, fix.lon)
        if (moved < max(MIN_MOVE_M, max(from.accuracyM, fix.accuracyM).toDouble())) return false
        if (moved / seconds > MAX_SPEED_MPS) return false
        meters += moved
        anchor = fix
        return true
    }

    companion object {
        const val MAX_ACCURACY_M = 30f
        const val MIN_MOVE_M = 10.0
        const val STANDING_MPS = 0.5f
        const val MAX_SPEED_MPS = 250 / 3.6
    }
}

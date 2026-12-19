package io.github.kotaooka.carlog.ui

import androidx.compose.animation.core.CubicBezierEasing

val StopEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

fun mix(a: Double, b: Double, t: Double) = a + (b - a) * t

fun smooth(from: Float, to: Float, v: Float): Float {
    val t = ((v - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

fun turn(from: Double, to: Double, t: Double): Double = from + (((to - from) % 360 + 540) % 360 - 180) * t

package io.github.kotaooka.carlog.ui.car

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.ui.StopEasing
import io.github.kotaooka.carlog.ui.theme.CarTheme

private const val WIDTH = 360f
private const val HEIGHT = 240f

private fun line(data: String): Path = PathParser().parsePathString(data).toPath()

@Composable
fun RouteArt(modifier: Modifier = Modifier) {
    val c = CarTheme.colors
    val water = remember { line("M250 -60C238 10 262 40 300 62C340 86 330 130 372 150L520 150L520 -60Z") }
    val park = remember { line("M-120 168C-40 156 20 170 52 196C70 214 64 260 60 320L-120 320Z") }
    val minor = remember { line("M-120 46L120 70L250 58M60 -60L84 60L76 320M176 -60L168 66L196 178L190 320M-120 128L80 138L196 178L520 208M286 74L262 196L270 320") }
    val major = remember { line("M-120 96C-10 92 60 106 128 116C196 126 250 122 292 150C330 176 420 176 520 172M128 116C140 60 132 0 140 -60") }
    val route = remember { line("M66 186L79 138C84 122 100 111 128 116L140 119C140 90 150 68 168 66L178 104L196 178C212 184 236 188 262 192L276 122") }
    val drawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(1500, 250, StopEasing)) }
    Canvas(modifier.clip(RoundedCornerShape(24.dp)).background(c.land).clearAndSetSemantics { }) {
        val k = maxOf(size.height / HEIGHT, minOf(size.width / WIDTH, 1.25f * size.height / HEIGHT))
        withTransform({
            translate((size.width - WIDTH * k) / 2, (size.height - HEIGHT * k) / 2)
            scale(k, k, Offset.Zero)
        }) {
            fun Path.stroke(color: androidx.compose.ui.graphics.Color, width: Float) = drawPath(this, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(water, c.water)
            drawPath(park, c.park)
            minor.stroke(c.roadMinor, 4f)
            major.stroke(c.roadCasing, 10f)
            major.stroke(c.roadMajor, 8f)
            val measure = PathMeasure().apply { setPath(route, false) }
            val end = measure.length * drawn.value
            val part = Path()
            measure.getSegment(0f, end, part, true)
            part.stroke(c.bg, 10f)
            part.stroke(c.accent, 6f)
            val start = measure.getPosition(0f)
            drawCircle(c.surface, 10f, start)
            drawCircle(c.accent, 7f, start, style = Stroke(5f))
            val at = measure.getPosition(end)
            drawCircle(c.surface, 13f, at)
            drawCircle(c.accent, 9f, at)
        }
    }
}

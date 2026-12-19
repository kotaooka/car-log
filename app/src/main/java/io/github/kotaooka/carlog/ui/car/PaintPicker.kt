package io.github.kotaooka.carlog.ui.car

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.domain.CarPaint
import io.github.kotaooka.carlog.ui.StopEasing
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.capped
import io.github.kotaooka.carlog.ui.theme.textStyle

private const val CAR_PART = 0.48f

@Composable
fun CarStage(paint: CarPaint, modifier: Modifier = Modifier) {
    val c = CarTheme.colors
    val resources = LocalResources.current
    val first = remember { mutableStateOf(firstCar(resources, paint, c.dark)) }
    val car by produceState(first.value, paint, c.dark) { value = loadCar(resources, paint, c.dark) }
    BoxWithConstraints(modifier.clipToBounds().clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight / CAR_PART)
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2, size.height * 0.66f)
            val radius = side.toPx() * 0.48f
            scale(1f, 0.5f * size.height / side.toPx(), center) {
                drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = if (c.dark) 0.36f else 0.22f), Color.Transparent), center, radius), radius, center)
            }
        }
        Crossfade(car, animationSpec = tween(420), label = "paint") {
            Image(it, contentDescription = null, modifier = Modifier.requiredSize(side))
        }
        Canvas(Modifier.fillMaxSize()) { drawRect(Brush.verticalGradient(0.86f to c.bg.copy(alpha = 0f), 1f to c.bg)) }
    }
}

private fun tone(paint: CarPaint, gain: Float, lift: Float): Color {
    val p = paint.light
    fun v(x: Float) = (x * gain + lift).coerceIn(0f, 1f)
    return Color(v(p.r), v(p.g), v(p.b))
}

@Composable
fun PaintSwatches(selected: CarPaint, onPick: (CarPaint) -> Unit, modifier: Modifier = Modifier) {
    val c = CarTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CarPaint.entries.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { paint ->
                    val on = paint == selected
                    val gap by animateDpAsState(if (on) 5.dp else 0.dp, tween(220, easing = StopEasing), label = "swatch")
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .selectable(on, role = Role.RadioButton) {
                                if (!on) {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onPick(paint)
                                }
                            }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.size(50.dp)) {
                            val r = size.minDimension / 2
                            val inner = r - gap.toPx()
                            drawCircle(
                                Brush.linearGradient(
                                    0f to tone(paint, 1.05f, 0.2f), 0.42f to tone(paint, 0.92f, 0.04f), 1f to tone(paint, 0.62f, 0f),
                                    start = Offset(r * 0.4f, 0f), end = Offset(r * 1.6f, size.height),
                                ),
                                inner,
                            )
                            drawCircle(c.lead.copy(alpha = 0.55f), inner - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
                            if (on) drawCircle(c.ink, r - 1.25.dp.toPx(), style = Stroke(2.5.dp.toPx()))
                        }
                        Text(
                            paint.label, style = textStyle(12, if (on) FontWeight.Bold else FontWeight.Medium, 1.25f).capped(1.15f), color = if (on) c.ink else c.sub,
                            maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PaintScreen(paint: CarPaint, onPick: (CarPaint) -> Unit, onBack: () -> Unit) {
    val c = CarTheme.colors
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        TopBar("車の色", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            CarStage(paint, Modifier.fillMaxWidth().height((LocalWindowInfo.current.containerDpSize.height * 0.46f).coerceIn(220.dp, 440.dp)))
            AnimatedContent(
                paint, Modifier.padding(horizontal = 24.dp),
                transitionSpec = { (fadeIn(tween(260, 80)) + slideInVertically(tween(320, easing = StopEasing)) { it / 3 }) togetherWith fadeOut(tween(90)) }, label = "name",
            ) { Text(it.label, style = textStyle(30, FontWeight.Bold, 1.3f), color = c.ink, modifier = Modifier.fillMaxWidth().semantics { heading() }) }
            Text(
                "ボタンや地図の道の色も、車に合わせて変わります。", style = textStyle(14, line = 1.6f), color = c.sub,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 18.dp),
            )
            PaintSwatches(paint, onPick, Modifier.padding(horizontal = 12.dp).padding(bottom = 20.dp))
        }
    }
}

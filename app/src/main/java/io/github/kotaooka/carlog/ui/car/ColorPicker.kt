package io.github.kotaooka.carlog.ui.car

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.AppColor
import io.github.kotaooka.carlog.ui.StopEasing
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.capped
import io.github.kotaooka.carlog.ui.theme.carColors
import io.github.kotaooka.carlog.ui.theme.textStyle

private const val IN_ROW = 3

@Composable
fun ColorSwatches(selected: AppColor, onPick: (AppColor) -> Unit, modifier: Modifier = Modifier) {
    val c = CarTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppColor.entries.chunked(IN_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { color ->
                    val on = color == selected
                    val gap by animateDpAsState(if (on) 6.dp else 0.dp, tween(220, easing = StopEasing), label = "swatch")
                    val fill = carColors(c.dark, color).fill
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .selectable(on, role = Role.RadioButton) {
                                if (!on) {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onPick(color)
                                }
                            }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.size(52.dp)) {
                            val r = size.minDimension / 2
                            drawCircle(fill, r - gap.toPx())
                            if (on) drawCircle(c.ink, r - 1.25.dp.toPx(), style = Stroke(2.5.dp.toPx()))
                        }
                        Text(
                            color.label, style = textStyle(13, if (on) FontWeight.Bold else FontWeight.Medium, 1.25f).capped(1.3f), color = if (on) c.ink else c.sub,
                            maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ColorScreen(color: AppColor, onPick: (AppColor) -> Unit, onBack: () -> Unit) {
    val c = CarTheme.colors
    FormPage("アプリの色", onBack, close = false) {
        Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            RouteArt(Modifier.fillMaxWidth().height(250.dp))
            Box(
                Modifier.align(Alignment.BottomEnd).padding(16.dp).clearAndSetSemantics { }.shadow(10.dp, CircleShape, ambientColor = c.accent, spotColor = c.accent)
                    .size(60.dp).background(c.fill, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Glyph(R.drawable.ic_fuel_camera, 28.dp, c.onFill) }
        }
        Text("ボタンと、地図の道の色が変わります。", style = textStyle(14, line = 1.6f), color = c.sub, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 10.dp))
        ColorSwatches(color, onPick)
    }
}

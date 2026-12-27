package io.github.kotaooka.carlog.ui.components

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle

@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val base = modifier
        .clip(shape)
        .background(CarTheme.colors.surface)
        .border(1.dp, CarTheme.colors.edge.copy(alpha = 0.55f), shape)
    Column(
        (if (onClick != null) base.clickable(onClick = onClick) else base).padding(horizontal = 16.dp, vertical = 10.dp),
        content = content,
    )
}

@Composable
fun Notice(title: String, text: String, modifier: Modifier = Modifier) {
    val c = CarTheme.colors
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.5.dp, c.warn, RoundedCornerShape(18.dp)).semantics(mergeDescendants = true) { }.padding(14.dp)) {
        Icon(ImageVector.vectorResource(R.drawable.ic_warn), contentDescription = null, tint = c.warn, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, style = textStyle(15, FontWeight.Bold), color = c.ink)
            Text(text, style = textStyle(13, line = 1.6f), color = c.sub, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = CarTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.fill, contentColor = c.onFill, disabledContainerColor = c.track, disabledContentColor = c.sub),
    ) { Text(text, style = textStyle(16, FontWeight.Bold), maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 16.sp, 0.5.sp)) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = CarTheme.colors.ink, icon: Int? = null) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.5.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
    ) {
        if (icon != null) Icon(ImageVector.vectorResource(icon), contentDescription = null, modifier = Modifier.padding(end = 10.dp).size(22.dp))
        Text(text, style = textStyle(16, FontWeight.Bold), maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 16.sp, 0.5.sp))
    }
}

@Composable
fun RoundButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    val c = CarTheme.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, label = "press")
    Box(
        modifier
            .size(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(c.raised.copy(alpha = 0.9f))
            .border(1.dp, c.edge, CircleShape)
            .clickable(source, ripple(), role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides c.ink) { icon() }
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, close: Boolean = false, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(if (close) "閉じる" else "戻る", onBack) {
            if (close) Icon(Icons.Default.Close, contentDescription = null) else Icon(ImageVector.vectorResource(R.drawable.ic_back), contentDescription = null)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = CarTheme.colors.ink, modifier = Modifier.weight(1f).padding(start = 14.dp).semantics { heading() })
        actions()
    }
}

package io.github.kotaooka.carlog.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.segStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun SegmentText(value: String, size: Int, modifier: Modifier = Modifier, color: Color = CarTheme.colors.seg) {
    val ghost = value.map { if (it.isDigit() || it == '-' || it == ' ') '8' else it }.joinToString("")
    Box(modifier.semantics(mergeDescendants = true) { contentDescription = value }) {
        Text(ghost, style = segStyle(size), color = color.copy(alpha = 0.12f))
        Text(value, style = segStyle(size), color = color)
    }
}

@Composable
fun DisplayWindow(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = CarTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.win)
            .border(4.dp, Color.Black.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        content = content,
    )
}

@Composable
fun WindowLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = CarTheme.colors.seg.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
}

@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val base = modifier
        .clip(RoundedCornerShape(14.dp))
        .background(CarTheme.colors.dial)
    Column(
        (if (onClick != null) base.clickable(onClick = onClick) else base).padding(horizontal = 16.dp, vertical = 10.dp),
        content = content,
    )
}

@Composable
fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String = "",
    hint: String? = null,
    error: String? = null,
    keyboard: KeyboardType = KeyboardType.Number,
    numeric: Boolean = true,
    placeholder: String = "",
) {
    val c = CarTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier
            .clip(shape)
            .background(c.dial)
            .then(
                when {
                    error != null -> Modifier.border(2.dp, c.warn, shape)
                    focused -> Modifier.border(3.dp, c.needle, shape)
                    else -> Modifier
                },
            )
            .clickable(indication = null, interactionSource = null) { focus.requestFocus() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.sub)
        Row(verticalAlignment = Alignment.Bottom) {
            Box(Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(placeholder, style = if (numeric) numStyle(28) else MaterialTheme.typography.bodyLarge, color = c.sub.copy(alpha = 0.6f))
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = (if (numeric) numStyle(28) else MaterialTheme.typography.bodyLarge).copy(color = c.ink),
                    cursorBrush = SolidColor(c.needle),
                    keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .focusRequester(focus)
                        .onFocusChanged { focused = it.isFocused }
                        .semantics { contentDescription = label },
                )
            }
            if (suffix.isNotEmpty()) Text(suffix, color = c.sub, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
        }
        if (error != null) Text(error, style = MaterialTheme.typography.labelMedium, color = c.warn)
        else if (hint != null) Text(hint, style = MaterialTheme.typography.labelMedium, color = c.sub)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate, onChange: (LocalDate) -> Unit, modifier: Modifier = Modifier, today: LocalDate = LocalDate.now()) {
    var open by remember { mutableStateOf(false) }
    val c = CarTheme.colors
    Card(modifier, onClick = { open = true }) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.sub)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(Fmt.date(date), style = numStyle(28), color = c.ink, modifier = Modifier.weight(1f))
            if (date == today) Text("今日", color = c.sub, modifier = Modifier.padding(bottom = 6.dp))
        }
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("決める") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("やめる") } },
        ) { DatePicker(state = state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionalDateField(label: String, date: LocalDate?, onChange: (LocalDate?) -> Unit, modifier: Modifier = Modifier, today: LocalDate = LocalDate.now()) {
    var open by remember { mutableStateOf(false) }
    val c = CarTheme.colors
    Card(modifier, onClick = { open = true }) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.sub)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(date?.let { Fmt.date(it) } ?: "未設定", style = if (date != null) numStyle(24) else MaterialTheme.typography.bodyLarge, color = if (date != null) c.ink else c.sub, modifier = Modifier.weight(1f).padding(vertical = 4.dp))
            if (date != null) TextButton(onClick = { onChange(null) }) { Text("消す", color = c.sub) }
        }
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (date ?: today).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("決める") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("やめる") } },
        ) { DatePicker(state = state) }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = CarTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.needle, contentColor = c.onNeedle, disabledContainerColor = c.track, disabledContentColor = c.sub),
    ) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = CarTheme.colors.ink) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
    ) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, close: Boolean = false, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(if (close) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (close) "閉じる" else "戻る", tint = CarTheme.colors.ink)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = CarTheme.colors.ink, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = CarTheme.colors.ink)
        trailing()
    }
}

fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

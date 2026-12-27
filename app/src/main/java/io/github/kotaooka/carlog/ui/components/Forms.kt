package io.github.kotaooka.carlog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.ui.dateText
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
private fun Framed(note: String?, problem: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val c = CarTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.fillMaxWidth().then(
            if (problem) Modifier.padding(vertical = 6.dp).clip(shape).background(c.warn.copy(alpha = 0.09f)).border(1.5.dp, c.warn, shape) else Modifier,
        ),
    ) {
        content()
        if (note != null) {
            Row(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
                Glyph(R.drawable.ic_warn, 20.dp, c.warn)
                Text(note, style = textStyle(13), color = c.ink, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
    if (!problem) HorizontalDivider(color = c.track)
}

@Composable
private fun Cells(label: String, hint: String?, onClick: () -> Unit, modifier: Modifier = Modifier, value: @Composable () -> Unit) {
    val c = CarTheme.colors
    val name = @Composable { m: Modifier ->
        Column(m) {
            Text(label, style = textStyle(15), color = c.ink)
            if (hint != null) Text(hint, style = textStyle(13, line = 1.35f), color = c.sub)
        }
    }
    val base = modifier.fillMaxWidth().clickable(interactionSource = null, indication = null, onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 4.dp, vertical = 4.dp)
    if (LocalDensity.current.fontScale > 1.2f) {
        Column(base, verticalArrangement = Arrangement.Center) {
            name(Modifier.padding(top = 6.dp))
            Box(Modifier.align(Alignment.End)) { value() }
        }
    } else {
        Row(base, verticalAlignment = Alignment.CenterVertically) {
            name(Modifier.weight(1f).padding(end = 12.dp))
            value()
        }
    }
}

@Composable
fun InputLine(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    modifier: Modifier = Modifier,
    field: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Number,
    numeric: Boolean = true,
    placeholder: String = "",
    hint: String? = null,
    warning: String? = null,
    error: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val c = CarTheme.colors
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var inner by remember { mutableStateOf(TextFieldValue(value)) }
    val shown = if (inner.text == value) inner else TextFieldValue(value, TextRange(value.length))
    val style = if (numeric) numStyle(24) else textStyle(16)
    val note = error ?: warning
    val wide = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    Framed(note, note != null, modifier) {
        Cells(label, hint, { focus.requestFocus() }, Modifier.padding(horizontal = if (note != null) 6.dp else 0.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).then(if (focused) Modifier.background(c.surface).border(2.dp, c.ink, RoundedCornerShape(10.dp)) else Modifier)
                        .heightIn(min = 48.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(field, contentAlignment = Alignment.CenterEnd) {
                        if (value.isEmpty() && !focused) {
                            if (placeholder.isNotEmpty()) Text(placeholder, style = style, color = c.sub, maxLines = 1)
                            else Text("未入力", style = textStyle(15), color = c.sub, maxLines = 1)
                        }
                        BasicTextField(
                            shown,
                            {
                                inner = it
                                if (it.text != value) onValueChange(it.text)
                            },
                            singleLine = true,
                            textStyle = style.copy(color = c.ink, textAlign = TextAlign.End),
                            cursorBrush = SolidColor(c.accent),
                            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { if (!manager.moveFocus(FocusDirection.Down)) manager.clearFocus() }),
                            modifier = Modifier.width(if (numeric) 112.dp * wide else 190.dp).focusRequester(focus)
                                .onFocusChanged {
                                    if (it.isFocused && !focused) inner = TextFieldValue(value, TextRange(if (numeric) 0 else value.length, value.length))
                                    focused = it.isFocused
                                }
                                .semantics {
                                    contentDescription = if (unit.isEmpty()) label else "$label、$unit"
                                    if (note != null) error(note)
                                },
                        )
                    }
                    if (unit.isNotEmpty()) Text(unit, style = textStyle(14), color = c.sub, modifier = Modifier.padding(start = 6.dp).widthIn(min = if (action == null) 34.dp else 24.dp))
                }
                if (action != null) Box(Modifier.padding(start = 6.dp)) { action() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Pick(date: LocalDate, onClose: () -> Unit, onPick: (LocalDate) -> Unit) {
    val c = CarTheme.colors
    val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onClose()
            }) { Text("この日にする", color = c.accent) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("やめる", color = c.ink) } },
    ) { DatePicker(state) }
}

@Composable
fun DateLine(label: String, date: LocalDate, today: LocalDate, warning: String?, modifier: Modifier = Modifier, field: Modifier = Modifier, onChange: (LocalDate) -> Unit) {
    val c = CarTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    Framed(warning, warning != null, modifier) {
        Cells(label, null, { open = true }, Modifier.semantics(mergeDescendants = true) { }.padding(horizontal = if (warning != null) 6.dp else 0.dp)) {
            Row(field.padding(horizontal = 8.dp)) {
                Text(dateText(date), Modifier.alignByBaseline(), style = textStyle(17, FontWeight.Bold), color = c.ink)
                if (date == today) Text("今日", Modifier.alignByBaseline().padding(start = 8.dp), style = textStyle(14), color = c.sub)
            }
        }
    }
    if (open) Pick(date, { open = false }, onChange)
}

@Composable
fun OptionalDateLine(label: String, date: LocalDate?, today: LocalDate, modifier: Modifier = Modifier, onChange: (LocalDate?) -> Unit) {
    val c = CarTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    Framed(null, false, modifier) {
        Cells(label, null, { open = true }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    date?.let { dateText(it) } ?: "選ぶ", style = textStyle(if (date != null) 17 else 15, FontWeight.Bold), color = if (date != null) c.ink else c.accent,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                if (date != null) TextButton(onClick = { onChange(null) }) { Text("消す", style = textStyle(14, FontWeight.Bold), color = c.sub) }
            }
        }
    }
    if (open) Pick(date ?: today, { open = false }, onChange)
}

@Composable
fun SwitchLine(label: String, hint: String?, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val c = CarTheme.colors
    Row(
        modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 64.dp).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = textStyle(15), color = c.ink)
            if (hint != null) Text(hint, style = textStyle(13), color = c.sub)
        }
        Switch(
            on, null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.ink, checkedThumbColor = c.surface, uncheckedTrackColor = c.track, uncheckedThumbColor = c.surface, uncheckedBorderColor = c.lead,
            ),
        )
    }
    HorizontalDivider(color = c.track)
}

@Composable
fun ChoiceChip(label: String, on: Boolean, onClick: () -> Unit, icon: Int? = null) {
    val c = CarTheme.colors
    val mark = if (on) R.drawable.ic_ok else icon
    FilterChip(
        on, onClick,
        label = { Text(label, style = textStyle(14, if (on) FontWeight.Bold else FontWeight.Medium)) },
        leadingIcon = if (mark != null) ({ Glyph(mark, 18.dp, if (on) c.bg else c.accent) }) else null,
        shape = CircleShape,
        modifier = Modifier.heightIn(min = 48.dp),
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.ink, selectedLabelColor = c.bg, containerColor = c.raised, labelColor = c.ink),
        border = FilterChipDefaults.filterChipBorder(true, on, borderColor = c.edge),
    )
}

@Composable
fun <T> ChoiceLine(label: String, options: List<T>, selected: T?, text: (T) -> String, onChange: (T?) -> Unit) {
    val c = CarTheme.colors
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = textStyle(15), color = c.ink, modifier = Modifier.padding(end = 12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option -> ChoiceChip(text(option), option == selected, { onChange(if (option == selected) null else option) }) }
        }
    }
    HorizontalDivider(color = c.track)
}

@Composable
fun LinkLine(icon: Int, label: String, hint: String?, modifier: Modifier = Modifier, go: Int = R.drawable.ic_go, onClick: () -> Unit) {
    val c = CarTheme.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon, 24.dp, c.sub)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(label, style = textStyle(15), color = c.ink)
            if (hint != null) Text(hint, style = textStyle(13), color = c.sub)
        }
        Glyph(go, 18.dp, c.lead)
    }
    HorizontalDivider(color = c.track)
}

@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = CarTheme.colors
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(c.surface)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, (placeable.height - 1.dp.roundToPx()).coerceAtLeast(0)) { placeable.place(0, 0) }
            }
            .padding(horizontal = 12.dp),
        content = content,
    )
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, note: String? = null) {
    val c = CarTheme.colors
    Column(modifier.padding(start = 8.dp, end = 8.dp, top = 26.dp, bottom = 10.dp)) {
        Text(text, style = textStyle(16, FontWeight.Bold), color = c.ink, modifier = Modifier.semantics { heading() })
        if (note != null) Text(note, style = textStyle(13), color = c.sub, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
fun FormPage(title: String, onBack: () -> Unit, close: Boolean = true, action: @Composable () -> Unit = {}, bottom: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(CarTheme.colors.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        TopBar(title, onBack, close) { action() }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 20.dp), content = content)
        if (bottom != null) Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { bottom() }
    }
}

@Composable
fun Ask(title: String, text: String, yes: String, no: String, onNo: () -> Unit, onYes: () -> Unit) {
    val c = CarTheme.colors
    AlertDialog(
        onDismissRequest = onNo,
        containerColor = c.surface,
        title = { Text(title, style = textStyle(19, FontWeight.Bold)) },
        text = { Text(text, style = textStyle(14, line = 1.65f)) },
        confirmButton = { TextButton(onClick = onYes) { Text(yes, style = textStyle(15, FontWeight.Bold), color = c.warn) } },
        dismissButton = { TextButton(onClick = onNo) { Text(no, style = textStyle(15, FontWeight.Bold), color = c.ink) } },
    )
}

package io.github.kotaooka.carlog.ui.maintenance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.domain.Input
import io.github.kotaooka.carlog.domain.OdometerCheck
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.DateField
import io.github.kotaooka.carlog.ui.components.NumberField
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SectionTitle
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.theme.CarTheme
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaintenanceEditScreen(
    data: AppData,
    editId: Long?,
    onSave: (MaintenanceRecord) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val original = editId?.let { id -> data.records.firstOrNull { it.id == id } }
    var epochDay by rememberSaveable { mutableStateOf(original?.date?.toEpochDay() ?: data.today.toEpochDay()) }
    var odo by rememberSaveable { mutableStateOf(original?.odometerKm?.toString() ?: "") }
    var cost by rememberSaveable { mutableStateOf(original?.costYen?.toString() ?: "") }
    var memo by rememberSaveable { mutableStateOf(original?.memo ?: "") }
    var selected by rememberSaveable { mutableStateOf(original?.itemIds?.toLongArray() ?: longArrayOf()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val c = CarTheme.colors

    val date = LocalDate.ofEpochDay(epochDay)
    val odoValue = Input.wholeNumber(odo)
    val costValue = if (cost.isBlank()) 0 else Input.wholeNumber(cost)
    val previous = OdometerCheck.previousKm(data.fuel, data.records, date, excludeRecordId = original?.id)
    val below = odoValue != null && OdometerCheck.isBelowPrevious(odoValue, previous)
    val valid = odoValue != null && costValue != null && selected.isNotEmpty()

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        TopBar(if (original == null) "整備を記録" else "整備を直す", onBack = onClose, close = true) {
            if (original != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = "この整備を削除する", tint = c.ink) }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DateField("日付", date, { epochDay = it.toEpochDay() }, Modifier.fillMaxWidth(), data.today)
            NumberField(
                "総走行距離", odo, { odo = it.filter { ch -> ch.isDigit() || ch == ',' } }, Modifier.fillMaxWidth(), suffix = "km",
                hint = previous?.let { "前回の記録 ${Fmt.km(it)} km" },
                error = when {
                    below -> "前回の記録（${Fmt.km(previous!!)} km）より小さい値です。合っているか確かめてください"
                    tried && odoValue == null -> "総走行距離を数字で入れてください（例：48746）"
                    else -> null
                },
            )
            SectionTitle("行った整備", Modifier.padding(top = 4.dp))
            Text(
                if (tried && selected.isEmpty()) "1 つ以上選んでください" else "複数選べます",
                style = MaterialTheme.typography.labelMedium,
                color = if (tried && selected.isEmpty()) c.warn else c.sub,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                data.items.forEach { item ->
                    val on = item.id in selected
                    FilterChip(
                        selected = on,
                        onClick = { selected = if (on) selected.filter { it != item.id }.toLongArray() else selected + item.id },
                        label = { Text(item.name) },
                        leadingIcon = if (on) ({ Icon(Icons.Default.Check, contentDescription = null) }) else null,
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.needle, selectedLabelColor = c.onNeedle, selectedLeadingIconColor = c.onNeedle,
                            containerColor = c.dial, labelColor = c.ink,
                        ),
                    )
                }
            }
            NumberField("費用", cost, { cost = it.filter { ch -> ch.isDigit() || ch == ',' } }, Modifier.fillMaxWidth(), suffix = "円", placeholder = "0",
                error = if (costValue == null) "数字で入れてください（例：12800）" else null)
            NumberField("メモ", memo, { memo = it }, Modifier.fillMaxWidth(), keyboard = KeyboardType.Text, numeric = false, placeholder = "店名・部品の品番など")
        }
        PrimaryButton(
            "保存する",
            onClick = {
                tried = true
                if (!valid) return@PrimaryButton
                onSave(MaintenanceRecord(original?.id ?: 0, date, odoValue!!, costValue!!, memo.trim(), selected.toList()))
                onClose()
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
    if (confirmDelete && original != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("この整備を削除しますか") },
            text = { Text("${Fmt.date(original.date)} の記録を削除します。元に戻せません。") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(original.id)
                    confirmDelete = false
                    onClose()
                }) { Text("削除する", color = c.warn) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("やめる") } },
        )
    }
}

package io.github.kotaooka.carlog.ui.maintenance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.Input
import io.github.kotaooka.carlog.domain.OdometerCheck
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.domain.receipt.OdometerParser
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.Ask
import io.github.kotaooka.carlog.ui.components.DateLine
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.components.Heading
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.InputLine
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.RoundButton
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.scan.CameraScreen
import io.github.kotaooka.carlog.ui.scan.ScanTarget
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaintenanceEditScreen(
    data: AppData,
    editId: Long?,
    itemId: Long?,
    onSave: (MaintenanceRecord, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val c = CarTheme.colors
    val original = editId?.let { id -> data.records.firstOrNull { it.id == id } }
    var epochDay by rememberSaveable { mutableLongStateOf(original?.date?.toEpochDay() ?: data.today.toEpochDay()) }
    var odo by rememberSaveable { mutableStateOf((original?.odometerKm ?: data.odometer?.km)?.let { Fmt.km(it) } ?: "") }
    var odoTouched by rememberSaveable { mutableStateOf(false) }
    var unsure by rememberSaveable { mutableStateOf(false) }
    var cost by rememberSaveable { mutableStateOf(original?.costYen?.takeIf { it > 0 }?.let { Fmt.km(it) } ?: "") }
    var memo by rememberSaveable { mutableStateOf(original?.memo ?: "") }
    var selected by rememberSaveable { mutableStateOf(original?.itemIds?.toLongArray() ?: listOfNotNull(itemId).toLongArray()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var shooting by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }

    val date = LocalDate.ofEpochDay(epochDay)
    val km = Input.wholeNumber(odo)
    val yen = if (cost.isBlank()) 0 else Input.wholeNumber(cost)
    val previous = OdometerCheck.previousKm(data.fuel, data.records, date, excludeRecordId = original?.id)
    val below = km != null && OdometerCheck.isBelowPrevious(km, previous)
    val draft = if (km != null && yen != null) MaintenanceRecord(original?.id ?: 0, date, km, yen, memo.trim(), selected.toList()) else null
    val changed = if (original != null) draft?.copy(itemIds = draft.itemIds.sorted()) != original.copy(itemIds = original.itemIds.sorted())
    else odoTouched || cost.isNotBlank() || memo.isNotBlank() || selected.toList() != listOfNotNull(itemId)
    val leave = { if (changed) leaving = true else onClose() }
    BackHandler(changed && !shooting) { leaving = true }

    if (shooting) {
        CameraScreen(ScanTarget.METER, { shooting = false }, { shooting = false }) { _, lines ->
            val read = OdometerParser.parse(lines, data.odometer?.km)
            if (read != null) {
                odo = Fmt.km(read.value)
                odoTouched = true
                unsure = !read.sure
                shooting = false
            }
            read != null
        }
        return
    }

    FormPage(
        if (original == null) "整備を記録" else "整備を直す", leave,
        action = { if (original != null) RoundButton("この整備を削除する", { confirmDelete = true }) { Glyph(R.drawable.ic_trash) } },
        bottom = {
            PrimaryButton(
                if (original == null) "整備を保存する" else "保存する",
                {
                    tried = true
                    if (draft != null && selected.isNotEmpty()) {
                        onSave(draft, odoTouched || original == null && data.odometer?.estimated == false)
                        onClose()
                    }
                },
                Modifier.fillMaxWidth(),
            )
        },
    ) {
        Text("行った整備", style = textStyle(15, FontWeight.Bold), color = c.ink, modifier = Modifier.padding(start = 4.dp))
        val missing = tried && selected.isEmpty()
        Text(
            if (missing) "1 つ以上選んでください" else "まとめて行ったものは、いくつでも選べます", style = textStyle(13),
            color = if (missing) c.warn else c.sub, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 14.dp)) {
            data.items.forEach { item ->
                val on = item.id in selected
                FilterChip(
                    on, { selected = if (on) selected.filter { it != item.id }.toLongArray() else selected + item.id },
                    label = { Text(item.name, style = textStyle(14, if (on) FontWeight.Bold else FontWeight.Medium)) },
                    leadingIcon = if (on) ({ Glyph(R.drawable.ic_ok, 18.dp, c.bg) }) else null,
                    shape = CircleShape,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.ink, selectedLabelColor = c.bg, containerColor = c.raised, labelColor = c.ink),
                    border = FilterChipDefaults.filterChipBorder(true, on, borderColor = c.edge),
                )
            }
        }
        Group {
            DateLine("日付", date, data.today, null) { epochDay = it.toEpochDay() }
            InputLine(
                "総走行距離", odo,
                {
                    odo = it.filter { ch -> ch.isDigit() || ch == ',' }
                    odoTouched = true
                    unsure = false
                },
                "km",
                hint = previous?.let { "前回の記録は ${Fmt.km(it)} km です" } ?: "メーターの値を入れてください",
                warning = when {
                    below -> "前回の ${Fmt.km(previous!!)} km より小さい値です。合っているか確かめてください"
                    unsure -> "自信がありません。メーターと見比べてください"
                    else -> null
                },
                error = if (tried && km == null) "数字で入れてください（例：48,746）" else null,
                action = { RoundButton("メーターを撮る", { shooting = true }) { Glyph(R.drawable.ic_gauge) } },
            )
            InputLine(
                "費用", cost, { cost = it.filter { ch -> ch.isDigit() || ch == ',' } }, "円", placeholder = "0",
                error = if (yen == null) "数字で入れてください（例：12,800）" else null,
            )
            InputLine("メモ", memo, { memo = it }, "", keyboard = KeyboardType.Text, numeric = false, placeholder = "お店や部品の品番など")
        }
    }
    if (leaving) Ask("入力した内容を捨てますか", "この整備は、まだ保存していません。", "捨てる", "入力に戻る", { leaving = false }, onClose)
    if (confirmDelete && original != null) {
        Ask("この整備を削除しますか", "${Fmt.date(original.date)} の記録を削除します。元に戻せません。", "削除する", "残す", { confirmDelete = false }) {
            onDelete(original.id)
            onClose()
        }
    }
}

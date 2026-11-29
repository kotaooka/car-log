package io.github.kotaooka.carlog.ui.items

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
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
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.components.NumberField
import io.github.kotaooka.carlog.ui.components.OptionalDateField
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SectionTitle
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.theme.CarTheme
import java.time.LocalDate

@Composable
fun ItemEditScreen(
    data: AppData,
    editId: Long?,
    onSave: (MaintenanceItem) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val original = editId?.let { id -> data.items.firstOrNull { it.id == id } }
    var name by rememberSaveable { mutableStateOf(original?.name ?: "") }
    var km by rememberSaveable { mutableStateOf(original?.intervalKm?.toString() ?: "") }
    var months by rememberSaveable { mutableStateOf(original?.intervalMonths?.toString() ?: "") }
    var baseDay by rememberSaveable { mutableStateOf(original?.baseDate?.toEpochDay()) }
    var baseKm by rememberSaveable { mutableStateOf(original?.baseKm?.toString() ?: "") }
    var overrideDay by rememberSaveable { mutableStateOf(original?.overrideDate?.toEpochDay()) }
    var overrideKm by rememberSaveable { mutableStateOf(original?.overrideKm?.toString() ?: "") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val c = CarTheme.colors

    val kmValue = km.takeIf { it.isNotBlank() }?.let { Input.wholeNumber(it) }
    val monthsValue = months.takeIf { it.isNotBlank() }?.let { Input.wholeNumber(it, 240) }
    val baseKmValue = baseKm.takeIf { it.isNotBlank() }?.let { Input.wholeNumber(it) }
    val overrideKmValue = overrideKm.takeIf { it.isNotBlank() }?.let { Input.wholeNumber(it) }
    val kmBad = km.isNotBlank() && (kmValue == null || kmValue == 0)
    val monthsBad = months.isNotBlank() && (monthsValue == null || monthsValue == 0)
    val baseKmBad = baseKm.isNotBlank() && baseKmValue == null
    val overrideKmBad = overrideKm.isNotBlank() && overrideKmValue == null
    val valid = name.isNotBlank() && !kmBad && !monthsBad && !baseKmBad && !overrideKmBad

    val hasOverride = overrideDay != null || overrideKmValue != null
    val overrideChanged = original == null ||
        original.overrideDate?.toEpochDay() != overrideDay || original.overrideKm != overrideKmValue

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        TopBar(if (original == null) "項目を追加" else "項目を直す", onBack = onClose, close = true) {
            if (original != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = "この項目を削除する", tint = c.ink) }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NumberField("項目名", name, { name = it }, Modifier.fillMaxWidth(), keyboard = KeyboardType.Text, numeric = false, placeholder = "例：ブレーキパッド",
                error = if (tried && name.isBlank()) "項目名を入れてください" else null)
            SectionTitle("交換・点検の間隔", Modifier.padding(top = 4.dp))
            Text("片方だけでも構いません。両方入れると早く来る方を次回にします", style = MaterialTheme.typography.labelMedium, color = c.sub)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField("距離", km, { km = it.filter { ch -> ch.isDigit() || ch == ',' } }, Modifier.weight(1f), suffix = "km ごと", error = if (kmBad) "1 以上の数字" else null)
                NumberField("期間", months, { months = it.filter { ch -> ch.isDigit() } }, Modifier.weight(1f), suffix = "か月ごと", error = if (monthsBad) "1〜240" else null)
            }
            SectionTitle("前回の実施", Modifier.padding(top = 4.dp))
            Text("整備の記録が無いときに使います。記録の方が新しければ記録を使います", style = MaterialTheme.typography.labelMedium, color = c.sub)
            OptionalDateField("前回の日付", baseDay?.let(LocalDate::ofEpochDay), { baseDay = it?.toEpochDay() }, Modifier.fillMaxWidth(), data.today)
            NumberField("前回の総走行距離", baseKm, { baseKm = it.filter { ch -> ch.isDigit() || ch == ',' } }, Modifier.fillMaxWidth(), suffix = "km", error = if (baseKmBad) "数字で入れてください" else null)
            SectionTitle("次回を直接入れる", Modifier.padding(top = 4.dp))
            Text("車検の満了日や、メンテナンスインジケーターに出た次回を入れます。次にこの項目の整備を記録すると、間隔の計算に戻ります", style = MaterialTheme.typography.labelMedium, color = c.sub)
            OptionalDateField("次回の日付", overrideDay?.let(LocalDate::ofEpochDay), { overrideDay = it?.toEpochDay() }, Modifier.fillMaxWidth(), data.today)
            NumberField("次回の総走行距離", overrideKm, { overrideKm = it.filter { ch -> ch.isDigit() || ch == ',' } }, Modifier.fillMaxWidth(), suffix = "km", error = if (overrideKmBad) "数字で入れてください" else null)
        }
        PrimaryButton(
            "保存する",
            onClick = {
                tried = true
                if (!valid) return@PrimaryButton
                onSave(
                    MaintenanceItem(
                        id = original?.id ?: 0,
                        name = name.trim(),
                        intervalKm = kmValue,
                        intervalMonths = monthsValue,
                        baseDate = baseDay?.let(LocalDate::ofEpochDay),
                        baseKm = baseKmValue,
                        overrideDate = overrideDay?.let(LocalDate::ofEpochDay),
                        overrideKm = overrideKmValue,
                        overrideSetOn = when {
                            !hasOverride -> null
                            overrideChanged -> data.today
                            else -> original?.overrideSetOn ?: data.today
                        },
                        sortOrder = original?.sortOrder ?: ((data.items.maxOfOrNull { it.sortOrder } ?: -1) + 1),
                    ),
                )
                onClose()
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
    if (confirmDelete && original != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("「${original.name}」を削除しますか") },
            text = { Text("項目を削除すると、整備の記録からもこの項目が外れます。元に戻せません。") },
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

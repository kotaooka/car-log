package io.github.kotaooka.carlog.ui.fuel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import io.github.kotaooka.carlog.domain.FuelEconomy
import io.github.kotaooka.carlog.domain.Input
import io.github.kotaooka.carlog.domain.OdometerCheck
import io.github.kotaooka.carlog.domain.model.FuelEntry
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.Card
import io.github.kotaooka.carlog.ui.components.DateField
import io.github.kotaooka.carlog.ui.components.DisplayWindow
import io.github.kotaooka.carlog.ui.components.NumberField
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SegmentText
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.components.WindowLabel
import io.github.kotaooka.carlog.ui.theme.CarTheme
import java.time.LocalDate

@Composable
fun FuelEditScreen(
    data: AppData,
    editId: Long?,
    onSave: (FuelEntry) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val original = editId?.let { id -> data.fuel.firstOrNull { it.id == id } }
    var epochDay by rememberSaveable { mutableLongStateOfCompat(original?.date?.toEpochDay() ?: data.today.toEpochDay()) }
    var odo by rememberSaveable { mutableStringState(original?.odometerKm?.toString() ?: "") }
    var liters by rememberSaveable { mutableStringState(original?.let { Input.litersText(it.centiliters) } ?: "") }
    var price by rememberSaveable { mutableStringState(original?.priceYen?.toString() ?: "") }
    var full by rememberSaveable { androidx.compose.runtime.mutableStateOf(original?.fullTank ?: true) }
    var memo by rememberSaveable { mutableStringState(original?.memo ?: "") }
    var tried by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var confirmDelete by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }

    val date = LocalDate.ofEpochDay(epochDay)
    val odoValue = Input.wholeNumber(odo)
    val cl = Input.centiliters(liters)?.takeIf { it > 0 }
    val yen = Input.wholeNumber(price)
    val previous = OdometerCheck.previousKm(data.fuel, data.records, date, excludeFuelId = original?.id)
    val below = odoValue != null && OdometerCheck.isBelowPrevious(odoValue, previous)
    val draft = if (odoValue != null && cl != null && yen != null) {
        FuelEntry(original?.id ?: 0, date, odoValue, cl, yen, full, memo.trim())
    } else null
    val kmPerL = draft?.let { FuelEconomy.kmPerLIfSaved(data.fuel, it) }
    val unit = if (cl != null && yen != null) FuelEconomy.unitPrice(cl, yen) else null
    val c = CarTheme.colors

    Column(
        Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().imePadding(),
    ) {
        TopBar(if (original == null) "給油を記録" else "給油を直す", onBack = onClose, close = true) {
            if (original != null) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = "この給油を削除する", tint = c.ink) }
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DateField("日付", date, { epochDay = it.toEpochDay() }, Modifier.fillMaxWidth(), data.today)
            NumberField(
                "総走行距離", odo, { odo = it.filter { ch -> ch.isDigit() || ch == ',' } }, Modifier.fillMaxWidth(), suffix = "km",
                hint = when {
                    previous == null -> "メーターの総走行距離を入れてください"
                    odoValue != null -> "前回 ${Fmt.km(previous)} km から +${Fmt.km(odoValue - previous)} km"
                    else -> "前回 ${Fmt.km(previous)} km"
                },
                error = when {
                    below -> "前回の記録（${Fmt.km(previous!!)} km）より小さい値です。合っているか確かめてください"
                    tried && odoValue == null -> "総走行距離を数字で入れてください（例：48746）"
                    else -> null
                },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(
                    "給油量", liters, { liters = it.filter { ch -> ch.isDigit() || ch == '.' } }, Modifier.weight(1f), suffix = "L",
                    keyboard = KeyboardType.Decimal,
                    error = if (tried && cl == null) "例：29.6" else null,
                )
                NumberField(
                    "金額", price, { price = it.filter { ch -> ch.isDigit() || ch == ',' } }, Modifier.weight(1f), suffix = "円",
                    error = if (tried && yen == null) "例：5180" else null,
                )
            }
            Card(
                Modifier.fillMaxWidth().toggleable(value = full, role = Role.Switch, onValueChange = { full = it }),
            ) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("満タンにした", style = MaterialTheme.typography.bodyLarge, color = c.ink)
                        Text(if (full) "前回の満タンからの燃費を出します" else "燃費は次の満タンでまとめて出します", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    }
                    Switch(checked = full, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = c.needle, checkedThumbColor = c.dial))
                }
            }
            NumberField("メモ", memo, { memo = it }, Modifier.fillMaxWidth(), keyboard = KeyboardType.Text, numeric = false, placeholder = "スタンド名など")
            DisplayWindow(Modifier.fillMaxWidth()) {
                Row {
                    Column(Modifier.weight(1f)) {
                        WindowLabel("この給油の燃費")
                        Row(verticalAlignment = Alignment.Bottom) {
                            SegmentText(kmPerL?.let { Fmt.one(it) } ?: "--.-", 32, Modifier.padding(top = 6.dp))
                            WindowLabel(" km/L", Modifier.padding(bottom = 2.dp))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        WindowLabel("単価")
                        Row(verticalAlignment = Alignment.Bottom) {
                            SegmentText(unit?.let { Fmt.whole(it).replace(",", "") } ?: "---", 32, Modifier.padding(top = 6.dp))
                            WindowLabel(" 円/L", Modifier.padding(bottom = 2.dp))
                        }
                    }
                }
                if (!full) WindowLabel("途中までの給油は燃費を出しません", Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(4.dp))
        }
        PrimaryButton(
            "保存する",
            onClick = {
                tried = true
                if (draft != null) {
                    onSave(draft)
                    onClose()
                }
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }

    if (confirmDelete && original != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("この給油を削除しますか") },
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

private fun mutableStringState(v: String) = androidx.compose.runtime.mutableStateOf(v)
private fun mutableLongStateOfCompat(v: Long) = androidx.compose.runtime.mutableLongStateOf(v)

package io.github.kotaooka.carlog.ui.items

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.Input
import io.github.kotaooka.carlog.domain.model.MaintenanceItem
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.Ask
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.Heading
import io.github.kotaooka.carlog.ui.components.InputLine
import io.github.kotaooka.carlog.ui.components.OptionalDateLine
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.RoundButton
import io.github.kotaooka.carlog.ui.home.Glyph
import java.time.LocalDate

private fun digits(text: String) = text.filter { it.isDigit() || it == ',' }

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
    var km by rememberSaveable { mutableStateOf(original?.intervalKm?.let { Fmt.km(it) } ?: "") }
    var months by rememberSaveable { mutableStateOf(original?.intervalMonths?.toString() ?: "") }
    var baseDay by rememberSaveable { mutableStateOf(original?.baseDate?.toEpochDay()) }
    var baseKm by rememberSaveable { mutableStateOf(original?.baseKm?.let { Fmt.km(it) } ?: "") }
    var overrideDay by rememberSaveable { mutableStateOf(original?.overrideDate?.toEpochDay()) }
    var overrideKm by rememberSaveable { mutableStateOf(original?.overrideKm?.let { Fmt.km(it) } ?: "") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }

    val kmValue = Input.wholeNumber(km)
    val monthsValue = Input.wholeNumber(months, 240)
    val baseKmValue = Input.wholeNumber(baseKm)
    val overrideKmValue = Input.wholeNumber(overrideKm)
    val kmBad = km.isNotBlank() && (kmValue == null || kmValue == 0)
    val monthsBad = months.isNotBlank() && (monthsValue == null || monthsValue == 0)
    val baseKmBad = baseKm.isNotBlank() && baseKmValue == null
    val overrideKmBad = overrideKm.isNotBlank() && overrideKmValue == null
    val twin = data.items.any { it.id != original?.id && it.name == name.trim() }
    val valid = name.isNotBlank() && !twin && !kmBad && !monthsBad && !baseKmBad && !overrideKmBad

    val hasOverride = overrideDay != null || overrideKmValue != null
    val overrideChanged = original == null || original.overrideDate?.toEpochDay() != overrideDay || original.overrideKm != overrideKmValue
    val draft = MaintenanceItem(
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
            else -> original.overrideSetOn ?: data.today
        },
        sortOrder = original?.sortOrder ?: ((data.items.maxOfOrNull { it.sortOrder } ?: -1) + 1),
    )
    val changed = if (original != null) draft != original else listOf(name, km, months, baseKm, overrideKm).any { it.isNotBlank() } || baseDay != null || overrideDay != null
    BackHandler(changed) { leaving = true }

    FormPage(
        if (original == null) "項目を足す" else "項目を直す", { if (changed) leaving = true else onClose() },
        action = { if (original != null) RoundButton("この項目を削除する", { confirmDelete = true }) { Glyph(R.drawable.ic_trash) } },
        bottom = {
            PrimaryButton(
                if (original == null) "項目を足す" else "保存する",
                {
                    tried = true
                    if (valid) {
                        onSave(draft)
                        onClose()
                    }
                },
                Modifier.fillMaxWidth(),
            )
        },
    ) {
        Group {
            InputLine(
                "項目の名前", name, { name = it }, "", keyboard = KeyboardType.Text, numeric = false, placeholder = "例：ブレーキパッド",
                error = if (twin) "同じ名前の項目があります" else if (tried && name.isBlank()) "名前を入れてください（例：ブレーキパッド）" else null,
            )
        }
        Heading("交換・点検の間隔", note = "片方だけでも構いません。両方入れると、早く来る方を次回にします")
        Group {
            InputLine("距離", km, { km = digits(it) }, "km ごと", error = if (kmBad) "1 以上の数字で入れてください" else null)
            InputLine("期間", months, { months = it.filter(Char::isDigit) }, "か月ごと", error = if (monthsBad) "1 から 240 までの数字で入れてください" else null)
        }
        Heading("前回の実施", note = "整備の記録が無いときに使います。記録の方が新しければ、記録を使います")
        Group {
            OptionalDateLine("前回の日付", baseDay?.let(LocalDate::ofEpochDay), data.today) { baseDay = it?.toEpochDay() }
            InputLine("前回の総走行距離", baseKm, { baseKm = digits(it) }, "km", error = if (baseKmBad) "数字で入れてください" else null)
        }
        Heading("次回を直接入れる", note = "車検の満了日や、車の画面に出た次回の時期を入れます。この項目の整備を次に記録すると、間隔の計算に戻ります")
        Group {
            OptionalDateLine("次回の日付", overrideDay?.let(LocalDate::ofEpochDay), data.today) { overrideDay = it?.toEpochDay() }
            InputLine("次回の総走行距離", overrideKm, { overrideKm = digits(it) }, "km", error = if (overrideKmBad) "数字で入れてください" else null)
        }
    }
    if (leaving) Ask("変更を捨てますか", "この項目の変更は、まだ保存していません。", "捨てる", "入力に戻る", { leaving = false }, onClose)
    if (confirmDelete && original != null) {
        Ask("「${original.name}」を削除しますか", "整備の記録からも、この項目が外れます。元に戻せません。", "削除する", "残す", { confirmDelete = false }) {
            onDelete(original.id)
            onClose()
        }
    }
}

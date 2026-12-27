package io.github.kotaooka.carlog.ui.wash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.kotaooka.carlog.domain.model.WashRecord
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.Ask
import io.github.kotaooka.carlog.ui.components.ChoiceChip
import io.github.kotaooka.carlog.ui.components.ChoiceLine
import io.github.kotaooka.carlog.ui.components.DateLine
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.InputLine
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.RoundButton
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle
import java.time.LocalDate

const val KIND_NAME_MAX = 20

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WashEditScreen(
    data: AppData,
    editId: Long?,
    onAddKind: (String, (Long) -> Unit) -> Unit,
    onSave: (WashRecord) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val c = CarTheme.colors
    val original = editId?.let { id -> data.wash.records.firstOrNull { it.id == id } }
    var epochDay by rememberSaveable { mutableLongStateOf(original?.date?.toEpochDay() ?: data.today.toEpochDay()) }
    var selected by rememberSaveable { mutableStateOf(original?.kindIds?.toLongArray() ?: LongArray(0)) }
    var cost by rememberSaveable { mutableStateOf(original?.costYen?.takeIf { it > 0 }?.let { Fmt.km(it) } ?: "") }
    var atShop by rememberSaveable { mutableStateOf(original?.atShop) }
    var memo by rememberSaveable { mutableStateOf(original?.memo ?: "") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }

    val date = LocalDate.ofEpochDay(epochDay)
    val yen = if (cost.isBlank()) 0 else Input.wholeNumber(cost)
    val draft = yen?.let { WashRecord(original?.id ?: 0, date, it, atShop, memo.trim(), selected.toList()) }
    val changed = if (original != null) draft?.copy(kindIds = draft.kindIds.sorted()) != original.copy(kindIds = original.kindIds.sorted())
    else selected.isNotEmpty() || cost.isNotBlank() || atShop != null || memo.isNotBlank()
    BackHandler(changed) { leaving = true }

    FormPage(
        if (original == null) "洗車を記録" else "洗車の記録を直す", { if (changed) leaving = true else onClose() },
        action = { if (original != null) RoundButton("この記録を削除する", { confirmDelete = true }) { Glyph(R.drawable.ic_trash) } },
        bottom = {
            PrimaryButton(
                if (original == null) "洗車を保存する" else "保存する",
                {
                    tried = true
                    if (draft != null && selected.isNotEmpty()) {
                        onSave(draft)
                        onClose()
                    }
                },
                Modifier.fillMaxWidth(),
            )
        },
    ) {
        val missing = tried && selected.isEmpty()
        Text("やったこと", style = textStyle(15, FontWeight.Bold), color = c.ink, modifier = Modifier.padding(start = 4.dp))
        Text(
            if (missing) "1 つ以上選んでください" else "同じ日にやったものは、いくつでも選べます", style = textStyle(13),
            color = if (missing) c.warn else c.sub, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 14.dp)) {
            data.wash.kinds.forEach { kind ->
                val on = kind.id in selected
                ChoiceChip(kind.name, on, { selected = if (on) selected.filter { it != kind.id }.toLongArray() else selected + kind.id })
            }
            ChoiceChip("種類を足す", false, { naming = true }, R.drawable.ic_pick)
        }
        Group {
            DateLine("日付", date, data.today, if (date.isAfter(data.today)) "先の日付です。その日が来るまで、前回の日数には数えません" else null) { epochDay = it.toEpochDay() }
            ChoiceLine("どこで", listOf(false, true), atShop, { placeText(it)!! }) { atShop = it }
            InputLine(
                "費用", cost, { cost = it.filter { ch -> ch.isDigit() || ch == ',' } }, "円", placeholder = "0",
                error = if (yen == null) "数字で入れてください（例：1,500）" else null,
            )
            InputLine("メモ", memo, { memo = it }, "", keyboard = KeyboardType.Text, numeric = false, placeholder = "使った商品など")
        }
    }
    if (naming) {
        KindDialog({ naming = false }) { name ->
            naming = false
            val twin = data.wash.kinds.firstOrNull { it.name == name }
            if (twin == null) onAddKind(name) { selected += it } else if (twin.id !in selected) selected += twin.id
        }
    }
    if (leaving) Ask("入力した内容を捨てますか", "この洗車は、まだ保存していません。", "捨てる", "入力に戻る", { leaving = false }, onClose)
    if (confirmDelete && original != null) {
        Ask("この記録を削除しますか", "${Fmt.date(original.date)} の洗車の記録を削除します。元に戻せません。", "削除する", "残す", { confirmDelete = false }) {
            onDelete(original.id)
            onClose()
        }
    }
}

@Composable
private fun KindDialog(onClose: () -> Unit, onName: (String) -> Unit) {
    val c = CarTheme.colors
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = c.surface,
        title = { Text("足す種類の名前", style = textStyle(19, FontWeight.Bold)) },
        text = {
            OutlinedTextField(
                text, { text = it.take(KIND_NAME_MAX) }, singleLine = true, label = { Text("例：鉄粉取り") }, textStyle = textStyle(16), shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.ink, focusedLabelColor = c.ink, cursorColor = c.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onName(text.trim()) }, enabled = text.isNotBlank()) {
                Text("足す", style = textStyle(15, FontWeight.Bold), color = if (text.isNotBlank()) c.accent else c.sub)
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("やめる", style = textStyle(15, FontWeight.Bold), color = c.ink) } },
    )
}

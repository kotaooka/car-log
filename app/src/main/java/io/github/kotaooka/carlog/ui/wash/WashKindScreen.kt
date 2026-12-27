package io.github.kotaooka.carlog.ui.wash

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
import io.github.kotaooka.carlog.domain.model.WashKind
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.components.Ask
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.Heading
import io.github.kotaooka.carlog.ui.components.InputLine
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.RoundButton
import io.github.kotaooka.carlog.ui.home.Glyph

@Composable
fun WashKindScreen(data: AppData, editId: Long?, noticesOff: Boolean, onSave: (WashKind) -> Unit, onDelete: (Long) -> Unit, onClose: () -> Unit) {
    val original = editId?.let { id -> data.wash.kinds.firstOrNull { it.id == id } }
    var name by rememberSaveable { mutableStateOf(original?.name ?: "") }
    var months by rememberSaveable { mutableStateOf(original?.intervalMonths?.toString() ?: "") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }

    val interval = Input.wholeNumber(months, 240)
    val bad = months.isNotBlank() && (interval == null || interval == 0)
    val twin = !saved && data.wash.kinds.any { it.id != original?.id && it.name == name.trim() }
    val draft = WashKind(original?.id ?: 0, name.trim(), interval, original?.sortOrder ?: data.wash.nextOrder)
    val changed = if (original != null) draft != original || bad else name.isNotBlank() || months.isNotBlank()
    BackHandler(changed) { leaving = true }

    FormPage(
        if (original == null) "種類を足す" else "種類を直す", { if (changed) leaving = true else onClose() },
        action = { if (original != null) RoundButton("この種類を削除する", { confirmDelete = true }) { Glyph(R.drawable.ic_trash) } },
        bottom = {
            PrimaryButton(
                if (original == null) "種類を足す" else "保存する",
                {
                    tried = true
                    if (name.isNotBlank() && !twin && !bad) {
                        saved = true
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
                "名前", name, { name = it.take(KIND_NAME_MAX) }, "", keyboard = KeyboardType.Text, numeric = false, placeholder = "例：鉄粉取り",
                error = if (twin) "同じ名前の種類があります" else if (tried && name.isBlank()) "名前を入れてください（例：鉄粉取り）" else null,
            )
        }
        Heading("お知らせ", note = "間隔を入れると、前回から数えて 7 日前と当日に通知します。空のままなら知らせません")
        Group {
            InputLine(
                "間隔", months, { months = it.filter(Char::isDigit) }, "か月ごと",
                error = if (bad) "1 から 240 までの数字で入れてください" else null,
                warning = if (noticesOff && interval != null) "通知が切れているので届きません。端末の設定で car-log の通知を許可してください" else null,
            )
        }
    }
    if (leaving) Ask("変更を捨てますか", "この種類の変更は、まだ保存していません。", "捨てる", "入力に戻る", { leaving = false }, onClose)
    if (confirmDelete && original != null) {
        val used = data.wash.records.count { original.id in it.kindIds }
        Ask(
            "「${original.name}」を削除しますか", if (used > 0) "$used 件の洗車の記録からも、この種類が外れます。元に戻せません。" else "元に戻せません。", "削除する", "残す", { confirmDelete = false },
        ) {
            onDelete(original.id)
            onClose()
        }
    }
}

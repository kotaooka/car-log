package io.github.kotaooka.carlog.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.data.backup.AutoBackup
import io.github.kotaooka.carlog.domain.AutoBackupState
import io.github.kotaooka.carlog.ui.clockText
import io.github.kotaooka.carlog.ui.components.Ask
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.Heading
import io.github.kotaooka.carlog.ui.components.LinkLine
import io.github.kotaooka.carlog.ui.components.Notice
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.components.SwitchLine
import io.github.kotaooka.carlog.ui.dayOf
import io.github.kotaooka.carlog.ui.dayText
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle
import java.time.LocalDate

const val EVERYTHING = "通った道・場所の名前・車の写真も含める"
const val EVERYTHING_NOTE = "含めると、家や勤め先の位置や車のナンバーが分かるファイルになります"

private const val WAIT = "控えを残しています。終わってからもう一度押してください"
private const val NO_PICKER = "ファイルの保存先を選ぶアプリがありません"

private fun ActivityResultLauncher<String>.launchOr(failed: () -> Unit) {
    if (runCatching { launch(AutoBackup.FILE_NAME) }.isFailure) failed()
}

fun savedText(state: AutoBackupState, today: LocalDate): String =
    state.savedAtMs?.let { "最後に残したのは ${dayText(dayOf(it), today)} ${clockText(it)}" } ?: "まだ残していません"

class BackupActions(
    val choose: (Uri, Boolean, Boolean) -> Unit,
    val keepOld: () -> Unit,
    val everything: (Boolean) -> Unit,
    val now: () -> Unit,
    val stop: () -> Unit,
    val tell: (String) -> Unit,
    val back: () -> Unit,
)

@Composable
fun BackupScreen(state: AutoBackupState?, today: LocalDate, busy: Boolean, overwriting: Pair<Uri, Boolean>?, actions: BackupActions) {
    val c = CarTheme.colors
    var wish by rememberSaveable { mutableStateOf(true) }
    var stopping by rememberSaveable { mutableStateOf(false) }
    val everything = state?.everything ?: wish
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { actions.choose(it, everything, false) } }
    val asker = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { picker.launchOr { actions.tell(NO_PICKER) } }
    val context = LocalContext.current
    val pick = {
        when {
            busy -> actions.tell(WAIT)
            Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED -> asker.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> picker.launchOr { actions.tell(NO_PICKER) }
        }
    }

    FormPage("自動の控え", actions.back, close = false) {
        Text("1 日 1 回、記録が変わっていたら、選んだ 1 つのファイルに書き直します。アプリを開く必要はありません。", style = textStyle(14, line = 1.65f), color = c.sub, modifier = Modifier.padding(horizontal = 4.dp))
        state?.problem?.let { Notice(it.title, it.detail, Modifier.padding(top = 14.dp)) }
        if (state != null) {
            Heading("保存先", note = "押すと選び直せます")
            Group { LinkLine(R.drawable.ic_backup, state.name, savedText(state, today)) { pick() } }
            if (AutoBackup.onDevice(state)) {
                Text("このファイルは端末の中にあります。端末が故障したり無くしたりすると、一緒に消えます。", style = textStyle(13, line = 1.6f), color = c.ink, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp))
            }
        }
        Heading("残すもの", note = "給油・整備・項目と、走行の日時と距離は、いつも残します")
        Group {
            SwitchLine(EVERYTHING, EVERYTHING_NOTE, everything) { if (busy) actions.tell(WAIT) else if (state == null) wish = it else actions.everything(it) }
        }
        if (state == null) {
            PrimaryButton("保存先を選んで始める", pick, Modifier.fillMaxWidth().padding(top = 18.dp), enabled = !busy)
        } else {
            PrimaryButton(if (busy) "残しています" else "今すぐ残す", actions.now, Modifier.fillMaxWidth().padding(top = 18.dp), enabled = !busy)
            SecondaryButton("自動の控えをやめる", { stopping = true }, Modifier.fillMaxWidth().padding(top = 10.dp))
        }
        Heading("保存先の選び方")
        Text(
            "Google ドライブなど端末の外の保存先を選ぶと、端末が故障しても残ります。その場合、ファイルは選んだサービスに送られます。ファイルは暗号化していません。\n\n" +
                "戻すときは、設定の「読み込む」でこのファイルを選びます。",
            style = textStyle(14, line = 1.65f), color = c.sub, modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
    overwriting?.let { (uri, all) ->
        Ask(
            "このファイルに上書きしますか", "選んだファイルには、すでに中身があります。前の控えなら、先に設定の「読み込む」で記録を戻してください。上書きすると、前の中身は戻せません。",
            "上書きする", "やめる", actions.keepOld,
        ) { actions.choose(uri, all, true) }
    }
    if (stopping) {
        Ask("自動の控えをやめますか", "これからは控えを残しません。残したファイルは消えません。", "やめる", "続ける", { stopping = false }) {
            stopping = false
            actions.stop()
        }
    }
}

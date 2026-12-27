package io.github.kotaooka.carlog.ui.settings

import io.github.kotaooka.carlog.domain.Trouble
import io.github.kotaooka.carlog.domain.AutoBackupState
import android.content.ActivityNotFoundException
import android.content.Context
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.kotaooka.carlog.BuildConfig
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.data.Snapshot
import io.github.kotaooka.carlog.domain.Input
import io.github.kotaooka.carlog.drive.CarLink
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.components.Ask
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.Heading
import io.github.kotaooka.carlog.ui.components.InputLine
import io.github.kotaooka.carlog.ui.components.LinkLine
import io.github.kotaooka.carlog.ui.components.SwitchLine
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.widget.CarWidget
import io.github.kotaooka.carlog.ui.theme.LocalAppColor
import io.github.kotaooka.carlog.ui.theme.textStyle
import java.time.LocalDate
import java.time.format.DateTimeFormatter

const val REPO_URL = "https://github.com/kotaooka/car-log"

const val MAP_NOTE = "OpenFreeMap から、表示する範囲の地図を読み込みます"
const val PLACE_NOTE = "出発地と到着地の緯度・経度を、端末の地名検索（多くは Google）に送ります。番地は出しません"

fun openLink(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    true
} catch (e: ActivityNotFoundException) {
    false
}

class SettingsActions(
    val carName: (String) -> Unit,
    val tank: (Int?) -> Unit,
    val map: (Boolean) -> Unit,
    val places: (Boolean) -> Unit,
    val car: () -> Unit,
    val items: () -> Unit,
    val clearTrips: () -> Unit,
    val export: (Uri, Boolean) -> Unit,
    val import: (Uri) -> Unit,
    val confirmImport: () -> Unit,
    val cancelImport: () -> Unit,
    val licenses: () -> Unit,
    val color: () -> Unit,
    val backup: () -> Unit,
    val photo: () -> Unit,
    val tell: (String) -> Unit,
    val back: () -> Unit,
)

@Composable
fun SettingsScreen(data: AppData, pendingImport: Snapshot?, backup: AutoBackupState?, actions: SettingsActions) {
    val c = CarTheme.colors
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(data.carName) }
    var tank by rememberSaveable { mutableStateOf(data.tankLiters?.toString() ?: "") }
    var withPaths by rememberSaveable { mutableStateOf(false) }
    var exporting by rememberSaveable { mutableStateOf(false) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(data.carName) { if (name.trim() != data.carName) name = data.carName }
    LaunchedEffect(data.tankLiters) { if (Input.wholeNumber(tank, 200)?.takeIf { it > 0 } != data.tankLiters && data.tankLiters != null) tank = data.tankLiters.toString() }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { actions.export(it, withPaths) } }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(actions.import) }
    val car = remember { CarLink(context).name }
    var trouble by remember { mutableStateOf<Trouble?>(null) }
    var notified by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        trouble = CarLink(context).trouble()
        notified = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    val tankBad = tank.isNotBlank() && (Input.wholeNumber(tank, 200) ?: 0) == 0

    FormPage("設定", actions.back, close = false) {
        Heading("車", Modifier)
        Group {
            LinkLine(R.drawable.ic_photo, "車の写真", "ホームとウィジェットに出す写真", onClick = actions.photo)
            LinkLine(R.drawable.ic_paint, "アプリの色", LocalAppColor.current.label, onClick = actions.color)
            InputLine(
                "車の名前", name,
                {
                    name = it.take(30)
                    actions.carName(name.trim())
                },
                "", keyboard = KeyboardType.Text, numeric = false, placeholder = "例：マイカー",
            )
            InputLine(
                "タンクの容量", tank,
                {
                    tank = it.filter(Char::isDigit)
                    actions.tank(Input.wholeNumber(tank, 200)?.takeIf { v -> v > 0 })
                },
                "L", hint = "走れる距離の計算に使用", error = if (tankBad) "1 から 200 までの数字で入れてください" else null,
            )
            LinkLine(R.drawable.ic_car_bt, "走行の自動記録", trouble?.title ?: if (car == null) "車の Bluetooth を選んでください" else "${car}とつながると記録します", onClick = actions.car)
            LinkLine(R.drawable.ic_wrench, "整備の項目と間隔", "${data.items.size} 項目", onClick = actions.items)
            LinkLine(R.drawable.ic_bell, "整備の時期の通知", if (notified) "出しています。種類ごとの切り替えは端末の設定で行います" else "端末の設定で切れています") {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }
        }

        if (remember { AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true }) {
            Heading("ホーム画面")
            Group {
                LinkLine(R.drawable.ic_gauge, "ウィジェットを置く", "総走行距離と次の整備を、端末のホーム画面に出します") {
                    AppWidgetManager.getInstance(context).requestPinAppWidget(CarWidget.name(context), null, null)
                }
            }
        }

        Heading("地図と地名")
        Group {
            SwitchLine("地図を出す", MAP_NOTE, data.mapOn, onChange = actions.map)
            SwitchLine("地名を自動で出す", PLACE_NOTE, data.placesOn, onChange = actions.places)
        }

        Heading("データ")
        Group {
            LinkLine(R.drawable.ic_backup, "自動の控え", if (backup == null) "切れています。1 日 1 回、選んだファイルに残せます" else backup.problem?.title ?: savedText(backup, data.today), onClick = actions.backup)
            LinkLine(R.drawable.ic_export, "書き出す", "機種変更や控えのためのファイル（.json）を作ります") { exporting = true }
            LinkLine(R.drawable.ic_import, "読み込む", "書き出したファイルの中身に置き換えます") {
                importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            }
            LinkLine(R.drawable.ic_trash, "走行の記録をまとめて消す", "走行 ${data.summaries.size} 件。給油・整備・洗車は残ります") { if (data.summaries.isEmpty() && data.trips.isEmpty()) actions.tell("走行の記録はありません") else clearing = true }
        }

        Heading("このアプリについて")
        Group {
            LinkLine(R.drawable.ic_open, "car-log v${BuildConfig.VERSION_NAME}", "ソースコードと最新版（GitHub）", go = R.drawable.ic_open) {
                if (!openLink(context, REPO_URL)) actions.tell("ブラウザがありません。${REPO_URL.removePrefix("https://")} を開いてください")
            }
            LinkLine(R.drawable.ic_book, "ライセンス", "アプリ・書体・地図・絵", onClick = actions.licenses)
        }
        Text(
            "外へ送るのは、上の「地図と地名」と、写真の読み取りで使う ML Kit の動作の情報（機種や処理時間など）です。給油・整備・洗車・通った道の内容は、「自動の控え」か「書き出す」で端末の外の保存先を選んだときだけ、そこへ送られます。駐車位置の「地図アプリで開く」を押すと、その場所を端末の地図アプリに渡します。" +
                "端末の Google バックアップが有効なら、通った道・場所・車の写真を除く記録がバックアップに入ります。",
            style = textStyle(13, line = 1.65f), color = c.sub, modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
        )
    }

    if (exporting) {
        AlertDialog(
            onDismissRequest = { exporting = false },
            containerColor = c.surface,
            title = { Text("記録を書き出す", style = textStyle(19, FontWeight.Bold)) },
            text = {
                Column {
                    Text("給油・整備・洗車と、走行の日時と距離を書き出します。", style = textStyle(14, line = 1.65f))
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp).toggleable(withPaths, role = Role.Checkbox) { withPaths = it }.heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(withPaths, null, colors = CheckboxDefaults.colors(checkedColor = c.ink, checkmarkColor = c.bg))
                        Text(EVERYTHING, style = textStyle(15, FontWeight.Bold), modifier = Modifier.padding(start = 12.dp))
                    }
                    Text("$EVERYTHING_NOTE。人に渡すときは外してください。", style = textStyle(13, line = 1.6f), color = c.sub)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    exporting = false
                    exportLauncher.launch("car-log-${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.json")
                }) { Text("保存先を選ぶ", style = textStyle(15, FontWeight.Bold), color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { exporting = false }) { Text("やめる", style = textStyle(15, FontWeight.Bold), color = c.ink) } },
        )
    }
    if (clearing) {
        Ask(
            "走行の記録をすべて消しますか", "走行 ${maxOf(data.summaries.size, data.trips.size)} 件と、通った道・付けた場所の名前を消します。推定の総走行距離は、最後に入れたメーターの値に戻ります。元に戻せません。",
            "すべて消す", "残す", { clearing = false },
        ) {
            clearing = false
            actions.clearTrips()
        }
    }
    if (pendingImport != null) {
        val trips = pendingImport.trips
        val wash = pendingImport.wash
        Ask(
            "今のデータを置き換えますか",
            "読み込むファイル：給油 ${pendingImport.fuel.size} 件・整備 ${pendingImport.records.size} 件・項目 ${pendingImport.items.size} 件" +
                (if (wash != null) "・洗車 ${wash.records.size} 件" else "") + (if (trips != null) "・走行 ${trips.size} 件" else "") +
                "\n\n今の給油 ${data.fuel.size} 件・整備 ${data.records.size} 件" + (if (wash != null) "・洗車 ${data.wash.records.size} 件" else "") + (if (trips != null) "・走行 ${data.summaries.size} 件" else "") + " は消えます。元に戻せません。" +
                (if (wash == null) "洗車の記録はそのまま残ります。" else "") +
                (if (trips == null) "走行の記録はそのまま残ります。" else if (pendingImport.drive == null) "このファイルに通った道は入っていません。" else ""),
            "置き換える", "やめる", actions.cancelImport, actions.confirmImport,
        )
    }
}

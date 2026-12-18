package io.github.kotaooka.carlog.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.BuildConfig
import io.github.kotaooka.carlog.data.Snapshot
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.components.Card
import io.github.kotaooka.carlog.ui.components.NumberField
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.components.SectionTitle
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.numStyle
import java.time.LocalDate
import java.time.format.DateTimeFormatter

const val REPO_URL = "https://github.com/kotaooka/car-log"

@Composable
fun SettingsScreen(
    data: AppData,
    pendingImport: Snapshot?,
    onCarName: (String) -> Unit,
    onExport: (Uri) -> Unit,
    onImport: (Uri) -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImport: () -> Unit,
    onLicenses: () -> Unit,
    onDriveTrial: () -> Unit,
    onBack: () -> Unit,
) {
    val c = CarTheme.colors
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(data.carName) }
    LaunchedEffect(data.carName) {
        if (name.trim() != data.carName) name = data.carName
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(onExport) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onImport) }
    var linkError by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        TopBar("設定", onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NumberField(
                "車の名前", name, { name = it; onCarName(it.trim()) }, Modifier.fillMaxWidth(),
                keyboard = KeyboardType.Text, numeric = false, placeholder = "例：プリウス", hint = "ホームの総走行距離の上に出ます",
            )
            Card(Modifier.fillMaxWidth(), onClick = onDriveTrial) {
                Text("走行の自動記録（試作）", style = MaterialTheme.typography.bodyLarge, color = c.ink)
                Text("車の Bluetooth とつながると記録を始めます", style = MaterialTheme.typography.labelMedium, color = c.sub)
            }
            SectionTitle("データの書き出し・読み込み", Modifier.padding(top = 8.dp))
            Text(
                "機種変更やバックアップに使います。書き出したファイル（.json）を読み込むと、今のデータはすべて置き換わります。",
                style = MaterialTheme.typography.bodyMedium, color = c.sub,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("書き出す", {
                    exportLauncher.launch("car-log-${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.json")
                }, Modifier.weight(1f))
                SecondaryButton("読み込む", { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, Modifier.weight(1f))
            }
            SectionTitle("このアプリについて", Modifier.padding(top = 8.dp))
            Card(Modifier.fillMaxWidth()) {
                Text("バージョン", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Text("v${BuildConfig.VERSION_NAME}", style = numStyle(22), color = c.ink)
            }
            Card(Modifier.fillMaxWidth(), onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)))
                } catch (e: ActivityNotFoundException) {
                    linkError = true
                }
            }) {
                Text("ソースコードと最新版（GitHub）", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Text(REPO_URL.removePrefix("https://"), style = MaterialTheme.typography.bodyLarge, color = c.ink)
                if (linkError) Text("開けるブラウザがありません。上のアドレスを入力してください", style = MaterialTheme.typography.labelMedium, color = c.warn)
            }
            Card(Modifier.fillMaxWidth(), onClick = onLicenses) {
                Text("ライセンス", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Text("アプリ（MIT）と書体（SIL Open Font License）", style = MaterialTheme.typography.bodyLarge, color = c.ink)
            }
            Text("このアプリは記録を端末の中に保存し、外部に送信しません。端末の Google バックアップが有効なら、記録もそのバックアップに含まれます。", style = MaterialTheme.typography.labelMedium, color = c.sub, modifier = Modifier.padding(bottom = 16.dp))
        }
    }

    if (pendingImport != null) {
        AlertDialog(
            onDismissRequest = onCancelImport,
            title = { Text("今のデータを置き換えますか") },
            text = {
                Text(
                    "読み込むファイル：給油 ${pendingImport.fuel.size} 件・整備 ${pendingImport.records.size} 件・整備項目 ${pendingImport.items.size} 件\n" +
                        "今のデータ（給油 ${data.fuel.size} 件・整備 ${data.records.size} 件）は消えます。元に戻せません。",
                )
            },
            confirmButton = { TextButton(onClick = onConfirmImport) { Text("置き換える", color = c.warn) } },
            dismissButton = { TextButton(onClick = onCancelImport) { Text("やめる") } },
        )
    }
}

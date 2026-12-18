package io.github.kotaooka.carlog.ui.drive

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.drive.CarLink
import io.github.kotaooka.carlog.drive.TripService
import io.github.kotaooka.carlog.ui.components.Card
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.components.SectionTitle
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.theme.CarTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class Need(val permissions: List<String>, val title: String, val reason: String)

private fun needs(): List<Need> = buildList {
    if (Build.VERSION.SDK_INT >= 33) {
        add(Need(listOf(Manifest.permission.POST_NOTIFICATIONS), "通知を許可する", "記録中の距離を通知に出します"))
    }
    if (Build.VERSION.SDK_INT >= 31) {
        add(Need(listOf(Manifest.permission.BLUETOOTH_CONNECT), "付近のデバイスを許可する", "車の Bluetooth とつながったことを知るためです"))
    }
    add(
        Need(
            listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            "位置情報を許可する", "走った距離と道を測ります。「正確」を選んでください",
        ),
    )
    if (Build.VERSION.SDK_INT >= 29) {
        add(
            Need(
                listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                "位置情報を「常に許可」にする", "アプリを開かずに記録を始めるために要ります",
            ),
        )
    }
}

private val stamp = DateTimeFormatter.ofPattern("M/d H:mm:ss")

private fun time(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(stamp)

@Composable
fun DriveTrialScreen(onBack: () -> Unit) {
    val c = CarTheme.colors
    val context = LocalContext.current
    val store = (context.applicationContext as CarLogApp).drive
    val link = remember { CarLink(context) }
    val recording by TripService.recording.collectAsStateWithLifecycle()
    val trips by store.trips.collectAsStateWithLifecycle(emptyList())
    val events by store.events.collectAsStateWithLifecycle(emptyList())
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        refresh++
        message = if (result.values.any { it }) null else "許可されませんでした。「端末の設定を開く」からも変えられます"
    }
    val confirm = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            link.confirmedOnAndroid12()?.let { message = it }
        } else {
            message = "車の登録をやめました"
        }
        refresh++
    }
    val next = remember(refresh) {
        needs().firstOrNull { context.checkSelfPermission(it.permissions.first()) != PackageManager.PERMISSION_GRANTED }
    }
    val carName = remember(refresh, message) { link.name }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        TopBar("走行の自動記録（試作）", onBack = onBack)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    if (next != null) {
                        Text(next.title, style = MaterialTheme.typography.titleMedium, color = c.ink)
                        Text(next.reason, style = MaterialTheme.typography.bodyMedium, color = c.sub)
                        PrimaryButton("許可の画面を開く", { ask.launch(next.permissions.toTypedArray()) }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                        SecondaryButton("端末の設定を開く", {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                        }, Modifier.fillMaxWidth())
                    } else {
                        Text(if (carName == null) "車を選んでください" else "登録した車：$carName", style = MaterialTheme.typography.titleMedium, color = c.ink)
                        SecondaryButton(if (carName == null) "車を選ぶ" else "車を選び直す", { choosing = !choosing }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                        if (choosing) {
                            val cars = remember(refresh) { link.paired() }
                            if (cars.isEmpty()) {
                                Text("ペアリング済みの機器がありません。端末の設定で、先に車と Bluetooth をつないでください", style = MaterialTheme.typography.bodyMedium, color = c.sub)
                            }
                            cars.forEach { car ->
                                SecondaryButton(car.name, {
                                    choosing = false
                                    link.choose(car, onConfirm = { confirm.launch(IntentSenderRequest.Builder(it).build()) }, onDone = { message = it })
                                }, Modifier.fillMaxWidth().padding(bottom = 8.dp))
                            }
                        }
                    }
                }
            }
            message?.let { text -> item { Text(text, style = MaterialTheme.typography.bodyMedium, color = c.ink) } }
            item {
                if (recording) {
                    PrimaryButton("記録を終える", { TripService.stop(context) }, Modifier.fillMaxWidth())
                } else {
                    PrimaryButton("今すぐ記録を始める", { TripService.connected(context, "手動") }, Modifier.fillMaxWidth())
                }
            }
            item { SectionTitle("走行") }
            if (trips.isEmpty()) item { Text("まだ走行がありません", style = MaterialTheme.typography.bodyMedium, color = c.sub) }
            items(trips, key = { "t${it.id}" }) { trip ->
                Text(
                    "${time(trip.startedAtMs)} から ${trip.endedAtMs?.let(::time) ?: "記録中"}　${TripService.kilometers(trip.meters)} km",
                    style = MaterialTheme.typography.bodyMedium, color = c.ink,
                )
            }
            item { SectionTitle("出来事の記録") }
            item {
                SecondaryButton("出来事の記録をコピーする", {
                    val text = events.reversed().joinToString("\n") { "${time(it.timeMs)} ${it.text}" }
                    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("car-log", text))) }
                }, Modifier.fillMaxWidth())
            }
            items(events, key = { "e${it.id}" }) { e ->
                Text("${time(e.timeMs)}　${e.text}", style = MaterialTheme.typography.bodySmall, color = c.sub)
            }
        }
    }
}

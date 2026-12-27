package io.github.kotaooka.carlog.ui.drive

import io.github.kotaooka.carlog.ui.components.Notice
import io.github.kotaooka.carlog.drive.TripService
import io.github.kotaooka.carlog.domain.Trouble
import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.drive.CarLink
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.Heading
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class Need(val permissions: List<String>, val title: String, val reason: String, val button: String)

private fun needs(): List<Need> = buildList {
    if (Build.VERSION.SDK_INT >= 31) {
        add(Need(listOf(Manifest.permission.BLUETOOTH_CONNECT), "付近のデバイス", "車の Bluetooth とつながったことを知るため", "付近のデバイスを許可する"))
    }
    add(
        Need(
            listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            "位置情報", "走った距離と道を測るため。「正確」を選んでください", "位置情報を許可する",
        ),
    )
    if (Build.VERSION.SDK_INT >= 29) {
        add(
            Need(
                listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                "位置情報を「常に許可」", "アプリを開かずに記録を始めるため。記録するのは、車とつながっている間だけです", "「常に許可」にする",
            ),
        )
    }
    if (Build.VERSION.SDK_INT >= 33) {
        add(Need(listOf(Manifest.permission.POST_NOTIFICATIONS), "通知", "記録中の距離と、整備の時期を知らせるため", "通知を許可する"))
    }
}

private val stamp = DateTimeFormatter.ofPattern("M/d H:mm:ss")

private fun time(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(stamp)

fun openAppSettings(context: Context) =
    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))

@Composable
fun CarLinkScreen(onBack: () -> Unit) {
    val c = CarTheme.colors
    val context = LocalContext.current
    val store = (context.applicationContext as CarLogApp).drive
    val link = remember { CarLink(context) }
    val events by store.events.collectAsStateWithLifecycle(emptyList())
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        refresh++
        denied = result.values.none { it }
    }
    val confirm = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) link.confirmedOnAndroid12()?.let { message = it } else message = "車の登録をやめました"
        refresh++
    }
    val states = remember(refresh) { needs().map { it to (context.checkSelfPermission(it.permissions.first()) == PackageManager.PERMISSION_GRANTED) } }
    val trouble = remember(refresh) { link.trouble() }
    val next = states.firstOrNull { !it.second }?.first
    val nearby = Build.VERSION.SDK_INT < 31 || context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    val cars = remember(refresh) { link.paired() }
    val address = remember(refresh, message) { link.address }
    val on = remember(refresh) { context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true }

    FormPage("走行の自動記録", onBack, close = false) {
        Text(
            "車の Bluetooth とつながると記録を始め、切れると終えます。アプリを開く必要はありません。",
            style = textStyle(14, line = 1.65f), color = c.sub, modifier = Modifier.padding(horizontal = 4.dp),
        )
        trouble?.let {
            Notice(it.title, it.detail, Modifier.padding(top = 14.dp))
            if (it == Trouble.LOCATION_OFF) {
                SecondaryButton("位置情報の設定を開く", { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }, Modifier.fillMaxWidth().padding(top = 10.dp))
            }
            if (it == Trouble.MISSED) {
                SecondaryButton("端末の設定を開く", { openAppSettings(context) }, Modifier.fillMaxWidth().padding(top = 10.dp))
                SecondaryButton("知らせを消す", {
                    TripService.forgetMissed(context)
                    refresh++
                }, Modifier.fillMaxWidth().padding(top = 10.dp))
            }
        }
        Heading("1. 許可する")
        Group {
            states.forEach { (need, ok) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp).semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(if (ok) c.ink else c.surface).border(1.5.dp, if (ok) c.ink else c.lead, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (ok) Glyph(R.drawable.ic_ok, 18.dp, c.bg) }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(need.title + if (ok) "（許可済み）" else "", style = textStyle(15, if (need == next) FontWeight.Bold else FontWeight.Medium), color = c.ink)
                        Text(need.reason, style = textStyle(13), color = c.sub)
                    }
                }
            }
        }
        if (next != null) {
            PrimaryButton(next.button, { ask.launch(next.permissions.toTypedArray()) }, Modifier.fillMaxWidth().padding(top = 8.dp))
            if (denied) {
                Text("許可されませんでした。画面が出ないときは、端末の設定から許可してください", style = textStyle(13), color = c.ink, modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 6.dp))
                SecondaryButton("端末の設定を開く", { openAppSettings(context) }, Modifier.fillMaxWidth())
            }
        }
        Heading("2. 車を選ぶ", note = "端末とペアリングしてある機器から選びます")
        when {
            !nearby -> Text("「付近のデバイス」を許可すると、ここに機器が出ます", style = textStyle(14), color = c.sub, modifier = Modifier.padding(4.dp))
            cars.isEmpty() -> {
                Text(
                    if (on) "ペアリングした機器がありません。端末の設定で、先に車とつないでください" else "端末の Bluetooth が切れています。入れてから、もう一度開いてください",
                    style = textStyle(14), color = c.sub, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                )
                SecondaryButton("Bluetooth の設定を開く", { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }, Modifier.fillMaxWidth())
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                cars.forEach { car ->
                    val picked = car.address.equals(address, ignoreCase = true)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (picked) c.ink else c.raised)
                            .border(1.dp, if (picked) c.ink else c.edge, RoundedCornerShape(16.dp))
                            .selectable(picked, role = Role.RadioButton) {
                                link.choose(car, onConfirm = { confirm.launch(IntentSenderRequest.Builder(it).build()) }, onDone = {
                                    message = it
                                    refresh++
                                })
                            }
                            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(R.drawable.ic_car_bt, 24.dp, if (picked) c.bg else c.sub)
                        Text(car.name, style = textStyle(15, FontWeight.Bold), color = if (picked) c.bg else c.ink, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                        if (picked) Glyph(R.drawable.ic_ok, 22.dp, c.bg)
                    }
                }
            }
        }
        if (address != null) {
            SecondaryButton("登録を外す", {
                link.forget()
                message = "登録を外しました。自動では記録しません"
                refresh++
            }, Modifier.fillMaxWidth().padding(top = 10.dp))
        }
        message?.let {
            Text(it, style = textStyle(14, FontWeight.Bold), color = c.ink, modifier = Modifier.padding(start = 4.dp, top = 14.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
        Heading("うまく記録されないとき", note = "つながった時刻や止められた理由を、この端末の中に残しています。位置は含みません")
        SecondaryButton("出来事の記録をコピーする", {
            val text = events.reversed().joinToString("\n") { "${time(it.timeMs)} ${it.text}" }
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("car-log", text)))
                message = "コピーしました（${events.size} 件）"
            }
        }, Modifier.fillMaxWidth().padding(top = 6.dp))
        events.take(8).forEach { e ->
            Text("${time(e.timeMs)}　${e.text}", style = textStyle(12), color = c.sub, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
        }
    }
}

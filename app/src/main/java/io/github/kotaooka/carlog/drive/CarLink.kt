package io.github.kotaooka.carlog.drive

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.companion.ObservingDevicePresenceRequest
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.edit
import io.github.kotaooka.carlog.CarLogApp

data class PairedCar(val address: String, val name: String)

class CarLink(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("drive", Context.MODE_PRIVATE)
    private val store get() = (app as CarLogApp).drive
    private var pending: PairedCar? = null

    val address: String? get() = prefs.getString(KEY_ADDRESS, null)
    val name: String? get() = prefs.getString(KEY_NAME, null)

    private fun companion(): CompanionDeviceManager? =
        if (app.packageManager.hasSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP)) {
            app.getSystemService(CompanionDeviceManager::class.java)
        } else {
            null
        }

    @SuppressLint("MissingPermission")
    fun paired(): List<PairedCar> {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            app.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return emptyList()
        val adapter = app.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
        return adapter.bondedDevices.orEmpty().map { PairedCar(it.address, it.name ?: it.address) }.sortedBy { it.name }
    }

    fun choose(car: PairedCar, onConfirm: (IntentSender) -> Unit, onDone: (String) -> Unit) {
        val manager = companion()
        if (manager == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            save(car)
            onDone("${car.name} を登録しました")
            return
        }
        val request = AssociationRequest.Builder()
            .addDeviceFilter(BluetoothDeviceFilter.Builder().setAddress(car.address).build())
            .setSingleDevice(true)
            .build()
        val callback = object : CompanionDeviceManager.Callback() {
            @Deprecated("Android 12 までの呼び出し")
            override fun onDeviceFound(sender: IntentSender) = onConfirm(sender)

            override fun onAssociationPending(sender: IntentSender) = onConfirm(sender)

            override fun onAssociationCreated(info: AssociationInfo) {
                save(car)
                onDone(observe(manager, car.address))
            }

            override fun onFailure(error: CharSequence?) {
                store.log("車の登録に失敗しました：$error")
                onDone("登録できませんでした。車の Bluetooth とつながった状態で、もう一度選んでください")
            }
        }
        pending = car
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.associate(request, app.mainExecutor, callback)
        } else {
            manager.associate(request, callback, Handler(Looper.getMainLooper()))
        }
    }

    fun confirmedOnAndroid12(): String? {
        val car = pending ?: return null
        val manager = companion() ?: return null
        if (Build.VERSION.SDK_INT !in Build.VERSION_CODES.S..Build.VERSION_CODES.S_V2) return null
        save(car)
        return observe(manager, car.address)
    }

    private fun save(car: PairedCar) {
        prefs.edit {
            putString(KEY_ADDRESS, car.address)
            putString(KEY_NAME, car.name)
        }
        store.log("車を登録しました")
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun observe(manager: CompanionDeviceManager, address: String): String = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val id = manager.myAssociations.first { it.deviceMacAddress?.toString().equals(address, ignoreCase = true) }.id
            manager.startObservingDevicePresence(ObservingDevicePresenceRequest.Builder().setAssociationId(id).build())
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.startObservingDevicePresence(address)
        }
        store.log("接続の見張りを始めました")
        "登録しました。次に車とつながると記録が始まります"
    } catch (e: RuntimeException) {
        store.log("接続の見張りを始められませんでした：${e.javaClass.simpleName}")
        "登録しましたが、接続の見張りを始められませんでした"
    }

    private companion object {
        const val KEY_ADDRESS = "carAddress"
        const val KEY_NAME = "carName"
    }
}

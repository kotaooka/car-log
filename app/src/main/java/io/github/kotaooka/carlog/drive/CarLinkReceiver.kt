package io.github.kotaooka.carlog.drive

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.IntentCompat

class CarLinkReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val car = CarLink(context).address ?: return
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        if (!device.address.equals(car, ignoreCase = true)) return
        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> TripService.connected(context, SOURCE)
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> TripService.disconnected(context, SOURCE)
        }
    }

    private companion object {
        const val SOURCE = "Bluetooth の接続"
    }
}

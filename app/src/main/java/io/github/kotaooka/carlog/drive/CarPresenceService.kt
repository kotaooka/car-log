package io.github.kotaooka.carlog.drive

import android.companion.CompanionDeviceService
import android.companion.DevicePresenceEvent
import android.os.Build
import androidx.annotation.RequiresApi

@RequiresApi(Build.VERSION_CODES.S)
class CarPresenceService : CompanionDeviceService() {

    @Deprecated("Android 12 から 15 までの呼び出し")
    override fun onDeviceAppeared(address: String) {
        if (CarLink(this).isCar(address)) TripService.connected(this, SOURCE)
    }

    @Deprecated("Android 12 から 15 までの呼び出し")
    override fun onDeviceDisappeared(address: String) {
        if (CarLink(this).isCar(address)) TripService.disconnected(this, SOURCE)
    }

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    override fun onDevicePresenceEvent(event: DevicePresenceEvent) {
        if (!CarLink(this).isCar(event.associationId)) return
        when (event.event) {
            DevicePresenceEvent.EVENT_BT_CONNECTED -> TripService.connected(this, SOURCE)
            DevicePresenceEvent.EVENT_BT_DISCONNECTED -> TripService.disconnected(this, SOURCE)
        }
    }

    private companion object {
        const val SOURCE = "コンパニオンデバイス"
    }
}

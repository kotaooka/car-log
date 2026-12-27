package io.github.kotaooka.carlog.drive

import io.github.kotaooka.carlog.notify.Alerts
import io.github.kotaooka.carlog.domain.Trouble
import io.github.kotaooka.carlog.domain.RecordHealth
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.MainActivity
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.data.drive.DriveStore
import io.github.kotaooka.carlog.domain.drive.Fix
import io.github.kotaooka.carlog.domain.drive.TripDistance
import io.github.kotaooka.carlog.domain.drive.TripLink
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

data class LiveTrip(val startedAtMs: Long, val meters: Double)

class TripService : LifecycleService() {
    private val store: DriveStore get() = (application as CarLogApp).drive
    private var link = TripLink()
    private var distance = TripDistance()
    private var tripId: Long? = null
    private var startedAt = 0L
    private var lastMoveAt = 0L
    private var ticker: Job? = null
    private var listening = false
    private var received = 0
    private var handled = 0

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) = onFix(location)
        override fun onProviderEnabled(provider: String) {
            store.log("位置情報が入りました")
            Alerts.clear(this@TripService, Alerts.RECORD)
        }

        override fun onProviderDisabled(provider: String) = store.log("位置情報が切られました")

        @Deprecated("Android 9 では、この呼び出しが無いと落ちる")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val now = System.currentTimeMillis()
        val action = intent?.action
        received = startId
        if (!goForeground() && tripId == null) {
            if (action == ACTION_CONNECTED && !prefs(this).getBoolean(KEY_MANUAL, false)) miss(this)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        lifecycleScope.launch {
            lock.withLock {
                handled = startId
                when (action) {
                    ACTION_CONNECTED -> if (link.connected(now) == TripLink.Step.Start) begin(now)
                    ACTION_DISCONNECTED -> link.disconnected(now)
                    ACTION_STOP -> finish(now)
                    else -> resume(now)
                }
                if (tripId == null) leave() else lostAt(this@TripService)?.let { link.disconnected(it) }
            }
        }
        return START_STICKY
    }

    private suspend fun begin(now: Long) {
        store.closeLeftovers()
        distance = TripDistance()
        startedAt = now
        lastMoveAt = now
        tripId = store.open(now)
        _recording.value = true
        prefs(this).edit { remove(KEY_MISSED) }
        if (CarLink(this).trouble() == null) Alerts.clear(this, Alerts.RECORD)
        store.log("記録を始めました")
        listen()
    }

    private suspend fun resume(now: Long) {
        val open = store.lastOpen() ?: return
        val last = store.lastPointAt(open.id) ?: open.startedAtMs
        if (now - last > IDLE_MS) {
            store.closeLeftovers()
            (applicationContext as CarLogApp).syncTrips()
            return
        }
        store.closeLeftovers(except = open.id)
        link.connected(now)
        if (!prefs(this).getBoolean(KEY_MANUAL, false) && CarLink(this).surelyApart()) {
            store.log("止められている間に車と切れていました")
            link.disconnected(now)
        }
        distance = store.replay(open.id)
        startedAt = open.startedAtMs
        lastMoveAt = last
        tripId = open.id
        _recording.value = true
        store.log("止められた記録を続けます")
        listen()
    }

    private suspend fun finish(endedAt: Long) {
        val id = tripId ?: return
        tripId = null
        link = TripLink()
        val meters = store.close(id, endedAt)
        (applicationContext as CarLogApp).syncTrips()
        store.log(if (meters == null) "300 m 未満なので残しませんでした" else "記録を終えました（${kilometers(meters)} km）")
    }

    private fun leave() {
        _live.value = null
        stopListening()
        _recording.value = false
        if (received != handled) return
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf(received)
    }

    private fun listen() {
        _live.value = LiveTrip(startedAt, distance.meters)
        val manager = getSystemService(LocationManager::class.java)
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED ||
            LocationManager.GPS_PROVIDER !in manager.allProviders
        ) {
            store.log("GPS が使えないため、距離を測れません")
        } else if (!listening) {
            if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) store.log("端末の位置情報が切れています")
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            listening = true
        }
        ticker?.cancel()
        ticker = lifecycleScope.launch {
            while (true) {
                delay(TICK_MS)
                lock.withLock {
                    endIfDue(System.currentTimeMillis())
                    if (tripId != null) showProgress()
                }
            }
        }
    }

    private suspend fun endIfDue(now: Long) {
        val step = link.tick(now)
        val endedAt = when {
            step is TripLink.Step.Finish -> step.endedAtMs
            now - lastMoveAt > IDLE_MS -> lastMoveAt
            else -> return
        }
        finish(endedAt)
        leave()
    }

    private fun stopListening() {
        if (listening) getSystemService(LocationManager::class.java).removeUpdates(listener)
        listening = false
        ticker?.cancel()
        ticker = null
    }

    private fun onFix(location: Location) {
        val age = (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000
        val fix = Fix(
            timeMs = System.currentTimeMillis() - age,
            lat = location.latitude,
            lon = location.longitude,
            accuracyM = if (location.hasAccuracy()) location.accuracy else Float.MAX_VALUE,
            speedMps = if (location.hasSpeed()) location.speed else null,
        )
        lifecycleScope.launch {
            lock.withLock {
                val id = tripId ?: return@withLock
                if (distance.add(fix)) {
                    lastMoveAt = System.currentTimeMillis()
                    store.addPoint(id, fix, distance.meters)
                    _live.value = LiveTrip(startedAt, distance.meters)
                }
            }
        }
    }

    private fun goForeground(): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
        true
    } catch (e: IllegalStateException) {
        store.log("裏からの開始を Android に止められました：${e.javaClass.simpleName}")
        false
    } catch (e: SecurityException) {
        store.log("位置情報の許可が足りず、始められませんでした")
        false
    }

    private fun showProgress() = getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "走行の記録中", NotificationManager.IMPORTANCE_LOW).apply {
                description = "走行を記録している間、距離と時間を出します"
            },
        )
        val minutes = if (startedAt == 0L) 0 else (System.currentTimeMillis() - startedAt) / 60_000
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, intent(this, ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("走行を記録しています")
            .setContentText("${kilometers(distance.meters)} km、$minutes 分")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "記録を終える", stop)
            .build()
    }

    override fun onDestroy() {
        stopListening()
        _live.value = null
        _recording.value = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "trip"
        private const val NOTIFICATION_ID = 1_000_001
        private const val TICK_MS = 5_000L
        private const val IDLE_MS = 60 * 60_000L
        const val MANUAL = "手動"
        private const val KEY_MANUAL = "startedByHand"
        private const val KEY_LOST = "lostAtMs"
        private const val KEY_LINKED = "linkedAtMs"
        private const val KEY_MISSED = "missedAtMs"
        private const val ACTION_CONNECTED = "io.github.kotaooka.carlog.CONNECTED"
        private const val ACTION_DISCONNECTED = "io.github.kotaooka.carlog.DISCONNECTED"
        private const val ACTION_STOP = "io.github.kotaooka.carlog.STOP"
        private val _live = MutableStateFlow<LiveTrip?>(null)
        val live: StateFlow<LiveTrip?> = _live
        private val _recording = MutableStateFlow(false)
        val recording: StateFlow<Boolean> = _recording

        private val lock = Mutex()

        private fun prefs(context: Context) = context.getSharedPreferences("drive", Context.MODE_PRIVATE)

        private fun lostAt(context: Context): Long? = prefs(context).getLong(KEY_LOST, 0).takeIf { it > 0 }

        suspend fun closeStopped(app: CarLogApp): Boolean = lock.withLock {
            if (_recording.value) return false
            val open = app.drive.lastOpen() ?: return false
            val last = app.drive.lastPointAt(open.id) ?: open.startedAtMs
            if (System.currentTimeMillis() - last < TripLink.GRACE_MS) return false
            app.drive.closeLeftovers()
            true
        }

        private fun intent(context: Context, action: String) = Intent(context, TripService::class.java).setAction(action)

        private fun miss(context: Context) {
            if (RecordHealth.blocked(CarLink(context).trouble())) prefs(context).edit { putLong(KEY_MISSED, System.currentTimeMillis()) }
            MissedCheck.later(context)
        }

        fun missed(context: Context): Boolean = RecordHealth.missed(prefs(context).getLong(KEY_MISSED, 0), System.currentTimeMillis(), recording.value)

        fun forgetMissed(context: Context) = prefs(context).edit { remove(KEY_MISSED) }

        fun troubleAfterWait(context: Context): Trouble? {
            if (RecordHealth.brief(prefs(context).getLong(KEY_LINKED, 0), lostAt(context))) {
                forgetMissed(context)
                return null
            }
            return if ((live.value?.meters ?: 0.0) > 0) null else CarLink(context).trouble()
        }

        fun connected(context: Context, source: String) {
            val store = (context.applicationContext as CarLogApp).drive
            store.log("つながった知らせ：$source")
            prefs(context).edit {
                remove(KEY_LOST)
                putLong(KEY_LINKED, System.currentTimeMillis())
                if (!recording.value) putBoolean(KEY_MANUAL, source == MANUAL)
            }
            if (source != MANUAL && CarLink(context).trouble() != null) MissedCheck.later(context)
            if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                store.log("位置情報の許可が足りず、始められませんでした")
                return
            }
            try {
                ContextCompat.startForegroundService(context, intent(context, ACTION_CONNECTED))
            } catch (e: IllegalStateException) {
                if (source != MANUAL) miss(context)
                store.log("裏からの開始を Android に止められました：${e.javaClass.simpleName}")
            }
        }

        fun disconnected(context: Context, source: String) {
            (context.applicationContext as CarLogApp).drive.log("切れた知らせ：$source")
            prefs(context).edit { putLong(KEY_LOST, System.currentTimeMillis()) }
            if (recording.value) context.startService(intent(context, ACTION_DISCONNECTED))
        }

        fun stop(context: Context) {
            if (recording.value) context.startService(intent(context, ACTION_STOP))
        }

        fun kilometers(meters: Double): String = String.format(Locale.JAPAN, "%.1f", meters / 1000)
    }
}

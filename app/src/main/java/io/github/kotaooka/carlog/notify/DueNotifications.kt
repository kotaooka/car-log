package io.github.kotaooka.carlog.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.Open
import io.github.kotaooka.carlog.Opens
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.Forecast
import io.github.kotaooka.carlog.domain.MaintenanceDue
import io.github.kotaooka.carlog.domain.NotificationPlanner
import io.github.kotaooka.carlog.domain.OdometerEstimate
import io.github.kotaooka.carlog.domain.PlannedNotice
import io.github.kotaooka.carlog.domain.WashStatus
import io.github.kotaooka.carlog.widget.CarWidget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object DueNotifications {
    private const val CHANNEL = "due"
    private const val WASH = "wash"
    private const val GROUP_ID = -1
    private const val WORK = "due-check"
    private val lock = Mutex()

    fun schedule(context: Context) {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(LocalTime.of(9, 0))
        if (!next.isAfter(now)) next = next.plusDays(1)
        val request = PeriodicWorkRequestBuilder<DueCheckWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    suspend fun check(context: Context) = lock.withLock {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return@withLock
        ensureChannel(context)
        val repo = (context.applicationContext as CarLogApp).repository
        val s = repo.snapshot()
        val today = LocalDate.now()
        val readings = repo.readings.first()
        val trips = repo.trips.first()
        val km = OdometerEstimate.of(readings, trips)?.km
        val dues = s.items.map { MaintenanceDue.compute(it, s.records, today, km) }
        val sent = NotificationPlanner.prune(repo.settings.notifiedKeys, today, dues)
        val notices = NotificationPlanner.plan(dues, today, sent, Forecast.kmPerDay(readings, trips, System.currentTimeMillis()))
        val washes = NotificationPlanner.wash(s.wash?.let { WashStatus.of(it.kinds, it.records, today) }.orEmpty(), sent)
        if (!post(context, manager, NotificationPlanner.shown(notices), CHANNEL, null, R.drawable.ic_notification) { Open.Care(it.itemId) }) return@withLock
        if (!post(context, manager, NotificationPlanner.shown(washes, "洗車"), WASH, WASH, R.drawable.ic_wash_mark) { Open.Wash }) return@withLock
        repo.settings.notifiedKeys = sent + (notices + washes).map { it.key }
    }

    private fun post(context: Context, manager: NotificationManagerCompat, notices: List<PlannedNotice>, channel: String, tag: String?, icon: Int, open: (PlannedNotice) -> Open): Boolean {
        notices.forEach { n ->
            val notification = NotificationCompat.Builder(context, channel)
                .setSmallIcon(icon)
                .setContentTitle(n.title)
                .setContentText(n.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(n.text))
                .setContentIntent(Opens.pending(context, open(n)))
                .setAutoCancel(true)
                .build()
            try {
                manager.notify(tag, n.itemId?.toInt() ?: GROUP_ID, notification)
            } catch (e: SecurityException) {
                return false
            }
        }
        return true
    }

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "整備のお知らせ", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "整備の 7 日前と当日、距離で残り 500 km と次回の距離に着いたときに知らせます"
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(WASH, "洗車のお知らせ", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "間隔を決めた洗車・ワックスなどの 7 日前と当日に知らせます"
            },
        )
    }
}

class DueCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        DueNotifications.check(applicationContext)
        CarWidget.refresh(applicationContext)
        return Result.success()
    }
}

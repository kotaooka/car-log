package io.github.kotaooka.carlog.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.MainActivity
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.MaintenanceDue
import io.github.kotaooka.carlog.domain.NotificationPlanner
import io.github.kotaooka.carlog.domain.OdometerEstimate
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
        val km = OdometerEstimate.of(repo.readings.first(), repo.trips.first())?.km
        val dues = s.items.map { MaintenanceDue.compute(it, s.records, today, km) }
        val sent = NotificationPlanner.prune(repo.settings.notifiedKeys, today)
        val notices = NotificationPlanner.plan(dues, today, sent)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        notices.forEach { n ->
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(n.title)
                .setContentText(n.text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            try {
                manager.notify(n.itemId.toInt(), notification)
            } catch (e: SecurityException) {
                return@withLock
            }
        }
        repo.settings.notifiedKeys = sent + notices.map { it.key }
    }

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "整備のお知らせ", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "日付で決まる整備の 7 日前と当日に知らせます"
                },
            )
        }
    }
}

class DueCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        DueNotifications.check(applicationContext)
        return Result.success()
    }
}

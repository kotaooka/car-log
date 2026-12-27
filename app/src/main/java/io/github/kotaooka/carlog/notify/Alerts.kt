package io.github.kotaooka.carlog.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.kotaooka.carlog.Open
import io.github.kotaooka.carlog.Opens
import io.github.kotaooka.carlog.R

object Alerts {
    const val RECORD = 1_000_002
    const val BACKUP = 1_000_003
    private const val CHANNEL = "trouble"

    fun show(context: Context, id: Int, title: String, text: String, open: Open) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "記録と控えの問題", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "走行を記録できなかったときと、自動の控えを残せなかったときに知らせます"
            },
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(Opens.pending(context, open))
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(id, notification)
        } catch (e: SecurityException) {
            return
        }
    }

    fun clear(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)
}

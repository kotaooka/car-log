package io.github.kotaooka.carlog.drive

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.kotaooka.carlog.Open
import io.github.kotaooka.carlog.domain.RecordHealth
import io.github.kotaooka.carlog.notify.Alerts
import java.util.concurrent.TimeUnit

class MissedCheck(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val trouble = TripService.troubleAfterWait(applicationContext) ?: return Result.success()
        Alerts.show(applicationContext, Alerts.RECORD, trouble.title, trouble.detail, Open.Link)
        return Result.success()
    }

    companion object {
        private const val WORK = "missed-check"

        fun later(context: Context) {
            val request = OneTimeWorkRequestBuilder<MissedCheck>().setInitialDelay(RecordHealth.WAIT_MS + 1_000, TimeUnit.MILLISECONDS).build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
        }
    }
}

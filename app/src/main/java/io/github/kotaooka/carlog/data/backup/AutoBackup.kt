package io.github.kotaooka.carlog.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.net.toUri
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.Open
import io.github.kotaooka.carlog.data.CarPhotos
import io.github.kotaooka.carlog.data.Repository
import io.github.kotaooka.carlog.data.Snapshot
import io.github.kotaooka.carlog.data.drive.DriveStore
import io.github.kotaooka.carlog.domain.AutoBackupState
import io.github.kotaooka.carlog.domain.BackupRule
import io.github.kotaooka.carlog.domain.BackupStep
import io.github.kotaooka.carlog.notify.Alerts
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AutoBackup(private val context: Context, private val repository: Repository, private val drive: DriveStore, private val photos: CarPhotos) {
    private val resolver = context.contentResolver
    private val settings = repository.settings
    private val lock = Mutex()

    enum class Done { SAVED, SAME, EMPTY, OFF, RETRY, FAILED, TAKEN }

    suspend fun content(everything: Boolean): Snapshot {
        val s = repository.snapshot()
        return if (everything) s.copy(drive = drive.snapshot(), photo = photos.pack()) else s
    }

    suspend fun <T> hold(work: suspend () -> T): T = lock.withLock { work() }

    suspend fun choose(uri: Uri, everything: Boolean, overwrite: Boolean): Done? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!overwrite && BackupRule.askFirst(settings.autoBackup.value, uri.toString(), filled(uri))) return@withContext Done.TAKEN
            try {
                resolver.takePersistableUriPermission(uri, FLAGS)
            } catch (e: SecurityException) {
                return@withContext null
            }
            val old = settings.autoBackup.value
            settings.setAutoBackup(AutoBackupState(uri.toString(), nameOf(uri), everything))
            if (old != null && old.uri != uri.toString()) release(old.uri)
        }
        schedule()
        run(again = true)
    }

    suspend fun setEverything(on: Boolean) = lock.withLock {
        settings.autoBackup.value?.let { settings.setAutoBackup(it.copy(everything = on)) }
    }

    suspend fun stop() = lock.withLock {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        settings.autoBackup.value?.let { release(it.uri) }
        settings.setAutoBackup(null)
        Alerts.clear(context, Alerts.BACKUP)
    }

    suspend fun run(again: Boolean = false, attempt: Int = BackupRule.TRIES - 1): Done = withContext(Dispatchers.IO) {
        lock.withLock {
            var state = settings.autoBackup.value ?: return@withLock Done.OFF
            val uri = state.uri.toUri()
            val draft = File(context.cacheDir, DRAFT)
            try {
                val s = content(state.everything)
                if (s.empty) return@withLock Done.EMPTY
                if (!again && !BackupRule.shouldWrite(false, s.hashCode(), state.print, there(uri))) {
                    settle(state.copy(problem = null))
                    return@withLock Done.SAME
                }
                draft.outputStream().buffered().use { BackupCodec.write(s, LocalDateTime.now().withNano(0).toString(), it) }
                state = state.copy(print = null)
                settings.setAutoBackup(state)
                write(draft, uri)
                settle(state.copy(name = nameOf(uri), savedAtMs = System.currentTimeMillis(), print = s.hashCode(), problem = null))
                Done.SAVED
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed(state, e, attempt)
            } catch (e: OutOfMemoryError) {
                failed(state, e, attempt)
            } finally {
                draft.delete()
            }
        }
    }

    private fun failed(state: AutoBackupState, e: Throwable, attempt: Int): Done {
        Log.w("AutoBackup", "backup failed", e)
        val missing = e is FileNotFoundException || e is IllegalArgumentException
        return when (val step = BackupRule.afterError(e is SecurityException, missing, attempt)) {
            BackupStep.Retry -> Done.RETRY
            is BackupStep.Fail -> {
                settings.setAutoBackup(state.copy(problem = step.problem))
                if (state.problem == null) Alerts.show(context, Alerts.BACKUP, step.problem.title, step.problem.detail, Open.Backup)
                Done.FAILED
            }
        }
    }

    private fun settle(state: AutoBackupState) {
        settings.setAutoBackup(state)
        Alerts.clear(context, Alerts.BACKUP)
    }

    private suspend fun write(from: File, uri: Uri) {
        val out = try {
            resolver.openOutputStream(uri, "wt")
        } catch (e: FileNotFoundException) {
            resolver.openOutputStream(uri, "w")
        } catch (e: IllegalArgumentException) {
            resolver.openOutputStream(uri, "w")
        } catch (e: UnsupportedOperationException) {
            resolver.openOutputStream(uri, "w")
        } ?: throw FileNotFoundException("no stream")
        out.use { to -> from.inputStream().use { it.copyTo(to) } }
        repeat(LOOKS) {
            val back = try {
                resolver.openInputStream(uri)
            } catch (e: IOException) {
                null
            } ?: return
            if (back.buffered().use { a -> from.inputStream().buffered().use { b -> same(a, b) } }) return
            delay(LOOK_AGAIN_MS)
        }
        throw IOException("written file differs")
    }

    private fun same(a: InputStream, b: InputStream): Boolean {
        while (true) {
            val x = a.read()
            if (x != b.read()) return false
            if (x < 0) return true
        }
    }

    private fun filled(uri: Uri): Boolean = runCatching { resolver.openInputStream(uri)?.use { it.read() >= 0 } }.getOrNull() == true

    private fun there(uri: Uri): Boolean = resolver.query(uri, null, null, null, null)?.use { it.moveToFirst() } == true

    private fun nameOf(uri: Uri): String = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull() ?: FILE_NAME

    private fun release(uri: String) {
        runCatching { resolver.releasePersistableUriPermission(uri.toUri(), FLAGS) }
    }

    fun schedule() {
        if (settings.autoBackup.value == null) return
        val request = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS).setInitialDelay(24, TimeUnit.HOURS).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    companion object {
        const val FILE_NAME = "car-log-backup.json"
        private const val LOOKS = 3
        private const val LOOK_AGAIN_MS = 2_000L
        private const val DRAFT = "auto-backup.json"
        private const val WORK = "auto-backup"
        private const val FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

        fun onDevice(state: AutoBackupState): Boolean = runCatching {
            val uri = state.uri.toUri()
            BackupRule.onDevice(uri.authority, DocumentsContract.getDocumentId(uri))
        }.getOrDefault(false)
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val done = (applicationContext as CarLogApp).autoBackup.run(attempt = runAttemptCount)
        return if (done == AutoBackup.Done.RETRY) Result.retry() else Result.success()
    }
}

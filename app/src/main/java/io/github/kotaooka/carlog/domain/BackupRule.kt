package io.github.kotaooka.carlog.domain

enum class BackupProblem(val title: String, val detail: String) {
    LOST("控えの保存先に書けなくなりました", "ファイルが消えたか、移されたか、書き込みの許可が切れています。保存先を選び直してください"),
    FAILED("自動の控えを残せませんでした", "保存先の空き容量と通信を確かめてください。次は 1 日以内にもう一度試します"),
}

data class AutoBackupState(
    val uri: String,
    val name: String,
    val everything: Boolean,
    val savedAtMs: Long? = null,
    val print: Int? = null,
    val problem: BackupProblem? = null,
)

sealed interface BackupStep {
    data object Retry : BackupStep
    data class Fail(val problem: BackupProblem) : BackupStep
}

object BackupRule {
    const val TRIES = 3
    private const val STORAGE = "com.android.externalstorage.documents"
    private const val DOWNLOADS = "com.android.providers.downloads.documents"

    fun shouldWrite(empty: Boolean, print: Int, last: Int?, there: Boolean): Boolean = !empty && (!there || print != last)

    fun askFirst(now: AutoBackupState?, uri: String, filled: Boolean): Boolean = filled && (now?.uri != uri || now.problem != null || now.print == null)

    fun afterError(denied: Boolean, missing: Boolean, attempt: Int): BackupStep = when {
        denied -> BackupStep.Fail(BackupProblem.LOST)
        attempt + 1 < TRIES -> BackupStep.Retry
        else -> BackupStep.Fail(if (missing) BackupProblem.LOST else BackupProblem.FAILED)
    }

    fun onDevice(authority: String?, documentId: String): Boolean =
        authority == DOWNLOADS || authority == STORAGE && (documentId.startsWith("primary:") || documentId.startsWith("home:"))
}

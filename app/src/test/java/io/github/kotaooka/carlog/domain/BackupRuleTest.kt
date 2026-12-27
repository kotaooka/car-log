package io.github.kotaooka.carlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRuleTest {
    @Test
    fun 中身が変わったときだけ書く() {
        assertTrue(BackupRule.shouldWrite(empty = false, print = 7, last = null, there = true))
        assertTrue(BackupRule.shouldWrite(empty = false, print = 7, last = 6, there = true))
        assertFalse(BackupRule.shouldWrite(empty = false, print = 7, last = 7, there = true))
    }

    @Test
    fun ファイルが無くなっていれば同じ中身でも書く() = assertTrue(BackupRule.shouldWrite(empty = false, print = 7, last = 7, there = false))

    @Test
    fun 記録が空のときは前の控えを上書きしない() = assertFalse(BackupRule.shouldWrite(empty = true, print = 7, last = 6, there = true))

    @Test
    fun 保存先に書けない失敗は選び直しを促しほかは3回まで試す() {
        assertEquals(BackupStep.Fail(BackupProblem.LOST), BackupRule.afterError(denied = true, missing = false, attempt = 0))
        assertEquals(BackupStep.Retry, BackupRule.afterError(denied = false, missing = true, attempt = 0))
        assertEquals(BackupStep.Fail(BackupProblem.LOST), BackupRule.afterError(denied = false, missing = true, attempt = 2))
        assertEquals(BackupStep.Retry, BackupRule.afterError(denied = false, missing = false, attempt = 1))
        assertEquals(BackupStep.Fail(BackupProblem.FAILED), BackupRule.afterError(denied = false, missing = false, attempt = 2))
    }

    @Test
    fun 中身のある別のファイルを選んだら上書きの前に確かめる() {
        val now = AutoBackupState("content://a", "a.json", true, savedAtMs = 1, print = 7)
        assertTrue(BackupRule.askFirst(null, "content://a", filled = true))
        assertTrue(BackupRule.askFirst(now, "content://b", filled = true))
        assertTrue(BackupRule.askFirst(now.copy(problem = BackupProblem.LOST), "content://a", filled = true))
        assertFalse(BackupRule.askFirst(now, "content://a", filled = true))
        assertFalse(BackupRule.askFirst(null, "content://a", filled = false))
    }

    @Test
    fun 端末の中の保存先を見分ける() {
        assertTrue(BackupRule.onDevice("com.android.externalstorage.documents", "primary:Documents/car-log.json"))
        assertTrue(BackupRule.onDevice("com.android.externalstorage.documents", "home:car-log.json"))
        assertTrue(BackupRule.onDevice("com.android.providers.downloads.documents", "msf:31"))
        assertFalse(BackupRule.onDevice("com.android.externalstorage.documents", "1A2B-3C4D:car-log.json"))
        assertFalse(BackupRule.onDevice("com.google.android.apps.docs.storage", "acc=1;doc=2"))
    }
}

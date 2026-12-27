package io.github.kotaooka.carlog

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

sealed interface Open {
    data object Home : Open
    data object Scan : Open
    data object Write : Open
    data object Parking : Open
    data object Link : Open
    data object Backup : Open
    data object Wash : Open
    data object WriteWash : Open
    data class Care(val itemId: Long?) : Open
    data class Receipt(val photo: Uri) : Open
}

object Opens {
    private const val ACTION = "io.github.kotaooka.carlog.OPEN"
    private const val WHAT = "what"
    private const val ITEM = "item"

    fun intent(context: Context, open: Open): Intent = Intent(context, MainActivity::class.java).setAction(ACTION)
        .setData(Uri.fromParts("carlog", nameOf(open) + (open as? Open.Care)?.itemId?.let { "/$it" }.orEmpty(), null))
        .putExtra(WHAT, nameOf(open))
        .putExtra(ITEM, (open as? Open.Care)?.itemId ?: -1L)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun pending(context: Context, open: Open): PendingIntent =
        PendingIntent.getActivity(context, 0, intent(context, open), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun read(intent: Intent?): Open? {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        if (intent.action == Intent.ACTION_SEND) {
            return IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.takeIf { it.scheme == "content" }?.let { Open.Receipt(it) }
        }
        return when (intent.getStringExtra(WHAT)) {
            "scan" -> Open.Scan
            "write" -> Open.Write
            "parking" -> Open.Parking
            "link" -> Open.Link
            "backup" -> Open.Backup
            "wash" -> Open.Wash
            "write-wash" -> Open.WriteWash
            "care" -> Open.Care(intent.getLongExtra(ITEM, -1).takeIf { it > 0 })
            else -> null
        }
    }

    private fun nameOf(open: Open) = when (open) {
        Open.Scan -> "scan"
        Open.Write -> "write"
        Open.Parking -> "parking"
        Open.Link -> "link"
        Open.Backup -> "backup"
        Open.Wash -> "wash"
        Open.WriteWash -> "write-wash"
        is Open.Care -> "care"
        Open.Home, is Open.Receipt -> "home"
    }

    fun publishShortcuts(context: Context) {
        fun shortcut(id: String, label: String, icon: Int, open: Open) = ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(label).setIcon(IconCompat.createWithResource(context, icon)).setIntent(intent(context, open)).build()
        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(
                context,
                listOf(
                    shortcut("scan", "給油を撮る", R.drawable.shortcut_scan, Open.Scan),
                    shortcut("write", "整備を記録", R.drawable.shortcut_write, Open.Write),
                    shortcut("wash", "洗車を記録", R.drawable.shortcut_wash, Open.WriteWash),
                    shortcut("parking", "駐車位置", R.drawable.shortcut_parking, Open.Parking),
                ),
            )
        }
    }
}

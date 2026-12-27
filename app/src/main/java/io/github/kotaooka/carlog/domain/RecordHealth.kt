package io.github.kotaooka.carlog.domain

enum class Trouble(val title: String, val detail: String) {
    NEARBY("走行を記録できません：「付近のデバイス」の許可がありません", "車とつながったことが分からないため、記録を始められません。「付近のデバイス」を許可してください"),
    LOCATION("走行を記録できません：位置情報の許可がありません", "距離と道を測れません。「正確」な位置情報を許可してください"),
    ALWAYS("走行を記録できません：位置情報が「常に許可」ではありません", "アプリを開いていないと記録を始められません。「常に許可」に変えてください"),
    LINK("走行を記録できません：車の登録が切れています", "車とつながったことが端末から届きません。もう一度車を選んでください"),
    LOCATION_OFF("走行を記録できません：端末の位置情報が切れています", "距離と道を測れません。端末の設定で位置情報を入れてください。車とつながっている間に入れたときは、つなぎ直すと記録を始めます"),
    MISSED(
        "前回の走行を記録できませんでした",
        "車とつながりましたが、Android が、アプリを開いていないときの記録の開始を止めました。端末の設定で、このアプリの電池の使用を「制限なし」にすると止められにくくなります",
    ),
}

data class RecordFacts(
    val registered: Boolean,
    val nearby: Boolean,
    val precise: Boolean,
    val always: Boolean,
    val watched: Boolean,
    val locationOn: Boolean,
    val missed: Boolean,
)

object RecordHealth {
    const val WAIT_MS = 30_000L

    fun of(f: RecordFacts): Trouble? = when {
        !f.registered -> null
        !f.nearby -> Trouble.NEARBY
        !f.precise -> Trouble.LOCATION
        !f.always -> Trouble.ALWAYS
        !f.watched -> Trouble.LINK
        !f.locationOn -> Trouble.LOCATION_OFF
        f.missed -> Trouble.MISSED
        else -> null
    }

    fun brief(linkedAtMs: Long, lostAtMs: Long?): Boolean = lostAtMs != null && lostAtMs - linkedAtMs < WAIT_MS

    fun blocked(cause: Trouble?): Boolean = cause == null || cause == Trouble.MISSED

    fun missed(missedAtMs: Long, nowMs: Long, recording: Boolean): Boolean = missedAtMs > 0 && !recording && nowMs - missedAtMs >= WAIT_MS
}

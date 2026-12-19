package io.github.kotaooka.carlog.domain.drive

class TripLink {
    sealed interface Step {
        data object Start : Step
        data object Keep : Step
        data class Finish(val endedAtMs: Long) : Step
    }

    private var running = false
    private var lostAt: Long? = null

    val waitingForReturn: Boolean get() = running && lostAt != null

    fun connected(atMs: Long): Step {
        lostAt = null
        if (running) return Step.Keep
        running = true
        return Step.Start
    }

    fun disconnected(atMs: Long): Step {
        if (running && lostAt == null) lostAt = atMs
        return Step.Keep
    }

    fun tick(atMs: Long): Step {
        val lost = lostAt ?: return Step.Keep
        if (atMs - lost < GRACE_MS) return Step.Keep
        running = false
        lostAt = null
        return Step.Finish(lost)
    }

    companion object {
        const val GRACE_MS = 180_000L
        const val MIN_TRIP_M = 300.0

        fun worthKeeping(meters: Double): Boolean = meters >= MIN_TRIP_M
    }
}

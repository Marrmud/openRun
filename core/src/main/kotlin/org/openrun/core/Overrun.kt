package org.openrun.core

/**
 * What happens past the end of the plan (D44, D57). The session goes on by itself as extra time: someone still running
 * is left alone, someone who stopped is reminded to finish it. Everything counts from the moment the runner went
 * still, not from the end of the plan. Times are on one clock that never jumps (the device's elapsed time).
 */
object Overrun {
    /** Still for this long past the plan: the session was forgotten, saving it first asks whether to cut it. */
    const val GRACE_MS = 10 * 60_000L

    /** After [GRACE_MS], another reminder this often while the session goes on. */
    const val NUDGE_EVERY_MS = 30 * 60_000L

    /** The reminders: soft at first (finish the session), then at the end of the grace. */
    private val REMINDERS_MS = listOf(30_000L, 2 * 60_000L, 5 * 60_000L, GRACE_MS)

    /** Steps per minute from which someone runs: a brisk walk stays under 130. */
    const val RUNNING_SPM = 140

    /** Speed from which someone runs (7 km/h), when only the GPS tells. */
    const val RUNNING_MPS = 1.95

    /** A stop this short (a crossing, a lace) is still running. */
    const val STILL_AFTER_MS = 8_000L

    fun isRunning(stepsPerMinute: Long?, speedMps: Double?): Boolean =
        (stepsPerMinute != null && stepsPerMinute >= RUNNING_SPM) || (speedMps != null && speedMps >= RUNNING_MPS)

    /** How long something has gone on since [sinceMs], or null when it has not begun. */
    fun since(sinceMs: Long?, nowMs: Long): Long? = sinceMs?.let { (nowMs - it).coerceAtLeast(0) }

    /** Past the grace: saving the session first asks whether to cut it where the runner stopped. */
    fun forgotten(idleMs: Long?): Boolean = idleMs != null && idleMs >= GRACE_MS

    /** Whether a reminder is due between two readings; several missed at once (the device slept) make one. */
    fun nudgeCrossed(prevIdleMs: Long?, idleMs: Long?): Boolean {
        if (idleMs == null) return false
        // going back to running starts again from nothing
        val prev = (prevIdleMs ?: 0L).takeIf { it <= idleMs } ?: 0L
        return slot(prev) < slot(idleMs)
    }

    private fun slot(ms: Long): Long {
        val first = REMINDERS_MS.count { ms >= it }.toLong()
        return first + if (ms >= GRACE_MS) (ms - GRACE_MS) / NUDGE_EVERY_MS else 0
    }
}

/**
 * Follows whether the runner still runs past the end of the plan, and since when they have been still. [stillSince] is
 * the end of the plan or the last moment of running, whichever came last: where a forgotten session is cut.
 */
data class Extra(val endedAt: Long, val lastRunningAt: Long? = null) {
    val stillSince: Long get() = maxOf(endedAt, lastRunningAt ?: endedAt)

    fun seen(running: Boolean, nowMs: Long): Extra = if (running) copy(lastRunningAt = nowMs) else this

    /** 0 while running (or just stopped), else how long the runner has been still. */
    fun idleMs(nowMs: Long): Long {
        val idle = (nowMs - stillSince).coerceAtLeast(0)
        return if (lastRunningAt != null && idle < Overrun.STILL_AFTER_MS) 0 else idle
    }
}

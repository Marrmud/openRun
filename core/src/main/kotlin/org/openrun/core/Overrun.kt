package org.openrun.core

/**
 * A session whose plan is over but that nobody stopped (phone in the pocket, back home): how long it has gone on, when
 * to ask "Tu cours toujours ?", and when saving it should first offer to cut it at the end of the plan (D44).
 * Times are on one clock that never jumps (the device's elapsed time), pauses included: what matters is how long ago.
 */
object Overrun {
    /** Room to walk off the track, stretch and stop the session by hand: nothing is asked before. */
    const val GRACE_MS = 10 * 60_000L

    /** After the first nudge, another one this often while the session goes on. */
    const val NUDGE_EVERY_MS = 30 * 60_000L

    /** How long the session has gone on past the end of its plan, or null while the plan is not over. */
    fun sinceEnd(endedAtMs: Long?, nowMs: Long): Long? = endedAtMs?.let { (nowMs - it).coerceAtLeast(0) }

    /** Past the grace: saving the session first asks whether to cut it at the end of the plan. */
    fun forgotten(sinceEndMs: Long?): Boolean = sinceEndMs != null && sinceEndMs >= GRACE_MS

    /** Whether a nudge is due between two readings: at the end of the grace, then every [NUDGE_EVERY_MS]. */
    fun nudgeCrossed(prevSinceEndMs: Long?, sinceEndMs: Long?): Boolean {
        if (sinceEndMs == null || sinceEndMs < GRACE_MS) return false
        val prev = prevSinceEndMs ?: 0L
        fun slot(ms: Long) = if (ms < GRACE_MS) -1 else (ms - GRACE_MS) / NUDGE_EVERY_MS
        return slot(prev) < slot(sinceEndMs)
    }
}

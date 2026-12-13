package org.openrun.core

/**
 * One session, seen from two devices (D56). The watch runs it: its clock, its measures, its saving. The phone follows:
 * it shows the same session, speaks, and sends what is touched on it back to the watch. There is a single recorder, so
 * the two never drift apart and a session is never saved twice.
 *
 * This is the session as it was at [sentAtMs]; between two pieces of news, [at] moves it forward with the same rules
 * as the clock of the watch, so the phone counts smoothly even when the news comes every few seconds.
 */
data class LiveSession(
    val startedAt: Long,
    val programId: String? = null,
    val sessionIndex: Int? = null,
    val skipWarmup: Boolean = false,
    val skipCooldown: Boolean = false,
    val treadmill: Boolean = true,
    val phaseIndex: Int = 0,
    val phaseElapsedMs: Long = 0,
    val finished: Boolean = false,
    /** Active time, pauses excluded. */
    val activeMs: Long = 0,
    val paused: Boolean = false,
    val distanceM: Double = 0.0,
    val paceSecPerKm: Double? = null,
    val hr: Int? = null,
    val kcal: Double = 0.0,
    val gpsReady: Boolean = false,
    /** How long the runner has been still past the end of the plan (D57); null while the plan goes on. */
    val idleMs: Long? = null,
    val sentAtMs: Long = 0,
    /** The session is over on the watch; [saved] tells a saved one from one thrown away. */
    val ended: Boolean = false,
    val saved: Boolean = false,
) {
    /** The plan being run, or null for a free run. */
    fun workout(): Workout? {
        val w = Programs.all.firstOrNull { it.id == programId }?.sessions?.getOrNull(sessionIndex ?: return null) ?: return null
        return w.let { if (skipWarmup) it.withoutWarmup() else it }.let { if (skipCooldown) it.withoutCooldown() else it }
    }

    val runState: RunState get() = RunState(phaseIndex, phaseElapsedMs, finished)

    /** The same session at [nowMs]: the clock went on since the last news, unless it is paused. Never backwards. */
    fun at(nowMs: Long): LiveSession {
        val delta = nowMs - sentAtMs
        if (paused || ended || delta <= 0) return this
        val w = workout()
        val next = if (w == null) runState else WorkoutRunner.tick(w, runState.copy(phaseIndex = phaseIndex.coerceIn(0, w.phases.lastIndex)), delta).state
        return copy(
            phaseIndex = next.phaseIndex, phaseElapsedMs = next.elapsedMs, finished = next.finished,
            activeMs = activeMs + delta, idleMs = idleMs?.let { it + delta }, sentAtMs = nowMs,
        )
    }

    /** Recent enough to believe the session still runs. Past that the watch is out of reach, or it died. */
    fun fresh(nowMs: Long): Boolean = !ended && nowMs - sentAtMs < LOST_AFTER_MS

    companion object {
        /** The watch gives news at least this often, even when nothing changes. */
        const val HEARTBEAT_MS = 30_000L
        /** While the phone follows, the figures (distance, heart rate) come this often. */
        const val FOLLOWED_EVERY_MS = 3_000L
        /** A phone that follows says so again this often; unheard for [FOLLOW_TIMEOUT_MS], the watch slows down. */
        const val FOLLOW_AGAIN_MS = 30_000L
        const val FOLLOW_TIMEOUT_MS = 75_000L
        /** No news for this long while following: the phone says the watch is out of reach. */
        const val QUIET_AFTER_MS = 12_000L
        const val LOST_AFTER_MS = 3 * 60_000L

        /**
         * Whether the phase at [index] is to be announced by the phone, the last one announced being [announced]. The
         * phone counts by itself and can be a moment ahead: the watch then says "still the phase before, almost over",
         * which is not a move back and must not make the phone announce the same phase twice.
         */
        fun entersPhase(announced: Int, index: Int, leftMs: Long): Boolean =
            index > announced || (index < announced && (announced - index > 1 || leftMs > 2_500))
    }
}

/** What either device can ask of the session; the phone sends these to the watch by [name]. */
enum class LiveCommand { PAUSE, RESUME, NEXT, PREVIOUS, RESTART, TO_START, GO_TO, UNDO_GO_TO, SAVE, SAVE_AT_END, DISCARD, FOLLOW, UNFOLLOW }

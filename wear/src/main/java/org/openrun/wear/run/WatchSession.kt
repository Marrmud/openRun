package org.openrun.wear.run

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import org.openrun.core.Phase
import org.openrun.core.PhaseKind
import org.openrun.core.Workout
import org.openrun.link.RunPayload

/** What the run screens show, published by [WatchRunService] several times a second. */
data class WatchRunState(
    val workout: Workout?,              // null for a free run
    val programId: String?,
    val sessionIndex: Int?,
    /** GPS and heart rate are warming up: the "Prêt" screen. */
    val preparing: Boolean,
    val gpsWanted: Boolean,
    val gpsReady: Boolean,
    val phaseIndex: Int,
    val phase: Phase?,
    val nextPhase: Phase?,
    val runsDone: Int,
    val runsTotal: Int,
    val walksDone: Int,
    val walksTotal: Int,
    val leftMs: Long,
    val phaseMs: Long,
    val elapsedMs: Long,
    val plannedMs: Long,
    val distanceM: Double,
    val paceSecPerKm: Double?,
    val hr: Int?,
    val hrZone: Int?,
    val kcal: Double,
    val paused: Boolean,
    val workoutFinished: Boolean,
    /** How long ago the plan ended (the extra time). */
    val sinceEndMs: Long?,
    /** How long the runner has been still past the end of the plan; 0 while they still run (D57). */
    val idleMs: Long?,
    /** The phase just entered, for the full-screen announcement (D50); null after two seconds. */
    val announced: PhaseKind?,
    /** The very first announcement of the session: it also says to tighten the watch. */
    val firstAnnounce: Boolean = false,
)

/** The one session of the watch. */
object WatchSession {
    val state = MutableStateFlow<WatchRunState?>(null)
    /** The session just saved, for the summary; cleared once the summary is left. */
    val finished = MutableStateFlow<RunPayload?>(null)
}

/** Commands to the service. */
object WatchControl {
    private fun send(context: Context, action: String, block: Intent.() -> Unit = {}) {
        val intent = Intent(context, WatchRunService::class.java).setAction(action).apply(block)
        if (action == WatchRunService.ACTION_PREPARE) context.startForegroundService(intent) else context.startService(intent)
    }

    fun prepare(context: Context, programId: String?, index: Int, skipWarmup: Boolean, skipCooldown: Boolean, treadmill: Boolean) =
        send(context, WatchRunService.ACTION_PREPARE) {
            putExtra(WatchRunService.EXTRA_PROGRAM, programId)
            putExtra(WatchRunService.EXTRA_INDEX, index)
            putExtra(WatchRunService.EXTRA_SKIP_WARMUP, skipWarmup)
            putExtra(WatchRunService.EXTRA_SKIP_COOLDOWN, skipCooldown)
            putExtra(WatchRunService.EXTRA_TREADMILL, treadmill)
        }

    fun go(context: Context) = send(context, WatchRunService.ACTION_GO)
    fun cancel(context: Context) = send(context, WatchRunService.ACTION_CANCEL)
    fun pause(context: Context) = send(context, WatchRunService.ACTION_PAUSE)
    fun resume(context: Context) = send(context, WatchRunService.ACTION_RESUME)
    fun next(context: Context) = send(context, WatchRunService.ACTION_NEXT)
    fun previous(context: Context) = send(context, WatchRunService.ACTION_PREVIOUS)
    fun save(context: Context) = send(context, WatchRunService.ACTION_SAVE)
    fun saveAtEnd(context: Context) = send(context, WatchRunService.ACTION_SAVE_AT_END)
    fun discard(context: Context) = send(context, WatchRunService.ACTION_DISCARD)
}

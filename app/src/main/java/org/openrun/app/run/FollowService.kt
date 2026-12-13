package org.openrun.app.run

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.openrun.app.OpenRunApp
import org.openrun.app.R
import org.openrun.core.AppSettings
import org.openrun.core.LiveCommand
import org.openrun.core.LiveSession
import org.openrun.core.PhaseKind
import org.openrun.core.WorkoutRunner

/** The session of the watch as the run screens show it, at [now]. */
fun LiveSession.toUi(now: Long, outOfReach: Boolean = false): RunUiState {
    val s = at(now)
    val w = s.workout()
    val i = if (w == null) 0 else s.phaseIndex.coerceIn(0, w.phases.lastIndex)
    val upTo = w?.phases?.take(i + 1).orEmpty()
    return RunUiState(
        workout = w, programId = programId, sessionIndex = sessionIndex,
        phaseIndex = i, phase = w?.phases?.getOrNull(i), nextPhase = w?.phases?.getOrNull(i + 1),
        runsDone = upTo.count { it.kind == PhaseKind.RUN }, runsTotal = w?.runCount ?: 0,
        walksDone = upTo.count { it.kind == PhaseKind.WALK }, walksTotal = w?.walkCount ?: 0,
        leftMs = w?.let { WorkoutRunner.leftMs(it, s.runState.copy(phaseIndex = i)) } ?: 0,
        phaseMs = w?.phases?.getOrNull(i)?.let { it.seconds * 1000L } ?: 0,
        elapsedMs = s.activeMs, plannedMs = (w?.totalSeconds ?: 0) * 1000L,
        distanceM = s.distanceM, paceNowSecPerKm = s.paceSecPerKm, paceAvgSecPerKm = s.paceSecPerKm, kcal = s.kcal,
        paused = s.paused, autoPaused = false, workoutFinished = w != null && s.finished,
        gpsOn = !s.treadmill && s.gpsReady, gpsAccuracyM = null, treadmill = s.treadmill,
        idleMs = s.idleMs, onWatch = true, outOfReach = outOfReach, hr = s.hr,
    )
}

/**
 * Follows the session of the watch on the phone (D56). The watch is the one that runs, measures and saves; here the
 * same run screen shows it, the voice speaks in the phone's headphones over the music, and what is touched is sent to
 * the watch. Out of reach, the phone goes on counting and the session goes on there.
 */
class FollowService : Service() {
    companion object {
        private const val ACTION_FOLLOW = "org.openrun.app.FOLLOW"
        private const val ACTION_UNFOLLOW = "org.openrun.app.UNFOLLOW"
        private const val GIVE_UP_AFTER_MS = 30 * 60_000L

        private val commands = mapOf(
            RunService.ACTION_PAUSE to LiveCommand.PAUSE, RunService.ACTION_RESUME to LiveCommand.RESUME,
            RunService.ACTION_NEXT to LiveCommand.NEXT, RunService.ACTION_PREVIOUS to LiveCommand.PREVIOUS,
            RunService.ACTION_RESTART to LiveCommand.RESTART, RunService.ACTION_TO_START to LiveCommand.TO_START,
            RunService.ACTION_GO_TO to LiveCommand.GO_TO, RunService.ACTION_UNDO_GO_TO to LiveCommand.UNDO_GO_TO,
            RunService.ACTION_SAVE to LiveCommand.SAVE, RunService.ACTION_SAVE_AT_END to LiveCommand.SAVE_AT_END,
            RunService.ACTION_DISCARD to LiveCommand.DISCARD,
        )

        /** Shows the session of the watch here. The screens see it at once, before the service is up. False: there is none. */
        fun follow(app: OpenRunApp): Boolean {
            if (RunSession.isActive) return RunSession.state.value?.onWatch == true
            val now = System.currentTimeMillis()
            val live = app.watch.live.value?.takeIf { it.fresh(now) } ?: return false
            RunSession.savedRunId.value = null
            RunSession.followedStart = live.startedAt
            RunSession.state.value = live.toUi(now)
            app.startForegroundService(Intent(app, FollowService::class.java).setAction(ACTION_FOLLOW))
            return true
        }

        /** The phone stops showing it; the watch goes on. */
        fun unfollow(context: Context) { context.startService(Intent(context, FollowService::class.java).setAction(ACTION_UNFOLLOW)) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val app get() = application as OpenRunApp
    private var loop: Job? = null
    private var cues: SessionCues? = null
    private var wake: PowerManager.WakeLock? = null
    @Volatile private var settings = AppSettings()
    private var startedAt = 0L
    private var noticeKey: Any? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (val action = intent?.action) {
            ACTION_FOLLOW -> {
                // a foreground service has a few seconds to say so, whatever happened since it was asked for
                SessionNotice.channels(this)
                val type = if (android.os.Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
                startForeground(SessionNotice.ID, SessionNotice.build(this, RunSession.state.value), type)
                if (loop == null) begin()
            }
            ACTION_UNFOLLOW -> {
                val start = startedAt
                app.appScope.launch { app.watch.command(LiveCommand.UNFOLLOW, start) }
                RunSession.followedStart = null
                stop()
            }
            SessionNotice.ACTION_SWIPED -> noticeKey = null
            null -> {}
            else -> commands[action]?.let { c -> send(c, intent.getIntExtra(RunService.EXTRA_PHASE, 0)) }
        }
        if (loop == null) stop()
        return START_NOT_STICKY
    }

    private fun send(c: LiveCommand, phase: Int) {
        scope.launch { if (!app.watch.command(c, startedAt, phase)) Toast.makeText(this@FollowService, R.string.watch_away, Toast.LENGTH_LONG).show() }
    }

    private fun begin() {
        startedAt = RunSession.followedStart ?: return
        cues = SessionCues(this)
        // a phone in the pocket still has to speak on time
        wake = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "openrun:follow").apply { acquire(6 * 60 * 60 * 1000L) }
        loop = scope.launch {
            settings = app.settings.settings.first()
            launch { app.settings.settings.collect { settings = it } }
            launch {
                while (isActive) {
                    app.watch.command(LiveCommand.FOLLOW, startedAt)
                    // asked more often while nothing comes, so the figures are back as soon as the watch is
                    delay(5_000)
                    if (!quiet()) delay(LiveSession.FOLLOW_AGAIN_MS - 5_000)
                }
            }
            follow()
        }
    }

    private fun quiet() = SystemClock.elapsedRealtime() - app.watch.heardAt > LiveSession.QUIET_AFTER_MS

    private suspend fun follow() {
        val from = SystemClock.elapsedRealtime()
        var last = RunSession.state.value ?: return stop()
        var announced = last.phaseIndex
        var over = last.workoutFinished
        // joined at the very start: the first phase is said here as on the watch
        last.workout?.let { w -> if (last.phaseIndex == 0 && last.elapsedMs < 12_000) cues?.phase(w, 0, settings, first = true) }
        while (true) {
            val live = app.watch.live.value
            if (live == null || live.startedAt != startedAt) return ended()
            val now = SystemClock.elapsedRealtime()
            // nothing for very long: the watch is off or far away; the session comes when it is back
            if (now - maxOf(app.watch.heardAt, from) > GIVE_UP_AFTER_MS) { RunSession.followedStart = null; return stop() }
            // joining a session whose last news is old takes a moment to be answered: not "out of reach" yet
            val s = live.toUi(System.currentTimeMillis(), outOfReach = quiet() && now - from > 8_000)
            RunSession.state.value = s
            val w = s.workout
            if (w != null && !s.workoutFinished) {
                if (LiveSession.entersPhase(announced, s.phaseIndex, s.leftMs)) { announced = s.phaseIndex; cues?.phase(w, announced, settings) }
                else if (s.phaseIndex == last.phaseIndex && !s.paused && s.leftMs <= last.leftMs) cues?.countdown(last.leftMs, s.leftMs, settings)
                if (!s.paused) {
                    cues?.halfway(position(last), position(s), s.plannedMs, settings)
                    cues?.reminder(last.elapsedMs, s.elapsedMs, settings)
                }
            } else if (w == null && !s.paused) cues?.reminder(last.elapsedMs, s.elapsedMs, settings)
            if (s.workoutFinished && !over) cues?.end(settings)
            over = s.workoutFinished
            last = s
            val key = SessionNotice.key(s)
            if (key != noticeKey) { noticeKey = key; getSystemService(NotificationManager::class.java).notify(SessionNotice.ID, SessionNotice.build(this, s)) }
            delay(if (w != null && !s.paused && !s.workoutFinished && s.leftMs <= 3_600) 50 else 250)
        }
    }

    private fun position(s: RunUiState): Long =
        (s.workout?.phases?.take(s.phaseIndex)?.sumOf { it.seconds * 1000L } ?: 0L) + (s.phaseMs - s.leftMs)

    /** Over on the watch: saved, its summary is on its way; thrown away, there is nothing to wait for. */
    private suspend fun ended() {
        val saved = app.watch.ended.value?.takeIf { it.startedAt == startedAt }?.saved == true
        // later than that, it still opens its summary when it comes
        if (saved) withTimeoutOrNull(8_000) { while (RunSession.followedStart == startedAt) delay(50) } else RunSession.followedStart = null
        stop()
    }

    private fun stop() {
        val running = loop
        loop = null
        cues?.release(); cues = null
        wake?.let { if (it.isHeld) it.release() }; wake = null
        if (RunSession.state.value?.onWatch == true) RunSession.state.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        running?.cancel()
    }

    override fun onDestroy() {
        if (loop != null) stop()
        scope.cancel()
        super.onDestroy()
    }
}

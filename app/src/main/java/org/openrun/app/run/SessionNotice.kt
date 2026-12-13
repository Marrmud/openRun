package org.openrun.app.run

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import org.openrun.app.MainActivity
import org.openrun.app.R
import org.openrun.app.ui.run.clock
import org.openrun.core.PhaseKind

/**
 * The notification of a session, run here or followed on the watch. Android counts the time by itself (a chronometer),
 * so it is only posted again when something changes. From Android 16 it asks to be a live notification: on top of the
 * others, on the lock screen, and as the countdown of the phase next to the time (D60).
 */
object SessionNotice {
    // "run" was created silent (importance low) in 0.1.0 and Android never lets an app raise a channel's importance:
    // the session notification lives on a newer channel, seen in the status bar but quiet (the session has its beeps)
    private const val OLD_CHANNEL = "run"
    private const val CHANNEL = "run_session"
    /** "Tu cours toujours ?": a heads-up with a buzz, for a session left running long after its plan ended. */
    const val ALERT_CHANNEL = "run_alert"
    const val ID = 1
    const val ALERT_ID = 2
    /** Android lets anyone swipe away even an ongoing notification: the service then posts it again. */
    const val ACTION_SWIPED = "org.openrun.app.NOTICE_SWIPED"

    fun channels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(OLD_CHANNEL)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
            setSound(null, null); enableVibration(false)
        })
        nm.createNotificationChannel(NotificationChannel(ALERT_CHANNEL, context.getString(R.string.notif_alert_channel), NotificationManager.IMPORTANCE_HIGH))
    }

    /** Everything the notification says except the running clock: while it stays the same, nothing is posted. */
    fun key(s: RunUiState): Any = listOf(s.phaseIndex, s.paused, s.autoPaused, s.workoutFinished, s.outOfReach)

    private fun phaseName(c: Context, kind: PhaseKind) = c.getString(when (kind) {
        PhaseKind.WARMUP -> R.string.phase_warmup; PhaseKind.RUN -> R.string.phase_run
        PhaseKind.WALK -> R.string.phase_walk; PhaseKind.COOLDOWN -> R.string.phase_cooldown
    })

    fun build(c: Service, s: RunUiState?): Notification {
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun service(code: Int, action: String) = PendingIntent.getService(c, code, Intent(c, c.javaClass).setAction(action), PendingIntent.FLAG_IMMUTABLE)
        val b = Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_run).setColor(0xFF00695C.toInt())
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open).setDeleteIntent(service(3, ACTION_SWIPED))
            .setCategory(if (Build.VERSION.SDK_INT >= 31) Notification.CATEGORY_WORKOUT else Notification.CATEGORY_SERVICE)
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        if (Build.VERSION.SDK_INT >= 36) b.addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
        if (s == null) return b.setContentTitle(c.getString(R.string.app_name)).build()

        // once the plan is over, the notification says so and how to stop (D44)
        if (s.workoutFinished) {
            return b.setContentTitle(c.getString(R.string.notif_done_title)).setContentText(c.getString(R.string.notif_done_text)).build()
        }

        val count = when (s.phase?.kind) {
            PhaseKind.RUN -> if (s.runsTotal > 1) " · ${s.runsDone} / ${s.runsTotal}" else ""
            PhaseKind.WALK -> if (s.walksTotal > 1) " · ${s.walksDone} / ${s.walksTotal}" else ""
            else -> ""
        }
        b.setContentTitle((s.phase?.let { phaseName(c, it.kind) } ?: c.getString(R.string.free_run)) + count)
        val paused = s.paused || s.autoPaused
        val time = if (s.workout != null) s.leftMs else s.elapsedMs
        val what = when {
            paused -> c.getString(R.string.paused) + " · " + clock(time)
            s.nextPhase != null -> c.getString(R.string.next_up, phaseName(c, s.nextPhase.kind), clock(s.nextPhase.seconds * 1000L))
            else -> null
        }
        val where = when {
            s.outOfReach -> c.getString(R.string.watch_away_short)
            s.onWatch -> c.getString(R.string.on_your_watch)
            else -> null
        }
        b.setContentText(listOfNotNull(what, where).joinToString(" · "))
        if (paused) b.setShowWhen(false) else {
            val now = System.currentTimeMillis()
            b.setUsesChronometer(true).setShowWhen(true)
            if (s.workout != null) b.setChronometerCountDown(true).setWhen(now + time) else b.setWhen(now - time)
        }
        val toggle = service(if (s.paused) 1 else 2, if (s.paused) RunService.ACTION_RESUME else RunService.ACTION_PAUSE)
        return b.addAction(Notification.Action.Builder(null, c.getString(if (s.paused) R.string.resume_run else R.string.pause), toggle).build()).build()
    }
}

package org.openrun.app.run

import android.content.Context
import org.openrun.app.R
import org.openrun.core.AppSettings
import org.openrun.core.Cues
import org.openrun.core.PhaseKind
import org.openrun.core.Workout

/** What is said and beeped along a session, the same whether it runs on this phone or is followed on the watch. */
class SessionCues(private val context: Context) {
    private val audio = RunAudio(context)

    private fun name(kind: PhaseKind) = context.getString(when (kind) {
        PhaseKind.WARMUP -> R.string.phase_warmup; PhaseKind.RUN -> R.string.phase_run
        PhaseKind.WALK -> R.string.phase_walk; PhaseKind.COOLDOWN -> R.string.phase_cooldown
    })

    /** "1 minute 30", "3 minutes", "45 secondes": as it is said. */
    private fun spoken(seconds: Int): String {
        val m = seconds / 60
        val s = seconds % 60
        val minutes = context.resources.getQuantityString(R.plurals.voice_minutes, m, m)
        return when {
            m == 0 -> context.resources.getQuantityString(R.plurals.voice_seconds, s, s)
            s == 0 -> minutes
            else -> "$minutes $s"
        }
    }

    fun phase(w: Workout, index: Int, s: AppSettings, first: Boolean = false) {
        val p = w.phases.getOrNull(index) ?: return
        var text = "${name(p.kind)}, ${spoken(p.seconds)}"
        // in the same breath: said apart, it would cut the first words
        if (s.encouragements && p.kind == PhaseKind.RUN && w.runCount > 1 && w.phases.drop(index + 1).none { it.kind == PhaseKind.RUN }) {
            text += ". " + context.getString(R.string.encourage_last_run)
        }
        audio.phaseChange(p.kind, text, s, first)
    }

    fun freeStart(s: AppSettings) { audio.startSignal(s); audio.say(context.getString(R.string.run_go), s) }

    /** The plan is over: said, buzzed and, if asked, a few notes (D38). */
    fun end(s: AppSettings) {
        audio.endSignal(s)
        audio.say(context.getString(R.string.run_done_voice), s)
        audio.buzzEnd(s)
    }

    fun nudge(s: AppSettings) = audio.buzzEnd(s)

    /** The 3, 2, 1, between two readings of the time left in a phase. */
    fun countdown(prevLeftMs: Long, leftMs: Long, s: AppSettings) {
        if (s.countdown) Cues.countdownCrossed(prevLeftMs, leftMs).forEach { audio.countdown(it, s) }
    }

    fun halfway(prevPositionMs: Long, positionMs: Long, plannedMs: Long, s: AppSettings) {
        if (s.encouragements && Cues.halfwayCrossed(prevPositionMs, positionMs, plannedMs)) audio.say(context.getString(R.string.encourage_half), s)
    }

    fun reminder(prevElapsedMs: Long, elapsedMs: Long, s: AppSettings) {
        if (s.timeReminder) Cues.reminderCrossed(prevElapsedMs, elapsedMs)?.let { audio.say(context.getString(R.string.reminder_minutes, it), s) }
    }

    fun release() = audio.release()
}

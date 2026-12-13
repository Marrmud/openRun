package org.openrun.core

enum class MusicMode { OVERLAY, DUCK, PAUSE }
enum class VibrationIntensity { LOW, MEDIUM, HIGH }
enum class ScreenStyle { FOCUS, TIMELINE, FULL }
enum class ThemeMode { LIGHT, DARK, SYSTEM }

/** Everything the settings screen can change. The defaults are what a first launch gets. */
data class AppSettings(
    val voice: Boolean = true,
    val voiceVolume: Float = 0.8f,
    val countdown: Boolean = true,
    val encouragements: Boolean = false,
    val timeReminder: Boolean = false,
    val beeps: Boolean = true,
    /** Loud by default: over music the beeps were hard to hear (D38). */
    val beepVolume: Float = 1f,
    /** A few notes when the session starts and when it is over (D38). */
    val startEndSignal: Boolean = true,
    val vibratePhone: Boolean = true,
    val vibrationIntensity: VibrationIntensity = VibrationIntensity.MEDIUM,
    val vibrateWatch: Boolean = true,
    val musicMode: MusicMode = MusicMode.OVERLAY,
    val keepScreenOn: Boolean = true,
    /** The run screen starts locked, for a phone that goes straight into the pocket. */
    val lockAtStart: Boolean = false,
    /**
     * Sessions without the GPS by default (D32): a session by the clock, like the guided programs, needs no position.
     * The runner turns the GPS on for one session in its preview, or by default here; the position is asked for then.
     */
    val treadmill: Boolean = true,
    val autoPause: Boolean = true,
    val defaultStyle: ScreenStyle = ScreenStyle.FOCUS,
    val weightKg: Double = 70.0,
    val theme: ThemeMode = ThemeMode.LIGHT,
    val activeProgramId: String? = null,
    val weeklyGoal: Int = 3,
    val onboarded: Boolean = false,
    /** The user chose to write each session to Health Connect (and the permissions were granted). */
    val healthConnect: Boolean = false,
    /** The notification permission was asked once, at the first session; it is never asked again (D34). */
    val notificationsAsked: Boolean = false,
    /** For the heart rate zones (D54): the maximum is estimated from it. */
    val age: Int = 35,
    /** "C'est parti" on the phone opens the session on the watch when openRun is there (D53). */
    val openOnWatch: Boolean = true,
    /** The last rank shown, as a step of the ladder, so a new one is celebrated once, wherever it was earned (D59). */
    val rankSeen: Int = -1,
) {
    /** The "with your music" setting only means something when something is played over it. */
    val playsSound: Boolean get() = voice || beeps

    /**
     * Whether a session may ask Android for audio focus. Never when everything is muted or when the music is left
     * alone: this is the rule that keeps a video playing (the bug that sent us away from other apps).
     */
    val requestsAudioFocus: Boolean get() = playsSound && musicMode != MusicMode.OVERLAY

    companion object {
        /**
         * The GPS setting of someone who never touched it. Before D32 the GPS was on by default: an install that already
         * went through "Où en es-tu ?" keeps it; only a first launch starts without it.
         */
        fun treadmillWhenUnset(onboarded: Boolean): Boolean = !onboarded
    }

    fun sanitized(): AppSettings = copy(
        voiceVolume = voiceVolume.coerceIn(0f, 1f),
        beepVolume = beepVolume.coerceIn(0f, 1f),
        weightKg = weightKg.coerceIn(30.0, 250.0),
        weeklyGoal = weeklyGoal.coerceIn(1, 7),
        age = age.coerceIn(10, 100),
    )
}

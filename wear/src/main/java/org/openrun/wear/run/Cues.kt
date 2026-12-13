package org.openrun.wear.run

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import org.openrun.core.AppSettings
import org.openrun.core.MusicMode
import org.openrun.core.PhaseKind
import org.openrun.core.VibrationIntensity
import java.util.Locale

/**
 * Vibrations, made to be felt while running and never taken for a notification (D57). The 3, 2, 1 are each a double
 * buzz; the phase that starts is one long buzz, followed by its signature so it is known without looking (D50):
 * running = three short, walking = two long, warm-up and cool-down = nothing more.
 */
class WatchHaptics(context: Context) {
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= 31) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)

    private fun amp(s: AppSettings) = when (s.vibrationIntensity) { VibrationIntensity.LOW -> 110; VibrationIntensity.MEDIUM -> 190; VibrationIntensity.HIGH -> 255 }

    private fun play(s: AppSettings, timings: LongArray, on: Int) {
        if (!s.vibrateWatch) return
        val amps = IntArray(timings.size) { if (it % 2 == 1) on else 0 }
        val effect = VibrationEffect.createWaveform(timings, amps, -1)
        // as an alarm: "Ne pas déranger" and a screen that turns off must not swallow the cues of a session
        if (Build.VERSION.SDK_INT >= 33) vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        else @Suppress("DEPRECATION") vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
    }

    fun phase(kind: PhaseKind, s: AppSettings) = when (kind) {
        PhaseKind.RUN -> play(s, longArrayOf(0, 700, 220, 130, 90, 130, 90, 130), amp(s))
        PhaseKind.WALK -> play(s, longArrayOf(0, 700, 220, 330, 160, 330), amp(s))
        PhaseKind.WARMUP, PhaseKind.COOLDOWN -> play(s, longArrayOf(0, 700), amp(s))
    }

    /** One digit of the 3, 2, 1: "bzz-bzz". */
    fun tick(s: AppSettings) = play(s, longArrayOf(0, 110, 80, 110), amp(s))

    /** A new rank (D59): quicker and quicker, then one long. */
    fun celebrate(s: AppSettings) = play(s, longArrayOf(0, 80, 140, 80, 100, 80, 60, 80, 60, 600), amp(s))
    fun end(s: AppSettings) = play(s, longArrayOf(0, 900), amp(s))
    fun nudge(s: AppSettings) = play(s, longArrayOf(0, 500, 250, 500), 255)
}

/**
 * The voice, only in Bluetooth headphones (D52: decided with the author): the watch speaker is too weak to be useful
 * and would surprise people around. With the music, the phone's setting applies: Superposer asks for no audio focus.
 */
class WatchVoice(context: Context) {
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var ready = false
    private val tts = TextToSpeech(context) { ready = it == TextToSpeech.SUCCESS }.apply { language = Locale.FRENCH }
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    private fun headphones(): Boolean = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET || it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
    }

    fun say(text: String, s: AppSettings) {
        if (!s.voice || !ready || !headphones()) return
        val focus = if (s.requestsAudioFocus) {
            val gain = if (s.musicMode == MusicMode.DUCK) AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK else AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            AudioFocusRequest.Builder(gain).setAudioAttributes(attrs).setOnAudioFocusChangeListener { }.build().also { audio.requestAudioFocus(it) }
        } else null
        tts.setAudioAttributes(attrs)
        tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { focus?.let { audio.abandonAudioFocusRequest(it) } }
            @Deprecated("old api") override fun onError(id: String?) { focus?.let { audio.abandonAudioFocusRequest(it) } }
        })
        tts.speak(text, TextToSpeech.QUEUE_ADD, android.os.Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, s.voiceVolume) }, "openrun")
    }

    fun release() { tts.shutdown() }
}

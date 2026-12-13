package org.openrun.wear.run

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.VibrationEffect
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import org.openrun.core.AppSettings
import org.openrun.core.MusicMode
import org.openrun.core.PhaseKind
import org.openrun.core.VibrationIntensity
import java.util.Locale

/**
 * Vibrations, one pattern per phase so it is felt without looking (D50): running = three short, walking = two long,
 * warm-up and cool-down = one, the end = one very long. The 3, 2, 1 are three light ticks.
 */
class WatchHaptics(context: Context) {
    private val vibrator = (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator

    private fun amp(s: AppSettings) = when (s.vibrationIntensity) { VibrationIntensity.LOW -> 110; VibrationIntensity.MEDIUM -> 190; VibrationIntensity.HIGH -> 255 }

    private fun play(s: AppSettings, timings: LongArray, on: Int) {
        if (!s.vibrateWatch) return
        val amps = IntArray(timings.size) { if (it % 2 == 1) on else 0 }
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
    }

    fun phase(kind: PhaseKind, s: AppSettings) = when (kind) {
        PhaseKind.RUN -> play(s, longArrayOf(0, 120, 90, 120, 90, 120), amp(s))
        PhaseKind.WALK -> play(s, longArrayOf(0, 380, 180, 380), amp(s))
        PhaseKind.WARMUP, PhaseKind.COOLDOWN -> play(s, longArrayOf(0, 300), amp(s))
    }

    fun tick(s: AppSettings) = play(s, longArrayOf(0, 45), amp(s))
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

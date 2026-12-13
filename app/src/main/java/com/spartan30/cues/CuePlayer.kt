package com.spartan30.cues

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Audio (ToneGenerator beeps + TextToSpeech) and haptic cues. Everything is on-device;
 * each feature degrades silently if the hardware or TTS engine is unavailable.
 */
class CuePlayer(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext

    var audioEnabled: Boolean = true
    var hapticEnabled: Boolean = true

    private val tone: ToneGenerator? = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 90) }.getOrNull()

    private var ttsReady = false
    private val tts: TextToSpeech? = runCatching { TextToSpeech(appContext, this) }.getOrNull()

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }.getOrNull()

    override fun onInit(status: Int) {
        val engine = tts ?: return
        if (status == TextToSpeech.SUCCESS) {
            val lang = engine.setLanguage(Locale.US)
            engine.setSpeechRate(1.05f)
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            ttsReady = lang != TextToSpeech.LANG_MISSING_DATA && lang != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    /** Short beep for the 3-2-1 countdown. */
    fun countdownBeep() {
        if (audioEnabled) tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 140)
    }

    /** Longer tone on every phase change. */
    fun transitionTone() {
        if (audioEnabled) tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 380)
    }

    /** Double tone at the halfway switch of unilateral exercises. */
    fun switchTone() {
        if (audioEnabled) tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 260)
    }

    /** Triumphant tone at session completion. */
    fun finishTone() {
        if (audioEnabled) tone?.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 700)
    }

    fun speak(text: String) {
        if (!audioEnabled || !ttsReady) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "spartan-${text.hashCode()}")
    }

    fun pulse(durationMs: Long = 60L) {
        if (!hapticEnabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        runCatching { v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }

    fun doublePulse() {
        if (!hapticEnabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        runCatching { v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 50, 80, 50), -1)) }
    }

    fun stopSpeech() {
        runCatching { tts?.stop() }
    }

    fun release() {
        runCatching { tts?.stop(); tts?.shutdown() }
        runCatching { tone?.release() }
    }
}

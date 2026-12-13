package com.spartan30.cues

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat

/** Pure matcher for the start phrase, so it can be unit-tested. */
object GoPhrase {
    private val goWord = Regex("\\b(go|goes|let's go|lets go)\\b")

    fun matches(heard: String): Boolean {
        val t = heard.lowercase().replace("-", " ")
        if (t.replace(" ", "").contains("gospart")) return true
        val hasSparta = t.contains("spart")
        return hasSparta && goWord.containsMatchIn(t)
    }
}

/**
 * Listens for "Go Spartan" with the platform SpeechRecognizer, preferring on-device
 * (offline) recognition. Restarts itself after silence or errors until [stop] is called.
 * Must be used from the main thread.
 */
class GoSpartanListener(
    context: Context,
    private val onGo: () -> Unit,
    private val onStatus: (listening: Boolean, heard: String?) -> Unit,
) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false

    fun canListen(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
            SpeechRecognizer.isRecognitionAvailable(appContext)

    fun start() {
        if (active) return
        if (!canListen()) {
            onStatus(false, null)
            return
        }
        active = true
        listen()
    }

    fun stop() {
        active = false
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.cancel() }
        onStatus(false, null)
    }

    fun release() {
        stop()
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private fun listen() {
        if (!active) return
        val r = recognizer ?: runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()?.also {
            it.setRecognitionListener(listener)
            recognizer = it
        } ?: return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
        }
        runCatching { r.startListening(intent) }.onFailure { retry(800) }
    }

    private fun retry(delayMs: Long) {
        if (!active) return
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ listen() }, delayMs)
    }

    private fun check(bundle: Bundle?): Boolean {
        val heard = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        heard.firstOrNull()?.let { onStatus(true, it) }
        if (heard.any { GoPhrase.matches(it) }) {
            active = false
            handler.removeCallbacksAndMessages(null)
            runCatching { recognizer?.cancel() }
            onStatus(false, heard.first())
            onGo()
            return true
        }
        return false
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = onStatus(true, null)
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
        override fun onPartialResults(partialResults: Bundle?) {
            check(partialResults)
        }

        override fun onResults(results: Bundle?) {
            if (!check(results)) retry(150)
        }

        override fun onError(error: Int) {
            if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                active = false
                onStatus(false, null)
                return
            }
            if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) runCatching { recognizer?.cancel() }
            retry(if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) 150 else 700)
        }
    }
}

package com.slora.ai.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.slora.ai.domain.WakeWord

/**
 * Foreground-only wake phrase ("Hey SLORA"). It runs only while the chat screen is resumed and
 * stops in onPause. It is not a background service, so Android background mic limits are respected.
 * It uses system speech recognition, so it can drain battery; it is off by default.
 */
class WakeWordListener(private val context: Context, private val onWake: () -> Unit) {

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false

    fun start() {
        if (active || !SpeechRecognizer.isRecognitionAvailable(context)) return
        active = true
        main.post { listenOnce() }
    }

    fun stop() {
        active = false
        main.post {
            recognizer?.cancel()
            recognizer?.destroy()
            recognizer = null
        }
    }

    private fun listenOnce() {
        if (!active) return
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
            recognizer = it
            it.setRecognitionListener(listener)
        }
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            },
        )
    }

    private val listener = object : BaseRecognitionListener() {
        override fun onPartialResults(partialResults: Bundle?) {
            if (matches(partialResults)) fire()
        }

        override fun onResults(results: Bundle?) {
            if (matches(results)) {
                fire()
            } else if (active) {
                main.postDelayed({ listenOnce() }, 300)
            }
        }

        override fun onError(error: Int) {
            if (active) main.postDelayed({ listenOnce() }, 1_000)
        }
    }

    private fun matches(bundle: Bundle?): Boolean {
        val heard = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return false
        return WakeWord.matches(heard)
    }

    private fun fire() {
        if (!active) return
        stop()
        onWake()
    }
}

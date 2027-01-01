package com.slora.ai.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.slora.ai.domain.Lang
import java.util.Locale

/**
 * On-device text-to-speech used for push-to-talk replies and voice previews.
 * Live mode plays Gemini's own voice instead. Pitch is an approximation of the chosen voice.
 */
class VoiceOutput(context: Context) {

    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var pending: (() -> Unit)? = null
    private var onDone: (() -> Unit)? = null

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            pending?.invoke()
        }
        pending = null
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = finished()
            override fun onError(utteranceId: String?) = finished()
        })
    }

    fun speak(text: String, lang: Lang, pitch: Float = 1f, done: () -> Unit = {}) {
        val action: () -> Unit = {
            onDone = done
            val locale = Locale.forLanguageTag(lang.tag)
            if (tts.setLanguage(locale) < 0) tts.setLanguage(Locale.US)
            tts.setPitch(pitch)
            tts.speak(text.take(4000), TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
        }
        if (ready) action() else pending = action
    }

    fun stop() {
        onDone = null
        tts.stop()
    }

    fun shutdown() {
        stop()
        tts.shutdown()
    }

    private fun finished() {
        val callback = onDone
        onDone = null
        main.post { callback?.invoke() }
    }

    private companion object {
        const val UTTERANCE_ID = "slora-tts"
    }
}

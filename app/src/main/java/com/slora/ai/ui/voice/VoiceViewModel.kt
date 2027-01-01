package com.slora.ai.ui.voice

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.slora.ai.data.AppContainer
import com.slora.ai.data.ReplyEvent
import com.slora.ai.domain.Lang
import com.slora.ai.domain.PromptBuilder
import com.slora.ai.domain.Voices
import com.slora.ai.voice.LiveVoiceSession
import com.slora.ai.voice.SpeechToText
import com.slora.ai.voice.VoiceOutput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class VoiceMode { PUSH_TO_TALK, LIVE }

enum class VoiceState { IDLE, LISTENING, THINKING, SPEAKING, CONNECTING, ERROR }

class VoiceViewModel(private val c: AppContainer, appContext: Context) : ViewModel() {

    private val tts = VoiceOutput(appContext)
    private val stt = SpeechToText(appContext)
    private val deviceLanguage = Locale.getDefault().language
    private var live: LiveVoiceSession? = null
    private var replyJob: Job? = null
    private var conversationId: Long? = null

    private val _mode = MutableStateFlow(VoiceMode.PUSH_TO_TALK)
    val mode: StateFlow<VoiceMode> = _mode.asStateFlow()

    private val _state = MutableStateFlow(VoiceState.IDLE)
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    private val _heard = MutableStateFlow("")
    val heard: StateFlow<String> = _heard.asStateFlow()

    private val _reply = MutableStateFlow("")
    val reply: StateFlow<String> = _reply.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val liveListener = object : LiveVoiceSession.Listener {
        override fun onStatus(status: LiveVoiceSession.Status) {
            _state.value = when (status) {
                LiveVoiceSession.Status.CONNECTING -> VoiceState.CONNECTING
                LiveVoiceSession.Status.LISTENING -> VoiceState.LISTENING
                LiveVoiceSession.Status.SPEAKING -> VoiceState.SPEAKING
                LiveVoiceSession.Status.ENDED -> VoiceState.IDLE
            }
        }

        override fun onInputText(fragment: String) {
            _heard.update { (it + fragment).takeLast(800) }
        }

        override fun onOutputText(fragment: String) {
            _reply.update { (it + fragment).takeLast(1200) }
        }

        override fun onError(message: String) {
            _state.value = VoiceState.ERROR
            _message.value = message
        }
    }

    fun setMode(mode: VoiceMode) {
        stopAll()
        _mode.value = mode
        _message.value = null
    }

    /** Push-to-talk: call on press. Interrupts any reply that is still playing (barge-in). */
    fun pressToTalkStart() {
        if (_mode.value != VoiceMode.PUSH_TO_TALK) return
        stopAll()
        _heard.value = ""
        _reply.value = ""
        _message.value = null
        viewModelScope.launch {
            val s = c.settings.snapshot()
            val lang = Lang.fromSetting(s.voiceLanguage, deviceLanguage)
            _state.value = VoiceState.LISTENING
            stt.listen(
                lang = lang,
                onPartialText = { _heard.value = it },
                onFinalText = { text ->
                    _heard.value = text
                    ask(text, lang)
                },
                onFail = { msg ->
                    _state.value = VoiceState.IDLE
                    _message.value = msg
                },
            )
        }
    }

    /** Push-to-talk: call on release. Ends capture; the final transcript is then sent. */
    fun pressToTalkEnd() {
        if (_state.value == VoiceState.LISTENING) stt.stop()
    }

    fun toggleLive() {
        if (live != null) stopAll() else startLive()
    }

    fun startLive() {
        if (_mode.value != VoiceMode.LIVE) return
        stopAll()
        _heard.value = ""
        _reply.value = ""
        viewModelScope.launch {
            val s = c.settings.snapshot()
            val memories = if (s.memoryEnabled) c.chat.memoryTexts() else emptyList()
            _state.value = VoiceState.CONNECTING
            val session = LiveVoiceSession(c.http, { c.keyStore.load() }, viewModelScope, liveListener)
            live = session
            session.start(Voices.byName(s.voiceName).name, PromptBuilder.systemInstruction(s, memories))
        }
    }

    /** Stops mic, playback, and network. Called on leave, on app background, and on cleared ViewModel. */
    fun stopAll() {
        replyJob?.cancel()
        replyJob = null
        stt.cancel()
        tts.stop()
        live?.stop()
        live = null
        if (_state.value != VoiceState.ERROR) _state.value = VoiceState.IDLE
    }

    private fun ask(text: String, lang: Lang) {
        if (text.isBlank()) {
            _state.value = VoiceState.IDLE
            _message.value = "I didn't catch that. Hold the button and try again."
            return
        }
        replyJob = viewModelScope.launch {
            _state.value = VoiceState.THINKING
            try {
                val cid = conversationId ?: c.chat.createConversation("Voice chat").also { conversationId = it }
                c.engine.reply(cid, text, emptyList(), emptyList()).collect { ev ->
                    when (ev) {
                        is ReplyEvent.Started -> Unit
                        is ReplyEvent.Partial -> _reply.value = ev.text
                        is ReplyEvent.Finished -> {
                            _reply.value = ev.text
                            speak(ev.text, lang)
                        }
                        is ReplyEvent.Failed -> {
                            _state.value = VoiceState.ERROR
                            _message.value = ev.message
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = VoiceState.ERROR
                _message.value = "Something went wrong. Try again."
            }
        }
    }

    private fun speak(text: String, lang: Lang) {
        viewModelScope.launch {
            val s = c.settings.snapshot()
            val pitch = if (Voices.byName(s.voiceName).female) 1.1f else 0.9f
            _state.value = VoiceState.SPEAKING
            tts.speak(text, lang, pitch) {
                if (_state.value == VoiceState.SPEAKING) _state.value = VoiceState.IDLE
            }
        }
    }

    override fun onCleared() {
        stopAll()
        stt.destroy()
        tts.shutdown()
        super.onCleared()
    }
}

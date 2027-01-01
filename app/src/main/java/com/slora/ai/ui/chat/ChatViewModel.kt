package com.slora.ai.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.slora.ai.attachments.AttachmentLoader
import com.slora.ai.attachments.PendingAttachment
import com.slora.ai.automation.SensitiveFilter
import com.slora.ai.automation.Sensitivity
import com.slora.ai.data.AppContainer
import com.slora.ai.data.AppSettings
import com.slora.ai.data.ReplyEvent
import com.slora.ai.data.db.ConversationEntity
import com.slora.ai.data.db.MessageEntity
import com.slora.ai.data.db.Roles
import com.slora.ai.domain.Greeting
import com.slora.ai.domain.Lang
import com.slora.ai.network.ChatPart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale

class ChatViewModel(private val c: AppContainer) : ViewModel() {

    private val repo = c.chat

    private val _conversationId = MutableStateFlow<Long?>(null)
    val conversationId: StateFlow<Long?> = _conversationId.asStateFlow()

    val messages: StateFlow<List<MessageEntity>> = _conversationId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val conversations: StateFlow<List<ConversationEntity>> = _query
        .flatMapLatest { q -> if (q.isBlank()) repo.observeConversations() else repo.searchConversations(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = c.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _attachments = MutableStateFlow<List<PendingAttachment>>(emptyList())
    val attachments: StateFlow<List<PendingAttachment>> = _attachments.asStateFlow()

    private val _streaming = MutableStateFlow<ReplyEvent.Partial?>(null)
    val streaming: StateFlow<ReplyEvent.Partial?> = _streaming.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Shown before the first message of a new chat. Saved to history only when the chat starts. */
    private val _greeting = MutableStateFlow<String?>(null)
    val greeting: StateFlow<String?> = _greeting.asStateFlow()

    private var job: Job? = null

    fun setQuery(q: String) {
        _query.value = q
    }

    fun clearError() {
        _error.value = null
    }

    fun newChat() {
        cancel()
        _conversationId.value = null
        _attachments.value = emptyList()
        viewModelScope.launch {
            val s = c.settings.snapshot()
            _greeting.value = if (s.greetingEnabled) {
                Greeting.greeting(
                    hour = LocalTime.now().hour,
                    lang = Lang.fromSetting(s.voiceLanguage, Locale.getDefault().language),
                    name = s.assistantName,
                )
            } else {
                null
            }
        }
    }

    fun openConversation(id: Long) {
        cancel()
        _greeting.value = null
        _conversationId.value = id
    }

    fun renameConversation(id: Long, title: String) {
        viewModelScope.launch { repo.renameConversation(id, title) }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            repo.deleteConversation(id)
            if (_conversationId.value == id) newChat()
        }
    }

    fun addAttachments(list: List<PendingAttachment>) {
        _attachments.update { (it + list).take(AttachmentLoader.MAX_ATTACHMENTS) }
    }

    fun removeAttachment(name: String) {
        _attachments.update { list -> list.filterNot { it.name == name } }
    }

    fun send(rawText: String) {
        val text = rawText.trim()
        val pending = _attachments.value
        if ((text.isEmpty() && pending.isEmpty()) || _busy.value) return
        _attachments.value = emptyList()

        val remember = Regex("^remember\\s+(.+)$", RegexOption.IGNORE_CASE).find(text)
        if (remember != null && pending.isEmpty()) {
            handleRemember(remember.groupValues[1].trim())
            return
        }
        job = viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                val cid = _conversationId.value ?: createConversation(text)
                _conversationId.value = cid
                runReply(cid, text, pending.map { it.name }, pending.map { it.part })
            } finally {
                _streaming.value = null
                _busy.value = false
            }
        }
    }

    /** Re-sends the prompt that produced [assistantMessageId]. Attachments are not kept, so only text is re-sent. */
    fun retry(assistantMessageId: Long) {
        if (_busy.value) return
        val list = messages.value
        val idx = list.indexOfFirst { it.id == assistantMessageId }
        if (idx < 1) return
        val userMsg = list[idx - 1]
        if (userMsg.role != Roles.USER) return
        job = viewModelScope.launch {
            _busy.value = true
            try {
                repo.deleteMessage(assistantMessageId)
                repo.deleteMessage(userMsg.id)
                runReply(userMsg.conversationId, userMsg.text, emptyList(), emptyList())
            } finally {
                _streaming.value = null
                _busy.value = false
            }
        }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch { repo.deleteMessage(id) }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }

    private suspend fun runReply(cid: Long, text: String, names: List<String>, parts: List<ChatPart>) {
        try {
            c.engine.reply(cid, text, names, parts).collect { ev ->
                when (ev) {
                    is ReplyEvent.Started -> Unit
                    is ReplyEvent.Partial -> _streaming.value = ev
                    is ReplyEvent.Finished -> _streaming.value = null
                    is ReplyEvent.Failed -> {
                        _streaming.value = null
                        _error.value = ev.message
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _streaming.value = null
            _error.value = "Something went wrong. Please try again."
        }
    }

    private suspend fun createConversation(firstText: String): Long {
        val id = repo.createConversation(firstText)
        _greeting.value?.let { repo.addMessage(id, Roles.ASSISTANT, it) }
        _greeting.value = null
        return id
    }

    private fun handleRemember(fact: String) {
        viewModelScope.launch {
            val s = c.settings.snapshot()
            val cid = _conversationId.value ?: createConversation("Memory")
            _conversationId.value = cid
            repo.addMessage(cid, Roles.USER, "remember $fact")
            val reply = when {
                !s.memoryEnabled -> "Memory is turned off. Turn it on in Settings to save notes."
                fact.isBlank() -> "Tell me what to remember after the word \"remember\"."
                SensitiveFilter.classify(fact) == Sensitivity.BLOCKED ->
                    "I won't save passwords, PINs, one-time codes, or banking details."
                else -> {
                    repo.addMemory(fact)
                    "Saved to memory: $fact"
                }
            }
            repo.addMessage(cid, Roles.ASSISTANT, reply)
            repo.touch(cid)
        }
    }
}

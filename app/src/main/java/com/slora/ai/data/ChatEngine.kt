package com.slora.ai.data

import android.os.SystemClock
import com.slora.ai.data.db.MessageStatus
import com.slora.ai.data.db.Roles
import com.slora.ai.domain.PromptBuilder
import com.slora.ai.domain.userMessage
import com.slora.ai.network.ChatPart
import com.slora.ai.network.ChatTurn
import com.slora.ai.network.GeminiClient
import com.slora.ai.network.GeminiError
import com.slora.ai.network.GeminiException
import com.slora.ai.network.GeminiModels
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.util.concurrent.CancellationException

sealed interface ReplyEvent {
    data class Started(val messageId: Long) : ReplyEvent
    data class Partial(val messageId: Long, val text: String) : ReplyEvent
    data class Finished(val messageId: Long, val text: String) : ReplyEvent
    data class Failed(val messageId: Long, val kind: GeminiError, val message: String) : ReplyEvent
}

/**
 * Persists the user turn, streams the model reply, and keeps the stored message in sync.
 * Cancelling the collector cancels the network call and marks the message CANCELLED.
 */
class ChatEngine(
    private val repo: ChatRepository,
    private val gemini: GeminiClient,
    private val settings: SettingsRepository,
) {
    fun reply(
        conversationId: Long,
        userText: String,
        attachmentNames: List<String>,
        parts: List<ChatPart>,
    ): Flow<ReplyEvent> = flow {
        val s = settings.snapshot()
        // Read history before inserting the new turn so it is not duplicated.
        val history = repo.recentHistory(conversationId, HISTORY_LIMIT).map { m ->
            ChatTurn(if (m.role == Roles.USER) "user" else "model", listOf(ChatPart.Text(m.text)))
        }
        val memories = if (s.memoryEnabled) repo.memoryTexts() else emptyList()
        val userFinal = userText.ifBlank { "Please analyze the attached file(s)." }

        repo.addMessage(conversationId, Roles.USER, userFinal, MessageStatus.DONE, attachmentNames.joinToString(", "))
        val assistantId = repo.addMessage(conversationId, Roles.ASSISTANT, "", MessageStatus.STREAMING)
        emit(ReplyEvent.Started(assistantId))

        val turns = history + ChatTurn("user", listOf<ChatPart>(ChatPart.Text(userFinal)) + parts)
        val acc = StringBuilder()
        var lastSave = 0L
        try {
            gemini.streamText(
                model = GeminiModels.TEXT_MODEL,
                systemInstruction = PromptBuilder.systemInstruction(s, memories),
                turns = turns,
                timeoutSeconds = s.timeoutSeconds,
            ).collect { chunk ->
                acc.append(chunk)
                emit(ReplyEvent.Partial(assistantId, acc.toString()))
                val now = SystemClock.elapsedRealtime()
                if (now - lastSave > SAVE_INTERVAL_MS) {
                    repo.updateMessage(assistantId, acc.toString(), MessageStatus.STREAMING)
                    lastSave = now
                }
            }
            val final = acc.toString()
            if (final.isBlank()) {
                repo.updateMessage(assistantId, "Gemini returned an empty response.", MessageStatus.ERROR)
                emit(ReplyEvent.Failed(assistantId, GeminiError.UNKNOWN, "Gemini returned an empty response. Tap Retry."))
            } else {
                repo.updateMessage(assistantId, final, MessageStatus.DONE)
                repo.touch(conversationId)
                emit(ReplyEvent.Finished(assistantId, final))
            }
        } catch (e: GeminiException) {
            val friendly = e.kind.userMessage()
            val shown = if (acc.isNotEmpty()) acc.toString() else friendly
            repo.updateMessage(assistantId, shown, MessageStatus.ERROR)
            emit(ReplyEvent.Failed(assistantId, e.kind, friendly))
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                repo.updateMessage(assistantId, acc.toString(), MessageStatus.CANCELLED)
            }
            throw e
        }
    }

    private companion object {
        const val HISTORY_LIMIT = 20
        const val SAVE_INTERVAL_MS = 400L
    }
}

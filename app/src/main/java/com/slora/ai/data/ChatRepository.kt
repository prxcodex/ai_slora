package com.slora.ai.data

import com.slora.ai.data.db.ConversationDao
import com.slora.ai.data.db.ConversationEntity
import com.slora.ai.data.db.MemoryDao
import com.slora.ai.data.db.MemoryEntity
import com.slora.ai.data.db.MessageDao
import com.slora.ai.data.db.MessageEntity
import com.slora.ai.data.db.MessageStatus
import kotlinx.coroutines.flow.Flow

class ChatRepository(
    private val conversations: ConversationDao,
    private val messages: MessageDao,
    private val memories: MemoryDao,
) {
    fun observeConversations(): Flow<List<ConversationEntity>> = conversations.observeAll()

    fun searchConversations(query: String): Flow<List<ConversationEntity>> = conversations.search(query.trim())

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> = messages.observe(conversationId)

    suspend fun createConversation(title: String): Long {
        val now = System.currentTimeMillis()
        return conversations.insert(
            ConversationEntity(title = title.trim().take(60).ifBlank { "New chat" }, createdAt = now, updatedAt = now),
        )
    }

    suspend fun renameConversation(id: Long, title: String) =
        conversations.rename(id, title.trim().take(60).ifBlank { "Untitled" })

    suspend fun deleteConversation(id: Long) = conversations.delete(id)

    /** Deletes every conversation and its messages (cascade). Memories are separate. */
    suspend fun deleteAllHistory() = conversations.deleteAll()

    suspend fun addMessage(
        conversationId: Long,
        role: String,
        text: String,
        status: String = MessageStatus.DONE,
        attachmentNames: String = "",
    ): Long = messages.insert(
        MessageEntity(
            conversationId = conversationId,
            role = role,
            text = text,
            attachmentNames = attachmentNames,
            status = status,
            createdAt = System.currentTimeMillis(),
        ),
    )

    suspend fun updateMessage(id: Long, text: String, status: String) = messages.update(id, text, status)

    suspend fun deleteMessage(id: Long) = messages.delete(id)

    /** Last completed messages, oldest first. */
    suspend fun recentHistory(conversationId: Long, limit: Int): List<MessageEntity> =
        messages.recentDone(conversationId, limit).asReversed()

    suspend fun touch(conversationId: Long) = conversations.touch(conversationId, System.currentTimeMillis())

    fun observeMemories(): Flow<List<MemoryEntity>> = memories.observeAll()

    suspend fun memoryTexts(): List<String> = memories.all().map { it.text }

    suspend fun addMemory(text: String): Long =
        memories.insert(MemoryEntity(text = text.trim().take(500), createdAt = System.currentTimeMillis()))

    suspend fun updateMemory(id: Long, text: String) = memories.update(id, text.trim().take(500))

    suspend fun deleteMemory(id: Long) = memories.delete(id)

    suspend fun clearMemories() = memories.deleteAll()
}

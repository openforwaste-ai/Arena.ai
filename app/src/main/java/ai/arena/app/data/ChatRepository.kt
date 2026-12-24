package ai.arena.app.data

import ai.arena.app.data.local.ConversationDao
import ai.arena.app.data.local.ConversationEntity
import ai.arena.app.data.local.MessageDao
import ai.arena.app.data.local.MessageEntity
import ai.arena.app.model.ChatMessage
import ai.arena.app.model.Conversation
import ai.arena.app.model.Role
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Room-backed conversation and message persistence. */
class ChatRepository(
    @Suppress("unused") private val settings: SettingsRepository,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
) {
    fun observeConversations(): Flow<List<Conversation>> = conversationDao.observeAll().map { entities ->
        entities.map { it.toConversation() }
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        messageDao.observeForConversation(conversationId).map { entities -> entities.map { it.toChatMessage() } }

    suspend fun getMessages(conversationId: String): List<ChatMessage> =
        messageDao.getForConversation(conversationId).map { it.toChatMessage() }

    suspend fun createConversation(title: String = "New chat", model: String): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        conversationDao.insert(ConversationEntity(id, title, model, now, now))
        return id
    }

    suspend fun addUserMessage(conversationId: String, content: String, model: String): String =
        addMessage(conversationId, Role.User, content, model)

    suspend fun addAssistantMessage(conversationId: String, model: String, streaming: Boolean = true): String =
        addMessage(conversationId, Role.Assistant, "", model, streaming)

    suspend fun addSystemMessage(conversationId: String, content: String): String =
        addMessage(conversationId, Role.System, content, null, false)

    private suspend fun addMessage(
        conversationId: String,
        role: Role,
        content: String,
        model: String?,
        streaming: Boolean = false,
    ): String {
        val id = UUID.randomUUID().toString()
        messageDao.insert(
            MessageEntity(
                id = id,
                conversationId = conversationId,
                role = role.name,
                content = content,
                model = model,
                createdAt = System.currentTimeMillis(),
                isError = false,
                isStreaming = streaming,
            )
        )
        touchConversation(conversationId)
        return id
    }

    suspend fun updateMessage(id: String, content: String, streaming: Boolean = false, error: Boolean = false) {
        messageDao.updateContent(id, content, streaming, error)
    }

    suspend fun renameConversation(id: String, title: String) {
        conversationDao.getById(id)?.let { conversationDao.update(it.copy(title = title, updatedAt = System.currentTimeMillis())) }
    }

    suspend fun touchConversation(id: String) {
        conversationDao.getById(id)?.let { conversationDao.update(it.copy(updatedAt = System.currentTimeMillis())) }
    }

    suspend fun deleteConversation(id: String) {
        messageDao.deleteForConversation(id)
        conversationDao.deleteById(id)
    }

    private fun ConversationEntity.toConversation() = Conversation(id, title, model, createdAt, updatedAt)

    private fun MessageEntity.toChatMessage(): ChatMessage = ChatMessage(
        id = id,
        role = runCatching { Role.valueOf(role) }.getOrDefault(Role.User),
        content = content,
        model = model,
        createdAt = createdAt,
        isError = isError,
        isStreaming = isStreaming,
    )
}

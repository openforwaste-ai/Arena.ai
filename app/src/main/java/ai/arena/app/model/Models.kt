package ai.arena.app.model

import java.util.UUID

enum class Role { System, User, Assistant }

/** A model the user can pick from. Mirrors the catalog surfaced on arena.ai. */
data class ArenaModel(
    val id: String,
    val name: String,
    val provider: String,
    val description: String = "",
    val canImage: Boolean = false,
)

/** In-memory chat message used by the UI layer. */
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: Role,
    val content: String,
    val model: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isError: Boolean = false,
    val isStreaming: Boolean = false,
)

data class Conversation(
    val id: String,
    val title: String,
    val model: String,
    val createdAt: Long,
    val updatedAt: Long,
)

data class AgentSpec(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val systemPrompt: String,
)

data class LeaderboardEntry(
    val rank: Int,
    val model: String,
    val provider: String,
    val category: String,
    val note: String,
)

/** An image can be returned as bytes, a remote URL, or a local demo gradient. */
data class GeneratedImage(
    val prompt: String,
    val bytes: ByteArray? = null,
    val url: String? = null,
    val demoColors: Pair<Long, Long>? = null,
)

enum class ProjectType(val label: String) {
    ANDROID("Android app"),
    WEBSITE("Website"),
}

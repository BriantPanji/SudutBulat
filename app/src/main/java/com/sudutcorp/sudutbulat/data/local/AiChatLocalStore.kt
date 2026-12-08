package com.sudutcorp.sudutbulat.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private const val MAX_STORED_SESSIONS = 30
private const val MAX_MESSAGES_PER_SESSION = 80

@Serializable
data class PersistedAiEvidenceMetric(
    val label: String,
    val value: String
)

@Serializable
data class PersistedAiEvidenceCard(
    val periodLabel: String,
    val outletScope: String,
    val confidence: String,
    val metrics: List<PersistedAiEvidenceMetric>,
    val note: String? = null
)

@Serializable
data class PersistedAiChatMessage(
    val id: String,
    val sender: String,
    val content: String,
    val evidence: PersistedAiEvidenceCard? = null,
    val timestampLabel: String
)

@Serializable
data class PersistedAiChatSession(
    val id: String,
    val title: String,
    val subtitle: String,
    val messages: List<PersistedAiChatMessage>
)

interface AiChatLocalStore {
    suspend fun loadSessions(scopeKey: String): List<PersistedAiChatSession>
    suspend fun saveSessions(scopeKey: String, sessions: List<PersistedAiChatSession>)
}

/**
 * Persists Owner AI chat sessions using Android's built-in internal file storage (`context.filesDir`)
 * with atomic temp-file replacement — no SQLite/Room required.
 */
class FileAiChatLocalStore(
    context: Context
) : AiChatLocalStore {

    private val storageDir: File = File(context.applicationContext.filesDir, "ai_chat_history")
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun fileFor(scopeKey: String): File {
        val sanitized = scopeKey.trim().lowercase()
            .replace(Regex("[^a-z0-9_]+"), "_")
            .ifBlank { "default" }
        return File(storageDir, "sessions_$sanitized.json")
    }

    override suspend fun loadSessions(scopeKey: String): List<PersistedAiChatSession> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val target = fileFor(scopeKey)
                if (!target.exists()) return@withLock emptyList()
                runCatching {
                    json.decodeFromString<List<PersistedAiChatSession>>(target.readText())
                }.getOrDefault(emptyList())
            }
        }

    override suspend fun saveSessions(scopeKey: String, sessions: List<PersistedAiChatSession>) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!storageDir.exists()) storageDir.mkdirs()
                val capped = sessions
                    .takeLast(MAX_STORED_SESSIONS)
                    .map { session ->
                        if (session.messages.size > MAX_MESSAGES_PER_SESSION) {
                            session.copy(messages = session.messages.takeLast(MAX_MESSAGES_PER_SESSION))
                        } else {
                            session
                        }
                    }
                val target = fileFor(scopeKey)
                val temp = File(storageDir, "${target.name}.tmp")
                temp.writeText(json.encodeToString(capped))
                if (!temp.renameTo(target)) {
                    target.writeText(temp.readText())
                    temp.delete()
                }
            }
        }
}

class InMemoryAiChatLocalStore : AiChatLocalStore {
    private val store = LinkedHashMap<String, List<PersistedAiChatSession>>()

    override suspend fun loadSessions(scopeKey: String): List<PersistedAiChatSession> =
        store[scopeKey].orEmpty()

    override suspend fun saveSessions(scopeKey: String, sessions: List<PersistedAiChatSession>) {
        store[scopeKey] = sessions
    }
}

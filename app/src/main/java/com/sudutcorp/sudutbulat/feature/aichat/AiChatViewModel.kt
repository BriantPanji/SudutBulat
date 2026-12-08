package com.sudutcorp.sudutbulat.feature.aichat

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sudutcorp.sudutbulat.data.local.AiChatLocalStore
import com.sudutcorp.sudutbulat.data.local.InMemoryAiChatLocalStore
import com.sudutcorp.sudutbulat.data.local.PersistedAiChatMessage
import com.sudutcorp.sudutbulat.data.local.PersistedAiChatSession
import com.sudutcorp.sudutbulat.data.local.PersistedAiEvidenceCard
import com.sudutcorp.sudutbulat.data.local.PersistedAiEvidenceMetric
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

class AiChatViewModel(
    private val assistantClient: AiChatAssistantClient = StaticAiChatAssistantClient(),
    private val localStore: AiChatLocalStore = InMemoryAiChatLocalStore(),
    private val timeProvider: () -> String = {
        LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
    }
) : ViewModel() {

    private data class SessionRecord(
        val id: String,
        val title: String,
        val subtitle: String,
        val messages: List<AiChatMessageUi>
    )

    private val sessionsMap = LinkedHashMap<String, SessionRecord>()
    private var ownerScopeKey: String = "owner"
    private var loadedScopeKey: String? = null

    private val _state = MutableStateFlow(AiChatUiState())
    val state: StateFlow<AiChatUiState> = _state.asStateFlow()

    private val _effects = Channel<AiChatUiEffect>(Channel.BUFFERED)
    val effects: Flow<AiChatUiEffect> = _effects.receiveAsFlow()

    init {
        ensureFreshActiveSession()
    }

    fun onEvent(event: AiChatUiEvent) {
        when (event) {
            is AiChatUiEvent.SetOwnerContext -> setOwnerContext(event.ownerKey)
            is AiChatUiEvent.SendMessage -> sendMessage(event.text)
            is AiChatUiEvent.QuickPromptClicked -> sendMessage(event.prompt)
            AiChatUiEvent.CreateNewSession -> createNewSession()
            is AiChatUiEvent.SelectSession -> selectSession(event.sessionId)
            is AiChatUiEvent.DeleteSession -> deleteSession(event.sessionId)
            is AiChatUiEvent.SetHistorySheetVisible -> {
                _state.update { it.copy(isHistorySheetOpen = event.visible) }
            }
        }
    }

    private fun setOwnerContext(ownerKey: String) {
        val normalized = ownerKey.trim().ifBlank { "owner" }
        if (loadedScopeKey == normalized) return
        ownerScopeKey = normalized
        loadedScopeKey = normalized

        viewModelScope.launch {
            val saved = localStore.loadSessions(normalized)
            sessionsMap.clear()
            saved.forEach { persisted ->
                sessionsMap[persisted.id] = persisted.toRecord()
            }
            val freshId = newSessionId()
            sessionsMap[freshId] = SessionRecord(
                id = freshId,
                title = "Percakapan Baru",
                subtitle = "Hari ini",
                messages = emptyList()
            )
            publishSessionState(activeId = freshId, isSending = false, isHistorySheetOpen = false)
        }
    }

    private fun ensureFreshActiveSession() {
        val freshSessionId = newSessionId()
        sessionsMap[freshSessionId] = SessionRecord(
            id = freshSessionId,
            title = "Percakapan Baru",
            subtitle = "Hari ini",
            messages = emptyList()
        )
        publishSessionState(activeId = freshSessionId)
    }

    private fun sendMessage(rawText: String) {
        val prompt = rawText.trim()
        if (prompt.isEmpty() || _state.value.isSending) return

        val activeId = _state.value.activeSessionId.ifBlank { newSessionId() }
        val existing = sessionsMap[activeId] ?: SessionRecord(
            id = activeId,
            title = "Percakapan Baru",
            subtitle = "Hari ini",
            messages = emptyList()
        )
        val historyBeforePrompt = existing.messages
        val userMessage = AiChatMessageUi(
            id = newMessageId(),
            sender = AiMessageSender.USER,
            content = prompt,
            timestampLabel = timeProvider()
        )
        val updatedTitle = if (existing.messages.isEmpty()) {
            prompt.take(44).let { if (prompt.length > 44) "$it…" else it }
        } else {
            existing.title
        }
        sessionsMap[activeId] = existing.copy(
            title = updatedTitle,
            subtitle = "Hari ini • ${userMessage.timestampLabel}",
            messages = existing.messages + userMessage
        )
        publishSessionState(activeId = activeId, isSending = true)
        persistNonEmptySessions()

        viewModelScope.launch {
            runCatching { assistantClient.generateReply(prompt, historyBeforePrompt) }
                .onSuccess { reply ->
                    val current = sessionsMap[activeId] ?: return@onSuccess
                    val assistantMessage = AiChatMessageUi(
                        id = newMessageId(),
                        sender = AiMessageSender.ASSISTANT,
                        content = reply.content,
                        evidence = reply.evidence,
                        timestampLabel = timeProvider()
                    )
                    sessionsMap[activeId] = current.copy(
                        messages = current.messages + assistantMessage
                    )
                    publishSessionState(activeId = activeId, isSending = false)
                    persistNonEmptySessions()
                }
                .onFailure { error ->
                    runCatching { Log.e("SudutBulatAI", "AiChatViewModel sendMessage failed", error) }
                    _state.update { it.copy(isSending = false) }
                    _effects.trySend(
                        AiChatUiEffect.ShowSnackbar(
                            error.message ?: "Gagal memproses respons AI."
                        )
                    )
                }
        }
    }

    private fun createNewSession() {
        if (_state.value.isSending) return
        val active = sessionsMap[_state.value.activeSessionId]
        if (active != null && active.messages.isEmpty()) {
            _state.update { it.copy(isHistorySheetOpen = false) }
            return
        }
        val id = newSessionId()
        sessionsMap[id] = SessionRecord(
            id = id,
            title = "Percakapan Baru",
            subtitle = "Hari ini",
            messages = emptyList()
        )
        publishSessionState(activeId = id, isHistorySheetOpen = false)
    }

    private fun selectSession(sessionId: String) {
        if (_state.value.isSending || !sessionsMap.containsKey(sessionId)) return
        publishSessionState(activeId = sessionId, isHistorySheetOpen = false)
    }

    private fun deleteSession(sessionId: String) {
        if (_state.value.isSending) return
        sessionsMap.remove(sessionId)
        val nextActiveId = when {
            _state.value.activeSessionId != sessionId &&
                sessionsMap.containsKey(_state.value.activeSessionId) -> _state.value.activeSessionId

            sessionsMap.isNotEmpty() -> sessionsMap.keys.last()
            else -> {
                val id = newSessionId()
                sessionsMap[id] = SessionRecord(
                    id = id,
                    title = "Percakapan Baru",
                    subtitle = "Hari ini",
                    messages = emptyList()
                )
                id
            }
        }
        publishSessionState(activeId = nextActiveId)
        persistNonEmptySessions()
    }

    private fun persistNonEmptySessions() {
        val snapshotToSave = sessionsMap.values
            .filter { it.messages.isNotEmpty() }
            .map { it.toPersisted() }
        val scope = ownerScopeKey
        viewModelScope.launch {
            runCatching { localStore.saveSessions(scope, snapshotToSave) }
        }
    }

    private fun publishSessionState(
        activeId: String,
        isSending: Boolean = _state.value.isSending,
        isHistorySheetOpen: Boolean = _state.value.isHistorySheetOpen
    ) {
        val activeMessages = sessionsMap[activeId]?.messages.orEmpty()
        val sessionSummaries = sessionsMap.values
            .filter { it.messages.isNotEmpty() || it.id == activeId }
            .reversed()
            .map { record ->
                AiChatSessionUi(
                    id = record.id,
                    title = record.title,
                    subtitle = record.subtitle,
                    messageCount = record.messages.size
                )
            }
        _state.update {
            it.copy(
                sessions = sessionSummaries,
                activeSessionId = activeId,
                messages = activeMessages,
                isSending = isSending,
                isHistorySheetOpen = isHistorySheetOpen
            )
        }
    }

    private fun SessionRecord.toPersisted() = PersistedAiChatSession(
        id = id,
        title = title,
        subtitle = subtitle,
        messages = messages.map { msg ->
            PersistedAiChatMessage(
                id = msg.id,
                sender = msg.sender.name,
                content = msg.content,
                evidence = msg.evidence?.let { ev ->
                    PersistedAiEvidenceCard(
                        periodLabel = ev.periodLabel,
                        outletScope = ev.outletScope,
                        confidence = ev.confidence.name,
                        metrics = ev.metrics.map { PersistedAiEvidenceMetric(it.label, it.value) },
                        note = ev.note
                    )
                },
                timestampLabel = msg.timestampLabel
            )
        }
    )

    private fun PersistedAiChatSession.toRecord() = SessionRecord(
        id = id,
        title = title,
        subtitle = subtitle,
        messages = messages.map { msg ->
            AiChatMessageUi(
                id = msg.id,
                sender = runCatching { AiMessageSender.valueOf(msg.sender) }.getOrDefault(AiMessageSender.ASSISTANT),
                content = msg.content,
                evidence = msg.evidence?.let { ev ->
                    AiEvidenceCardUi(
                        periodLabel = ev.periodLabel,
                        outletScope = ev.outletScope,
                        confidence = runCatching { AiConfidenceLevel.valueOf(ev.confidence) }
                            .getOrDefault(AiConfidenceLevel.MEDIUM),
                        metrics = ev.metrics.map { AiEvidenceMetricUi(it.label, it.value) },
                        note = ev.note
                    )
                },
                timestampLabel = msg.timestampLabel
            )
        }
    )

    private fun newSessionId(): String = "session-${UUID.randomUUID()}"
    private fun newMessageId(): String = "msg-${UUID.randomUUID()}"
}

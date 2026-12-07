package com.sudutcorp.sudutbulat.feature.aichat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

// shortcut: in-memory sessions for static UI preview, replace with Room AiChatRepository in phase 2
class AiChatViewModel(
    private val assistantClient: AiChatAssistantClient = StaticAiChatAssistantClient(),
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

    private val _state = MutableStateFlow(AiChatUiState())
    val state: StateFlow<AiChatUiState> = _state.asStateFlow()

    private val _effects = Channel<AiChatUiEffect>(Channel.BUFFERED)
    val effects: Flow<AiChatUiEffect> = _effects.receiveAsFlow()

    init {
        seedInitialSessions()
    }

    fun onEvent(event: AiChatUiEvent) {
        when (event) {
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

    private fun seedInitialSessions() {
        val sampleSessionId = "sample-session-1"
        val sampleMessages = listOf(
            AiChatMessageUi(
                id = "sample-msg-1",
                sender = AiMessageSender.USER,
                content = "Ringkas performa penjualan 30 hari terakhir.",
                timestampLabel = "09:15"
            ),
            AiChatMessageUi(
                id = "sample-msg-2",
                sender = AiMessageSender.ASSISTANT,
                content = "Omzet 30 hari terakhir mencapai Rp 21.850.000 dengan total 14.560 pcs terjual. Outlet Dipatiukur mencatat capaian tertinggi (114% dari target harian).",
                evidence = AiEvidenceCardUi(
                    periodLabel = "30 Hari Terakhir",
                    outletScope = "Semua Outlet (4)",
                    confidence = AiConfidenceLevel.HIGH,
                    metrics = listOf(
                        AiEvidenceMetricUi("Total Omzet", "Rp 21,85 jt"),
                        AiEvidenceMetricUi("Terjual", "14.560 pcs")
                    ),
                    note = "Contoh riwayat statis untuk pratinjau UI."
                ),
                timestampLabel = "09:15"
            )
        )
        sessionsMap[sampleSessionId] = SessionRecord(
            id = sampleSessionId,
            title = "Ringkasan penjualan 30 hari",
            subtitle = "Contoh Riwayat",
            messages = sampleMessages
        )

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

        viewModelScope.launch {
            runCatching { assistantClient.generateReply(prompt) }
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
                }
                .onFailure { error ->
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

    private fun newSessionId(): String = "session-${UUID.randomUUID()}"
    private fun newMessageId(): String = "msg-${UUID.randomUUID()}"
}

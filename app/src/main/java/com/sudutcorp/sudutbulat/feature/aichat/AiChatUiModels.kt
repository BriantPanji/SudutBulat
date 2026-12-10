package com.sudutcorp.sudutbulat.feature.aichat

enum class AiMessageSender {
    USER,
    ASSISTANT
}

enum class AiConfidenceLevel {
    HIGH,
    MEDIUM,
    LOW
}

enum class AiMessageContentType {
    USER_BUBBLE,
    AI_BUBBLE
}

data class AiEvidenceMetricUi(
    val label: String,
    val value: String
)

data class AiEvidenceCardUi(
    val periodLabel: String,
    val outletScope: String,
    val confidence: AiConfidenceLevel,
    val metrics: List<AiEvidenceMetricUi>,
    val note: String? = null
)

data class AiChatMessageUi(
    val id: String,
    val sender: AiMessageSender,
    val content: String,
    val evidence: AiEvidenceCardUi? = null,
    val timestampLabel: String
) {
    val contentType: AiMessageContentType
        get() = when (sender) {
            AiMessageSender.USER -> AiMessageContentType.USER_BUBBLE
            AiMessageSender.ASSISTANT -> AiMessageContentType.AI_BUBBLE
        }
}

data class AiChatSessionUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val messageCount: Int
)

data class AiChatUiState(
    val sessions: List<AiChatSessionUi> = emptyList(),
    val activeSessionId: String = "",
    val messages: List<AiChatMessageUi> = emptyList(),
    val isSending: Boolean = false,
    val isHistorySheetOpen: Boolean = false,
    val lastFailedPrompt: String? = null,
    val lastErrorMessage: String? = null
)

sealed interface AiChatUiEvent {
    data class SetOwnerContext(val ownerKey: String) : AiChatUiEvent
    data class SendMessage(val text: String) : AiChatUiEvent
    data class QuickPromptClicked(val prompt: String) : AiChatUiEvent
    data object RetryLastMessage : AiChatUiEvent
    data object StopGenerating : AiChatUiEvent
    data object RefreshDataCache : AiChatUiEvent
    data object MessageCopied : AiChatUiEvent
    data object CreateNewSession : AiChatUiEvent
    data class SelectSession(val sessionId: String) : AiChatUiEvent
    data class DeleteSession(val sessionId: String) : AiChatUiEvent
    data class SetHistorySheetVisible(val visible: Boolean) : AiChatUiEvent
}

sealed interface AiChatUiEffect {
    data class ShowSnackbar(val message: String) : AiChatUiEffect
}

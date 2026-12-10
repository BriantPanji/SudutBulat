package com.sudutcorp.sudutbulat.feature.aichat

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBSubHeader
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor

@Composable
fun AiChatScreen(
    uiState: AiChatUiState,
    onEvent: (AiChatUiEvent) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AiChatScreenContent(
        uiState = uiState,
        onEvent = onEvent,
        onBackClick = onBackClick,
        modifier = modifier
    )
}

@Composable
private fun AiChatScreenContent(
    uiState: AiChatUiState,
    onEvent: (AiChatUiEvent) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = remember(context) {
        context.getSystemService(ClipboardManager::class.java)
    }
    val onCopyMessage: (String) -> Unit = remember(clipboardManager, onEvent) {
        { text ->
            clipboardManager?.setPrimaryClip(ClipData.newPlainText("SudutBulat AI", text))
            onEvent(AiChatUiEvent.MessageCopied)
        }
    }

    val listState = rememberLazyListState()
    var inputText by rememberSaveable { mutableStateOf("") }

    val quickPrompts = listOf(
        stringResource(R.string.ai_chat_quick_prompt_1),
        stringResource(R.string.ai_chat_quick_prompt_2),
        stringResource(R.string.ai_chat_quick_prompt_3),
        stringResource(R.string.ai_chat_quick_prompt_4)
    )

    val hasRetryBanner = !uiState.isSending && uiState.lastFailedPrompt != null
    val totalMessageItems = uiState.messages.size +
        (if (uiState.isSending) 1 else 0) +
        (if (hasRetryBanner) 1 else 0)
    LaunchedEffect(uiState.activeSessionId, totalMessageItems) {
        if (totalMessageItems > 0) {
            listState.animateScrollToItem(totalMessageItems - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            SBSubHeader(
                eyebrow = stringResource(R.string.ai_chat_eyebrow),
                title = stringResource(R.string.ai_chat_title),
                onBackClick = onBackClick,
                trailingContent = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = { onEvent(AiChatUiEvent.RefreshDataCache) },
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = SBColor.Grey_100
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_refresh),
                                    contentDescription = stringResource(R.string.ai_chat_refresh_data_cd),
                                    tint = SBColor.Grey_700,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = { onEvent(AiChatUiEvent.SetHistorySheetVisible(true)) },
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = SBColor.Grey_100
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.calendar),
                                    contentDescription = stringResource(R.string.ai_chat_history_cd),
                                    tint = SBColor.Grey_700,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = { onEvent(AiChatUiEvent.CreateNewSession) },
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = SBColor.Primary_100
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_spark),
                                    contentDescription = stringResource(R.string.ai_chat_new_session_cd),
                                    tint = SBColor.Primary_550,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            )
        }

        HorizontalDivider(color = SBColor.Grey_100)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (uiState.messages.isEmpty() && !uiState.isSending) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    item(key = "quick_prompts", contentType = "quick_prompts") {
                        AiQuickPromptSection(
                            prompts = quickPrompts,
                            onPromptClick = { prompt ->
                                onEvent(AiChatUiEvent.QuickPromptClicked(prompt))
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(
                        items = uiState.messages,
                        key = { it.id },
                        contentType = { it.contentType }
                    ) { message ->
                        when (message.sender) {
                            AiMessageSender.USER -> AiUserMessageBubble(message = message)
                            AiMessageSender.ASSISTANT -> AiAssistantMessageBubble(
                                message = message,
                                onCopyClick = onCopyMessage
                            )
                        }
                    }

                    if (uiState.isSending) {
                        item(key = "typing_indicator", contentType = "typing_indicator") {
                            AiTypingIndicatorBubble()
                        }
                    }

                    if (hasRetryBanner) {
                        item(key = "retry_banner", contentType = "retry_banner") {
                            AiRetryErrorBanner(
                                errorMessage = uiState.lastErrorMessage ?: "Gagal memproses respons AI.",
                                onRetryClick = { onEvent(AiChatUiEvent.RetryLastMessage) }
                            )
                        }
                    }
                }
            }
        }

        AiChatInputBar(
            inputText = inputText,
            isSending = uiState.isSending,
            onInputChanged = { inputText = it },
            onSendClick = {
                val text = inputText.trim()
                if (text.isNotEmpty()) {
                    inputText = ""
                    onEvent(AiChatUiEvent.SendMessage(text))
                }
            },
            onStopClick = { onEvent(AiChatUiEvent.StopGenerating) }
        )
    }

    if (uiState.isHistorySheetOpen) {
        AiSessionHistorySheet(
            sessions = uiState.sessions,
            activeSessionId = uiState.activeSessionId,
            onDismiss = { onEvent(AiChatUiEvent.SetHistorySheetVisible(false)) },
            onSelectSession = { sessionId -> onEvent(AiChatUiEvent.SelectSession(sessionId)) },
            onCreateNewSession = { onEvent(AiChatUiEvent.CreateNewSession) },
            onDeleteSession = { sessionId -> onEvent(AiChatUiEvent.DeleteSession(sessionId)) }
        )
    }
}

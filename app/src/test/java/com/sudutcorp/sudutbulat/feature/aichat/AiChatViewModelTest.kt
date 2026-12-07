package com.sudutcorp.sudutbulat.feature.aichat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AiChatViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun sendMessage_appendsUserAndAssistantReplyWithEvidence() = runTest(testDispatcher) {
        val viewModel = AiChatViewModel(
            assistantClient = StaticAiChatAssistantClient(simulatedDelayMs = 0L),
            timeProvider = { "10:00" }
        )

        viewModel.onEvent(AiChatUiEvent.SendMessage("Produk apa yang paling tidak menguntungkan karena rusak?"))
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isSending)
        assertEquals(2, state.messages.size)
        assertEquals(AiMessageSender.USER, state.messages[0].sender)
        assertEquals(AiMessageSender.ASSISTANT, state.messages[1].sender)
        assertNotNull(state.messages[1].evidence)
        assertTrue(state.messages[1].evidence!!.metrics.isNotEmpty())
    }

    @Test
    fun sendMessage_ignoresBlankInput() = runTest(testDispatcher) {
        val viewModel = AiChatViewModel(
            assistantClient = StaticAiChatAssistantClient(simulatedDelayMs = 0L),
            timeProvider = { "10:00" }
        )

        viewModel.onEvent(AiChatUiEvent.SendMessage("   "))
        advanceUntilIdle()

        assertTrue(viewModel.state.value.messages.isEmpty())
        assertFalse(viewModel.state.value.isSending)
    }

    @Test
    fun sessionManagement_createSelectAndDeleteWorksConsistently() = runTest(testDispatcher) {
        val viewModel = AiChatViewModel(
            assistantClient = StaticAiChatAssistantClient(simulatedDelayMs = 0L),
            timeProvider = { "10:00" }
        )

        val initialSessionId = viewModel.state.value.activeSessionId
        viewModel.onEvent(AiChatUiEvent.QuickPromptClicked("Produk apa yang harus diperbanyak di setiap outlet?"))
        advanceUntilIdle()

        viewModel.onEvent(AiChatUiEvent.CreateNewSession)
        val newSessionId = viewModel.state.value.activeSessionId
        assertNotEquals(initialSessionId, newSessionId)
        assertTrue(viewModel.state.value.messages.isEmpty())

        viewModel.onEvent(AiChatUiEvent.SelectSession(initialSessionId))
        assertEquals(initialSessionId, viewModel.state.value.activeSessionId)
        assertEquals(2, viewModel.state.value.messages.size)

        viewModel.onEvent(AiChatUiEvent.DeleteSession(initialSessionId))
        assertNotEquals(initialSessionId, viewModel.state.value.activeSessionId)
        assertTrue(viewModel.state.value.sessions.none { it.id == initialSessionId })
    }
}

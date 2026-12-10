package com.sudutcorp.sudutbulat.feature.aichat

import com.sudutcorp.sudutbulat.data.local.InMemoryAiChatLocalStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
            localStore = InMemoryAiChatLocalStore(),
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
            localStore = InMemoryAiChatLocalStore(),
            timeProvider = { "10:00" }
        )

        viewModel.onEvent(AiChatUiEvent.SendMessage("   "))
        advanceUntilIdle()

        assertTrue(viewModel.state.value.messages.isEmpty())
        assertFalse(viewModel.state.value.isSending)
    }

    @Test
    fun sessionManagement_persistsAndRestoresAcrossViewModelInstances() = runTest(testDispatcher) {
        val sharedStore = InMemoryAiChatLocalStore()
        val firstVm = AiChatViewModel(
            assistantClient = StaticAiChatAssistantClient(simulatedDelayMs = 0L),
            localStore = sharedStore,
            timeProvider = { "10:00" }
        )
        firstVm.onEvent(AiChatUiEvent.SetOwnerContext("owner@sudutbulat.id"))
        advanceUntilIdle()

        val firstSessionId = firstVm.state.value.activeSessionId
        firstVm.onEvent(AiChatUiEvent.QuickPromptClicked("Produk apa yang harus diperbanyak di setiap outlet?"))
        advanceUntilIdle()

        // Simulate app restart with a fresh ViewModel instance reading the same local store
        val secondVm = AiChatViewModel(
            assistantClient = StaticAiChatAssistantClient(simulatedDelayMs = 0L),
            localStore = sharedStore,
            timeProvider = { "10:05" }
        )
        secondVm.onEvent(AiChatUiEvent.SetOwnerContext("owner@sudutbulat.id"))
        advanceUntilIdle()

        assertTrue(secondVm.state.value.sessions.any { it.id == firstSessionId && it.messageCount == 2 })

        secondVm.onEvent(AiChatUiEvent.SelectSession(firstSessionId))
        assertEquals(2, secondVm.state.value.messages.size)

        secondVm.onEvent(AiChatUiEvent.DeleteSession(firstSessionId))
        advanceUntilIdle()
        assertNotEquals(firstSessionId, secondVm.state.value.activeSessionId)
        assertTrue(secondVm.state.value.sessions.none { it.id == firstSessionId })
    }

    @Test
    fun retryLastMessage_retriesWithoutDuplicatingUserBubble() = runTest(testDispatcher) {
        var attempts = 0
        var cacheInvalidated = false
        val flakyClient = object : AiChatAssistantClient {
            override suspend fun generateReply(prompt: String, history: List<AiChatMessageUi>): AiAssistantReply {
                attempts++
                if (attempts == 1) throw IllegalStateException("Timeout")
                return AiAssistantReply(
                    content = "**Kesimpulan:** Berhasil.",
                    evidence = AiEvidenceCardUi("7 Hari", "Semua", AiConfidenceLevel.MEDIUM, emptyList())
                )
            }

            override fun invalidateDataCache() {
                cacheInvalidated = true
            }
        }
        val vm = AiChatViewModel(
            assistantClient = flakyClient,
            localStore = InMemoryAiChatLocalStore(),
            timeProvider = { "10:00" }
        )

        vm.onEvent(AiChatUiEvent.SendMessage("Ringkas omzet"))
        advanceUntilIdle()
        assertEquals(1, vm.state.value.messages.size)
        assertEquals("Ringkas omzet", vm.state.value.lastFailedPrompt)

        vm.onEvent(AiChatUiEvent.RetryLastMessage)
        advanceUntilIdle()
        assertEquals(2, vm.state.value.messages.size)
        assertEquals(null, vm.state.value.lastFailedPrompt)

        vm.onEvent(AiChatUiEvent.RefreshDataCache)
        assertTrue(cacheInvalidated)
    }

    @Test
    fun stopGenerating_cancelsInFlightRequestAndAllowsRetry() = runTest(testDispatcher) {
        val slowClient = object : AiChatAssistantClient {
            override suspend fun generateReply(prompt: String, history: List<AiChatMessageUi>): AiAssistantReply {
                delay(10_000L)
                return AiAssistantReply("Selesai", null)
            }
        }
        val vm = AiChatViewModel(
            assistantClient = slowClient,
            localStore = InMemoryAiChatLocalStore(),
            timeProvider = { "10:00" }
        )

        vm.onEvent(AiChatUiEvent.SendMessage("Analisis minggu ini"))
        assertTrue(vm.state.value.isSending)

        vm.onEvent(AiChatUiEvent.StopGenerating)
        assertFalse(vm.state.value.isSending)
        assertEquals("Analisis minggu ini", vm.state.value.lastFailedPrompt)
    }
}

package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.BackendNotConfiguredException
import com.example.data.remote.LegalFirestoreRepository
import com.example.data.remote.LegalQueryMode
import com.example.data.remote.LexiaBackendClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

data class StructuredLegalAnswer(
    val titulo: String,
    val resumenEjecutivo: String,
    val normativaAplicable: List<String>,
    val analisisJuridico: String,
    val fuentesOficiales: List<String>,
    val advertenciaAcademica: String
)

data class StructuredChatMessage(
    val id: String,
    val isFromUser: Boolean,
    val rawText: String,
    val structuredAnswer: StructuredLegalAnswer? = null
)

sealed interface ChatUiState {
    data object Idle : ChatUiState
    data class Loading(val pendingMessages: List<StructuredChatMessage>) : ChatUiState
    data class Success(val messages: List<StructuredChatMessage>) : ChatUiState
    data class Error(
        val message: String,
        val previousMessages: List<StructuredChatMessage>,
        val isConfigError: Boolean = false
    ) : ChatUiState
}

class ChatViewModel(
    private val backendClient: LexiaBackendClient? = null,
    private val firestoreRepo: LegalFirestoreRepository? = null,
    private val currentUserId: String = ""
) : ViewModel() {

    private companion object {
        const val TAG = "ChatViewModel"
        const val TIMEOUT_MS = 60_000L
    }

    private val messageHistory = mutableListOf<StructuredChatMessage>()
    private var activeConversationId: String? = null
    private var lastFailedPrompt: String? = null
    private var lastFailedFuero: String = "General"
    private var activeJob: Job? = null

    private val _uiState = MutableStateFlow<ChatUiState>(ChatUiState.Idle)
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    fun sendLegalQuery(rawQuery: String, fuero: String = "General") {
        val query = rawQuery.trim()
        if (query.isEmpty() || _uiState.value is ChatUiState.Loading) return

        val userMsg = StructuredChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isFromUser = true,
            rawText = query
        )
        messageHistory.add(userMsg)
        lastFailedPrompt = query
        lastFailedFuero = fuero

        executeStructuredCall(query = query, fuero = fuero, userAlreadyPersisted = false)
    }

    fun retryLastQuery(fuero: String = lastFailedFuero) {
        val retryPrompt = lastFailedPrompt ?: return
        if (_uiState.value is ChatUiState.Loading) return
        executeStructuredCall(query = retryPrompt, fuero = fuero, userAlreadyPersisted = true)
    }

    fun cancelQuery() {
        if (activeJob?.isActive == true) {
            activeJob?.cancel()
            activeJob = null
            _uiState.value = if (messageHistory.isEmpty()) {
                ChatUiState.Idle
            } else {
                ChatUiState.Success(messageHistory.toList())
            }
        }
    }

    fun clearConversation() {
        activeJob?.cancel()
        messageHistory.clear()
        activeConversationId = null
        lastFailedPrompt = null
        _uiState.value = ChatUiState.Idle
    }

    private fun executeStructuredCall(
        query: String,
        fuero: String,
        userAlreadyPersisted: Boolean
    ) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.value = ChatUiState.Loading(messageHistory.toList())
            try {
                val client = backendClient ?: throw BackendNotConfiguredException()

                if (firestoreRepo != null && currentUserId.isNotBlank() && !userAlreadyPersisted) {
                    if (activeConversationId.isNullOrBlank()) {
                        activeConversationId = firestoreRepo.createConversation(
                            title = "[Dictamen] ${query.take(65)}",
                            fuero = fuero,
                            mode = LegalQueryMode.HIGH_THINKING,
                            lastPreview = query
                        ).getOrNull()
                    }
                    activeConversationId?.let { convId ->
                        firestoreRepo.addMessage(
                            conversationId = convId,
                            role = "USER",
                            text = query,
                            modelUsed = "fastapi-structured",
                            citations = emptyList()
                        )
                    }
                }

                val historyPairs = messageHistory
                    .dropLast(1)
                    .map { (if (it.isFromUser) "USER" else "ASSISTANT") to it.rawText }

                val parsed = withTimeout(TIMEOUT_MS) {
                    client.requestStructuredOpinion(
                        prompt = query,
                        fuero = fuero,
                        conversationId = activeConversationId,
                        history = historyPairs
                    )
                }

                val summaryText = buildPlainSummary(parsed)
                val assistantMsg = StructuredChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isFromUser = false,
                    rawText = summaryText,
                    structuredAnswer = parsed
                )
                messageHistory.add(assistantMsg)
                lastFailedPrompt = null

                if (firestoreRepo != null && currentUserId.isNotBlank()) {
                    activeConversationId?.let { convId ->
                        firestoreRepo.addMessage(
                            conversationId = convId,
                            role = "ASSISTANT",
                            text = summaryText,
                            modelUsed = "fastapi-structured",
                            citations = parsed.fuentesOficiales
                        )
                    }
                }

                _uiState.value = ChatUiState.Success(messageHistory.toList())
            } catch (e: BackendNotConfiguredException) {
                Log.w(TAG, "FastAPI backend not configured for structured query", e)
                _uiState.value = ChatUiState.Error(
                    message = e.message ?: "El servidor FastAPI no está configurado.",
                    previousMessages = messageHistory.toList(),
                    isConfigError = true
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Structured legal query timed out after 60s", e)
                _uiState.value = ChatUiState.Error(
                    message = "La consulta en FastAPI superó el tiempo límite de 60 segundos. Intenta nuevamente.",
                    previousMessages = messageHistory.toList()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Structured legal query failed", e)
                _uiState.value = ChatUiState.Error(
                    message = e.localizedMessage ?: "No se pudo procesar el dictamen estructurado en FastAPI.",
                    previousMessages = messageHistory.toList()
                )
            }
        }
    }

    private fun buildPlainSummary(answer: StructuredLegalAnswer): String = buildString {
        appendLine(answer.titulo)
        appendLine()
        appendLine(answer.resumenEjecutivo)
        if (answer.normativaAplicable.isNotEmpty()) {
            appendLine()
            appendLine("Normativa aplicable:")
            answer.normativaAplicable.forEach { appendLine("• $it") }
        }
        appendLine()
        appendLine(answer.analisisJuridico)
    }.trim()

    override fun onCleared() {
        super.onCleared()
        activeJob?.cancel()
    }
}

package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.BackendChatRequest
import com.example.data.remote.BackendNotConfiguredException
import com.example.data.remote.ConversationRecord
import com.example.data.remote.LegalFirestoreRepository
import com.example.data.remote.LegalQueryMode
import com.example.data.remote.LexiaBackendClient
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

data class LexIapyChatMessage(
    val id: String,
    val isFromUser: Boolean,
    val text: String,
    val fuero: String,
    val sources: List<String> = emptyList(),
    val timestampMillis: Long = System.currentTimeMillis()
)

sealed interface ParaguayanLawChatUiState {
    data object Idle : ParaguayanLawChatUiState
    data class Loading(val messages: List<LexIapyChatMessage>) : ParaguayanLawChatUiState
    data class Streaming(
        val messages: List<LexIapyChatMessage>,
        val partialText: String,
        val sources: List<String>
    ) : ParaguayanLawChatUiState
    data class Success(val messages: List<LexIapyChatMessage>) : ParaguayanLawChatUiState
    data class Error(
        val errorMessage: String,
        val messages: List<LexIapyChatMessage>,
        val isConfigError: Boolean = false
    ) : ParaguayanLawChatUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ParaguayanLawChatViewModel(
    private val backendClient: LexiaBackendClient,
    private val firestoreRepo: LegalFirestoreRepository? = null,
    private val currentUserId: String = ""
) : ViewModel() {

    private companion object {
        const val TAG = "ParaguayanLawChatVM"
        const val TIMEOUT_MS = 60_000L
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun Throwable.unwrapFirestoreError(): Throwable {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        return firestoreError ?: this
    }

    val conversationsState: StateFlow<UiState<List<ConversationRecord>>> =
        if (firestoreRepo != null && currentUserId.isNotBlank()) {
            firestoreRepo.observeConversations(currentUserId)
                .map<List<ConversationRecord>, UiState<List<ConversationRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val root = error.unwrapFirestoreError()
                    Log.w(TAG, "Error observing LexIAPY conversations", root)
                    emit(UiState.Error(root.message ?: "No se pudo cargar el historial."))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
        } else {
            MutableStateFlow<UiState<List<ConversationRecord>>>(UiState.Success(emptyList())).asStateFlow()
        }

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _selectedFuero = MutableStateFlow("General")
    val selectedFuero: StateFlow<String> = _selectedFuero.asStateFlow()

    private val _localMessages = MutableStateFlow<List<LexIapyChatMessage>>(emptyList())

    private sealed interface ActiveTurnState {
        data object None : ActiveTurnState
        data object Loading : ActiveTurnState
        data class Streaming(val partialText: String, val sources: List<String>) : ActiveTurnState
        data class Error(val message: String, val isConfigError: Boolean) : ActiveTurnState
    }

    private val _turnState = MutableStateFlow<ActiveTurnState>(ActiveTurnState.None)

    private val persistedMessagesFlow: StateFlow<List<LexIapyChatMessage>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank() || firestoreRepo == null || currentUserId.isBlank()) {
                    flowOf(emptyList())
                } else {
                    firestoreRepo.observeMessages(currentUserId, convId)
                        .map { list ->
                            val fueroLabel = _selectedFuero.value
                            list.map { rec ->
                                LexIapyChatMessage(
                                    id = rec.id,
                                    isFromUser = rec.role == "USER",
                                    text = rec.text,
                                    fuero = fueroLabel,
                                    sources = rec.citations,
                                    timestampMillis = rec.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                                )
                            }
                        }
                        .catch { error ->
                            val root = error.unwrapFirestoreError()
                            Log.w(TAG, "Error observing persisted LexIAPY messages", root)
                            emit(emptyList())
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val activeMessagesFlow = combine(
        _activeConversationId,
        persistedMessagesFlow,
        _localMessages
    ) { convId, persisted, local ->
        if (!convId.isNullOrBlank() && firestoreRepo != null && currentUserId.isNotBlank()) {
            persisted
        } else {
            local
        }
    }

    val uiState: StateFlow<ParaguayanLawChatUiState> =
        combine(activeMessagesFlow, _turnState) { messages, turn ->
            when (turn) {
                ActiveTurnState.Loading -> ParaguayanLawChatUiState.Loading(messages)
                is ActiveTurnState.Streaming -> ParaguayanLawChatUiState.Streaming(
                    messages = messages,
                    partialText = turn.partialText,
                    sources = turn.sources
                )
                is ActiveTurnState.Error -> ParaguayanLawChatUiState.Error(
                    errorMessage = turn.message,
                    messages = messages,
                    isConfigError = turn.isConfigError
                )
                ActiveTurnState.None -> {
                    if (messages.isEmpty()) {
                        ParaguayanLawChatUiState.Idle
                    } else {
                        ParaguayanLawChatUiState.Success(messages)
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ParaguayanLawChatUiState.Idle)

    private var activeQueryJob: Job? = null
    private var lastSubmittedPrompt: String? = null
    private var lastSubmittedFuero: String = "General"
    private var lastSubmittedConversationId: String? = null
    private var lastUserTurnPersisted: Boolean = false

    fun selectFuero(fuero: String) {
        _selectedFuero.value = fuero
        val convId = _activeConversationId.value ?: return
        if (firestoreRepo != null && currentUserId.isNotBlank()) {
            viewModelScope.launch {
                firestoreRepo.updateConversationMode(convId, LegalQueryMode.SEARCH_GROUNDING, fuero)
            }
        }
    }

    fun selectConversation(conversation: ConversationRecord) {
        activeQueryJob?.cancel()
        _activeConversationId.value = conversation.id
        _selectedFuero.value = conversation.fuero.ifBlank { "General" }
        _turnState.value = ActiveTurnState.None
        lastSubmittedPrompt = null
        lastUserTurnPersisted = false
    }

    fun startNewConversation() {
        clearConversation()
    }

    fun deleteConversation(conversationId: String) {
        val repo = firestoreRepo ?: return
        viewModelScope.launch {
            val res = repo.deleteConversation(conversationId)
            if (res.isSuccess && _activeConversationId.value == conversationId) {
                clearConversation()
            }
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        val repo = firestoreRepo ?: return
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repo.renameConversation(conversationId, clean)
        }
    }

    fun sendMessage(rawMessage: String) {
        val text = rawMessage.trim()
        val currentTurn = _turnState.value
        if (text.isEmpty() ||
            currentTurn is ActiveTurnState.Loading ||
            currentTurn is ActiveTurnState.Streaming
        ) {
            return
        }

        val fuero = _selectedFuero.value
        lastSubmittedPrompt = text
        lastSubmittedFuero = fuero
        lastSubmittedConversationId = _activeConversationId.value
        lastUserTurnPersisted = false

        executeBackendStream(prompt = text, fuero = fuero)
    }

    fun retryLastMessage() {
        val prompt = lastSubmittedPrompt ?: return
        val currentTurn = _turnState.value
        if (currentTurn is ActiveTurnState.Loading || currentTurn is ActiveTurnState.Streaming) {
            return
        }
        executeBackendStream(prompt = prompt, fuero = lastSubmittedFuero)
    }

    fun cancelActiveQuery() {
        if (activeQueryJob?.isActive == true) {
            activeQueryJob?.cancel()
            activeQueryJob = null
            _turnState.value = ActiveTurnState.None
        }
    }

    fun clearConversation() {
        activeQueryJob?.cancel()
        _activeConversationId.value = null
        _localMessages.value = emptyList()
        lastSubmittedPrompt = null
        lastSubmittedConversationId = null
        lastUserTurnPersisted = false
        _turnState.value = ActiveTurnState.None
    }

    private fun executeBackendStream(prompt: String, fuero: String) {
        activeQueryJob?.cancel()
        activeQueryJob = viewModelScope.launch {
            _turnState.value = ActiveTurnState.Loading
            try {
                val useFirestore = firestoreRepo != null && currentUserId.isNotBlank()
                var convId = lastSubmittedConversationId ?: _activeConversationId.value
                val historyPairs: List<Pair<String, String>>

                if (useFirestore) {
                    val repo = checkNotNull(firestoreRepo)
                    if (convId.isNullOrBlank()) {
                        val created = repo.createConversation(
                            title = prompt.take(80),
                            fuero = fuero,
                            mode = LegalQueryMode.SEARCH_GROUNDING,
                            lastPreview = prompt
                        )
                        convId = created.getOrElse { err ->
                            _turnState.value = ActiveTurnState.Error(
                                message = err.localizedMessage ?: "No se pudo crear la conversación en Firestore.",
                                isConfigError = false
                            )
                            return@launch
                        }
                        _activeConversationId.value = convId
                        lastSubmittedConversationId = convId
                    }

                    val existingMsgs = persistedMessagesFlow.value
                    if (!lastUserTurnPersisted) {
                        historyPairs = existingMsgs.map { (if (it.isFromUser) "USER" else "ASSISTANT") to it.text }
                        val savedUser = repo.addMessage(
                            conversationId = convId,
                            role = "USER",
                            text = prompt,
                            modelUsed = LegalQueryMode.SEARCH_GROUNDING.modelLabel,
                            citations = emptyList()
                        )
                        if (savedUser.isFailure) {
                            _turnState.value = ActiveTurnState.Error(
                                message = savedUser.exceptionOrNull()?.localizedMessage
                                    ?: "No se pudo guardar el mensaje en Firestore.",
                                isConfigError = false
                            )
                            return@launch
                        }
                        lastUserTurnPersisted = true
                    } else {
                        historyPairs = existingMsgs.dropLast(1).map { (if (it.isFromUser) "USER" else "ASSISTANT") to it.text }
                    }
                } else {
                    if (!lastUserTurnPersisted) {
                        historyPairs = _localMessages.value.map { (if (it.isFromUser) "USER" else "ASSISTANT") to it.text }
                        val localMsg = LexIapyChatMessage(
                            id = "usr_${System.currentTimeMillis()}_${_localMessages.value.size}",
                            isFromUser = true,
                            text = prompt,
                            fuero = fuero
                        )
                        _localMessages.value = _localMessages.value + localMsg
                        lastUserTurnPersisted = true
                    } else {
                        historyPairs = _localMessages.value.dropLast(1).map { (if (it.isFromUser) "USER" else "ASSISTANT") to it.text }
                    }
                }

                var finalText = ""
                var finalSources = emptyList<String>()
                var finalModel = LegalQueryMode.SEARCH_GROUNDING.modelLabel

                withTimeout(TIMEOUT_MS) {
                    backendClient.streamLegalChat(
                        BackendChatRequest(
                            prompt = prompt,
                            conversationId = convId,
                            fuero = fuero,
                            analysisMode = AnalysisOption.WEB_SEARCH.name,
                            queryMode = LegalQueryMode.SEARCH_GROUNDING,
                            analysisInstruction = AnalysisOption.WEB_SEARCH.instruction,
                            history = historyPairs
                        )
                    ).collect { chunk ->
                        finalText = chunk.accumulatedText
                        finalSources = chunk.groundingSources
                        finalModel = chunk.modelUsed
                        if (finalText.isNotBlank()) {
                            _turnState.value = ActiveTurnState.Streaming(
                                partialText = finalText,
                                sources = finalSources
                            )
                        }
                    }
                }

                val cleanAnswer = finalText.trim()
                if (cleanAnswer.isEmpty()) {
                    _turnState.value = ActiveTurnState.Error(
                        message = "El backend FastAPI no devolvió contenido. Intenta reformular tu consulta.",
                        isConfigError = false
                    )
                    return@launch
                }

                if (useFirestore && !convId.isNullOrBlank()) {
                    val repo = checkNotNull(firestoreRepo)
                    repo.addMessage(
                        conversationId = convId,
                        role = "ASSISTANT",
                        text = cleanAnswer,
                        modelUsed = finalModel,
                        citations = finalSources
                    )
                    repo.logAuditEvent(
                        actionType = "CONSULTA_RAG",
                        summary = "Consulta Directa FastAPI/pgvector · $fuero",
                        details = prompt.take(240),
                        sourceRefs = finalSources.take(5).joinToString(" | "),
                        targetId = convId
                    )
                } else {
                    val assistantMsg = LexIapyChatMessage(
                        id = "ast_${System.currentTimeMillis()}_${_localMessages.value.size}",
                        isFromUser = false,
                        text = cleanAnswer,
                        fuero = fuero,
                        sources = finalSources
                    )
                    _localMessages.value = _localMessages.value + assistantMsg
                }

                lastSubmittedPrompt = null
                lastUserTurnPersisted = false
                _turnState.value = ActiveTurnState.None
            } catch (e: BackendNotConfiguredException) {
                Log.w(TAG, "FastAPI backend not configured", e)
                _turnState.value = ActiveTurnState.Error(
                    message = e.message ?: "El servidor FastAPI no está configurado.",
                    isConfigError = true
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "FastAPI request timed out after 60s", e)
                _turnState.value = ActiveTurnState.Error(
                    message = "La consulta en FastAPI superó el tiempo límite de 60 segundos. Intenta nuevamente.",
                    isConfigError = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "FastAPI request failed", e)
                _turnState.value = ActiveTurnState.Error(
                    message = e.localizedMessage ?: "No se pudo obtener respuesta del backend FastAPI.",
                    isConfigError = false
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeQueryJob?.cancel()
    }
}

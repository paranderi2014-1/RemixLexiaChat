package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.LegalTtsPlayer
import com.example.data.catalog.DeadlineDayType
import com.example.data.domain.CitationVerificationService
import com.example.data.domain.ParaguayDeadlineCalculator
import com.example.data.domain.VerifiedCitationItem
import com.example.data.local.LegalChunkEntity
import com.example.data.local.LegalVectorRepository
import com.example.data.local.VectorSearchMatch
import com.example.data.remote.BackendAttachmentPayload
import com.example.data.remote.BackendChatRequest
import com.example.data.remote.BackendNotConfiguredException
import com.example.data.remote.ChatMessageRecord
import com.example.data.remote.ConversationRecord
import com.example.data.remote.CustomDocumentRecord
import com.example.data.remote.LegalCaseRecord
import com.example.data.remote.LegalFirestoreRepository
import com.example.data.remote.LegalQueryMode
import com.example.data.remote.LexiaBackendClient
import com.example.data.remote.SavedCitationRecord
import com.google.firebase.Timestamp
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

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface StreamingChatState {
    data object Idle : StreamingChatState
    data object Preparing : StreamingChatState
    data class Streaming(
        val text: String,
        val thinkingText: String,
        val sources: List<String>
    ) : StreamingChatState
    data class Error(
        val message: String,
        val isConfigError: Boolean = false,
        val canRetry: Boolean = true
    ) : StreamingChatState
}

enum class AnalysisOption(
    val label: String,
    val description: String,
    val instruction: String,
    val queryMode: LegalQueryMode
) {
    WEB_SEARCH(
        label = "Búsqueda web",
        description = "Verifica leyes y jurisprudencia en fuentes oficiales CSJ/BACN",
        instruction = "Prioriza la verificación con fuentes web oficiales paraguayas (BACN, PJ, CSJ).",
        queryMode = LegalQueryMode.SEARCH_GROUNDING
    ),
    EXPLAIN(
        label = "Explicar",
        description = "Explica conceptos jurídicos de forma clara, didáctica y con ejemplos",
        instruction = "Explica de forma didáctica, clara y paso a paso, con ejemplos prácticos aplicados al derecho paraguayo.",
        queryMode = LegalQueryMode.SEARCH_GROUNDING
    ),
    DEEP_RESEARCH(
        label = "Investigación profunda",
        description = "Análisis doctrinal y procesal exhaustivo con razonamiento avanzado",
        instruction = "Realiza una investigación jurídica profunda, sistemática y exhaustiva con doctrina, artículos concordantes y análisis procesal.",
        queryMode = LegalQueryMode.HIGH_THINKING
    ),
    CONTRACT_REVIEW(
        label = "Analizar contrato",
        description = "Detecta cláusulas riesgosas, omisiones y riesgos bajo el Código Civil",
        instruction = "Analiza cláusula por cláusula señalando riesgos (CRÍTICO/ALTO/MEDIO/BAJO), desequilibrios y mejoras de redacción bajo derecho paraguayo.",
        queryMode = LegalQueryMode.HIGH_THINKING
    ),
    DRAFT_PREP(
        label = "Estructurar escrito",
        description = "Genera esquema forense con citas y requisitos del CPC/CPT/CPP",
        instruction = "Estructura un borrador procesal paraguayo completo con Objeto, Hechos, Derecho, Pruebas y Petitorio, marcando entre corchetes los datos a completar.",
        queryMode = LegalQueryMode.SEARCH_GROUNDING
    ),
    CASE_SUMMARY(
        label = "Resumir expediente",
        description = "Extrae partes, plazos, pretensiones y riesgos del texto o caso",
        instruction = "Resume ejecutivamente hechos, partes, montos, plazos críticos, pretensiones, defensas y riesgos procesales en derecho paraguayo.",
        queryMode = LegalQueryMode.SEARCH_GROUNDING
    )
}

data class PendingAttachment(
    val name: String,
    val textContent: String? = null,
    val imageBitmap: Bitmap? = null,
    val binaryBytes: ByteArray? = null,
    val mimeType: String? = null
)

data class VectorSearchUiState(
    val query: String = "",
    val fueroFilter: String = "Todos",
    val onlyCustom: Boolean = false,
    val vigenciaFilter: String = "Todas",
    val sourceCategoryFilter: String = "Todas",
    val aiExpansionEnabled: Boolean = true,
    val expandedTerms: String = "",
    val isSearching: Boolean = false,
    val matches: List<VectorSearchMatch> = emptyList()
)

data class TtsPlaybackState(
    val activeMessageId: String? = null,
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false
)

data class CitationVerificationDialogState(
    val messageId: String,
    val modelUsed: String,
    val items: List<VerifiedCitationItem>
)

private data class PendingChatSubmission(
    val prompt: String,
    val displayUserText: String,
    val attachment: PendingAttachment?,
    val analyzeOption: AnalysisOption,
    val fuero: String,
    val temporary: Boolean,
    val activeCase: LegalCaseRecord?,
    val userMessagePersisted: Boolean,
    val persistedConversationId: String?
)

@OptIn(ExperimentalCoroutinesApi::class)
class LexiaViewModel(
    private val firestoreRepo: LegalFirestoreRepository,
    private val vectorRepo: LegalVectorRepository,
    private val backendClient: LexiaBackendClient,
    private val ttsPlayer: LegalTtsPlayer,
    private val currentUserId: String,
    private val onPersistBackendUrl: suspend (String) -> Unit = {}
) : ViewModel() {

    private companion object {
        const val TAG = "LexiaViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun Throwable.unwrapFirestoreError(): Throwable {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        return firestoreError ?: this
    }

    val backendBaseUrl: StateFlow<String> = backendClient.baseUrlFlow

    val conversationsState: StateFlow<UiState<List<ConversationRecord>>> =
        firestoreRepo.observeConversations(currentUserId)
            .map<List<ConversationRecord>, UiState<List<ConversationRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                Log.w(TAG, "Error observing conversations", root)
                emit(UiState.Error(root.message ?: "No se pudieron cargar las conversaciones."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _conversationSearchQuery = MutableStateFlow("")
    val conversationSearchQuery: StateFlow<String> = _conversationSearchQuery.asStateFlow()

    val filteredConversationsState: StateFlow<UiState<List<ConversationRecord>>> =
        combine(conversationsState, _conversationSearchQuery) { state, query ->
            val q = query.trim().lowercase()
            when (state) {
                is UiState.Success -> {
                    val items = if (q.isEmpty()) {
                        state.data
                    } else {
                        state.data.filter {
                            it.title.lowercase().contains(q) ||
                                it.fuero.lowercase().contains(q) ||
                                it.lastPreview.lowercase().contains(q)
                        }
                    }
                    UiState.Success(items)
                }
                else -> state
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val casesState: StateFlow<UiState<List<LegalCaseRecord>>> =
        firestoreRepo.observeCases(currentUserId)
            .map<List<LegalCaseRecord>, UiState<List<LegalCaseRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                Log.w(TAG, "Error observing cases", root)
                emit(UiState.Error(root.message ?: "No se pudieron cargar los expedientes."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _activeCaseId = MutableStateFlow<String?>(null)
    val activeCaseId: StateFlow<String?> = _activeCaseId.asStateFlow()

    val selectedCase: StateFlow<LegalCaseRecord?> =
        combine(casesState, _activeCaseId) { state, caseId ->
            val list = (state as? UiState.Success)?.data.orEmpty()
            list.firstOrNull { it.id == caseId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val messagesState: StateFlow<UiState<List<ChatMessageRecord>>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank()) {
                    flowOf<UiState<List<ChatMessageRecord>>>(UiState.Success(emptyList()))
                } else {
                    firestoreRepo.observeMessages(currentUserId, convId)
                        .map<List<ChatMessageRecord>, UiState<List<ChatMessageRecord>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = error.unwrapFirestoreError()
                            Log.w(TAG, "Error observing messages", root)
                            emit(UiState.Error(root.message ?: "No se pudieron cargar los mensajes."))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    private val _isTemporaryChat = MutableStateFlow(false)
    val isTemporaryChat: StateFlow<Boolean> = _isTemporaryChat.asStateFlow()

    private val _temporaryMessages = MutableStateFlow<List<ChatMessageRecord>>(emptyList())
    val temporaryMessages: StateFlow<List<ChatMessageRecord>> = _temporaryMessages.asStateFlow()

    private val _selectedAnalysisOption = MutableStateFlow(AnalysisOption.WEB_SEARCH)
    val selectedAnalysisOption: StateFlow<AnalysisOption> = _selectedAnalysisOption.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
    val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

    val savedCitationsState: StateFlow<UiState<List<SavedCitationRecord>>> =
        firestoreRepo.observeSavedCitations(currentUserId)
            .map<List<SavedCitationRecord>, UiState<List<SavedCitationRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                Log.w(TAG, "Error observing saved citations", root)
                emit(UiState.Error(root.message ?: "No se pudieron cargar las citas guardadas."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val customDocumentsState: StateFlow<UiState<List<CustomDocumentRecord>>> =
        firestoreRepo.observeCustomDocuments(currentUserId)
            .map<List<CustomDocumentRecord>, UiState<List<CustomDocumentRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                Log.w(TAG, "Error observing custom documents", root)
                emit(UiState.Error(root.message ?: "No se pudieron cargar los documentos."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val localChunks: StateFlow<List<LegalChunkEntity>> =
        vectorRepo.observeAllChunks()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _selectedMode = MutableStateFlow(LegalQueryMode.SEARCH_GROUNDING)
    val selectedMode: StateFlow<LegalQueryMode> = _selectedMode.asStateFlow()

    private val _selectedFuero = MutableStateFlow("General")
    val selectedFuero: StateFlow<String> = _selectedFuero.asStateFlow()

    private val _streamingState = MutableStateFlow<StreamingChatState>(StreamingChatState.Idle)
    val streamingState: StateFlow<StreamingChatState> = _streamingState.asStateFlow()

    private val _vectorSearchState = MutableStateFlow(VectorSearchUiState())
    val vectorSearchState: StateFlow<VectorSearchUiState> = _vectorSearchState.asStateFlow()

    private val _ttsState = MutableStateFlow(TtsPlaybackState())
    val ttsState: StateFlow<TtsPlaybackState> = _ttsState.asStateFlow()

    private val _citationVerificationState = MutableStateFlow<CitationVerificationDialogState?>(null)
    val citationVerificationState: StateFlow<CitationVerificationDialogState?> = _citationVerificationState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var activeQueryJob: Job? = null
    private var lastFailedSubmission: PendingChatSubmission? = null

    init {
        viewModelScope.launch {
            vectorRepo.ensureSeeded()
            searchVectorDatabase(
                query = "",
                fueroFilter = "Todos",
                onlyCustom = false,
                useAiExpansion = false
            )
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun updateBackendBaseUrl(rawUrl: String): Result<Unit> {
        val res = backendClient.setBaseUrl(rawUrl)
        return res.map { normalized ->
            viewModelScope.launch {
                onPersistBackendUrl(normalized)
            }
            if ((_streamingState.value as? StreamingChatState.Error)?.isConfigError == true && normalized.isNotBlank()) {
                _streamingState.value = StreamingChatState.Idle
            }
            _statusBanner.value = if (normalized.isBlank()) {
                "URL del servidor FastAPI borrada."
            } else {
                "Servidor FastAPI configurado: $normalized"
            }
        }
    }

    fun setConversationSearchQuery(query: String) {
        _conversationSearchQuery.value = query
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val res = firestoreRepo.renameConversation(conversationId, clean)
            _statusBanner.value = if (res.isSuccess) {
                "Consulta renombrada."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "No se pudo renombrar la consulta."
            }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            val res = firestoreRepo.deleteConversation(conversationId)
            if (res.isSuccess) {
                if (_activeConversationId.value == conversationId) {
                    activeQueryJob?.cancel()
                    _activeConversationId.value = null
                    _streamingState.value = StreamingChatState.Idle
                }
                _statusBanner.value = "Consulta eliminada del historial."
            } else {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "No se pudo eliminar la consulta."
            }
        }
    }

    fun selectActiveCase(caseId: String?) {
        _activeCaseId.value = caseId?.takeIf { it.isNotBlank() }
        val active = ((casesState.value as? UiState.Success)?.data.orEmpty()).firstOrNull { it.id == caseId }
        if (active != null) {
            _selectedFuero.value = active.fuero.ifBlank { "General" }
            _statusBanner.value = "Memoria activa del expediente: ${active.caratula}"
        } else if (caseId == null) {
            _statusBanner.value = "Memoria de expediente desactivada."
        }
        searchVectorDatabase(
            query = _vectorSearchState.value.query,
            fueroFilter = _vectorSearchState.value.fueroFilter,
            onlyCustom = _vectorSearchState.value.onlyCustom,
            useAiExpansion = false,
            vigenciaFilter = _vectorSearchState.value.vigenciaFilter,
            sourceCategoryFilter = _vectorSearchState.value.sourceCategoryFilter
        )
    }

    fun selectAnalysisOption(option: AnalysisOption) {
        _selectedAnalysisOption.value = option
        setMode(option.queryMode)
    }

    fun toggleTemporaryChat(): Boolean {
        activeQueryJob?.cancel()
        val next = !_isTemporaryChat.value
        _isTemporaryChat.value = next
        _temporaryMessages.value = emptyList()
        _streamingState.value = StreamingChatState.Idle
        lastFailedSubmission = null
        if (next) {
            _activeConversationId.value = null
        }
        return next
    }

    fun attachImage(name: String, bitmap: Bitmap) {
        _pendingAttachment.value = PendingAttachment(
            name = name,
            imageBitmap = bitmap
        )
    }

    fun attachTextDocument(name: String, content: String) {
        _pendingAttachment.value = PendingAttachment(
            name = name,
            textContent = content
        )
    }

    fun attachBinaryDocument(name: String, bytes: ByteArray, mimeType: String) {
        _pendingAttachment.value = PendingAttachment(
            name = name,
            binaryBytes = bytes,
            mimeType = mimeType
        )
    }

    fun clearAttachment() {
        _pendingAttachment.value = null
    }

    fun setMode(mode: LegalQueryMode) {
        _selectedMode.value = mode
        if (_isTemporaryChat.value) return
        val convId = _activeConversationId.value ?: return
        viewModelScope.launch {
            firestoreRepo.updateConversationMode(convId, mode, _selectedFuero.value)
        }
    }

    fun setFuero(fuero: String) {
        _selectedFuero.value = fuero
        if (_isTemporaryChat.value) return
        val convId = _activeConversationId.value ?: return
        viewModelScope.launch {
            firestoreRepo.updateConversationMode(convId, _selectedMode.value, fuero)
        }
    }

    fun selectConversation(conversation: ConversationRecord) {
        activeQueryJob?.cancel()
        _isTemporaryChat.value = false
        _temporaryMessages.value = emptyList()
        _activeConversationId.value = conversation.id
        _selectedMode.value = LegalQueryMode.safeFrom(conversation.mode)
        _selectedAnalysisOption.value = when (_selectedMode.value) {
            LegalQueryMode.HIGH_THINKING -> AnalysisOption.DEEP_RESEARCH
            LegalQueryMode.SEARCH_GROUNDING -> AnalysisOption.WEB_SEARCH
        }
        _selectedFuero.value = conversation.fuero.ifBlank { "General" }
        _activeCaseId.value = conversation.caseId?.takeIf { it.isNotBlank() }
        _streamingState.value = StreamingChatState.Idle
        lastFailedSubmission = null
    }

    fun startNewConversation() {
        activeQueryJob?.cancel()
        if (_isTemporaryChat.value) {
            _temporaryMessages.value = emptyList()
        } else {
            _activeConversationId.value = null
        }
        _streamingState.value = StreamingChatState.Idle
        lastFailedSubmission = null
    }

    fun cancelActiveChatQuery() {
        if (activeQueryJob?.isActive == true) {
            activeQueryJob?.cancel()
            activeQueryJob = null
            _streamingState.value = StreamingChatState.Idle
            _statusBanner.value = "Generación detenida."
        }
    }

    fun clearStreamingError() {
        if (_streamingState.value is StreamingChatState.Error) {
            _streamingState.value = StreamingChatState.Idle
        }
    }

    fun retryLastFailedPrompt() {
        val pending = lastFailedSubmission ?: return
        if (_streamingState.value is StreamingChatState.Preparing || _streamingState.value is StreamingChatState.Streaming) {
            return
        }
        executeChatSubmission(pending)
    }

    fun sendChatPrompt(rawPrompt: String) {
        val attachment = _pendingAttachment.value
        val prompt = rawPrompt.trim().ifEmpty {
            if (attachment != null) "Analiza el documento o imagen adjunto (${attachment.name}) bajo la legislación paraguaya." else ""
        }
        if (prompt.isEmpty() || _streamingState.value is StreamingChatState.Streaming || _streamingState.value is StreamingChatState.Preparing) {
            return
        }

        val analyzeOption = _selectedAnalysisOption.value
        val fuero = _selectedFuero.value
        val temporary = _isTemporaryChat.value
        val activeCase = selectedCase.value
        _pendingAttachment.value = null

        val displayUserText = if (attachment != null) {
            "[Adjunto: ${attachment.name}]\n$prompt"
        } else {
            prompt
        }

        val submission = PendingChatSubmission(
            prompt = prompt,
            displayUserText = displayUserText,
            attachment = attachment,
            analyzeOption = analyzeOption,
            fuero = fuero,
            temporary = temporary,
            activeCase = activeCase,
            userMessagePersisted = false,
            persistedConversationId = if (temporary) null else _activeConversationId.value
        )
        executeChatSubmission(submission)
    }

    private fun executeChatSubmission(initialSubmission: PendingChatSubmission) {
        var submission = initialSubmission
        val mode = submission.analyzeOption.queryMode

        activeQueryJob?.cancel()
        activeQueryJob = viewModelScope.launch {
            _streamingState.value = StreamingChatState.Preparing
            try {
                val historyPairs: List<Pair<String, String>>
                var convId: String? = submission.persistedConversationId

                if (submission.temporary) {
                    if (!submission.userMessagePersisted) {
                        historyPairs = _temporaryMessages.value.map { it.role to it.text }
                        val localUserMsg = ChatMessageRecord(
                            id = "tmp_u_${System.currentTimeMillis()}",
                            role = "USER",
                            text = submission.displayUserText,
                            modelUsed = mode.modelLabel,
                            createdAt = Timestamp.now(),
                            updatedAt = Timestamp.now()
                        )
                        _temporaryMessages.value = _temporaryMessages.value + localUserMsg
                        submission = submission.copy(userMessagePersisted = true)
                    } else {
                        historyPairs = _temporaryMessages.value.dropLast(1).map { it.role to it.text }
                    }
                } else {
                    if (convId.isNullOrBlank()) {
                        val created = firestoreRepo.createConversation(
                            title = submission.prompt.take(80),
                            fuero = submission.fuero,
                            mode = mode,
                            lastPreview = submission.prompt,
                            caseId = submission.activeCase?.id
                        )
                        convId = created.getOrElse { err ->
                            lastFailedSubmission = submission
                            _streamingState.value = StreamingChatState.Error(
                                message = err.localizedMessage ?: "No se pudo crear la conversación en Firestore."
                            )
                            return@launch
                        }
                        _activeConversationId.value = convId
                        submission = submission.copy(persistedConversationId = convId)
                    }

                    val currentMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
                    if (!submission.userMessagePersisted) {
                        historyPairs = currentMessages.map { it.role to it.text }
                        val userMsgResult = firestoreRepo.addMessage(
                            conversationId = convId,
                            role = "USER",
                            text = submission.displayUserText,
                            modelUsed = mode.modelLabel,
                            citations = emptyList()
                        )
                        if (userMsgResult.isFailure) {
                            lastFailedSubmission = submission
                            _streamingState.value = StreamingChatState.Error(
                                message = userMsgResult.exceptionOrNull()?.localizedMessage
                                    ?: "No se pudo guardar la consulta en Firestore."
                            )
                            return@launch
                        }
                        submission = submission.copy(userMessagePersisted = true)
                    } else {
                        historyPairs = currentMessages.dropLast(1).map { it.role to it.text }
                    }
                }

                lastFailedSubmission = submission

                val activeCaseRef = submission.activeCase
                val localCaseHints = if (activeCaseRef != null) {
                    vectorRepo.searchHybrid(
                        query = submission.prompt,
                        expandedTerms = "",
                        fueroFilter = if (submission.fuero == "General") "Todos" else submission.fuero,
                        activeCaseId = activeCaseRef.id,
                        limit = 4
                    )
                } else {
                    emptyList()
                }

                val backendRequest = BackendChatRequest(
                    prompt = submission.prompt,
                    conversationId = convId,
                    fuero = submission.fuero,
                    analysisMode = submission.analyzeOption.name,
                    queryMode = mode,
                    analysisInstruction = submission.analyzeOption.instruction,
                    history = historyPairs,
                    activeCase = submission.activeCase,
                    localCaseHints = localCaseHints,
                    attachment = submission.attachment?.let { att ->
                        BackendAttachmentPayload(
                            name = att.name,
                            textContent = att.textContent,
                            imageBitmap = att.imageBitmap,
                            binaryBytes = att.binaryBytes,
                            mimeType = att.mimeType
                        )
                    }
                )

                var finalAnswer = ""
                var finalThinking = ""
                var finalSources = emptyList<String>()
                var finalModel = mode.modelLabel

                backendClient.streamLegalChat(backendRequest).collect { chunk ->
                    finalAnswer = chunk.accumulatedText
                    finalThinking = chunk.thinkingText
                    finalSources = chunk.groundingSources
                    finalModel = chunk.modelUsed
                    _streamingState.value = StreamingChatState.Streaming(
                        text = chunk.accumulatedText,
                        thinkingText = chunk.thinkingText,
                        sources = chunk.groundingSources
                    )
                }

                if (submission.temporary) {
                    val localAssistantMsg = ChatMessageRecord(
                        id = "tmp_a_${System.currentTimeMillis()}",
                        role = "ASSISTANT",
                        text = finalAnswer,
                        thinkingSummary = finalThinking.takeIf { it.isNotBlank() },
                        modelUsed = "$finalModel · ${submission.analyzeOption.label}",
                        citations = finalSources,
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now()
                    )
                    _temporaryMessages.value = _temporaryMessages.value + localAssistantMsg
                } else if (!convId.isNullOrBlank()) {
                    val assistantResult = firestoreRepo.addMessage(
                        conversationId = convId,
                        role = "ASSISTANT",
                        text = finalAnswer,
                        modelUsed = finalModel,
                        citations = finalSources,
                        thinkingSummary = finalThinking.takeIf { it.isNotBlank() }
                    )
                    if (assistantResult.isFailure) {
                        _statusBanner.value = "Respuesta recibida de FastAPI, pero no se pudo sincronizar en Firestore."
                    }
                    firestoreRepo.logAuditEvent(
                        actionType = "CONSULTA_RAG",
                        summary = "Consulta FastAPI/pgvector (${submission.analyzeOption.label}) · ${submission.fuero}",
                        details = submission.prompt.take(240),
                        sourceRefs = finalSources.take(5).joinToString(" | "),
                        targetId = submission.activeCase?.id
                    )
                }

                lastFailedSubmission = null
                _streamingState.value = StreamingChatState.Idle
            } catch (e: BackendNotConfiguredException) {
                Log.w(TAG, "FastAPI backend not configured", e)
                lastFailedSubmission = submission
                _streamingState.value = StreamingChatState.Error(
                    message = e.message ?: "El servidor FastAPI no está configurado.",
                    isConfigError = true,
                    canRetry = true
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "FastAPI chat request timed out", e)
                lastFailedSubmission = submission
                _streamingState.value = StreamingChatState.Error(
                    message = "La consulta en FastAPI superó el tiempo límite. Intenta nuevamente.",
                    isConfigError = false,
                    canRetry = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "FastAPI chat request failed", e)
                lastFailedSubmission = submission
                _streamingState.value = StreamingChatState.Error(
                    message = e.localizedMessage ?: "Error al procesar la consulta en el servidor FastAPI.",
                    isConfigError = false,
                    canRetry = true
                )
            }
        }
    }

    fun verifyMessageCitations(message: ChatMessageRecord) {
        viewModelScope.launch {
            val corpus = vectorRepo.getAllChunksOnce()
            val results = CitationVerificationService.verifyCitations(
                responseText = message.text,
                groundingSources = message.citations,
                corpusChunks = corpus
            )
            _citationVerificationState.value = CitationVerificationDialogState(
                messageId = message.id,
                modelUsed = message.modelUsed,
                items = results
            )
            firestoreRepo.logAuditEvent(
                actionType = "VERIFICACION_CITA",
                summary = "Verificación de ${results.size} referencias en respuesta",
                details = results.joinToString("; ") { "${it.detectedReference}: ${it.status.label}" }.take(800),
                sourceRefs = results.mapNotNull { it.officialUrl.takeIf { u -> u.isNotBlank() } }.distinct().joinToString(", "),
                targetId = message.id
            )
        }
    }

    fun dismissCitationVerification() {
        _citationVerificationState.value = null
    }

    fun reportCitationIssue(item: VerifiedCitationItem, reason: String) {
        viewModelScope.launch {
            firestoreRepo.logAuditEvent(
                actionType = "REPORTE_CITA",
                summary = "Reporte de cita: ${item.detectedReference.take(120)}",
                details = "Motivo: $reason | Estado detectado: ${item.status.label}",
                sourceRefs = item.officialUrl
            )
            _statusBanner.value = "Reporte de cita registrado en Auditoría para revisión."
        }
    }

    fun saveMessageAsDraft(message: ChatMessageRecord) {
        viewModelScope.launch {
            val firstLine = message.text.lineSequence().firstOrNull().orEmpty().trim().take(120)
                .ifBlank { "Borrador desde Consulta" }
            val result = firestoreRepo.saveLegalDraft(
                caseId = _activeCaseId.value,
                templateKey = "consulta_chat",
                title = firstLine,
                fuero = _selectedFuero.value.takeIf { it != "General" } ?: "Civil y Comercial",
                content = message.text,
                status = "BORRADOR",
                version = 1L,
                sourcesSummary = message.citations.joinToString(" · "),
                reviewNotes = "Importado desde respuesta de Chat · pendiente revisión humana."
            )
            if (result.isSuccess) {
                firestoreRepo.logAuditEvent(
                    actionType = "BORRADOR_GENERADO",
                    summary = "Borrador guardado desde Chat: $firstLine",
                    sourceRefs = message.citations.take(4).joinToString(" · "),
                    targetId = result.getOrNull()
                )
                _statusBanner.value = "Guardado como borrador en Despacho -> Productividad."
            } else {
                _statusBanner.value = result.exceptionOrNull()?.localizedMessage ?: "No se pudo guardar el borrador."
            }
        }
    }

    fun createTaskFromChat(title: String, days: Int, fuero: String, ruleName: String) {
        viewModelScope.launch {
            val calc = ParaguayDeadlineCalculator.calculateCustomDeadline(
                title = title,
                codeRef = ruleName,
                days = days,
                dayType = DeadlineDayType.HABILES,
                baseDateEpochMs = System.currentTimeMillis()
            )
            val result = firestoreRepo.saveLegalTask(
                caseId = _activeCaseId.value,
                title = title,
                taskType = "PLAZO",
                ruleName = ruleName,
                baseDateEpochMs = calc.baseDateEpochMs,
                dueDateEpochMs = calc.dueDateEpochMs,
                businessDays = days.toLong(),
                urgency = calc.urgency,
                notes = "Creado desde Chat ($fuero) · Vence ${calc.formattedDueDate}"
            )
            if (result.isSuccess) {
                firestoreRepo.logAuditEvent(
                    actionType = "EXPEDIENTE",
                    summary = "Plazo creado desde Chat: $title",
                    details = "Vencimiento calculado: ${calc.formattedDueDate}",
                    targetId = result.getOrNull()
                )
                _statusBanner.value = "Plazo agregado (${calc.formattedDueDate}) en Despacho -> Plazos y Tareas."
            } else {
                _statusBanner.value = result.exceptionOrNull()?.localizedMessage ?: "No se pudo guardar el plazo."
            }
        }
    }

    fun toggleSpeechForMessage(messageId: String, text: String) {
        val current = _ttsState.value
        if (current.activeMessageId == messageId && (current.isPlaying || current.isLoading)) {
            ttsPlayer.stop()
            _ttsState.value = TtsPlaybackState()
            return
        }

        viewModelScope.launch {
            _ttsState.value = TtsPlaybackState(
                activeMessageId = messageId,
                isLoading = true,
                isPlaying = false
            )
            try {
                val audio = backendClient.synthesizeSpeech(text)
                _ttsState.value = TtsPlaybackState(
                    activeMessageId = messageId,
                    isLoading = false,
                    isPlaying = true
                )
                ttsPlayer.play(audio) {
                    _ttsState.value = TtsPlaybackState()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "FastAPI TTS failed", e)
                _ttsState.value = TtsPlaybackState()
                _statusBanner.value = e.localizedMessage
                    ?: "No se pudo sintetizar el audio en el servidor FastAPI."
            }
        }
    }

    fun saveCitation(
        title: String,
        fuero: String,
        sourceName: String,
        sourceUrl: String,
        excerpt: String,
        academicNote: String = ""
    ) {
        viewModelScope.launch {
            val result = firestoreRepo.saveCitation(
                title = title,
                fuero = fuero,
                sourceName = sourceName,
                sourceUrl = sourceUrl,
                excerpt = excerpt,
                academicNote = academicNote
            )
            _statusBanner.value = if (result.isSuccess) {
                "Cita guardada en tu biblioteca personal."
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "No se pudo guardar la cita."
            }
        }
    }

    fun deleteCitation(citationId: String) {
        viewModelScope.launch {
            val result = firestoreRepo.deleteCitation(citationId)
            if (result.isFailure) {
                _statusBanner.value = result.exceptionOrNull()?.localizedMessage
                    ?: "No se pudo eliminar la cita."
            }
        }
    }

    fun searchVectorDatabase(
        query: String,
        fueroFilter: String = _vectorSearchState.value.fueroFilter,
        onlyCustom: Boolean = _vectorSearchState.value.onlyCustom,
        useAiExpansion: Boolean = _vectorSearchState.value.aiExpansionEnabled,
        vigenciaFilter: String = _vectorSearchState.value.vigenciaFilter,
        sourceCategoryFilter: String = _vectorSearchState.value.sourceCategoryFilter
    ) {
        viewModelScope.launch {
            _vectorSearchState.value = _vectorSearchState.value.copy(
                query = query,
                fueroFilter = fueroFilter,
                onlyCustom = onlyCustom,
                vigenciaFilter = vigenciaFilter,
                sourceCategoryFilter = sourceCategoryFilter,
                aiExpansionEnabled = useAiExpansion,
                isSearching = true
            )
            try {
                val pgVectorMatches = if (!onlyCustom && query.isNotBlank() && backendClient.isConfigured()) {
                    runCatching {
                        backendClient.searchPgVector(
                            query = query,
                            fuero = fueroFilter,
                            vigencia = vigenciaFilter,
                            sourceCategory = sourceCategoryFilter,
                            caseId = _activeCaseId.value,
                            limit = 15
                        )
                    }.onFailure { err ->
                        Log.w(TAG, "pgvector search fallback to local corpus: ${err.message}")
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }

                val localResults = vectorRepo.searchHybrid(
                    query = query,
                    expandedTerms = "",
                    fueroFilter = fueroFilter,
                    onlyCustom = onlyCustom,
                    vigenciaFilter = vigenciaFilter,
                    sourceCategoryFilter = sourceCategoryFilter,
                    activeCaseId = _activeCaseId.value,
                    limit = 20
                )

                val merged = (pgVectorMatches + localResults)
                    .distinctBy { "${it.chunk.documentTitle}|${it.chunk.articleRef}".lowercase() }
                    .sortedByDescending { it.score }
                    .take(24)

                _vectorSearchState.value = _vectorSearchState.value.copy(
                    expandedTerms = if (pgVectorMatches.isNotEmpty()) "PostgreSQL + pgvector (${pgVectorMatches.size})" else "",
                    isSearching = false,
                    matches = merged
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vector search error", e)
                _vectorSearchState.value = _vectorSearchState.value.copy(isSearching = false)
                _statusBanner.value = e.localizedMessage ?: "Error en el buscador vectorial."
            }
        }
    }

    fun indexCustomDocument(
        title: String,
        fuero: String,
        rawText: String,
        sourceType: String,
        caseId: String? = _activeCaseId.value,
        confidentiality: String = "CONFIDENCIAL"
    ) {
        val cleanText = rawText.trim()
        if (cleanText.isEmpty()) {
            _statusBanner.value = "El documento está vacío."
            return
        }
        viewModelScope.launch {
            try {
                val docId = "doc_${System.currentTimeMillis()}"
                val safeCaseId = caseId?.trim().orEmpty()
                val chunkCount = vectorRepo.indexCustomDocument(
                    documentId = docId,
                    title = title.trim().ifEmpty { "Documento Jurídico" },
                    fuero = fuero,
                    rawText = cleanText,
                    sourceLabel = if (sourceType == "ESTRUCTURA") "Estructura Adjunta" else "Documento Propio",
                    caseId = safeCaseId,
                    confidentialityLevel = confidentiality
                )
                firestoreRepo.saveCustomDocumentMetadata(
                    documentId = docId,
                    title = title.trim().ifEmpty { "Documento Jurídico" },
                    fuero = fuero,
                    sourceType = sourceType,
                    chunkCount = chunkCount.toLong(),
                    charCount = cleanText.length.toLong(),
                    summary = cleanText.take(280),
                    caseId = safeCaseId.takeIf { it.isNotEmpty() },
                    confidentiality = confidentiality
                )
                firestoreRepo.logAuditEvent(
                    actionType = "EXPEDIENTE",
                    summary = "Documento indexado: ${title.trim().take(100)}",
                    details = "Fragmentos: $chunkCount | Confidencialidad: $confidentiality | Caso: ${safeCaseId.ifBlank { "General" }}",
                    targetId = docId
                )
                _statusBanner.value = "Indexado en base vectorial ($chunkCount fragmentos)."
                searchVectorDatabase(
                    query = _vectorSearchState.value.query,
                    fueroFilter = _vectorSearchState.value.fueroFilter,
                    onlyCustom = _vectorSearchState.value.onlyCustom,
                    useAiExpansion = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Custom document indexing error", e)
                _statusBanner.value = e.localizedMessage ?: "No se pudo indexar el documento."
            }
        }
    }

    fun deleteCustomDocument(documentId: String, title: String) {
        viewModelScope.launch {
            vectorRepo.deleteCustomDocument(documentId)
            firestoreRepo.deleteCustomDocumentMetadata(documentId)
            firestoreRepo.logAuditEvent(
                actionType = "ELIMINACION_DATOS",
                summary = "Documento propio eliminado: ${title.take(120)}",
                targetId = documentId
            )
            _statusBanner.value = "Documento eliminado del índice vectorial y de Firestore."
            searchVectorDatabase(
                query = _vectorSearchState.value.query,
                fueroFilter = _vectorSearchState.value.fueroFilter,
                onlyCustom = _vectorSearchState.value.onlyCustom,
                useAiExpansion = false
            )
        }
    }

    fun stopAllAudio() {
        ttsPlayer.stop()
        _ttsState.value = TtsPlaybackState()
    }

    override fun onCleared() {
        super.onCleared()
        activeQueryJob?.cancel()
        ttsPlayer.stop()
    }
}

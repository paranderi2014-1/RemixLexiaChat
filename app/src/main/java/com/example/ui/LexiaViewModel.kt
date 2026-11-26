package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.LegalAiService
import com.example.data.ai.LegalTtsPlayer
import com.example.data.local.LegalChunkEntity
import com.example.data.local.LegalVectorRepository
import com.example.data.local.VectorSearchMatch
import com.example.data.remote.ChatMessageRecord
import com.example.data.remote.ConversationRecord
import com.example.data.remote.CustomDocumentRecord
import com.example.data.remote.LegalFirestoreRepository
import com.example.data.remote.LegalQueryMode
import com.example.data.remote.SavedCitationRecord
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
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
    data class Error(val message: String) : StreamingChatState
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

@OptIn(ExperimentalCoroutinesApi::class)
class LexiaViewModel(
    private val firestoreRepo: LegalFirestoreRepository,
    private val vectorRepo: LegalVectorRepository,
    private val aiService: LegalAiService,
    private val ttsPlayer: LegalTtsPlayer,
    private val currentUserId: String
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

    val conversationsState: StateFlow<UiState<List<ConversationRecord>>> =
        firestoreRepo.observeConversations(currentUserId)
            .map<List<ConversationRecord>, UiState<List<ConversationRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                Log.w(TAG, "Error observing conversations", root)
                emit(UiState.Error(root.message ?: "No se pudieron cargar las conversaciones."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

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

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        viewModelScope.launch {
            vectorRepo.ensureSeeded()
            searchVectorDatabase("", "Todos", onlyCustom = false, useAiExpansion = false)
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun selectAnalysisOption(option: AnalysisOption) {
        _selectedAnalysisOption.value = option
        setMode(option.queryMode)
    }

    fun toggleTemporaryChat(): Boolean {
        val next = !_isTemporaryChat.value
        _isTemporaryChat.value = next
        _temporaryMessages.value = emptyList()
        _streamingState.value = StreamingChatState.Idle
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
        _isTemporaryChat.value = false
        _temporaryMessages.value = emptyList()
        _activeConversationId.value = conversation.id
        _selectedMode.value = LegalQueryMode.safeFrom(conversation.mode)
        _selectedAnalysisOption.value = when (_selectedMode.value) {
            LegalQueryMode.HIGH_THINKING -> AnalysisOption.DEEP_RESEARCH
            LegalQueryMode.SEARCH_GROUNDING -> AnalysisOption.WEB_SEARCH
        }
        _selectedFuero.value = conversation.fuero.ifBlank { "General" }
        _streamingState.value = StreamingChatState.Idle
    }

    fun startNewConversation() {
        if (_isTemporaryChat.value) {
            _temporaryMessages.value = emptyList()
        } else {
            _activeConversationId.value = null
        }
        _streamingState.value = StreamingChatState.Idle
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
        val mode = analyzeOption.queryMode
        val fuero = _selectedFuero.value
        val temporary = _isTemporaryChat.value
        _pendingAttachment.value = null

        val displayUserText = if (attachment != null) {
            "[Adjunto: ${attachment.name}]\n$prompt"
        } else {
            prompt
        }

        viewModelScope.launch {
            _streamingState.value = StreamingChatState.Preparing
            try {
                val historyPairs: List<Pair<String, String>>
                var convId: String? = null

                if (temporary) {
                    historyPairs = _temporaryMessages.value.map { it.role to it.text }
                    val localUserMsg = ChatMessageRecord(
                        id = "tmp_u_${System.currentTimeMillis()}",
                        role = "USER",
                        text = displayUserText,
                        modelUsed = mode.modelLabel,
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now()
                    )
                    _temporaryMessages.value = _temporaryMessages.value + localUserMsg
                } else {
                    convId = _activeConversationId.value
                    if (convId.isNullOrBlank()) {
                        val created = firestoreRepo.createConversation(
                            title = prompt.take(80),
                            fuero = fuero,
                            mode = mode,
                            lastPreview = prompt
                        )
                        convId = created.getOrElse { err ->
                            _streamingState.value = StreamingChatState.Error(
                                err.localizedMessage ?: "No se pudo crear la conversación en Firestore."
                            )
                            return@launch
                        }
                        _activeConversationId.value = convId
                    }

                    val currentMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
                    historyPairs = currentMessages.map { it.role to it.text }

                    val userMsgResult = firestoreRepo.addMessage(
                        conversationId = convId,
                        role = "USER",
                        text = displayUserText,
                        modelUsed = mode.modelLabel,
                        citations = emptyList()
                    )
                    if (userMsgResult.isFailure) {
                        _streamingState.value = StreamingChatState.Error(
                            userMsgResult.exceptionOrNull()?.localizedMessage
                                ?: "No se pudo guardar la consulta en Firestore."
                        )
                        return@launch
                    }
                }

                // Hybrid vector retrieval
                val expanded = aiService.expandLegalSearchQuery(prompt)
                val vectorMatches = vectorRepo.searchHybrid(
                    query = prompt,
                    expandedTerms = expanded,
                    fueroFilter = if (fuero == "General") "Todos" else fuero,
                    limit = 4
                )

                var finalAnswer = ""
                var finalThinking = ""
                var finalSources = emptyList<String>()

                aiService.streamLegalAnswer(
                    userPrompt = prompt,
                    fuero = fuero,
                    mode = mode,
                    vectorContext = vectorMatches,
                    conversationHistory = historyPairs,
                    analysisInstruction = analyzeOption.instruction,
                    attachmentName = attachment?.name,
                    attachmentText = attachment?.textContent,
                    attachmentImage = attachment?.imageBitmap,
                    attachmentBinaryBytes = attachment?.binaryBytes,
                    attachmentBinaryMimeType = attachment?.mimeType
                ).collect { chunk ->
                    finalAnswer = chunk.accumulatedText
                    finalThinking = chunk.thinkingText
                    finalSources = chunk.groundingSources
                    _streamingState.value = StreamingChatState.Streaming(
                        text = chunk.accumulatedText,
                        thinkingText = chunk.thinkingText,
                        sources = chunk.groundingSources
                    )
                }

                if (temporary) {
                    val localAssistantMsg = ChatMessageRecord(
                        id = "tmp_a_${System.currentTimeMillis()}",
                        role = "ASSISTANT",
                        text = finalAnswer,
                        thinkingSummary = finalThinking.takeIf { it.isNotBlank() },
                        modelUsed = "${mode.modelLabel} · ${analyzeOption.label}",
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
                        modelUsed = mode.modelLabel,
                        citations = finalSources,
                        thinkingSummary = finalThinking.takeIf { it.isNotBlank() }
                    )
                    if (assistantResult.isFailure) {
                        _statusBanner.value = "Respuesta generada, pero no se pudo sincronizar en Firestore."
                    }
                }
                _streamingState.value = StreamingChatState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat request timed out", e)
                _streamingState.value = StreamingChatState.Error(
                    "La consulta superó los 60 segundos. Intenta nuevamente o divide la pregunta."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat request failed", e)
                _streamingState.value = StreamingChatState.Error(
                    e.localizedMessage ?: "Error al consultar el modelo jurídico de Gemini."
                )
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
                val audio = aiService.synthesizeSpeech(text)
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
                Log.e(TAG, "TTS failed", e)
                _ttsState.value = TtsPlaybackState()
                _statusBanner.value = e.localizedMessage ?: "No se pudo sintetizar el audio con gemini-3.8-flash-tts."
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
        useAiExpansion: Boolean = _vectorSearchState.value.aiExpansionEnabled
    ) {
        viewModelScope.launch {
            _vectorSearchState.value = _vectorSearchState.value.copy(
                query = query,
                fueroFilter = fueroFilter,
                onlyCustom = onlyCustom,
                aiExpansionEnabled = useAiExpansion,
                isSearching = true
            )
            try {
                val expanded = if (useAiExpansion && query.trim().length >= 4) {
                    aiService.expandLegalSearchQuery(query)
                } else {
                    ""
                }
                val results = vectorRepo.searchHybrid(
                    query = query,
                    expandedTerms = expanded,
                    fueroFilter = fueroFilter,
                    onlyCustom = onlyCustom,
                    limit = 18
                )
                _vectorSearchState.value = _vectorSearchState.value.copy(
                    expandedTerms = expanded,
                    isSearching = false,
                    matches = results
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
        sourceType: String
    ) {
        val cleanText = rawText.trim()
        if (cleanText.isEmpty()) {
            _statusBanner.value = "El documento está vacío."
            return
        }
        viewModelScope.launch {
            try {
                val docId = "doc_${System.currentTimeMillis()}"
                val chunkCount = vectorRepo.indexCustomDocument(
                    documentId = docId,
                    title = title.trim().ifEmpty { "Documento Jurídico" },
                    fuero = fuero,
                    rawText = cleanText,
                    sourceLabel = if (sourceType == "ESTRUCTURA") "Estructura Adjunta" else "Documento Propio"
                )
                firestoreRepo.saveCustomDocumentMetadata(
                    documentId = docId,
                    title = title.trim().ifEmpty { "Documento Jurídico" },
                    fuero = fuero,
                    sourceType = sourceType,
                    chunkCount = chunkCount.toLong(),
                    charCount = cleanText.length.toLong(),
                    summary = cleanText.take(280)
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

    fun stopAllAudio() {
        ttsPlayer.stop()
        _ttsState.value = TtsPlaybackState()
    }

    override fun onCleared() {
        super.onCleared()
        ttsPlayer.stop()
    }
}

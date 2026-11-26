package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
        val messages: List<LexIapyChatMessage>
    ) : ParaguayanLawChatUiState
}

@OptIn(PublicPreviewAPI::class)
class ParaguayanLawChatViewModel : ViewModel() {

    private companion object {
        const val TAG = "ParaguayanLawChatVM"
        const val MODEL_NAME = "gemini-3.8-flash"
        const val TIMEOUT_MS = 60_000L

        val PARAGUAY_LAW_SYSTEM_PROMPT = """
            Eres LexIAPY, un asistente jurídico académico especializado exclusivamente en la legislación, doctrina y jurisprudencia de la República del Paraguay.
            Reglas de respuesta:
            1. Responde siempre en castellano jurídico claro, preciso y estructurado (Base normativa -> Análisis jurídico -> Fuentes oficiales).
            2. Fundamenta tus respuestas en el derecho positivo paraguayo vigente: Constitución Nacional de 1992, Código Civil (Ley 1183/85), Código Procesal Civil (Ley 1337/88), Código Penal (Ley 1160/97), Código Procesal Penal (Ley 1286/98), Código del Trabajo (Ley 213/93), Código de la Niñez y la Adolescencia (Ley 1680/01) y Acordadas de la Corte Suprema de Justicia.
            3. Referencia portales oficiales verificables cuando corresponda: BACN (bacn.gov.py/leyes-paraguayas), Poder Judicial (pj.gov.py) y Corte Suprema de Justicia (csj.gov.py).
            4. Nunca inventes números de leyes, artículos ni fallos; si algo requiere verificación adicional en gaceta o expediente, indícalo con claridad.
            5. Cierra con una breve nota académica aclarando que la orientación es informativa y no sustituye patrocinio profesional.
        """.trimIndent()
    }

    private val generativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            tools = listOf(Tool.googleSearch()),
            generationConfig = generationConfig {
                temperature = 0.25f
            },
            systemInstruction = content { text(PARAGUAY_LAW_SYSTEM_PROMPT) }
        )
    }

    private var chatSession: Chat? = null
    private val messageHistory = mutableListOf<LexIapyChatMessage>()
    private var lastSubmittedPrompt: String? = null
    private var lastSubmittedFuero: String = "General"

    private val _selectedFuero = MutableStateFlow("General")
    val selectedFuero: StateFlow<String> = _selectedFuero.asStateFlow()

    private val _uiState = MutableStateFlow<ParaguayanLawChatUiState>(ParaguayanLawChatUiState.Idle)
    val uiState: StateFlow<ParaguayanLawChatUiState> = _uiState.asStateFlow()

    fun selectFuero(fuero: String) {
        _selectedFuero.value = fuero
    }

    fun sendMessage(rawMessage: String) {
        val text = rawMessage.trim()
        val current = _uiState.value
        if (text.isEmpty() ||
            current is ParaguayanLawChatUiState.Loading ||
            current is ParaguayanLawChatUiState.Streaming
        ) {
            return
        }

        val fuero = _selectedFuero.value
        val userMessage = LexIapyChatMessage(
            id = "usr_${System.currentTimeMillis()}_${messageHistory.size}",
            isFromUser = true,
            text = text,
            fuero = fuero
        )
        messageHistory.add(userMessage)
        lastSubmittedPrompt = text
        lastSubmittedFuero = fuero

        streamResponse(prompt = text, fuero = fuero)
    }

    fun retryLastMessage() {
        val prompt = lastSubmittedPrompt ?: return
        val current = _uiState.value
        if (current is ParaguayanLawChatUiState.Loading ||
            current is ParaguayanLawChatUiState.Streaming
        ) {
            return
        }
        streamResponse(prompt = prompt, fuero = lastSubmittedFuero)
    }

    fun clearConversation() {
        messageHistory.clear()
        lastSubmittedPrompt = null
        chatSession = null
        _uiState.value = ParaguayanLawChatUiState.Idle
    }

    private fun getOrCreateSession(): Chat {
        return chatSession ?: generativeModel.startChat().also { chatSession = it }
    }

    private fun streamResponse(prompt: String, fuero: String) {
        viewModelScope.launch {
            _uiState.value = ParaguayanLawChatUiState.Loading(messageHistory.toList())
            val contextualPrompt = "Fuero / Materia: $fuero\nConsulta sobre derecho paraguayo: $prompt"
            val accumulated = StringBuilder()
            val sources = linkedSetOf<String>()

            try {
                val session = getOrCreateSession()
                withTimeout(TIMEOUT_MS) {
                    session.sendMessageStream(contextualPrompt).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            accumulated.append(chunkText)
                        }
                        chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                            gChunk.web?.let { web ->
                                val label = listOfNotNull(
                                    web.title?.takeIf { it.isNotBlank() },
                                    web.uri?.takeIf { it.isNotBlank() }
                                ).joinToString(" — ")
                                if (label.isNotBlank()) sources.add(label)
                            }
                        }

                        if (accumulated.isNotEmpty()) {
                            _uiState.value = ParaguayanLawChatUiState.Streaming(
                                messages = messageHistory.toList(),
                                partialText = accumulated.toString(),
                                sources = sources.toList()
                            )
                        }
                    }
                }

                val finalText = accumulated.toString().trim()
                if (finalText.isEmpty()) {
                    _uiState.value = ParaguayanLawChatUiState.Error(
                        errorMessage = "El modelo Gemini no devolvió contenido. Intenta reformular tu consulta.",
                        messages = messageHistory.toList()
                    )
                    return@launch
                }

                val assistantMessage = LexIapyChatMessage(
                    id = "ast_${System.currentTimeMillis()}_${messageHistory.size}",
                    isFromUser = false,
                    text = finalText,
                    fuero = fuero,
                    sources = sources.toList()
                )
                messageHistory.add(assistantMessage)
                lastSubmittedPrompt = null
                _uiState.value = ParaguayanLawChatUiState.Success(messageHistory.toList())
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini request timed out after 60s", e)
                _uiState.value = ParaguayanLawChatUiState.Error(
                    errorMessage = "La consulta superó el tiempo límite de 60 segundos. Intenta nuevamente.",
                    messages = messageHistory.toList()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini request failed", e)
                _uiState.value = ParaguayanLawChatUiState.Error(
                    errorMessage = e.localizedMessage
                        ?: "No se pudo obtener respuesta de Gemini para la consulta jurídica.",
                    messages = messageHistory.toList()
                )
            }
        }
    }
}

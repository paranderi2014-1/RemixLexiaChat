package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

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
        val previousMessages: List<StructuredChatMessage>
    ) : ChatUiState
}

class ChatViewModel : ViewModel() {

    private companion object {
        const val TAG = "ChatViewModel"
        const val MODEL_NAME = "gemini-4-hydrogen"
        const val TIMEOUT_MS = 60_000L
    }

    private val legalResponseSchema = Schema.obj(
        properties = mapOf(
            "titulo" to Schema.string(description = "Título jurídico breve de la consulta en castellano"),
            "resumenEjecutivo" to Schema.string(description = "Síntesis directa de la respuesta jurídica"),
            "normativaAplicable" to Schema.array(
                items = Schema.string(),
                description = "Lista de artículos, leyes y códigos paraguayos aplicables"
            ),
            "analisisJuridico" to Schema.string(description = "Desarrollo doctrinal, procesal y sistemático"),
            "fuentesOficiales" to Schema.array(
                items = Schema.string(),
                description = "Referencias oficiales de BACN, Poder Judicial o Corte Suprema de Justicia"
            ),
            "advertenciaAcademica" to Schema.string(description = "Nota de alcance académico")
        ),
        optionalProperties = listOf("advertenciaAcademica")
    )

    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = legalResponseSchema
            },
            systemInstruction = content {
                text(
                    """
                    Eres LexIAPY Chat en modo Dictamen Jurídico Estructurado, especializado exclusivamente en la legislación, códigos vigentes y jurisprudencia de la República del Paraguay.
                    Responde siempre en castellano jurídico académico y preciso.
                    Cita únicamente artículos y leyes existentes del ordenamiento paraguayo (Constitución Nacional, Código Civil Ley 1183/85, Código Procesal Civil Ley 1337/88, Código Penal Ley 1160/97, Código del Trabajo Ley 213/93, Acordadas CSJ) e incluye como fuentes portales oficiales (bacn.gov.py, pj.gov.py, csj.gov.py).
                    """.trimIndent()
                )
            }
        )
    }

    private val chatSession by lazy { structuredModel.startChat() }

    private val messageHistory = mutableListOf<StructuredChatMessage>()
    private var lastFailedPrompt: String? = null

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

        executeStructuredCall(
            promptForModel = "Fuero / Materia: $fuero\nConsulta jurídica académica: $query"
        )
    }

    fun retryLastQuery(fuero: String = "General") {
        val retryPrompt = lastFailedPrompt ?: return
        if (_uiState.value is ChatUiState.Loading) return
        executeStructuredCall(
            promptForModel = "Fuero / Materia: $fuero\nConsulta jurídica académica: $retryPrompt"
        )
    }

    fun clearConversation() {
        messageHistory.clear()
        lastFailedPrompt = null
        _uiState.value = ChatUiState.Idle
    }

    private fun executeStructuredCall(promptForModel: String) {
        viewModelScope.launch {
            _uiState.value = ChatUiState.Loading(messageHistory.toList())
            try {
                val response = withTimeout(TIMEOUT_MS) {
                    chatSession.sendMessage(promptForModel)
                }
                val jsonString = response.text
                    ?: throw IllegalStateException("El modelo devolvió una respuesta JSON vacía.")

                val parsed = parseStructuredAnswer(jsonString)
                val assistantMsg = StructuredChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isFromUser = false,
                    rawText = buildPlainSummary(parsed),
                    structuredAnswer = parsed
                )
                messageHistory.add(assistantMsg)
                lastFailedPrompt = null
                _uiState.value = ChatUiState.Success(messageHistory.toList())
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Structured legal query timed out after 60s", e)
                _uiState.value = ChatUiState.Error(
                    message = "La consulta superó el tiempo límite de 60 segundos. Intenta nuevamente.",
                    previousMessages = messageHistory.toList()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Structured legal query failed", e)
                _uiState.value = ChatUiState.Error(
                    message = e.localizedMessage ?: "No se pudo procesar la consulta legal estructurada.",
                    previousMessages = messageHistory.toList()
                )
            }
        }
    }

    private fun parseStructuredAnswer(jsonString: String): StructuredLegalAnswer {
        val json = JSONObject(jsonString)
        val normasArray = json.optJSONArray("normativaAplicable")
        val normas = if (normasArray != null) {
            (0 until normasArray.length()).mapNotNull { idx ->
                normasArray.optString(idx).takeIf { it.isNotBlank() }
            }
        } else {
            emptyList()
        }

        val fuentesArray = json.optJSONArray("fuentesOficiales")
        val fuentes = if (fuentesArray != null) {
            (0 until fuentesArray.length()).mapNotNull { idx ->
                fuentesArray.optString(idx).takeIf { it.isNotBlank() }
            }
        } else {
            emptyList()
        }

        return StructuredLegalAnswer(
            titulo = json.optString("titulo", "Dictamen Jurídico"),
            resumenEjecutivo = json.optString("resumenEjecutivo", ""),
            normativaAplicable = normas,
            analisisJuridico = json.optString("analisisJuridico", ""),
            fuentesOficiales = fuentes,
            advertenciaAcademica = json.optString(
                "advertenciaAcademica",
                "Orientación jurídica académica basada en normativa paraguaya; no sustituye patrocinio letrado."
            )
        )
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
}

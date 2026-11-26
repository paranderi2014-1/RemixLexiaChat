package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.VectorSearchMatch
import com.example.data.remote.LegalQueryMode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

data class AiStreamChunk(
    val accumulatedText: String,
    val thinkingText: String = "",
    val groundingSources: List<String> = emptyList(),
    val isFinal: Boolean = false
)

data class GeneratedAudioPayload(
    val bytes: ByteArray,
    val mimeType: String
)

@OptIn(PublicPreviewAPI::class)
class LegalAiService {

    companion object {
        private const val TAG = "LegalAiService"
        private const val STREAM_TIMEOUT_MS = 60_000L
        private const val FAST_TIMEOUT_MS = 30_000L

        const val MODEL_SEARCH_GROUNDING = "gemini-4-hydrogen"
        const val MODEL_HIGH_THINKING = "gemini-4-carbon"
        const val MODEL_FAST_QUERY = "gemini-3.1-flash-lite"
        const val MODEL_TTS = "gemini-3.8-flash-tts"

        private val ACADEMIC_SYSTEM_PROMPT = """
            Eres LexIAPY Chat, un asistente jurídico académico de élite especializado exclusivamente en el derecho positivo, jurisprudencia y doctrina de la República del Paraguay.
            Reglas obligatorias de rigor académico:
            1. Responde siempre en castellano claro, técnico, sobrio y estructurado (Base normativa -> Análisis jurídico -> Citas y fuentes verificables).
            2. Prioriza como fuentes oficiales de verificación: Biblioteca y Archivo del Congreso Nacional (bacn.gov.py/leyes-paraguayas), Poder Judicial (pj.gov.py), Corte Suprema de Justicia (csj.gov.py/portal, csj.gov.py/gestion/, csj.gov.py/jurisprudencia/, csj.gov.py/legislacion/, apps.csj.gov.py).
            3. Cuando recibas fragmentos del Índice Vectorial Local o documentos adjuntos del usuario, cítalos explícitamente indicando el cuerpo legal y el número de artículo.
            4. Nunca inventes números de leyes, artículos ni acuerdos y sentencias. Si un dato normativo requiere verificación adicional o no consta con certeza en el contexto ni en la búsqueda, decláralo con honestidad académica.
            5. Incluye al final una breve nota de uso académico (orientación investigativa, no sustituye patrocinio letrado).
        """.trimIndent()
    }

    // Modelo general con Google Search Grounding (gemini-4-hydrogen)
    private val searchGroundedModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_SEARCH_GROUNDING,
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content { text(ACADEMIC_SYSTEM_PROMPT) }
        )
    }

    // Modelo de razonamiento profundo (gemini-4-carbon + ThinkingLevel.HIGH, sin maxOutputTokens)
    private val highThinkingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_HIGH_THINKING,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = content { text(ACADEMIC_SYSTEM_PROMPT) }
        )
    }

    // Modelo rápido para expansión semántica de términos jurídicos (gemini-3.1-flash-lite)
    private val fastQueryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_FAST_QUERY,
            generationConfig = generationConfig {
                temperature = 0.2f
            }
        )
    }

    // Modelo de síntesis de voz neuronal (gemini-3.8-flash-tts)
    private val ttsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_TTS,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice("KORE"))
            }
        )
    }

    suspend fun expandLegalSearchQuery(rawQuery: String): String {
        if (rawQuery.isBlank()) return ""
        return try {
            withTimeout(FAST_TIMEOUT_MS) {
                val prompt = """
                    Expande brevemente en una sola línea (máximo 15 palabras, sin explicaciones) los sinónimos jurídicos y números de códigos paraguayos relevantes para buscar: "$rawQuery"
                """.trimIndent()
                fastQueryModel.generateContent(prompt).text.orEmpty().trim()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Query expansion skipped: ${e.message}")
            ""
        }
    }

    fun streamLegalAnswer(
        userPrompt: String,
        fuero: String,
        mode: LegalQueryMode,
        vectorContext: List<VectorSearchMatch>,
        conversationHistory: List<Pair<String, String>>,
        analysisInstruction: String = "",
        attachmentName: String? = null,
        attachmentText: String? = null,
        attachmentImage: Bitmap? = null,
        attachmentBinaryBytes: ByteArray? = null,
        attachmentBinaryMimeType: String? = null
    ): Flow<AiStreamChunk> = flow {
        val activeModel = when (mode) {
            LegalQueryMode.SEARCH_GROUNDING -> searchGroundedModel
            LegalQueryMode.HIGH_THINKING -> highThinkingModel
        }

        val contextBlock = if (vectorContext.isNotEmpty()) {
            buildString {
                appendLine("=== FRAGMENTOS RECUPERADOS DEL ÍNDICE VECTORIAL ===")
                vectorContext.take(4).forEachIndexed { index, match ->
                    appendLine("[${index + 1}] ${match.chunk.documentTitle} | ${match.chunk.articleRef} | Fuente: ${match.chunk.sourceName} (${match.chunk.sourceUrl})")
                    appendLine(match.chunk.content)
                    appendLine()
                }
            }
        } else {
            ""
        }

        val historyContents: List<Content> = conversationHistory
            .takeLast(8)
            .map { (role, msgText) ->
                val mappedRole = if (role == "USER") "user" else "model"
                content(mappedRole) { text(msgText) }
            }

        val enrichedPrompt = buildString {
            appendLine("Fuero / Materia seleccionada: $fuero")
            if (analysisInstruction.isNotBlank()) {
                appendLine("Enfoque de análisis solicitado: $analysisInstruction")
            }
            if (contextBlock.isNotBlank()) {
                appendLine(contextBlock)
            }
            if (!attachmentName.isNullOrBlank()) {
                appendLine("=== DOCUMENTO / ARCHIVO ADJUNTO: $attachmentName ===")
                if (!attachmentText.isNullOrBlank()) {
                    appendLine(attachmentText.take(16_000))
                }
                appendLine()
            }
            appendLine("Consulta jurídica académica del usuario:")
            appendLine(userPrompt)
            if (mode == LegalQueryMode.SEARCH_GROUNDING) {
                appendLine("\nVerifica normativa vigente y jurisprudencia paraguaya en bacn.gov.py, pj.gov.py y csj.gov.py cuando corresponda.")
            }
        }

        val userTurnContent = content("user") {
            text(enrichedPrompt)
            if (attachmentImage != null) {
                image(attachmentImage)
            }
            if (attachmentBinaryBytes != null && !attachmentBinaryMimeType.isNullOrBlank()) {
                inlineData(attachmentBinaryBytes, attachmentBinaryMimeType)
            }
        }

        val accumulated = StringBuilder()
        val thinkingAccumulated = StringBuilder()
        val collectedSources = linkedSetOf<String>()

        vectorContext.take(3).forEach { match ->
            collectedSources.add("${match.chunk.documentTitle} · ${match.chunk.articleRef}")
        }
        if (!attachmentName.isNullOrBlank()) {
            collectedSources.add("Adjunto: $attachmentName")
        }

        val chat = activeModel.startChat(history = historyContents)

        withTimeout(STREAM_TIMEOUT_MS) {
            chat.sendMessageStream(userTurnContent).collect { chunk ->
                val chunkText = chunk.text.orEmpty()
                if (chunkText.isNotEmpty()) {
                    accumulated.append(chunkText)
                }

                // Extract thought parts if exposed by the SDK candidate
                chunk.candidates.firstOrNull()?.content?.parts?.forEach { part ->
                    try {
                        val isThoughtMethod = part::class.java.methods.firstOrNull { it.name == "isThought" || it.name == "getThought" }
                        val isThought = (isThoughtMethod?.invoke(part) as? Boolean) == true
                        if (isThought) {
                            val textMethod = part::class.java.methods.firstOrNull { it.name == "getText" }
                            val t = textMethod?.invoke(part) as? String
                            if (!t.isNullOrBlank()) thinkingAccumulated.append(t)
                        }
                    } catch (_: Exception) {
                        // Ignore reflection differences across SDK minors
                    }
                }

                // Extract Google Search grounding web sources
                chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                    gChunk.web?.let { web ->
                        val label = listOfNotNull(
                            web.title?.takeIf { it.isNotBlank() },
                            web.uri?.takeIf { it.isNotBlank() }
                        ).joinToString(" — ")
                        if (label.isNotBlank()) collectedSources.add(label)
                    }
                }

                emit(
                    AiStreamChunk(
                        accumulatedText = accumulated.toString(),
                        thinkingText = thinkingAccumulated.toString(),
                        groundingSources = collectedSources.toList(),
                        isFinal = false
                    )
                )
            }
        }

        if (accumulated.isBlank()) {
            throw IllegalStateException("El modelo devolvió una respuesta vacía.")
        }

        emit(
            AiStreamChunk(
                accumulatedText = accumulated.toString(),
                thinkingText = thinkingAccumulated.toString(),
                groundingSources = collectedSources.toList(),
                isFinal = true
            )
        )
    }

    suspend fun synthesizeSpeech(text: String): GeneratedAudioPayload {
        val clipped = text.trim().take(1800)
        require(clipped.isNotEmpty()) { "No hay texto para sintetizar." }
        return withTimeout(STREAM_TIMEOUT_MS) {
            val response = ttsModel.generateContent(
                "Lee en voz alta con tono jurídico académico, claro y pausado en español paraguayo el siguiente texto:\n\n$clipped"
            )
            val audioPart = response.candidates.firstOrNull()?.content?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull { it.mimeType.contains("audio", ignoreCase = true) }
                ?: throw IllegalStateException("El modelo TTS no devolvió audio compatible.")
            GeneratedAudioPayload(
                bytes = audioPart.inlineData,
                mimeType = audioPart.mimeType
            )
        }
    }
}

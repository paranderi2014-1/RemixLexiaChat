package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.catalog.LegalTemplateSpec
import com.example.data.local.VectorSearchMatch
import com.example.data.remote.LegalCaseRecord
import com.example.data.remote.LegalQueryMode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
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
import org.json.JSONArray
import org.json.JSONObject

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

data class ContractRiskClause(
    val clauseName: String,
    val severity: String, // CRITICO, ALTO, MEDIO, BAJO
    val legalFinding: String,
    val paraguayReference: String,
    val suggestedRedline: String
)

data class ContractReviewReport(
    val executiveSummary: String,
    val overallRiskLevel: String,
    val missingClauses: List<String>,
    val riskyClauses: List<ContractRiskClause>,
    val recommendations: List<String>
)

data class DocumentComparisonReport(
    val summary: String,
    val legalImpact: String,
    val addedPoints: List<String>,
    val removedPoints: List<String>,
    val modifiedPoints: List<String>,
    val actionChecklist: List<String>
)

data class GeneratedDraftPayload(
    val title: String,
    val content: String,
    val sourcesSummary: String,
    val humanReviewChecklist: List<String>
)

data class HearingPrepReport(
    val strategySummary: String,
    val keyArguments: List<String>,
    val strategicQuestions: List<String>,
    val anticipatedObjections: List<String>,
    val evidenceChecklist: List<String>
)

data class CaseExtractionReport(
    val parties: List<String>,
    val keyDatesAndDeadlines: List<String>,
    val monetaryAmountsAndObligations: List<String>,
    val factsSummary: String,
    val suggestedFuero: String,
    val proceduralRisks: List<String>
)

data class ClientLeadTriage(
    val urgency: String, // URGENTE, NORMAL, CONSULTIVA
    val lawyerSummary: String,
    val followUpQuestions: List<String>,
    val informativeGuidance: String
)

@OptIn(PublicPreviewAPI::class)
class LegalAiService {

    companion object {
        private const val TAG = "LegalAiService"
        private const val STREAM_TIMEOUT_MS = 60_000L
        private const val FAST_TIMEOUT_MS = 35_000L

        const val MODEL_SEARCH_GROUNDING = "gemini-4-hydrogen"
        const val MODEL_HIGH_THINKING = "gemini-4-carbon"
        const val MODEL_FAST_QUERY = "gemini-3.1-flash-lite"
        const val MODEL_TTS = "gemini-3.8-flash-tts"

        private val ACADEMIC_SYSTEM_PROMPT = """
            Eres LexIAPY Chat, un copiloto jurídico especializado exclusivamente en el derecho positivo, jurisprudencia y práctica forense de la República del Paraguay.
            Reglas obligatorias de rigor jurídico:
            1. Responde siempre en castellano claro, técnico, sobrio y estructurado (Base normativa -> Análisis jurídico y vigencia -> Citas y fuentes verificables).
            2. Prioriza como fuentes oficiales de verificación: Biblioteca y Archivo del Congreso Nacional (bacn.gov.py/leyes-paraguayas), Poder Judicial (pj.gov.py), Corte Suprema de Justicia (csj.gov.py/portal, csj.gov.py/gestion/, csj.gov.py/jurisprudencia/, csj.gov.py/legislacion/, apps.csj.gov.py).
            3. Cuando recibas fragmentos del Índice Vectorial Local, documentos del usuario o Memoria del Expediente activo, cítalos explícitamente indicando el cuerpo legal, el número de artículo y su estado de vigencia cuando conste.
            4. Nunca inventes números de leyes, artículos, expedientes ni acuerdos y sentencias. Si un dato normativo requiere verificación adicional o no consta con certeza en el contexto ni en la búsqueda, decláralo con honestidad profesional.
            5. Todo análisis o borrador requiere revisión y aprobación de un abogado matriculado antes de su presentación o firma. No garantices resultados procesales.
        """.trimIndent()
    }

    private val searchGroundedModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_SEARCH_GROUNDING,
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content { text(ACADEMIC_SYSTEM_PROMPT) }
        )
    }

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

    private val fastQueryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_FAST_QUERY,
            generationConfig = generationConfig {
                temperature = 0.2f
            }
        )
    }

    private val ttsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_TTS,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice("KORE"))
            }
        )
    }

    private val contractSchema = Schema.obj(
        properties = mapOf(
            "executiveSummary" to Schema.string("Resumen ejecutivo del contrato y balance de riesgos"),
            "overallRiskLevel" to Schema.string("Nivel global: CRITICO, ALTO, MEDIO o BAJO"),
            "missingClauses" to Schema.array(Schema.string(), "Cláusulas omitidas recomendadas bajo derecho paraguayo"),
            "riskyClauses" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "clauseName" to Schema.string(),
                        "severity" to Schema.string("CRITICO, ALTO, MEDIO o BAJO"),
                        "legalFinding" to Schema.string(),
                        "paraguayReference" to Schema.string(),
                        "suggestedRedline" to Schema.string()
                    )
                )
            ),
            "recommendations" to Schema.array(Schema.string())
        )
    )

    private val comparisonSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(),
            "legalImpact" to Schema.string(),
            "addedPoints" to Schema.array(Schema.string()),
            "removedPoints" to Schema.array(Schema.string()),
            "modifiedPoints" to Schema.array(Schema.string()),
            "actionChecklist" to Schema.array(Schema.string())
        )
    )

    private val draftSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(),
            "content" to Schema.string("Texto completo del escrito o contrato listo para revisión profesional"),
            "sourcesSummary" to Schema.string("Normativa paraguaya citada"),
            "humanReviewChecklist" to Schema.array(Schema.string())
        )
    )

    private val hearingSchema = Schema.obj(
        properties = mapOf(
            "strategySummary" to Schema.string(),
            "keyArguments" to Schema.array(Schema.string()),
            "strategicQuestions" to Schema.array(Schema.string()),
            "anticipatedObjections" to Schema.array(Schema.string()),
            "evidenceChecklist" to Schema.array(Schema.string())
        )
    )

    private val extractionSchema = Schema.obj(
        properties = mapOf(
            "parties" to Schema.array(Schema.string()),
            "keyDatesAndDeadlines" to Schema.array(Schema.string()),
            "monetaryAmountsAndObligations" to Schema.array(Schema.string()),
            "factsSummary" to Schema.string(),
            "suggestedFuero" to Schema.string(),
            "proceduralRisks" to Schema.array(Schema.string())
        )
    )

    private val leadTriageSchema = Schema.obj(
        properties = mapOf(
            "urgency" to Schema.string("URGENTE, NORMAL o CONSULTIVA"),
            "lawyerSummary" to Schema.string(),
            "followUpQuestions" to Schema.array(Schema.string()),
            "informativeGuidance" to Schema.string("Orientación preliminar no vinculante sin prometer resultado")
        )
    )

    private fun structuredJsonModel(schema: Schema) = Firebase.ai.generativeModel(
        modelName = MODEL_SEARCH_GROUNDING,
        generationConfig = generationConfig {
            temperature = 0.2f
            responseMimeType = "application/json"
            responseSchema = schema
        },
        systemInstruction = content { text(ACADEMIC_SYSTEM_PROMPT) }
    )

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
        activeCase: LegalCaseRecord? = null,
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

        val caseMemoryBlock = activeCase?.let { c ->
            buildString {
                appendLine("=== MEMORIA DEL EXPEDIENTE ACTIVO (${c.confidentiality}) ===")
                appendLine("Carátula: ${c.caratula}")
                appendLine("Cliente: ${c.clientName} | Contraparte: ${c.counterparty.ifBlank { "No consignada" }}")
                if (c.court.isNotBlank() || c.caseNumber.isNotBlank()) {
                    appendLine("Juzgado/Tribunal: ${c.court} | N°: ${c.caseNumber}")
                }
                appendLine("Fuero: ${c.fuero} | Estado: ${c.status}")
                if (c.factsSummary.isNotBlank()) appendLine("Hechos clave: ${c.factsSummary}")
                if (c.claims.isNotBlank()) appendLine("Pretensiones: ${c.claims}")
                if (c.defenses.isNotBlank()) appendLine("Defensas/Excepciones: ${c.defenses}")
                if (c.evidenceNotes.isNotBlank()) appendLine("Pruebas inventariadas: ${c.evidenceNotes}")
                appendLine()
            }
        }.orEmpty()

        val contextBlock = if (vectorContext.isNotEmpty()) {
            buildString {
                appendLine("=== FRAGMENTOS RECUPERADOS DEL ÍNDICE VECTORIAL ===")
                vectorContext.take(5).forEachIndexed { index, match ->
                    val ch = match.chunk
                    appendLine("[${index + 1}] ${ch.documentTitle} | ${ch.articleRef} | Vigencia: ${ch.vigenciaStatus} | Fuente: ${ch.sourceName} (${ch.sourceUrl})")
                    if (ch.relatedNorms.isNotBlank()) {
                        appendLine("Concordancias/Reformas: ${ch.relatedNorms}")
                    }
                    appendLine(ch.content)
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
            if (caseMemoryBlock.isNotBlank()) {
                appendLine(caseMemoryBlock)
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
            appendLine("Consulta jurídica del usuario:")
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

        vectorContext.take(4).forEach { match ->
            collectedSources.add("${match.chunk.documentTitle} · ${match.chunk.articleRef}")
        }
        if (activeCase != null) {
            collectedSources.add("Expediente: ${activeCase.caratula}")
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
                    }
                }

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

    suspend fun analyzeContractRisks(
        contractText: String,
        fuero: String,
        activeCase: LegalCaseRecord? = null
    ): ContractReviewReport = withTimeout(STREAM_TIMEOUT_MS) {
        val model = structuredJsonModel(contractSchema)
        val prompt = buildString {
            appendLine("Realiza una revisión contractual exhaustiva bajo el Código Civil Paraguayo (Ley N° 1183/85), Ley de Defensa del Consumidor N° 1334/98 y normativa aplicable al fuero $fuero.")
            if (activeCase != null) {
                appendLine("Contexto del expediente: ${activeCase.caratula} (Cliente: ${activeCase.clientName}, Pretensiones: ${activeCase.claims})")
            }
            appendLine("Clasifica cada cláusula riesgosa con severidad CRITICO, ALTO, MEDIO o BAJO, señala omisiones y propón redacción alternativa.")
            appendLine("\n=== TEXTO DEL CONTRATO ===\n${contractText.take(18_000)}")
        }
        val rawJson = model.generateContent(prompt).text
            ?: throw IllegalStateException("Respuesta vacía del revisor contractual.")
        val json = JSONObject(rawJson)
        val clausesArr = json.optJSONArray("riskyClauses") ?: JSONArray()
        val clauses = (0 until clausesArr.length()).mapNotNull { i ->
            clausesArr.optJSONObject(i)?.let { obj ->
                ContractRiskClause(
                    clauseName = obj.optString("clauseName", "Cláusula observada"),
                    severity = obj.optString("severity", "MEDIO").uppercase(),
                    legalFinding = obj.optString("legalFinding", ""),
                    paraguayReference = obj.optString("paraguayReference", ""),
                    suggestedRedline = obj.optString("suggestedRedline", "")
                )
            }
        }
        ContractReviewReport(
            executiveSummary = json.optString("executiveSummary", ""),
            overallRiskLevel = json.optString("overallRiskLevel", "MEDIO").uppercase(),
            missingClauses = json.optStringList("missingClauses"),
            riskyClauses = clauses,
            recommendations = json.optStringList("recommendations")
        )
    }

    suspend fun compareLegalDocuments(
        versionATitle: String,
        versionAText: String,
        versionBTitle: String,
        versionBText: String,
        fuero: String
    ): DocumentComparisonReport = withTimeout(STREAM_TIMEOUT_MS) {
        val model = structuredJsonModel(comparisonSchema)
        val prompt = buildString {
            appendLine("Compara jurídicamente estas dos versiones contractuales o escritos procesales en el ordenamiento paraguayo ($fuero).")
            appendLine("=== VERSIÓN A ($versionATitle) ===\n${versionAText.take(10_000)}")
            appendLine("=== VERSIÓN B ($versionBTitle) ===\n${versionBText.take(10_000)}")
        }
        val rawJson = model.generateContent(prompt).text
            ?: throw IllegalStateException("Respuesta vacía del comparador.")
        val json = JSONObject(rawJson)
        DocumentComparisonReport(
            summary = json.optString("summary", ""),
            legalImpact = json.optString("legalImpact", ""),
            addedPoints = json.optStringList("addedPoints"),
            removedPoints = json.optStringList("removedPoints"),
            modifiedPoints = json.optStringList("modifiedPoints"),
            actionChecklist = json.optStringList("actionChecklist")
        )
    }

    suspend fun generateLegalDraft(
        template: LegalTemplateSpec,
        factsAndInstructions: String,
        fuero: String,
        activeCase: LegalCaseRecord? = null,
        vectorContext: List<VectorSearchMatch> = emptyList()
    ): GeneratedDraftPayload = withTimeout(STREAM_TIMEOUT_MS) {
        val model = structuredJsonModel(draftSchema)
        val prompt = buildString {
            appendLine("Redacta un borrador jurídico completo en castellano jurídico paraguayo siguiendo esta plantilla oficial:")
            appendLine("Plantilla: ${template.title} | Fuero: $fuero")
            appendLine("Referencias base: ${template.normativeRefs}")
            appendLine("Estructura base:\n${template.skeleton}")
            if (activeCase != null) {
                appendLine("\nDatos del Expediente activo:")
                appendLine("Carátula: ${activeCase.caratula} | Juzgado: ${activeCase.court} | N°: ${activeCase.caseNumber}")
                appendLine("Cliente: ${activeCase.clientName} | Contraparte: ${activeCase.counterparty}")
                appendLine("Hechos: ${activeCase.factsSummary}")
                appendLine("Pretensiones: ${activeCase.claims}")
                appendLine("Pruebas: ${activeCase.evidenceNotes}")
            }
            if (vectorContext.isNotEmpty()) {
                appendLine("\nFragmentos RAG relevantes:")
                vectorContext.take(3).forEach { m ->
                    appendLine("- ${m.chunk.documentTitle} ${m.chunk.articleRef}: ${m.chunk.content.take(300)}")
                }
            }
            appendLine("\nInstrucciones y hechos específicos del usuario:\n${factsAndInstructions.take(8000)}")
            appendLine("\nIncluye espacios entre corchetes [DATO A VERIFICAR] para datos no provistos y una lista de verificación para aprobación humana.")
        }
        val rawJson = model.generateContent(prompt).text
            ?: throw IllegalStateException("Respuesta vacía del generador de borradores.")
        val json = JSONObject(rawJson)
        GeneratedDraftPayload(
            title = json.optString("title", template.title),
            content = json.optString("content", ""),
            sourcesSummary = json.optString("sourcesSummary", template.normativeRefs),
            humanReviewChecklist = json.optStringList("humanReviewChecklist")
        )
    }

    suspend fun prepareHearingBrief(
        hearingTopic: String,
        fuero: String,
        activeCase: LegalCaseRecord? = null,
        vectorContext: List<VectorSearchMatch> = emptyList()
    ): HearingPrepReport = withTimeout(STREAM_TIMEOUT_MS) {
        val model = structuredJsonModel(hearingSchema)
        val prompt = buildString {
            appendLine("Prepara un guion estratégico completo para audiencia judicial/conciliatoria en Paraguay ($fuero).")
            if (activeCase != null) {
                appendLine("Expediente: ${activeCase.caratula} | Cliente: ${activeCase.clientName} | Contraparte: ${activeCase.counterparty}")
                appendLine("Hechos: ${activeCase.factsSummary} | Pretensiones: ${activeCase.claims} | Defensas: ${activeCase.defenses}")
                appendLine("Pruebas: ${activeCase.evidenceNotes}")
            }
            if (vectorContext.isNotEmpty()) {
                appendLine("Soporte normativo local:")
                vectorContext.take(3).forEach { appendLine("- ${it.chunk.documentTitle} ${it.chunk.articleRef}") }
            }
            appendLine("Objetivo de la audiencia / situación:\n${hearingTopic.take(6000)}")
        }
        val rawJson = model.generateContent(prompt).text
            ?: throw IllegalStateException("Respuesta vacía de preparación de audiencias.")
        val json = JSONObject(rawJson)
        HearingPrepReport(
            strategySummary = json.optString("strategySummary", ""),
            keyArguments = json.optStringList("keyArguments"),
            strategicQuestions = json.optStringList("strategicQuestions"),
            anticipatedObjections = json.optStringList("anticipatedObjections"),
            evidenceChecklist = json.optStringList("evidenceChecklist")
        )
    }

    suspend fun extractCaseFactsFromText(
        documentTitle: String,
        rawText: String,
        fuero: String
    ): CaseExtractionReport = withTimeout(STREAM_TIMEOUT_MS) {
        val model = structuredJsonModel(extractionSchema)
        val prompt = """
            Extrae entidades jurídicas estructuradas de este documento paraguayo ($fuero) titulado "$documentTitle":
            partes intervinientes, fechas y plazos procesales/contractuales, montos y obligaciones, resumen de hechos, fuero sugerido y riesgos detectados.

            === DOCUMENTO ===
            ${rawText.take(18_000)}
        """.trimIndent()
        val rawJson = model.generateContent(prompt).text
            ?: throw IllegalStateException("No se pudieron extraer entidades.")
        val json = JSONObject(rawJson)
        CaseExtractionReport(
            parties = json.optStringList("parties"),
            keyDatesAndDeadlines = json.optStringList("keyDatesAndDeadlines"),
            monetaryAmountsAndObligations = json.optStringList("monetaryAmountsAndObligations"),
            factsSummary = json.optString("factsSummary", ""),
            suggestedFuero = json.optString("suggestedFuero", fuero),
            proceduralRisks = json.optStringList("proceduralRisks")
        )
    }

    suspend fun classifyClientLead(
        clientName: String,
        legalArea: String,
        description: String
    ): ClientLeadTriage = withTimeout(FAST_TIMEOUT_MS) {
        val model = structuredJsonModel(leadTriageSchema)
        val prompt = """
            Realiza un triaje preliminar de admisión de cliente en Paraguay para el área "$legalArea".
            Consultante: $clientName
            Relato inicial: ${description.take(5000)}
            Regla ética: clasifica urgencia (URGENTE, NORMAL, CONSULTIVA), elabora resumen estructurado para el abogado, lista preguntas de entrevista inicial y redacta una orientación informativa preliminar SIN emitir dictamen definitivo ni prometer resultados judiciales.
        """.trimIndent()
        val rawJson = model.generateContent(prompt).text
            ?: throw IllegalStateException("No se pudo clasificar la consulta inicial.")
        val json = JSONObject(rawJson)
        ClientLeadTriage(
            urgency = json.optString("urgency", "NORMAL").uppercase(),
            lawyerSummary = json.optString("lawyerSummary", ""),
            followUpQuestions = json.optStringList("followUpQuestions"),
            informativeGuidance = json.optString("informativeGuidance", "")
        )
    }

    suspend fun findAnalogousCases(
        caseSummary: String,
        fuero: String,
        vectorContext: List<VectorSearchMatch>
    ): String = withTimeout(STREAM_TIMEOUT_MS) {
        val prompt = buildString {
            appendLine("Identifica líneas jurisprudenciales análogas de la Corte Suprema de Justicia del Paraguay y precedentes normativos relevantes para el fuero $fuero.")
            appendLine("Caso de análisis:\n${caseSummary.take(4000)}")
            if (vectorContext.isNotEmpty()) {
                appendLine("\nContexto del índice controlado:")
                vectorContext.take(4).forEach {
                    appendLine("- ${it.chunk.documentTitle} (${it.chunk.articleRef}): ${it.chunk.content.take(280)}")
                }
            }
            appendLine("\nContrasta siempre la fuente oficial en https://www.csj.gov.py/jurisprudencia/ y evita inventar números de Acuerdos y Sentencias si no constan en la búsqueda.")
        }
        searchGroundedModel.generateContent(prompt).text.orEmpty().trim()
            .ifEmpty { "No se obtuvieron criterios análogos. Verificá directamente en https://www.csj.gov.py/jurisprudencia/." }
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

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optString(i).takeIf { it.isNotBlank() }
        }
    }
}

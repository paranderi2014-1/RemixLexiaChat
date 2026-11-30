package com.example.data.remote

import android.graphics.Bitmap
import android.util.Base64
import com.example.data.ai.GeneratedAudioPayload
import com.example.data.local.LegalChunkEntity
import com.example.data.local.VectorSearchMatch
import com.example.ui.StructuredLegalAnswer
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.IOException
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class BackendNotConfiguredException(
    message: String = "El servidor FastAPI no está configurado. Configura la URL base del backend (ej. https://api.tudominio.com) para procesar consultas con Gemini y PostgreSQL + pgvector."
) : IllegalStateException(message)

class BackendAuthException(
    message: String = "Sesión expirada o sin autorización en el backend FastAPI. Vuelve a iniciar sesión con Google."
) : SecurityException(message)

class BackendHttpException(
    val statusCode: Int,
    message: String
) : RuntimeException(message)

data class BackendAttachmentPayload(
    val name: String,
    val textContent: String? = null,
    val imageBitmap: Bitmap? = null,
    val binaryBytes: ByteArray? = null,
    val mimeType: String? = null
)

data class BackendChatRequest(
    val prompt: String,
    val conversationId: String? = null,
    val fuero: String = "General",
    val analysisMode: String = "WEB_SEARCH",
    val queryMode: LegalQueryMode = LegalQueryMode.SEARCH_GROUNDING,
    val analysisInstruction: String = "",
    val history: List<Pair<String, String>> = emptyList(),
    val activeCase: LegalCaseRecord? = null,
    val localCaseHints: List<VectorSearchMatch> = emptyList(),
    val attachment: BackendAttachmentPayload? = null
)

data class BackendChatStreamEvent(
    val accumulatedText: String,
    val thinkingText: String = "",
    val groundingSources: List<String> = emptyList(),
    val modelUsed: String = "gemini-fastapi",
    val backendConversationId: String? = null,
    val isFinal: Boolean = false
)

class LexiaBackendClient(
    initialBaseUrl: String = "",
    private val httpClient: OkHttpClient = defaultOkHttpClient(),
    private val tokenProvider: suspend (forceRefresh: Boolean) -> String? = defaultFirebaseTokenProvider()
) {
    private val _baseUrlFlow = MutableStateFlow(initialBaseUrl.trim().trimEnd('/'))
    val baseUrlFlow: StateFlow<String> = _baseUrlFlow.asStateFlow()

    fun isConfigured(): Boolean = _baseUrlFlow.value.isNotBlank()

    fun setBaseUrl(rawUrl: String): Result<String> {
        return normalizeAndValidateBaseUrl(rawUrl).onSuccess { normalized ->
            _baseUrlFlow.value = normalized
        }
    }

    fun streamLegalChat(requestPayload: BackendChatRequest): Flow<BackendChatStreamEvent> = flow {
        val baseUrl = requireConfiguredBaseUrl()
        val bodyJson = buildChatRequestJson(requestPayload)

        executeWithAuthRetry(
            baseUrl = baseUrl,
            path = "/api/v1/chat/query",
            jsonBody = bodyJson,
            acceptHeader = "text/event-stream, application/json"
        ) { response ->
            val contentType = (response.header("Content-Type") ?: response.body?.contentType()?.toString())
                .orEmpty()
                .lowercase()
            val accumulated = StringBuilder()
            val thinking = StringBuilder()
            val collectedSources = linkedSetOf<String>()
            var resolvedModel = requestPayload.queryMode.modelLabel
            var backendConvId = requestPayload.conversationId

            requestPayload.activeCase?.let {
                collectedSources.add("Expediente: ${it.caratula}")
            }
            requestPayload.attachment?.let {
                collectedSources.add("Adjunto: ${it.name}")
            }

            if (contentType.contains("text/event-stream")) {
                val source = response.body?.source()
                    ?: throw IllegalStateException("El backend FastAPI cerró el stream sin contenido.")
                while (!source.exhausted()) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || trimmed.startsWith(":")) continue
                    if (!trimmed.startsWith("data:")) continue

                    val dataPart = trimmed.removePrefix("data:").trim()
                    if (dataPart == "[DONE]") break

                    if (dataPart.startsWith("{")) {
                        val evt = JSONObject(dataPart)
                        val err = evt.optString("error").takeIf { it.isNotBlank() }
                        if (err != null) {
                            throw BackendHttpException(response.code, err)
                        }

                        val delta = evt.optString("delta")
                            .ifEmpty { evt.optString("text_delta") }
                            .ifEmpty { evt.optString("token") }
                            .ifEmpty { evt.optString("content") }
                        val fullOverride = evt.optString("answer")
                            .ifEmpty { evt.optString("full_text") }

                        when {
                            delta.isNotEmpty() -> accumulated.append(delta)
                            fullOverride.isNotEmpty() -> {
                                accumulated.clear()
                                accumulated.append(fullOverride)
                            }
                        }

                        val thinkDelta = evt.optString("thinking_delta")
                            .ifEmpty { evt.optString("thinking") }
                            .ifEmpty { evt.optString("thinking_summary") }
                        if (thinkDelta.isNotEmpty()) {
                            thinking.append(thinkDelta)
                        }

                        evt.optString("model_used")
                            .ifEmpty { evt.optString("model") }
                            .takeIf { it.isNotBlank() }
                            ?.let { resolvedModel = it }

                        evt.optString("conversation_id")
                            .ifEmpty { evt.optString("conversationId") }
                            .takeIf { it.isNotBlank() }
                            ?.let { backendConvId = it }

                        extractSources(evt).forEach { collectedSources.add(it) }

                        if (accumulated.isNotEmpty() || thinking.isNotEmpty()) {
                            emit(
                                BackendChatStreamEvent(
                                    accumulatedText = accumulated.toString(),
                                    thinkingText = thinking.toString(),
                                    groundingSources = collectedSources.toList(),
                                    modelUsed = resolvedModel,
                                    backendConversationId = backendConvId,
                                    isFinal = false
                                )
                            )
                        }
                    } else if (dataPart.isNotEmpty()) {
                        accumulated.append(dataPart)
                        emit(
                            BackendChatStreamEvent(
                                accumulatedText = accumulated.toString(),
                                thinkingText = thinking.toString(),
                                groundingSources = collectedSources.toList(),
                                modelUsed = resolvedModel,
                                backendConversationId = backendConvId,
                                isFinal = false
                            )
                        )
                    }
                }
            } else {
                val rawBody = response.body?.string().orEmpty()
                if (rawBody.isBlank()) {
                    throw IllegalStateException("El backend FastAPI devolvió una respuesta vacía.")
                }
                val json = JSONObject(rawBody)
                val answer = json.optString("answer")
                    .ifEmpty { json.optString("response") }
                    .ifEmpty { json.optString("text") }
                    .ifEmpty { json.optString("content") }
                accumulated.append(answer)

                val think = json.optString("thinking_summary")
                    .ifEmpty { json.optString("thinking") }
                if (think.isNotEmpty()) thinking.append(think)

                json.optString("model_used")
                    .ifEmpty { json.optString("model") }
                    .takeIf { it.isNotBlank() }
                    ?.let { resolvedModel = it }

                json.optString("conversation_id")
                    .ifEmpty { json.optString("conversationId") }
                    .takeIf { it.isNotBlank() }
                    ?.let { backendConvId = it }

                extractSources(json).forEach { collectedSources.add(it) }
            }

            if (accumulated.isBlank()) {
                throw IllegalStateException("El backend FastAPI no devolvió texto de respuesta.")
            }

            emit(
                BackendChatStreamEvent(
                    accumulatedText = accumulated.toString().trim(),
                    thinkingText = thinking.toString().trim(),
                    groundingSources = collectedSources.toList(),
                    modelUsed = resolvedModel,
                    backendConversationId = backendConvId,
                    isFinal = true
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    suspend fun requestStructuredOpinion(
        prompt: String,
        fuero: String,
        conversationId: String? = null,
        history: List<Pair<String, String>> = emptyList()
    ): StructuredLegalAnswer {
        val baseUrl = requireConfiguredBaseUrl()
        val payload = JSONObject().apply {
            put("prompt", prompt)
            put("fuero", fuero)
            put("use_pgvector", true)
            if (!conversationId.isNullOrBlank()) {
                put("conversation_id", conversationId)
            }
            if (history.isNotEmpty()) {
                put(
                    "history",
                    JSONArray().apply {
                        history.takeLast(8).forEach { (role, text) ->
                            put(
                                JSONObject().apply {
                                    put("role", if (role == "USER") "user" else "assistant")
                                    put("text", text)
                                }
                            )
                        }
                    }
                )
            }
        }

        var parsedResult: StructuredLegalAnswer? = null
        executeWithAuthRetry(
            baseUrl = baseUrl,
            path = "/api/v1/chat/structured",
            jsonBody = payload,
            acceptHeader = "application/json"
        ) { response ->
            val raw = response.body?.string().orEmpty()
            if (raw.isBlank()) {
                throw IllegalStateException("El backend FastAPI devolvió un dictamen JSON vacío.")
            }
            val json = JSONObject(raw)
            val dataObj = json.optJSONObject("data") ?: json
            parsedResult = StructuredLegalAnswer(
                titulo = dataObj.optString("titulo")
                    .ifEmpty { dataObj.optString("title") }
                    .ifEmpty { "Dictamen Jurídico" },
                resumenEjecutivo = dataObj.optString("resumenEjecutivo")
                    .ifEmpty { dataObj.optString("resumen_ejecutivo") },
                normativaAplicable = optStringListAny(dataObj, "normativaAplicable", "normativa_aplicable"),
                analisisJuridico = dataObj.optString("analisisJuridico")
                    .ifEmpty { dataObj.optString("analisis_juridico") },
                fuentesOficiales = optStringListAny(dataObj, "fuentesOficiales", "fuentes_oficiales"),
                advertenciaAcademica = dataObj.optString("advertenciaAcademica")
                    .ifEmpty { dataObj.optString("advertencia_academica") }
                    .ifEmpty { "Orientación jurídica académica basada en normativa paraguaya; no sustituye patrocinio letrado." }
            )
        }
        return parsedResult ?: throw IllegalStateException("No se pudo interpretar el dictamen estructurado.")
    }

    suspend fun searchPgVector(
        query: String,
        fuero: String = "Todos",
        vigencia: String = "Todas",
        sourceCategory: String = "Todas",
        caseId: String? = null,
        limit: Int = 20
    ): List<VectorSearchMatch> {
        val baseUrl = requireConfiguredBaseUrl()
        val payload = JSONObject().apply {
            put("query", query)
            put("fuero", fuero)
            put("vigencia", vigencia)
            put("source_category", sourceCategory)
            put("limit", limit)
            if (!caseId.isNullOrBlank()) {
                put("case_id", caseId)
            }
        }

        var results: List<VectorSearchMatch> = emptyList()
        executeWithAuthRetry(
            baseUrl = baseUrl,
            path = "/api/v1/rag/search",
            jsonBody = payload,
            acceptHeader = "application/json"
        ) { response ->
            val raw = response.body?.string().orEmpty()
            if (raw.isBlank()) return@executeWithAuthRetry
            val json = JSONObject(raw)
            val arr = json.optJSONArray("matches")
                ?: json.optJSONArray("results")
                ?: json.optJSONArray("chunks")
                ?: JSONArray()
            val mapped = mutableListOf<VectorSearchMatch>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val chunkObj = obj.optJSONObject("chunk") ?: obj
                val content = chunkObj.optString("content").ifEmpty { chunkObj.optString("text") }
                if (content.isBlank()) continue
                val entity = LegalChunkEntity(
                    id = chunkObj.optString("id", "pgvec_$i"),
                    documentId = chunkObj.optString("document_id")
                        .ifEmpty { chunkObj.optString("documentId", "pgvec_doc_$i") },
                    documentTitle = chunkObj.optString("document_title")
                        .ifEmpty { chunkObj.optString("documentTitle", "Normativa Paraguaya (pgvector)") },
                    fuero = chunkObj.optString("fuero", "General"),
                    articleRef = chunkObj.optString("article_ref")
                        .ifEmpty { chunkObj.optString("articleRef", "Referencia") },
                    sourceName = chunkObj.optString("source_name")
                        .ifEmpty { chunkObj.optString("sourceName", "PostgreSQL + pgvector") },
                    sourceUrl = chunkObj.optString("source_url")
                        .ifEmpty { chunkObj.optString("sourceUrl", "https://www.bacn.gov.py/leyes-paraguayas") },
                    content = content,
                    customDoc = chunkObj.optBoolean("custom_doc", chunkObj.optBoolean("customDoc", false)),
                    embeddingSerialized = "",
                    createdAtEpochMs = chunkObj.optLong("created_at_epoch_ms", System.currentTimeMillis()),
                    normNumber = chunkObj.optString("norm_number").ifEmpty { chunkObj.optString("normNumber") },
                    normDate = chunkObj.optString("norm_date").ifEmpty { chunkObj.optString("normDate") },
                    organo = chunkObj.optString("organo"),
                    vigenciaStatus = chunkObj.optString("vigencia_status")
                        .ifEmpty { chunkObj.optString("vigenciaStatus", "VIGENTE") },
                    normType = chunkObj.optString("norm_type")
                        .ifEmpty { chunkObj.optString("normType", "LEY") },
                    relatedNorms = chunkObj.optString("related_norms")
                        .ifEmpty { chunkObj.optString("relatedNorms") },
                    documentHash = chunkObj.optString("document_hash")
                        .ifEmpty { chunkObj.optString("documentHash") },
                    caseId = chunkObj.optString("case_id").ifEmpty { chunkObj.optString("caseId") },
                    confidentialityLevel = chunkObj.optString("confidentiality_level")
                        .ifEmpty { chunkObj.optString("confidentialityLevel", "ESTANDAR") }
                )
                val score = obj.optDouble("score", obj.optDouble("similarity", 0.85)).toFloat().coerceIn(0f, 1f)
                mapped.add(VectorSearchMatch(chunk = entity, score = score))
            }
            results = mapped
        }
        return results
    }

    suspend fun synthesizeSpeech(text: String): GeneratedAudioPayload {
        val clipped = text.trim().take(1800)
        require(clipped.isNotEmpty()) { "No hay texto para sintetizar." }
        val baseUrl = requireConfiguredBaseUrl()
        val payload = JSONObject().apply {
            put("text", clipped)
            put("language", "es-PY")
        }

        var audioPayload: GeneratedAudioPayload? = null
        executeWithAuthRetry(
            baseUrl = baseUrl,
            path = "/api/v1/chat/tts",
            jsonBody = payload,
            acceptHeader = "audio/*, application/json"
        ) { response ->
            val contentType = (response.header("Content-Type") ?: response.body?.contentType()?.toString())
                .orEmpty()
                .lowercase()
            if (contentType.contains("application/json")) {
                val json = JSONObject(response.body?.string().orEmpty())
                val b64 = json.optString("audio_base64").ifEmpty { json.optString("audioBase64") }
                val mime = json.optString("mime_type")
                    .ifEmpty { json.optString("mimeType", "audio/mpeg") }
                if (b64.isBlank()) {
                    throw IllegalStateException("El backend FastAPI no devolvió audio compatible.")
                }
                audioPayload = GeneratedAudioPayload(
                    bytes = Base64.decode(b64, Base64.DEFAULT),
                    mimeType = mime
                )
            } else {
                val bytes = response.body?.bytes()
                    ?: throw IllegalStateException("El backend FastAPI devolvió audio vacío.")
                if (bytes.isEmpty()) {
                    throw IllegalStateException("El backend FastAPI devolvió audio vacío.")
                }
                audioPayload = GeneratedAudioPayload(
                    bytes = bytes,
                    mimeType = contentType.ifBlank { "audio/mpeg" }
                )
            }
        }
        return audioPayload ?: throw IllegalStateException("No se pudo sintetizar audio desde FastAPI.")
    }

    private fun requireConfiguredBaseUrl(): String {
        val raw = _baseUrlFlow.value.trim().trimEnd('/')
        if (raw.isEmpty()) throw BackendNotConfiguredException()
        return normalizeAndValidateBaseUrl(raw).getOrElse {
            throw BackendNotConfiguredException(it.message ?: "URL del backend FastAPI inválida.")
        }
    }

    private suspend fun executeWithAuthRetry(
        baseUrl: String,
        path: String,
        jsonBody: JSONObject,
        acceptHeader: String,
        onResponse: suspend (Response) -> Unit
    ) {
        var token = tokenProvider(false)?.takeIf { it.isNotBlank() }
            ?: throw BackendAuthException("Inicia sesión con Google para autenticar tus consultas en FastAPI.")

        var retried = false
        while (true) {
            val request = Request.Builder()
                .url("$baseUrl$path")
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Accept", acceptHeader)
                .post(jsonBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val response = try {
                httpClient.newCall(request).awaitResponse()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SocketTimeoutException) {
                throw RuntimeException("Tiempo de espera agotado al conectar con FastAPI. Intenta nuevamente.", e)
            } catch (e: IOException) {
                throw RuntimeException("No se pudo conectar con el servidor FastAPI (${e.localizedMessage ?: "red no disponible"}).", e)
            }

            var handledSuccess = false
            response.use { res ->
                if (res.code == 401 && !retried) {
                    retried = true
                } else if (res.code == 401 || res.code == 403) {
                    throw BackendAuthException(
                        extractErrorDetail(res) ?: "Tu sesión Firebase fue rechazada por el servidor FastAPI (${res.code})."
                    )
                } else if (!res.isSuccessful) {
                    throw BackendHttpException(
                        statusCode = res.code,
                        message = extractErrorDetail(res) ?: "Error del servidor FastAPI (HTTP ${res.code})."
                    )
                } else {
                    onResponse(res)
                    handledSuccess = true
                }
            }

            if (handledSuccess) return

            token = tokenProvider(true)?.takeIf { it.isNotBlank() }
                ?: throw BackendAuthException("No se pudo renovar el token de Firebase Authentication.")
        }
    }

    private fun extractErrorDetail(response: Response): String? {
        val raw = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
        if (raw.isBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            obj.optString("detail")
                .ifEmpty { obj.optString("message") }
                .ifEmpty { obj.optString("error") }
                .takeIf { it.isNotBlank() }
        }.getOrNull() ?: raw.take(220)
    }

    private fun buildChatRequestJson(req: BackendChatRequest): JSONObject {
        return JSONObject().apply {
            put("prompt", req.prompt)
            put("fuero", req.fuero)
            put("analysis_mode", req.analysisMode)
            put("query_mode", req.queryMode.name)
            put("stream", true)
            put("use_pgvector", true)
            if (!req.conversationId.isNullOrBlank()) {
                put("conversation_id", req.conversationId)
            }
            if (req.analysisInstruction.isNotBlank()) {
                put("analysis_instruction", req.analysisInstruction)
            }
            if (req.history.isNotEmpty()) {
                put(
                    "history",
                    JSONArray().apply {
                        req.history.takeLast(10).forEach { (role, text) ->
                            put(
                                JSONObject().apply {
                                    put("role", if (role == "USER") "user" else "assistant")
                                    put("text", text)
                                }
                            )
                        }
                    }
                )
            }
            req.activeCase?.let { c ->
                put(
                    "case_context",
                    JSONObject().apply {
                        put("case_id", c.id)
                        put("caratula", c.caratula)
                        put("client_name", c.clientName)
                        put("counterparty", c.counterparty)
                        put("court", c.court)
                        put("case_number", c.caseNumber)
                        put("fuero", c.fuero)
                        put("status", c.status)
                        put("confidentiality", c.confidentiality)
                        put("facts_summary", c.factsSummary)
                        put("claims", c.claims)
                        put("defenses", c.defenses)
                        put("evidence_notes", c.evidenceNotes)
                    }
                )
            }
            if (req.localCaseHints.isNotEmpty()) {
                put(
                    "local_rag_hints",
                    JSONArray().apply {
                        req.localCaseHints.take(4).forEach { match ->
                            val ch = match.chunk
                            put(
                                JSONObject().apply {
                                    put("document_title", ch.documentTitle)
                                    put("article_ref", ch.articleRef)
                                    put("vigencia", ch.vigenciaStatus)
                                    put("source_url", ch.sourceUrl)
                                    put("content", ch.content.take(800))
                                }
                            )
                        }
                    }
                )
            }
            req.attachment?.let { att ->
                val attJson = JSONObject().apply {
                    put("name", att.name)
                    if (!att.mimeType.isNullOrBlank()) put("mime_type", att.mimeType)
                    if (!att.textContent.isNullOrBlank()) {
                        put("text_content", att.textContent.take(24_000))
                    }
                    if (att.imageBitmap != null) {
                        val b64 = encodeBitmapBase64(att.imageBitmap)
                        put("mime_type", "image/jpeg")
                        put("base64_data", b64)
                    } else if (att.binaryBytes != null) {
                        put("base64_data", Base64.encodeToString(att.binaryBytes, Base64.NO_WRAP))
                    }
                }
                put("attachment", attJson)
            }
        }
    }

    private fun encodeBitmapBase64(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun extractSources(json: JSONObject): List<String> {
        val results = mutableListOf<String>()
        val arrays = listOfNotNull(
            json.optJSONArray("sources"),
            json.optJSONArray("citations"),
            json.optJSONArray("grounding_sources")
        )
        arrays.forEach { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                when (item) {
                    is String -> item.trim().takeIf { it.isNotEmpty() }?.let { results.add(it) }
                    is JSONObject -> {
                        val title = item.optString("title")
                            .ifEmpty { item.optString("document_title") }
                            .ifEmpty { item.optString("source_name") }
                        val ref = item.optString("article_ref")
                        val url = item.optString("url").ifEmpty { item.optString("uri") }
                        val label = listOf(title, ref, url).filter { it.isNotBlank() }.joinToString(" — ")
                        if (label.isNotBlank()) results.add(label)
                    }
                }
            }
        }
        return results
    }

    private fun optStringListAny(obj: JSONObject, primary: String, secondary: String): List<String> {
        val arr = obj.optJSONArray(primary) ?: obj.optJSONArray(secondary) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            arr.optString(idx).trim().takeIf { it.isNotEmpty() }
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val LOCAL_DEV_HOSTS = setOf("10.0.2.2", "localhost", "127.0.0.1")

        fun normalizeAndValidateBaseUrl(rawUrl: String): Result<String> {
            val trimmed = rawUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return Result.success("")

            val parsed = trimmed.toHttpUrlOrNull()
                ?: return Result.failure(IllegalArgumentException("Ingresa una URL válida (ej. https://api.lexiapy.com)."))

            val host = parsed.host.lowercase()
            if (parsed.scheme.equals("http", ignoreCase = true) && host !in LOCAL_DEV_HOSTS) {
                return Result.failure(
                    IllegalArgumentException("Por confidencialidad jurídica, usa HTTPS (HTTP solo se permite para desarrollo local 10.0.2.2/localhost).")
                )
            }
            if (!parsed.scheme.equals("https", ignoreCase = true) && !parsed.scheme.equals("http", ignoreCase = true)) {
                return Result.failure(IllegalArgumentException("Esquema no soportado: usa https://"))
            }

            val normalized = trimmed.trimEnd('/')
            return Result.success(normalized)
        }

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        fun defaultFirebaseTokenProvider(): suspend (Boolean) -> String? = { forceRefresh ->
            runCatching {
                Firebase.auth.currentUser?.getIdToken(forceRefresh)?.await()?.token
            }.getOrNull()
        }
    }
}

private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: java.io.IOException) {
            if (cont.isActive) cont.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            if (cont.isActive) {
                cont.resume(response)
            } else {
                response.close()
            }
        }
    })
}

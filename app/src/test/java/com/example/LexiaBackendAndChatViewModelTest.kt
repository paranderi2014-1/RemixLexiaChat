package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.config.AppConfig
import com.example.data.ai.LegalTtsPlayer
import com.example.data.local.LegalVectorDatabase
import com.example.data.local.LegalVectorRepository
import com.example.data.remote.BackendAuthException
import com.example.data.remote.BackendChatRequest
import com.example.data.remote.BackendNotConfiguredException
import com.example.data.remote.LegalFirestoreRepository
import com.example.data.remote.LexiaBackendClient
import com.example.ui.ChatUiState
import com.example.ui.ChatViewModel
import com.example.ui.LexiaViewModel
import com.example.ui.ParaguayanLawChatUiState
import com.example.ui.ParaguayanLawChatViewModel
import com.example.ui.StreamingChatState
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LexiaBackendAndChatViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var inMemoryDb: LegalVectorDatabase

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        inMemoryDb = Room.inMemoryDatabaseBuilder(context, LegalVectorDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        inMemoryDb.close()
        Dispatchers.resetMain()
    }

    private fun TestScope.awaitCondition(
        timeoutMs: Long = 5_000L,
        predicate: () -> Boolean
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            runCurrent()
            if (!predicate()) {
                Thread.sleep(15L)
            }
        }
        runCurrent()
    }

    @Test
    fun baseUrlValidation_acceptsHttpsAndLocalDev_rejectsRemoteCleartext() {
        assertTrue(LexiaBackendClient.normalizeAndValidateBaseUrl("https://api.lexiapy.py/").isSuccess)
        assertEquals(
            "https://api.lexiapy.py",
            LexiaBackendClient.normalizeAndValidateBaseUrl("https://api.lexiapy.py/").getOrThrow()
        )
        assertTrue(LexiaBackendClient.normalizeAndValidateBaseUrl("http://10.0.2.2:8000").isSuccess)
        assertTrue(LexiaBackendClient.normalizeAndValidateBaseUrl("").isSuccess)
        assertTrue(LexiaBackendClient.normalizeAndValidateBaseUrl("http://insecure.example.com").isFailure)
        assertTrue(LexiaBackendClient.normalizeAndValidateBaseUrl("not_a_url").isFailure)
    }

    @Test
    fun appConfig_validateFastApiBaseUrl_sanitizesQuotesAndEnforcesHttpsExceptLocalDev() {
        assertEquals("", AppConfig.validateFastApiBaseUrl(null).getOrThrow())
        assertEquals("", AppConfig.validateFastApiBaseUrl("   ").getOrThrow())
        assertEquals(
            "https://api.lexiapy.py",
            AppConfig.validateFastApiBaseUrl("  \"https://api.lexiapy.py/\"  ").getOrThrow()
        )
        assertEquals(
            "http://10.0.2.2:8000",
            AppConfig.validateFastApiBaseUrl(" 'http://10.0.2.2:8000/' ").getOrThrow()
        )
        assertTrue(AppConfig.validateFastApiBaseUrl("http://localhost:8000").isSuccess)
        assertTrue(AppConfig.validateFastApiBaseUrl("http://127.0.0.1:8000").isSuccess)
        assertTrue(AppConfig.validateFastApiBaseUrl("http://api.lexiapy.py").isFailure)
        assertTrue(AppConfig.validateFastApiBaseUrl("ftp://api.lexiapy.py").isFailure)
        assertTrue(AppConfig.validateFastApiBaseUrl("invalid url").isFailure)
    }

    @Test
    fun appConfig_resolveFastApiBaseUrl_andCreateNetworkClients_areSafeWhenUnconfigured() {
        assertEquals(AppConfig.fastApiBaseUrl, AppConfig.resolveFastApiBaseUrl(null))
        assertEquals(AppConfig.fastApiBaseUrl, AppConfig.resolveFastApiBaseUrl("   "))
        assertEquals(AppConfig.fastApiBaseUrl, AppConfig.resolveFastApiBaseUrl("not_a_url"))
        assertEquals(
            "https://api.lexiapy.py",
            AppConfig.resolveFastApiBaseUrl("https://api.lexiapy.py/")
        )

        val httpClient = AppConfig.createOkHttpClient()
        assertEquals(15_000, httpClient.connectTimeoutMillis)
        assertEquals(60_000, httpClient.readTimeoutMillis)
        assertEquals(30_000, httpClient.writeTimeoutMillis)

        val configuredClient = AppConfig.createLexiaBackendClient(
            initialOverrideUrl = "\"https://legal-backend.py/\"",
            httpClient = httpClient
        )
        assertTrue(configuredClient.isConfigured())
        assertEquals("https://legal-backend.py", configuredClient.baseUrlFlow.value)

        val fallbackClient = AppConfig.createLexiaBackendClient(
            initialOverrideUrl = "http://insecure-remote.example.com",
            httpClient = httpClient
        )
        assertEquals(AppConfig.fastApiBaseUrl, fallbackClient.baseUrlFlow.value)
    }

    @Test
    fun streamLegalChat_throwsConfigErrorWhenUnconfigured() = runTest {
        val client = LexiaBackendClient(
            initialBaseUrl = "",
            tokenProvider = { "token-1" }
        )
        var thrown: Throwable? = null
        try {
            client.streamLegalChat(BackendChatRequest(prompt = "Art. 137 CN")).toList()
        } catch (e: Throwable) {
            thrown = e
        }
        assertTrue(thrown is BackendNotConfiguredException)
    }

    @Test
    fun streamLegalChat_refreshesFirebaseTokenOn401AndParsesSseDeltas() = runTest {
        val seenAuthHeaders = mutableListOf<String>()
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            val auth = req.header("Authorization").orEmpty()
            seenAuthHeaders.add(auth)
            if (auth == "Bearer expired-token") {
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(401)
                    .message("Unauthorized")
                    .body("{\"detail\":\"expired\"}".toResponseBody("application/json".toMediaType()))
                    .build()
            } else {
                val ssePayload = buildString {
                    appendLine("data: {\"delta\":\"Art. 137 CN \",\"thinking_delta\":\"Prela\",\"model_used\":\"gemini-fastapi\"}")
                    appendLine("data: {\"delta\":\"establece la supremacía constitucional.\",\"sources\":[\"BACN · Art. 137 CN\"]}")
                    appendLine("data: [DONE]")
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", "text/event-stream")
                    .body(ssePayload.toResponseBody("text/event-stream".toMediaType()))
                    .build()
            }
        }

        val okHttp = OkHttpClient.Builder().addInterceptor(interceptor).build()
        val client = LexiaBackendClient(
            initialBaseUrl = "https://api.lexiapy.py",
            httpClient = okHttp,
            tokenProvider = { forceRefresh ->
                if (forceRefresh) "fresh-token" else "expired-token"
            }
        )

        val events = client.streamLegalChat(
            BackendChatRequest(prompt = "¿Qué dice el Art. 137 CN?")
        ).toList()

        assertEquals(listOf("Bearer expired-token", "Bearer fresh-token"), seenAuthHeaders)
        assertTrue(events.isNotEmpty())
        val last = events.last()
        assertTrue(last.isFinal)
        assertEquals("Art. 137 CN establece la supremacía constitucional.", last.accumulatedText)
        assertEquals("Prela", last.thinkingText)
        assertEquals("gemini-fastapi", last.modelUsed)
        assertTrue(last.groundingSources.contains("BACN · Art. 137 CN"))
    }

    @Test(expected = BackendAuthException::class)
    fun streamLegalChat_throwsBackendAuthExceptionOn403() = runTest {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(403)
                    .message("Forbidden")
                    .body("{\"detail\":\"Rol no autorizado\"}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val client = LexiaBackendClient(
            initialBaseUrl = "https://api.lexiapy.py",
            httpClient = okHttp,
            tokenProvider = { "valid-token" }
        )
        client.streamLegalChat(BackendChatRequest(prompt = "Consulta")).toList()
    }

    @Test
    fun pgVectorSearch_parsesBackendMatchesCorrectly() = runTest {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val body = """
                    {
                      "matches": [
                        {
                          "score": 0.93,
                          "chunk": {
                            "id": "pg_1",
                            "document_id": "cn_1992",
                            "document_title": "Constitución Nacional (pgvector)",
                            "fuero": "Constitucional",
                            "article_ref": "Art. 137",
                            "source_name": "BACN PostgreSQL",
                            "source_url": "https://www.bacn.gov.py/leyes-paraguayas",
                            "content": "La ley suprema de la República es la Constitución.",
                            "vigencia_status": "VIGENTE"
                          }
                        }
                      ]
                    }
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val client = LexiaBackendClient(
            initialBaseUrl = "https://api.lexiapy.py",
            httpClient = okHttp,
            tokenProvider = { "token" }
        )
        val matches = client.searchPgVector(query = "supremacia", fuero = "Constitucional")
        assertEquals(1, matches.size)
        assertEquals("Constitución Nacional (pgvector)", matches.first().chunk.documentTitle)
        assertEquals("Art. 137", matches.first().chunk.articleRef)
        assertEquals(0.93f, matches.first().score, 0.001f)
    }

    @Test
    fun paraguayanLawChatViewModel_configErrorThenRetry_avoidsDuplicateUserMessage() = runTest {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val json = """
                    {
                      "answer": "Conforme al Art. 137 CN, la Constitución es la ley suprema.",
                      "model_used": "fastapi-gemini",
                      "sources": ["BACN · Art. 137 CN"]
                    }
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(json.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val client = LexiaBackendClient(
            initialBaseUrl = "",
            httpClient = okHttp,
            tokenProvider = { "token" }
        )
        val vm = ParaguayanLawChatViewModel(backendClient = client)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        vm.sendMessage("¿Qué establece el Art. 137 CN?")
        awaitCondition { vm.uiState.value is ParaguayanLawChatUiState.Error }

        val errorState = vm.uiState.value as? ParaguayanLawChatUiState.Error
        assertTrue("Expected Error state, got ${vm.uiState.value}", errorState != null)
        assertTrue(errorState!!.isConfigError)
        assertEquals(1, errorState.messages.size)

        client.setBaseUrl("https://api.lexiapy.py")
        vm.retryLastMessage()
        awaitCondition { vm.uiState.value is ParaguayanLawChatUiState.Success }

        val successState = vm.uiState.value as? ParaguayanLawChatUiState.Success
        assertTrue("Expected Success state after retry, got ${vm.uiState.value}", successState != null)
        assertEquals(2, successState!!.messages.size)
        assertTrue(successState.messages[0].isFromUser)
        assertFalse(successState.messages[1].isFromUser)
        assertTrue(successState.messages[1].text.contains("Art. 137 CN"))
    }

    @Test
    fun chatViewModel_structuredOpinion_successAndClear() = runTest {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val json = """
                    {
                      "titulo": "Supremacía Constitucional",
                      "resumen_ejecutivo": "Orden jerárquico del Art. 137 CN.",
                      "normativa_aplicable": ["Art. 137 Constitución Nacional"],
                      "analisis_juridico": "Las disposiciones opuestas carecen de validez.",
                      "fuentes_oficiales": ["https://www.bacn.gov.py/leyes-paraguayas"]
                    }
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", "application/json")
                    .body(json.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val client = LexiaBackendClient(
            initialBaseUrl = "https://api.lexiapy.py",
            httpClient = okHttp,
            tokenProvider = { "token" }
        )
        val vm = ChatViewModel(backendClient = client)
        vm.sendLegalQuery("Prelación normativa en Paraguay", fuero = "Constitucional")
        awaitCondition { vm.uiState.value is ChatUiState.Success }

        val state = vm.uiState.value as? ChatUiState.Success
        assertTrue("Expected ChatUiState.Success, got ${vm.uiState.value}", state != null)
        assertEquals(2, state!!.messages.size)
        assertEquals("Supremacía Constitucional", state.messages[1].structuredAnswer?.titulo)

        vm.clearConversation()
        assertTrue(vm.uiState.value is ChatUiState.Idle)
    }

    @Test
    fun lexiaViewModel_temporaryChatViaFastApi_recordsMessagesAndUpdatesBackendUrl() = runTest {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.encodedPath
                val body = if (url.endsWith("/api/v1/rag/search")) {
                    """{"matches":[]}"""
                } else {
                    """{"answer":"Respuesta jurídica verificada desde FastAPI.","model_used":"fastapi-gemini","sources":["BACN"]}"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", "application/json")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val client = LexiaBackendClient(
            initialBaseUrl = "https://api.lexiapy.py",
            httpClient = okHttp,
            tokenProvider = { "token" }
        )
        val firestore = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        var persistedUrl = ""
        val vm = LexiaViewModel(
            firestoreRepo = LegalFirestoreRepository(firestore),
            vectorRepo = LegalVectorRepository(inMemoryDb),
            backendClient = client,
            ttsPlayer = LegalTtsPlayer(context),
            currentUserId = "test_uid",
            onPersistBackendUrl = { persistedUrl = it }
        )
        advanceUntilIdle()

        assertTrue(vm.updateBackendBaseUrl("https://legal-api.paraguay.py/").isSuccess)
        advanceUntilIdle()
        assertEquals("https://legal-api.paraguay.py", vm.backendBaseUrl.value)
        assertEquals("https://legal-api.paraguay.py", persistedUrl)

        assertTrue(vm.toggleTemporaryChat())
        vm.sendChatPrompt("Explica el amparo en Paraguay")
        awaitCondition {
            vm.streamingState.value is StreamingChatState.Idle && vm.temporaryMessages.value.size >= 2
        }

        assertTrue(vm.streamingState.value is StreamingChatState.Idle)
        assertEquals(2, vm.temporaryMessages.value.size)
        assertEquals("USER", vm.temporaryMessages.value[0].role)
        assertEquals("ASSISTANT", vm.temporaryMessages.value[1].role)
        assertTrue(vm.temporaryMessages.value[1].text.contains("FastAPI"))
    }
}

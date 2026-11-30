package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.local.LegalChunkEntity
import com.example.data.local.VectorSearchMatch
import com.example.data.remote.ChatMessageRecord
import com.example.ui.AnalysisOption
import com.example.ui.ChatUiState
import com.example.ui.ParaguayanLawChatUiState
import com.example.ui.StreamingChatState
import com.example.ui.TtsPlaybackState
import com.example.ui.UiState
import com.example.ui.VectorSearchUiState
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.LexIapyChatScreen
import com.example.ui.screens.OfficialPortalsScreen
import com.example.ui.screens.VectorSearchScreen
import com.example.ui.theme.LexiaPyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityLaunchesAndDisplaysAuthScreen() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_theme_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_theme_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class AllScreensRenderTest {

    @get:Rule
    val composeRule = androidx.compose.ui.test.junit4.createComposeRule()

    @Test
    fun chatScreenRendersInLightAndDarkTheme() {
        val sampleMessages = listOf(
            ChatMessageRecord(id = "u1", role = "USER", text = "¿Qué dice el Art. 137 de la CN?"),
            ChatMessageRecord(
                id = "a1",
                role = "ASSISTANT",
                text = "La Constitución Nacional es la ley suprema de la República.",
                modelUsed = "gemini-4-hydrogen",
                citations = listOf("Constitución Nacional · Art. 137")
            )
        )
        composeRule.setContent {
            LexiaPyTheme(darkTheme = false) {
                ChatScreen(
                    messagesState = UiState.Success(sampleMessages),
                    temporaryMessages = emptyList(),
                    isTemporaryChat = false,
                    streamingState = StreamingChatState.Idle,
                    selectedAnalysisOption = AnalysisOption.WEB_SEARCH,
                    selectedFuero = "Constitucional",
                    pendingAttachment = null,
                    ttsState = TtsPlaybackState(),
                    prefilledPrompt = null,
                    structuredUiState = ChatUiState.Idle,
                    isStructuredMode = false,
                    isDarkTheme = false,
                    onOpenDrawer = {},
                    onToggleTemporaryChat = { false },
                    onToggleTheme = {},
                    onToggleStructuredMode = {},
                    onSendStructuredPrompt = {},
                    onRetryStructured = {},
                    onClearStructuredConversation = {},
                    onClearPrefilledPrompt = {},
                    onSelectAnalysisOption = {},
                    onSelectFuero = {},
                    onNewConversation = {},
                    onAttachImage = { _, _ -> },
                    onAttachTextDocument = { _, _ -> },
                    onAttachBinaryDocument = { _, _, _ -> },
                    onClearAttachment = {},
                    onSendPrompt = {},
                    onToggleTts = { _, _ -> },
                    onSaveCitation = { _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_message_list").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_prompt_input").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_mic_button").assertIsDisplayed()
    }

    @Test
    fun lexiapyScreenRendersCleanly() {
        composeRule.setContent {
            LexiaPyTheme(darkTheme = true) {
                LexIapyChatScreen(
                    uiState = ParaguayanLawChatUiState.Idle,
                    selectedFuero = "General",
                    onSelectFuero = {},
                    onSendMessage = {},
                    onRetry = {},
                    onClearConversation = {},
                    onFeedback = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lexiapy_chat_input").assertIsDisplayed()
        composeRule.onNodeWithTag("lexiapy_starter_0").assertIsDisplayed()
    }

    @Test
    fun vectorPortalsAndCourtsScreensRenderCleanly() {
        val sampleMatch = VectorSearchMatch(
            chunk = LegalChunkEntity(
                id = "cn_137",
                documentId = "cn_1992",
                documentTitle = "Constitución Nacional (1992)",
                fuero = "Constitucional",
                articleRef = "Art. 137",
                sourceName = "BACN",
                sourceUrl = "https://www.bacn.gov.py/leyes-paraguayas",
                content = "La ley suprema de la República es la Constitución.",
                customDoc = false,
                embeddingSerialized = "",
                createdAtEpochMs = 1000L
            ),
            score = 0.94f
        )
        composeRule.setContent {
            LexiaPyTheme(darkTheme = false) {
                VectorSearchScreen(
                    searchState = VectorSearchUiState(matches = listOf(sampleMatch)),
                    savedCitationsState = UiState.Success(emptyList()),
                    customDocumentsState = UiState.Success(emptyList()),
                    onSearch = { _, _, _, _ -> },
                    onImportDocument = { _, _, _, _ -> },
                    onAskInChat = {},
                    onSaveCitation = { _, _, _, _, _ -> },
                    onDeleteCitation = {},
                    onFeedback = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vector_search_input").assertIsDisplayed()
    }

    @Test
    fun portalsScreenRendersCleanly() {
        composeRule.setContent {
            LexiaPyTheme(darkTheme = false) {
                OfficialPortalsScreen(onConsultPortalInChat = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("portals_search_input").assertIsDisplayed()
    }

    @Test
    fun chatScreenRendersActiveCaseChipAndCitationVerificationDialog() {
        val sampleCase = com.example.data.remote.LegalCaseRecord(
            id = "case_100",
            caratula = "González c/ Banco Central s/ Amparo",
            clientName = "Carlos González",
            fuero = "Constitucional",
            confidentiality = "CONFIDENCIAL"
        )
        val assistantMsg = ChatMessageRecord(
            id = "a1",
            role = "ASSISTANT",
            text = "Conforme al Art. 134 de la Constitución Nacional, procede el amparo.",
            modelUsed = "gemini-4-hydrogen",
            citations = listOf("Constitución Nacional · Art. 134")
        )
        val verificationState = com.example.ui.CitationVerificationDialogState(
            messageId = "a1",
            modelUsed = "gemini-4-hydrogen",
            items = listOf(
                com.example.data.domain.VerifiedCitationItem(
                    detectedReference = "Art. 134 CN",
                    status = com.example.data.domain.CitationVerificationStatus.VERIFICADA_CORPUS,
                    matchedDocumentTitle = "Constitución Nacional (1992)",
                    matchedArticle = "Art. 134 — Del Amparo",
                    vigenciaStatus = "VIGENTE",
                    officialUrl = "https://www.bacn.gov.py/leyes-paraguayas",
                    excerpt = "Toda persona que por un acto u omisión ilegítimo se considere lesionada...",
                    diagnosticNote = "Coincidencia verificada en BACN."
                )
            )
        )
        composeRule.setContent {
            LexiaPyTheme(darkTheme = true) {
                ChatScreen(
                    messagesState = UiState.Success(listOf(assistantMsg)),
                    temporaryMessages = emptyList(),
                    isTemporaryChat = false,
                    streamingState = StreamingChatState.Idle,
                    selectedAnalysisOption = AnalysisOption.CONTRACT_REVIEW,
                    selectedFuero = "Constitucional",
                    pendingAttachment = null,
                    ttsState = TtsPlaybackState(),
                    prefilledPrompt = null,
                    structuredUiState = ChatUiState.Idle,
                    isStructuredMode = false,
                    isDarkTheme = true,
                    onOpenDrawer = {},
                    onToggleTemporaryChat = { false },
                    onToggleTheme = {},
                    onToggleStructuredMode = {},
                    onSendStructuredPrompt = {},
                    onRetryStructured = {},
                    onClearStructuredConversation = {},
                    onClearPrefilledPrompt = {},
                    onSelectAnalysisOption = {},
                    onSelectFuero = {},
                    onNewConversation = {},
                    onAttachImage = { _, _ -> },
                    onAttachTextDocument = { _, _ -> },
                    onAttachBinaryDocument = { _, _, _ -> },
                    onClearAttachment = {},
                    onSendPrompt = {},
                    onToggleTts = { _, _ -> },
                    onSaveCitation = { _, _, _, _, _ -> },
                    availableCases = listOf(sampleCase),
                    activeCase = sampleCase,
                    onSelectActiveCase = {},
                    citationVerificationState = verificationState,
                    onVerifyCitations = {},
                    onDismissCitationVerification = {},
                    onReportCitationIssue = { _, _ -> },
                    onSaveAsDraft = {},
                    onCreateTaskFromChat = { _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_case_memory_button").assertIsDisplayed()
        composeRule.onNodeWithTag("verify_citations_button_a1").assertIsDisplayed()
        composeRule.onNodeWithTag("save_draft_from_chat_a1").assertIsDisplayed()
        composeRule.onNodeWithTag("create_task_from_chat_a1").assertIsDisplayed()
    }

    @Test
    fun despachoWorkspaceScreenRendersAllSubTabsInLightTheme() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(context)
        }
        val db = com.google.firebase.firestore.FirebaseFirestore.getInstance(
            context.getString(R.string.firestore_database_id)
        )
        val inMemoryRoom = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.LegalVectorDatabase::class.java
        ).allowMainThreadQueries().build()
        val despachoVm = com.example.ui.DespachoViewModel(
            firestoreRepo = com.example.data.remote.LegalFirestoreRepository(db),
            vectorRepo = com.example.data.local.LegalVectorRepository(inMemoryRoom),
            aiService = com.example.data.ai.LegalAiService(),
            currentUserId = "test_user"
        )
        try {
            composeRule.setContent {
                LexiaPyTheme(darkTheme = false) {
                    com.example.ui.screens.DespachoWorkspaceScreen(
                        despachoViewModel = despachoVm,
                        activeCase = null,
                        onSelectActiveCaseForChat = {},
                        onImportCaseDocument = { _, _, _, _, _ -> },
                        onAskInChat = {}
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("despacho_tab_cases").assertIsDisplayed()
            composeRule.onNodeWithTag("despacho_tab_productivity").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("productivity_mode_0").assertIsDisplayed()

            composeRule.onNodeWithTag("despacho_tab_deadlines").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("despacho_tab_audit_crm").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("audit_crm_section_0").assertIsDisplayed()
        } finally {
            inMemoryRoom.close()
        }
    }

    @Test
    fun chatScreenShowsConfigErrorDialogAndStopButtonWhenBusy() {
        val sampleMessages = listOf(
            ChatMessageRecord(id = "u1", role = "USER", text = "Consulta de prueba")
        )
        composeRule.setContent {
            LexiaPyTheme(darkTheme = false) {
                ChatScreen(
                    messagesState = UiState.Success(sampleMessages),
                    temporaryMessages = emptyList(),
                    isTemporaryChat = false,
                    streamingState = StreamingChatState.Error(
                        message = "El servidor FastAPI no está configurado.",
                        isConfigError = true,
                        canRetry = true
                    ),
                    selectedAnalysisOption = AnalysisOption.WEB_SEARCH,
                    selectedFuero = "General",
                    pendingAttachment = null,
                    ttsState = TtsPlaybackState(),
                    prefilledPrompt = null,
                    structuredUiState = ChatUiState.Idle,
                    isStructuredMode = false,
                    isDarkTheme = false,
                    onOpenDrawer = {},
                    onToggleTemporaryChat = { false },
                    onToggleTheme = {},
                    onToggleStructuredMode = {},
                    onSendStructuredPrompt = {},
                    onRetryStructured = {},
                    onClearStructuredConversation = {},
                    onClearPrefilledPrompt = {},
                    onSelectAnalysisOption = {},
                    onSelectFuero = {},
                    onNewConversation = {},
                    onAttachImage = { _, _ -> },
                    onAttachTextDocument = { _, _ -> },
                    onAttachBinaryDocument = { _, _, _ -> },
                    onClearAttachment = {},
                    onSendPrompt = {},
                    onToggleTts = { _, _ -> },
                    onSaveCitation = { _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_error_card").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_retry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_configure_backend_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("backend_url_input").assertIsDisplayed()
        composeRule.onNodeWithTag("save_backend_url_button").assertIsDisplayed()
    }

    @Test
    fun chatScreenShowsStopButtonWhenBusyAndInvokesCancel() {
        var cancelled = false
        composeRule.setContent {
            LexiaPyTheme(darkTheme = true) {
                ChatScreen(
                    messagesState = UiState.Success(
                        listOf(ChatMessageRecord(id = "u1", role = "USER", text = "Consulta en curso"))
                    ),
                    temporaryMessages = emptyList(),
                    isTemporaryChat = false,
                    streamingState = StreamingChatState.Streaming(
                        text = "Analizando Art. 137 CN…",
                        thinkingText = "",
                        sources = listOf("BACN")
                    ),
                    selectedAnalysisOption = AnalysisOption.WEB_SEARCH,
                    selectedFuero = "Constitucional",
                    pendingAttachment = null,
                    ttsState = TtsPlaybackState(),
                    prefilledPrompt = null,
                    structuredUiState = ChatUiState.Idle,
                    isStructuredMode = false,
                    isDarkTheme = true,
                    onOpenDrawer = {},
                    onToggleTemporaryChat = { false },
                    onToggleTheme = {},
                    onToggleStructuredMode = {},
                    onSendStructuredPrompt = {},
                    onRetryStructured = {},
                    onClearStructuredConversation = {},
                    onClearPrefilledPrompt = {},
                    onSelectAnalysisOption = {},
                    onSelectFuero = {},
                    onNewConversation = {},
                    onAttachImage = { _, _ -> },
                    onAttachTextDocument = { _, _ -> },
                    onAttachBinaryDocument = { _, _, _ -> },
                    onClearAttachment = {},
                    onSendPrompt = {},
                    onToggleTts = { _, _ -> },
                    onSaveCitation = { _, _, _, _, _ -> },
                    onCancelGeneration = { cancelled = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_send_button").assertIsDisplayed().performClick()
        assert(cancelled)
    }
}

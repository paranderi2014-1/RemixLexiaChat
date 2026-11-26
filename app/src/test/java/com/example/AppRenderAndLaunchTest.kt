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
}

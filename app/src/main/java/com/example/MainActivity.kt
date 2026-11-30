package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.config.AppConfig
import com.example.data.ai.LegalAiService
import com.example.data.ai.LegalTtsPlayer
import com.example.data.local.LegalVectorDatabase
import com.example.data.local.LegalVectorRepository
import com.example.data.preferences.ThemePreferences
import com.example.data.remote.ConversationRecord
import com.example.data.remote.LegalFirestoreRepository
import com.example.data.remote.authStateFlow
import com.example.data.remote.configureAppCheck
import com.example.data.remote.signOutUser
import com.example.ui.ChatViewModel
import com.example.ui.DespachoViewModel
import com.example.ui.LexiaViewModel
import com.example.ui.ParaguayanLawChatViewModel
import com.example.ui.UiState
import com.example.ui.components.CsjBackdropContainer
import com.example.ui.components.LexiaMonogramBadge
import com.example.ui.components.ThemeTogglePill
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BackendUrlConfigDialog
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DespachoWorkspaceScreen
import com.example.ui.screens.LexIapyChatScreen
import com.example.ui.screens.OfficialPortalsScreen
import com.example.ui.screens.VectorSearchScreen
import com.example.ui.theme.LexiaPyTheme
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.SourceSans3FontFamily
import com.example.ui.theme.lexiaColors
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class LexiaTab(
    val labelRes: Int,
    val shortLabel: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CHAT(R.string.nav_chat, "Consulta", Icons.Filled.Forum, Icons.Outlined.Forum, "nav_tab_chat"),
    LEXIAPY(R.string.nav_lexiapy, "LexIAPY", Icons.Filled.Balance, Icons.Outlined.Balance, "nav_tab_lexiapy"),
    VECTOR(R.string.nav_vector, "Índice", Icons.Filled.ManageSearch, Icons.Outlined.ManageSearch, "nav_tab_vector"),
    CASES(R.string.nav_cases, "Despacho", Icons.Filled.FolderShared, Icons.Outlined.FolderShared, "nav_tab_cases"),
    PORTALS(R.string.nav_sources, "Portales", Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_tab_portals")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Obligatorio: App Check antes de Compose UI, ViewModels o llamadas Firebase
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        val themePrefs = ThemePreferences(applicationContext)

        setContent {
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme by themePrefs.observeDarkTheme(systemDark)
                .collectAsStateWithLifecycle(initialValue = systemDark)
            val scope = rememberCoroutineScope()

            LexiaPyTheme(darkTheme = isDarkTheme) {
                LexiaAppRoot(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = {
                        scope.launch {
                            themePrefs.setDarkTheme(!isDarkTheme)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun LexiaAppRoot(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            onAuthSuccess = { /* AuthStateListener actualiza currentUser automáticamente */ }
        )
    } else {
        key(user.uid) {
            LexiaAuthenticatedShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: user.email.orEmpty(),
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme
            )
        }
    }
}

@Composable
private fun LexiaAuthenticatedShell(
    currentUserId: String,
    userDisplayName: String,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val extra = MaterialTheme.lexiaColors

    val themePrefs = remember(context) { ThemePreferences(context.applicationContext) }
    val fastApiBaseUrl by themePrefs.observeFastApiBaseUrl(AppConfig.fastApiBaseUrl)
        .collectAsStateWithLifecycle(initialValue = AppConfig.fastApiBaseUrl)
    val backendClient = remember(currentUserId) {
        AppConfig.createLexiaBackendClient(initialOverrideUrl = fastApiBaseUrl)
    }
    LaunchedEffect(fastApiBaseUrl) {
        backendClient.setBaseUrl(AppConfig.resolveFastApiBaseUrl(fastApiBaseUrl))
    }

    val viewModel: LexiaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LexiaViewModel(
                    firestoreRepo = LegalFirestoreRepository(db),
                    vectorRepo = LegalVectorRepository(LegalVectorDatabase.getInstance(app)),
                    backendClient = backendClient,
                    ttsPlayer = LegalTtsPlayer(app),
                    currentUserId = currentUserId,
                    onPersistBackendUrl = { url -> themePrefs.setFastApiBaseUrl(url) }
                )
            }
        }
    )

    val despachoViewModel: DespachoViewModel = viewModel(
        key = "despacho_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                DespachoViewModel(
                    firestoreRepo = LegalFirestoreRepository(db),
                    vectorRepo = LegalVectorRepository(LegalVectorDatabase.getInstance(app)),
                    aiService = LegalAiService(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val chatViewModel: ChatViewModel = viewModel(
        key = "structured_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ChatViewModel(
                    backendClient = backendClient,
                    firestoreRepo = LegalFirestoreRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )
    val structuredUiState by chatViewModel.uiState.collectAsStateWithLifecycle()

    val paraguayanLawChatViewModel: ParaguayanLawChatViewModel = viewModel(
        key = "lexiapy_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ParaguayanLawChatViewModel(
                    backendClient = backendClient,
                    firestoreRepo = LegalFirestoreRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )
    val lexIapyChatState by paraguayanLawChatViewModel.uiState.collectAsStateWithLifecycle()
    val lexIapySelectedFuero by paraguayanLawChatViewModel.selectedFuero.collectAsStateWithLifecycle()
    val lexIapyConversationsState by paraguayanLawChatViewModel.conversationsState.collectAsStateWithLifecycle()
    val lexIapyActiveConvId by paraguayanLawChatViewModel.activeConversationId.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(LexiaTab.CHAT) }
    var isStructuredMode by rememberSaveable { mutableStateOf(false) }
    var prefilledChatPrompt by rememberSaveable { mutableStateOf<String?>(null) }
    var showBackendDialog by rememberSaveable { mutableStateOf(false) }

    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val filteredConversationsState by viewModel.filteredConversationsState.collectAsStateWithLifecycle()
    val conversationSearchQuery by viewModel.conversationSearchQuery.collectAsStateWithLifecycle()
    val backendBaseUrl by viewModel.backendBaseUrl.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val casesState by viewModel.casesState.collectAsStateWithLifecycle()
    val activeCase by viewModel.selectedCase.collectAsStateWithLifecycle()
    val citationVerificationState by viewModel.citationVerificationState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val temporaryMessages by viewModel.temporaryMessages.collectAsStateWithLifecycle()
    val isTemporaryChat by viewModel.isTemporaryChat.collectAsStateWithLifecycle()
    val selectedAnalysisOption by viewModel.selectedAnalysisOption.collectAsStateWithLifecycle()
    val selectedFuero by viewModel.selectedFuero.collectAsStateWithLifecycle()
    val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    val savedCitationsState by viewModel.savedCitationsState.collectAsStateWithLifecycle()
    val customDocumentsState by viewModel.customDocumentsState.collectAsStateWithLifecycle()
    val streamingState by viewModel.streamingState.collectAsStateWithLifecycle()
    val vectorSearchState by viewModel.vectorSearchState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val despachoFeedback by despachoViewModel.despachoFeedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }
    LaunchedEffect(despachoFeedback) {
        val msg = despachoFeedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            despachoViewModel.clearFeedback()
        }
    }

    // BackHandler en pestañas secundarias para volver a la pantalla principal de Consulta
    BackHandler(enabled = currentTab != LexiaTab.CHAT) {
        currentTab = LexiaTab.CHAT
    }

    val openDrawer: () -> Unit = {
        scope.launch { drawerState.open() }
    }

    val allConversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val filteredConversations = (filteredConversationsState as? UiState.Success)?.data.orEmpty()
    val lexIapyConversations = (lexIapyConversationsState as? UiState.Success)?.data.orEmpty()

    val signOutAction: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = { viewModel.stopAllAudio() }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = extra.sidebarBg,
                drawerContentColor = extra.sidebarText,
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.widthIn(max = 312.dp)
            ) {
                SidebarContent(
                    currentTab = currentTab,
                    userDisplayName = userDisplayName,
                    isDarkTheme = isDarkTheme,
                    conversations = filteredConversations,
                    totalConversationCount = allConversations.size,
                    searchQuery = conversationSearchQuery,
                    onSearchQueryChange = viewModel::setConversationSearchQuery,
                    activeConversationId = activeConversationId,
                    isTemporaryChat = isTemporaryChat,
                    isStructuredMode = isStructuredMode,
                    backendBaseUrl = backendBaseUrl,
                    onSelectTab = { tab ->
                        currentTab = tab
                        scope.launch { drawerState.close() }
                    },
                    onToggleTheme = onToggleTheme,
                    onNewConversation = {
                        isStructuredMode = false
                        viewModel.startNewConversation()
                        currentTab = LexiaTab.CHAT
                        scope.launch { drawerState.close() }
                    },
                    onSelectConversation = { conv ->
                        isStructuredMode = false
                        viewModel.selectConversation(conv)
                        currentTab = LexiaTab.CHAT
                        scope.launch { drawerState.close() }
                    },
                    onRenameConversation = viewModel::renameConversation,
                    onDeleteConversation = viewModel::deleteConversation,
                    onOpenBackendConfig = {
                        scope.launch { drawerState.close() }
                        showBackendDialog = true
                    },
                    onSignOut = signOutAction,
                    showHistoryInline = true
                )
            }
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(extra.ivory)
        ) {
            val isDesktop = maxWidth >= 840.dp

            val screenContent: @Composable (Modifier) -> Unit = { contentModifier ->
                Box(modifier = contentModifier) {
                    when (currentTab) {
                        LexiaTab.CHAT -> {
                            val availableCases = (casesState as? UiState.Success)?.data.orEmpty()
                            ChatScreen(
                                messagesState = messagesState,
                                temporaryMessages = temporaryMessages,
                                isTemporaryChat = isTemporaryChat,
                                streamingState = streamingState,
                                selectedAnalysisOption = selectedAnalysisOption,
                                selectedFuero = selectedFuero,
                                pendingAttachment = pendingAttachment,
                                ttsState = ttsState,
                                prefilledPrompt = prefilledChatPrompt,
                                structuredUiState = structuredUiState,
                                isStructuredMode = isStructuredMode,
                                isDarkTheme = isDarkTheme,
                                onOpenDrawer = openDrawer,
                                onToggleTemporaryChat = viewModel::toggleTemporaryChat,
                                onToggleTheme = onToggleTheme,
                                onToggleStructuredMode = { isStructuredMode = it },
                                onSendStructuredPrompt = { prompt ->
                                    chatViewModel.sendLegalQuery(prompt, selectedFuero)
                                },
                                onRetryStructured = {
                                    chatViewModel.retryLastQuery(selectedFuero)
                                },
                                onClearStructuredConversation = {
                                    chatViewModel.clearConversation()
                                },
                                onClearPrefilledPrompt = { prefilledChatPrompt = null },
                                onSelectAnalysisOption = viewModel::selectAnalysisOption,
                                onSelectFuero = viewModel::setFuero,
                                onNewConversation = viewModel::startNewConversation,
                                onAttachImage = viewModel::attachImage,
                                onAttachTextDocument = viewModel::attachTextDocument,
                                onAttachBinaryDocument = viewModel::attachBinaryDocument,
                                onClearAttachment = viewModel::clearAttachment,
                                onSendPrompt = viewModel::sendChatPrompt,
                                onToggleTts = viewModel::toggleSpeechForMessage,
                                onSaveCitation = { title, fuero, srcName, srcUrl, excerpt ->
                                    viewModel.saveCitation(title, fuero, srcName, srcUrl, excerpt)
                                },
                                availableCases = availableCases,
                                activeCase = activeCase,
                                onSelectActiveCase = viewModel::selectActiveCase,
                                citationVerificationState = citationVerificationState,
                                onVerifyCitations = viewModel::verifyMessageCitations,
                                onDismissCitationVerification = viewModel::dismissCitationVerification,
                                onReportCitationIssue = viewModel::reportCitationIssue,
                                onSaveAsDraft = viewModel::saveMessageAsDraft,
                                onCreateTaskFromChat = viewModel::createTaskFromChat,
                                backendBaseUrl = backendBaseUrl,
                                onConfigureBackendUrl = viewModel::updateBackendBaseUrl,
                                onCancelGeneration = viewModel::cancelActiveChatQuery,
                                onRetryLastPrompt = viewModel::retryLastFailedPrompt,
                                onDismissError = viewModel::clearStreamingError,
                                onCancelStructured = chatViewModel::cancelQuery
                            )
                        }

                        LexiaTab.LEXIAPY -> {
                            LexIapyChatScreen(
                                uiState = lexIapyChatState,
                                selectedFuero = lexIapySelectedFuero,
                                onSelectFuero = paraguayanLawChatViewModel::selectFuero,
                                onSendMessage = paraguayanLawChatViewModel::sendMessage,
                                onRetry = paraguayanLawChatViewModel::retryLastMessage,
                                onClearConversation = paraguayanLawChatViewModel::clearConversation,
                                onFeedback = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                backendBaseUrl = backendBaseUrl,
                                conversations = lexIapyConversations,
                                activeConversationId = lexIapyActiveConvId,
                                onSelectConversation = paraguayanLawChatViewModel::selectConversation,
                                onRenameConversation = paraguayanLawChatViewModel::renameConversation,
                                onDeleteConversation = paraguayanLawChatViewModel::deleteConversation,
                                onCancelQuery = paraguayanLawChatViewModel::cancelActiveQuery,
                                onOpenBackendConfig = { showBackendDialog = true }
                            )
                        }

                        LexiaTab.VECTOR -> {
                            VectorSearchScreen(
                                searchState = vectorSearchState,
                                savedCitationsState = savedCitationsState,
                                customDocumentsState = customDocumentsState,
                                onSearch = viewModel::searchVectorDatabase,
                                onImportDocument = viewModel::indexCustomDocument,
                                onAskInChat = { prompt ->
                                    prefilledChatPrompt = prompt
                                    currentTab = LexiaTab.CHAT
                                },
                                onSaveCitation = { title, fuero, srcName, srcUrl, excerpt ->
                                    viewModel.saveCitation(title, fuero, srcName, srcUrl, excerpt)
                                },
                                onDeleteCitation = viewModel::deleteCitation,
                                onFeedback = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onSearchWithFilters = viewModel::searchVectorDatabase,
                                onDeleteCustomDocument = viewModel::deleteCustomDocument
                            )
                        }

                        LexiaTab.CASES -> {
                            DespachoWorkspaceScreen(
                                despachoViewModel = despachoViewModel,
                                activeCase = activeCase,
                                onSelectActiveCaseForChat = { caseId ->
                                    viewModel.selectActiveCase(caseId)
                                },
                                onImportCaseDocument = { title, fuero, rawText, caseId, confidentiality ->
                                    viewModel.indexCustomDocument(
                                        title = title,
                                        fuero = fuero,
                                        rawText = rawText,
                                        sourceType = "IMPORTADO",
                                        caseId = caseId,
                                        confidentiality = confidentiality
                                    )
                                },
                                onAskInChat = { prompt ->
                                    prefilledChatPrompt = prompt
                                    currentTab = LexiaTab.CHAT
                                }
                            )
                        }

                        LexiaTab.PORTALS -> {
                            OfficialPortalsScreen(
                                onConsultPortalInChat = { prompt ->
                                    prefilledChatPrompt = prompt
                                    currentTab = LexiaTab.CHAT
                                }
                            )
                        }
                    }
                }
            }

            if (isDesktop) {
                // Diseño escritorio/tablet fiel al HTML: <aside class="w-[288px]"> + fondo CSJ
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 1500.dp)
                            .fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .width(288.dp)
                                .fillMaxHeight()
                                .background(extra.sidebarBg)
                        ) {
                            SidebarContent(
                                currentTab = currentTab,
                                userDisplayName = userDisplayName,
                                isDarkTheme = isDarkTheme,
                                conversations = filteredConversations,
                                totalConversationCount = allConversations.size,
                                searchQuery = conversationSearchQuery,
                                onSearchQueryChange = viewModel::setConversationSearchQuery,
                                activeConversationId = activeConversationId,
                                isTemporaryChat = isTemporaryChat,
                                isStructuredMode = isStructuredMode,
                                backendBaseUrl = backendBaseUrl,
                                onSelectTab = { currentTab = it },
                                onToggleTheme = onToggleTheme,
                                onNewConversation = {
                                    isStructuredMode = false
                                    viewModel.startNewConversation()
                                    currentTab = LexiaTab.CHAT
                                },
                                onSelectConversation = { conv ->
                                    isStructuredMode = false
                                    viewModel.selectConversation(conv)
                                    currentTab = LexiaTab.CHAT
                                },
                                onRenameConversation = viewModel::renameConversation,
                                onDeleteConversation = viewModel::deleteConversation,
                                onOpenBackendConfig = { showBackendDialog = true },
                                onSignOut = signOutAction,
                                showHistoryInline = false,
                                onOpenHistoryDrawer = openDrawer
                            )
                        }

                        CsjBackdropContainer(
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                            ) {
                                screenContent(Modifier.fillMaxSize())
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(16.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Diseño móvil fiel al HTML: <header> compacto + fondo CSJ + <nav> inferior fijo
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        MobileTopHeader(
                            isDarkTheme = isDarkTheme,
                            onOpenDrawer = openDrawer,
                            onToggleTheme = onToggleTheme
                        )
                    },
                    bottomBar = {
                        MobileBottomNavBar(
                            currentTab = currentTab,
                            onSelectTab = { currentTab = it }
                        )
                    }
                ) { innerPadding ->
                    CsjBackdropContainer(
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        screenContent(
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding)
                        )
                    }
                }
            }
        }
    }

    if (showBackendDialog) {
        BackendUrlConfigDialog(
            currentUrl = backendBaseUrl,
            onDismiss = { showBackendDialog = false },
            onSave = { candidate ->
                val result = viewModel.updateBackendBaseUrl(candidate)
                if (result.isSuccess) {
                    showBackendDialog = false
                }
                result
            }
        )
    }
}

@Composable
private fun SidebarContent(
    currentTab: LexiaTab,
    userDisplayName: String,
    isDarkTheme: Boolean,
    conversations: List<ConversationRecord>,
    totalConversationCount: Int,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    activeConversationId: String?,
    isTemporaryChat: Boolean,
    isStructuredMode: Boolean,
    backendBaseUrl: String,
    onSelectTab: (LexiaTab) -> Unit,
    onToggleTheme: () -> Unit,
    onNewConversation: () -> Unit,
    onSelectConversation: (ConversationRecord) -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onOpenBackendConfig: () -> Unit,
    onSignOut: () -> Unit,
    showHistoryInline: Boolean,
    onOpenHistoryDrawer: (() -> Unit)? = null
) {
    val extra = MaterialTheme.lexiaColors
    var renameTarget by remember { mutableStateOf<ConversationRecord?>(null) }
    var deleteTarget by remember { mutableStateOf<ConversationRecord?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Bloque de marca fiel al HTML (monograma L + LexIAPY + PARAGUAY · DERECHO)
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LexiaMonogramBadge(size = 44.dp, cornerRadius = 10.dp, fontSize = 22.sp)
                Column {
                    Text(
                        text = "LexIAPY",
                        style = TextStyle(
                            fontFamily = LibreBaskervilleFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            lineHeight = 26.sp
                        ),
                        color = Color.White
                    )
                    Text(
                        text = "PARAGUAY · DERECHO",
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.8.sp
                        ),
                        color = extra.sidebarMuted,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }

            Text(
                text = "Chat jurídico con citas y control de fuentes",
                style = TextStyle(
                    fontFamily = SourceSans3FontFamily,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                ),
                color = extra.sidebarDim,
                modifier = Modifier.padding(top = 16.dp)
            )
        }

        // Navegación principal
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            LexiaTab.entries.forEach { tab ->
                val selected = currentTab == tab
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) extra.chipActiveBg else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelectTab(tab) }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag(tab.testTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = null,
                        tint = if (selected) extra.chipActiveText else extra.sidebarText,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = tab.shortLabel,
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        ),
                        color = if (selected) extra.chipActiveText else extra.sidebarText,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(extra.bronze)
                        )
                    }
                }
            }

            // Botón de modo oscuro/claro en el sidebar (idéntico al HTML Ui("sidebar"))
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(extra.sidebarToggleBg)
                    .border(1.dp, extra.sidebarToggleBorder, RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onToggleTheme)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .testTag("theme_toggle_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = null,
                    tint = extra.sidebarToggleText,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isDarkTheme) "Modo claro" else "Modo oscuro",
                    style = TextStyle(
                        fontFamily = SourceSans3FontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    color = extra.sidebarToggleText
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Acción Nueva consulta
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onNewConversation)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("new_conversation_chip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddComment,
                    contentDescription = null,
                    tint = extra.bronzeSoft,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.chat_new_thread),
                    style = TextStyle(
                        fontFamily = SourceSans3FontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    ),
                    color = extra.sidebarText
                )
            }

            // Configuración de backend FastAPI
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onOpenBackendConfig)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("sidebar_backend_config_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudQueue,
                    contentDescription = null,
                    tint = if (backendBaseUrl.isBlank()) extra.sidebarMuted else extra.bronzeSoft,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (backendBaseUrl.isBlank()) "FastAPI (sin configurar)" else "FastAPI conectado",
                    style = TextStyle(
                        fontFamily = SourceSans3FontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    ),
                    color = extra.sidebarText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!showHistoryInline && onOpenHistoryDrawer != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onOpenHistoryDrawer)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("desktop_history_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = extra.sidebarMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Historial ($totalConversationCount)",
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = extra.sidebarText
                    )
                }
            }
        }

        if (showHistoryInline && totalConversationCount > 0) {
            HorizontalDivider(
                color = extra.sidebarCardBorder,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            Text(
                text = "CONSULTAS RECIENTES ($totalConversationCount)",
                style = TextStyle(
                    fontFamily = SourceSans3FontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp
                ),
                color = extra.sidebarSubtle,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Filtrar historial…",
                        style = MaterialTheme.typography.bodySmall,
                        color = extra.sidebarMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = extra.sidebarMuted,
                        modifier = Modifier.size(16.dp)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = extra.sidebarCardBg,
                    unfocusedContainerColor = extra.sidebarCardBg,
                    focusedBorderColor = extra.bronzeSoft,
                    unfocusedBorderColor = extra.sidebarCardBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = extra.sidebarText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .testTag("history_search_input")
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                items(conversations, key = { it.id }) { conv ->
                    val isSelected = !isTemporaryChat &&
                        !isStructuredMode &&
                        currentTab == LexiaTab.CHAT &&
                        conv.id == activeConversationId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) extra.sidebarCardBg else Color.Transparent)
                            .clickable { onSelectConversation(conv) }
                            .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("conversation_chip_${conv.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = if (isSelected) extra.bronzeSoft else extra.sidebarMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = conv.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) Color.White else extra.sidebarText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            var rowMenuExpanded by remember(conv.id) { mutableStateOf(false) }
                            IconButton(
                                onClick = { rowMenuExpanded = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("conversation_more_${conv.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = stringResource(R.string.chat_more_options),
                                    tint = extra.sidebarMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = rowMenuExpanded,
                                onDismissRequest = { rowMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_rename_conversation)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Edit, contentDescription = null)
                                    },
                                    onClick = {
                                        rowMenuExpanded = false
                                        renameTarget = conv
                                    },
                                    modifier = Modifier.testTag("rename_conv_${conv.id}")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_delete_conversation)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = extra.errorText)
                                    },
                                    onClick = {
                                        rowMenuExpanded = false
                                        deleteTarget = conv
                                    },
                                    modifier = Modifier.testTag("delete_conv_${conv.id}")
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        // Tarjeta inferior "Orientación académica." + usuario / cerrar sesión
        Column(
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = extra.sidebarCardBg,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, extra.sidebarCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = extra.bronzeSoft,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Orientación académica.",
                            style = TextStyle(
                                fontFamily = SourceSans3FontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            color = extra.bronzeSoft
                        )
                    }
                    Text(
                        text = "No es patrocinio. Verificá siempre la fuente original antes de usar una cita.",
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        ),
                        color = extra.sidebarMuted,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Corpus controlado · Fuentes oficiales",
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontSize = 11.sp
                        ),
                        color = extra.sidebarSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (userDisplayName.isNotBlank()) {
                        Text(
                            text = userDisplayName,
                            style = TextStyle(
                                fontFamily = SourceSans3FontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            ),
                            color = extra.sidebarDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = stringResource(R.string.sign_out),
                        tint = extra.sidebarText,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }

    renameTarget?.let { target ->
        var editedTitle by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = extra.paper,
            titleContentColor = extra.text,
            textContentColor = extra.text,
            title = { Text(stringResource(R.string.chat_rename_conversation)) },
            text = {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    label = { Text("Título") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameConversation(target.id, editedTitle)
                        renameTarget = null
                    },
                    enabled = editedTitle.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze)
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancelar", color = extra.muted)
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = extra.paper,
            titleContentColor = extra.text,
            textContentColor = extra.text,
            title = { Text(stringResource(R.string.chat_delete_conversation)) },
            text = {
                Text("¿Deseas eliminar \"${target.title}\" y todos sus mensajes guardados?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteConversation(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extra.errorText, contentColor = Color.White)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancelar", color = extra.muted)
                }
            }
        )
    }
}

@Composable
private fun MobileTopHeader(
    isDarkTheme: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(extra.paper)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("chat_hamburger_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.chat_menu_open),
                    tint = extra.text
                )
            }

            LexiaMonogramBadge(size = 40.dp, cornerRadius = 8.dp, fontSize = 19.sp)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LexIAPY",
                    style = TextStyle(
                        fontFamily = LibreBaskervilleFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        lineHeight = 20.sp
                    ),
                    color = extra.text
                )
                Text(
                    text = "Chat jurídico con citas y control de fuentes",
                    style = TextStyle(
                        fontFamily = SourceSans3FontFamily,
                        fontSize = 11.sp
                    ),
                    color = extra.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            ThemeTogglePill(
                isDarkTheme = isDarkTheme,
                onToggle = onToggleTheme,
                modifier = Modifier.testTag("secondary_theme_toggle_button")
            )
        }
        HorizontalDivider(color = extra.line, thickness = 1.dp)
    }
}

@Composable
private fun MobileBottomNavBar(
    currentTab: LexiaTab,
    onSelectTab: (LexiaTab) -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(extra.paper)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = extra.line, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LexiaTab.entries.forEach { tab ->
                val selected = currentTab == tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Tab) { onSelectTab(tab) }
                        .padding(vertical = 6.dp)
                        .testTag(tab.testTag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = null,
                        tint = if (selected) extra.bronze else extra.muted,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = tab.shortLabel,
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = if (selected) extra.bronze else extra.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (selected) extra.bronze else Color.Transparent)
                    )
                }
            }
        }
    }
}

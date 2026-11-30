package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.HistoryToggleOff
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.catalog.ParaguayLegalCatalog
import com.example.data.domain.CitationVerificationStatus
import com.example.data.domain.VerifiedCitationItem
import com.example.data.remote.ChatMessageRecord
import com.example.data.remote.LegalCaseRecord
import com.example.ui.AnalysisOption
import com.example.ui.ChatUiState
import com.example.ui.CitationVerificationDialogState
import com.example.ui.PendingAttachment
import com.example.ui.StreamingChatState
import com.example.ui.TtsPlaybackState
import com.example.ui.UiState
import com.example.ui.components.FueroPillRow
import com.example.ui.components.SectionHeaderBlock
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.MicCircleBlack
import com.example.ui.theme.OnMicCircleBlack
import com.example.ui.theme.SourceSans3FontFamily
import com.example.ui.theme.lexiaColors
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatScreen(
    messagesState: UiState<List<ChatMessageRecord>>,
    temporaryMessages: List<ChatMessageRecord>,
    isTemporaryChat: Boolean,
    streamingState: StreamingChatState,
    selectedAnalysisOption: AnalysisOption,
    selectedFuero: String,
    pendingAttachment: PendingAttachment?,
    ttsState: TtsPlaybackState,
    prefilledPrompt: String?,
    structuredUiState: ChatUiState,
    isStructuredMode: Boolean,
    isDarkTheme: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleTemporaryChat: () -> Boolean,
    onToggleTheme: () -> Unit,
    onToggleStructuredMode: (Boolean) -> Unit,
    onSendStructuredPrompt: (String) -> Unit,
    onRetryStructured: () -> Unit,
    onClearStructuredConversation: () -> Unit,
    onClearPrefilledPrompt: () -> Unit,
    onSelectAnalysisOption: (AnalysisOption) -> Unit,
    onSelectFuero: (String) -> Unit,
    onNewConversation: () -> Unit,
    onAttachImage: (String, android.graphics.Bitmap) -> Unit,
    onAttachTextDocument: (String, String) -> Unit,
    onAttachBinaryDocument: (String, ByteArray, String) -> Unit,
    onClearAttachment: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onToggleTts: (String, String) -> Unit,
    onSaveCitation: (title: String, fuero: String, sourceName: String, sourceUrl: String, excerpt: String) -> Unit,
    availableCases: List<LegalCaseRecord> = emptyList(),
    activeCase: LegalCaseRecord? = null,
    onSelectActiveCase: (String?) -> Unit = {},
    citationVerificationState: CitationVerificationDialogState? = null,
    onVerifyCitations: (ChatMessageRecord) -> Unit = {},
    onDismissCitationVerification: () -> Unit = {},
    onReportCitationIssue: (VerifiedCitationItem, String) -> Unit = { _, _ -> },
    onSaveAsDraft: (ChatMessageRecord) -> Unit = {},
    onCreateTaskFromChat: (title: String, days: Int, fuero: String, ruleName: String) -> Unit = { _, _, _, _ -> },
    backendBaseUrl: String = "",
    onConfigureBackendUrl: (String) -> Result<Unit> = { Result.success(Unit) },
    onCancelGeneration: () -> Unit = {},
    onRetryLastPrompt: () -> Unit = {},
    onDismissError: () -> Unit = {},
    onCancelStructured: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val extra = MaterialTheme.lexiaColors

    var inputText by rememberSaveable { mutableStateOf("") }
    var temporaryHint by remember { mutableStateOf<String?>(null) }

    var attachMenuExpanded by remember { mutableStateOf(false) }
    var analyzeMenuExpanded by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var fueroSubmenuExpanded by remember { mutableStateOf(false) }
    var caseSelectorExpanded by remember { mutableStateOf(false) }
    var taskDialogSeed by remember { mutableStateOf<String?>(null) }
    var showBackendConfigDialog by rememberSaveable { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val showTemporaryHint: (String) -> Unit = { hint ->
        temporaryHint = hint
    }

    LaunchedEffect(temporaryHint) {
        if (temporaryHint != null) {
            delay(2800L)
            temporaryHint = null
        }
    }

    LaunchedEffect(prefilledPrompt) {
        if (!prefilledPrompt.isNullOrBlank()) {
            inputText = prefilledPrompt
            onClearPrefilledPrompt()
        }
    }

    // Selector de imagen desde el dispositivo (Photo Picker sin permisos)
    val deviceImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val fileName = resolveFileName(context, uri) ?: "Imagen del dispositivo"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                val bitmap = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                if (bitmap != null) {
                    onAttachImage(fileName, bitmap)
                    showTemporaryHint("Imagen adjuntada desde el dispositivo: $fileName")
                } else {
                    showTemporaryHint("No se pudo decodificar la imagen seleccionada.")
                }
            } catch (e: Exception) {
                showTemporaryHint("Error al leer imagen: ${e.localizedMessage ?: "desconocido"}")
            }
        }
    }

    // Selector de archivos desde el almacenamiento (SAF sin permisos)
    val storageDocumentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val fileName = resolveFileName(context, uri) ?: "Documento del almacenamiento"
                val mimeType = context.contentResolver.getType(uri).orEmpty()
                if (mimeType.startsWith("image/")) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    val bitmap = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    if (bitmap != null) {
                        onAttachImage(fileName, bitmap)
                        showTemporaryHint("Imagen adjuntada: $fileName")
                    }
                } else if (mimeType == "application/pdf") {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.size <= 18 * 1024 * 1024) {
                        onAttachBinaryDocument(fileName, bytes, "application/pdf")
                        showTemporaryHint("PDF adjuntado desde el almacenamiento: $fileName")
                    } else {
                        showTemporaryHint("El PDF supera el límite de 18 MB.")
                    }
                } else {
                    val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                        BufferedReader(InputStreamReader(stream)).readText()
                    }.orEmpty()
                    if (text.isNotBlank()) {
                        onAttachTextDocument(fileName, text)
                        showTemporaryHint("Documento adjuntado: $fileName")
                    } else {
                        showTemporaryHint("El archivo seleccionado no contiene texto legible.")
                    }
                }
            } catch (e: Exception) {
                showTemporaryHint("No se pudo abrir el archivo: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    // Dictado por voz del sistema
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
                showTemporaryHint("Texto dictado agregado a la consulta.")
            }
        }
    }

    val displayedMessages = if (isTemporaryChat) {
        temporaryMessages
    } else {
        (messagesState as? UiState.Success)?.data.orEmpty()
    }

    val streamingTextPreview = (streamingState as? StreamingChatState.Streaming)?.text.orEmpty()

    LaunchedEffect(displayedMessages.size, streamingState, streamingTextPreview) {
        val extraItem = if (streamingState !is StreamingChatState.Idle) 1 else 0
        val total = displayedMessages.size + extraItem
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val isBusy = if (isStructuredMode) {
        structuredUiState is ChatUiState.Loading
    } else {
        streamingState is StreamingChatState.Preparing || streamingState is StreamingChatState.Streaming
    }

    val sendCurrentPrompt = {
        if (!isBusy && (inputText.isNotBlank() || pendingAttachment != null)) {
            val toSend = inputText
            inputText = ""
            if (isStructuredMode) {
                onSendStructuredPrompt(toSend)
            } else {
                onSendPrompt(toSend)
            }
        }
    }

    val fueroOptions = remember {
        listOf("General") + ParaguayLegalCatalog.fueros.filter { it != "Todos" }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        val isWide = maxWidth >= 640.dp
        val horizontalPad = if (isWide) 28.dp else 12.dp
        val verticalPad = if (isWide) 20.dp else 10.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPad, vertical = verticalPad),
            verticalArrangement = Arrangement.spacedBy(if (isWide) 14.dp else 10.dp)
        ) {
            // Encabezado fiel al HTML ("CONSULTA" + "¿Qué querés consultar hoy?" + acciones)
            SectionHeaderBlock(
                eyebrow = "Consulta",
                title = "¿Qué querés consultar hoy?",
                subtitle = if (isWide) {
                    "Formulá tu pregunta. LexIAPY responde con fragmentos del índice y la fuente de cada afirmación."
                } else {
                    ""
                },
                compactTitle = !isWide,
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Botón Chat temporal (estilo pill del HTML)
                        Surface(
                            color = if (isTemporaryChat) extra.chipActiveBg else extra.paper,
                            shape = CircleShape,
                            border = if (isTemporaryChat) null else BorderStroke(1.dp, extra.line),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    val active = onToggleTemporaryChat()
                                    showTemporaryHint(
                                        if (active) {
                                            "Chat temporal activado: esta sesión no se guardará en el historial."
                                        } else {
                                            "Chat temporal desactivado: historial sincronizado activo."
                                        }
                                    )
                                }
                                .testTag("chat_temporary_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (isTemporaryChat) {
                                        Icons.Filled.HistoryToggleOff
                                    } else {
                                        Icons.Outlined.HistoryToggleOff
                                    },
                                    contentDescription = stringResource(R.string.chat_temp_toggle),
                                    tint = if (isTemporaryChat) extra.chipActiveText else extra.text,
                                    modifier = Modifier.size(15.dp)
                                )
                                if (isWide || isTemporaryChat) {
                                    Text(
                                        text = if (isTemporaryChat) "Temporal" else "Efímero",
                                        style = TextStyle(
                                            fontFamily = SourceSans3FontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        ),
                                        color = if (isTemporaryChat) extra.chipActiveText else extra.text
                                    )
                                }
                            }
                        }

                        // Botón Limpiar / Nueva consulta (fiel al botón Limpiar del HTML)
                        Surface(
                            color = extra.paper,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, extra.line),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    if (isStructuredMode) {
                                        onClearStructuredConversation()
                                    } else {
                                        onNewConversation()
                                    }
                                    showTemporaryHint("Nueva consulta iniciada.")
                                }
                                .testTag("chat_clear_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = "Limpiar",
                                    tint = extra.text,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Limpiar",
                                    style = TextStyle(
                                        fontFamily = SourceSans3FontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    ),
                                    color = extra.text
                                )
                            }
                        }
                    }
                }
            )

            // Tira horizontal de Fueros + indicador verde "Índice de trabajo activo"
            FueroPillRow(
                fueros = fueroOptions,
                selectedFuero = selectedFuero,
                onSelectFuero = { fuero ->
                    onSelectFuero(fuero)
                    showTemporaryHint("Fuero seleccionado: $fuero")
                },
                showActiveIndexBadge = isWide,
                testTagPrefix = "chat_fuero_pill"
            )

            // Selector compacto de Memoria de Expediente activo (aislamiento y contexto del caso)
            if (availableCases.isNotEmpty() || activeCase != null) {
                Box {
                    Surface(
                        color = if (activeCase != null) extra.successBg else extra.paper,
                        shape = CircleShape,
                        border = BorderStroke(
                            1.dp,
                            if (activeCase != null) extra.successText.copy(alpha = 0.45f) else extra.line
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { caseSelectorExpanded = true }
                            .testTag("chat_case_memory_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderShared,
                                contentDescription = "Memoria de expediente",
                                tint = if (activeCase != null) extra.successText else extra.bronze,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (activeCase != null) {
                                    "Expediente: ${activeCase.caratula} (${activeCase.confidentiality})"
                                } else {
                                    "Vincular expediente (${availableCases.size})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (activeCase != null) extra.successText else extra.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 280.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = caseSelectorExpanded,
                        onDismissRequest = { caseSelectorExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Sin expediente vinculado (consulta general)") },
                            trailingIcon = if (activeCase == null) {
                                { Icon(Icons.Outlined.Check, contentDescription = null) }
                            } else {
                                null
                            },
                            onClick = {
                                caseSelectorExpanded = false
                                onSelectActiveCase(null)
                            }
                        )
                        availableCases.forEach { legalCase ->
                            DropdownMenuItem(
                                text = { Text("${legalCase.caratula} · ${legalCase.fuero}") },
                                trailingIcon = if (activeCase?.id == legalCase.id) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null) }
                                } else {
                                    null
                                },
                                onClick = {
                                    caseSelectorExpanded = false
                                    onSelectActiveCase(legalCase.id)
                                }
                            )
                        }
                    }
                }
            }

            // Contenedor principal de conversación redondeado 22dp (idéntico al HTML)
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = extra.paper),
                border = BorderStroke(1.dp, extra.line),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Área de mensajes scrollable
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (isStructuredMode) {
                            StructuredChatPanel(
                                uiState = structuredUiState,
                                ttsState = ttsState,
                                onPickStarter = { inputText = it },
                                onRetry = onRetryStructured,
                                onToggleTts = onToggleTts,
                                onSaveCitation = { title, sourceName, excerpt ->
                                    onSaveCitation(
                                        title,
                                        selectedFuero,
                                        sourceName,
                                        "https://www.bacn.gov.py/leyes-paraguayas",
                                        excerpt.take(2500)
                                    )
                                },
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                onConfigureBackend = { showBackendConfigDialog = true }
                            )
                        } else {
                            when {
                                !isTemporaryChat && messagesState is UiState.Error -> {
                                    Surface(
                                        color = extra.errorBg,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, extra.errorText.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(20.dp)
                                    ) {
                                        Text(
                                            text = messagesState.message,
                                            color = extra.errorText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }

                                displayedMessages.isEmpty() && streamingState is StreamingChatState.Idle -> {
                                    ChatEmptyState(
                                        selectedAnalysisOption = selectedAnalysisOption,
                                        selectedFuero = selectedFuero,
                                        isTemporaryChat = isTemporaryChat,
                                        onPickStarter = { starter ->
                                            inputText = starter
                                        }
                                    )
                                }

                                else -> {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("chat_message_list"),
                                        contentPadding = PaddingValues(
                                            horizontal = if (isWide) 24.dp else 14.dp,
                                            vertical = 16.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(displayedMessages, key = { it.id }) { msg ->
                                            val timeLabel = formatMessageTime(msg.createdAt)
                                            if (msg.role == "USER") {
                                                UserMessageBubble(
                                                    text = msg.text,
                                                    timestampLabel = timeLabel
                                                )
                                            } else {
                                                AssistantMessageCard(
                                                    message = msg,
                                                    timestampLabel = timeLabel,
                                                    ttsState = ttsState,
                                                    onToggleTts = {
                                                        showTemporaryHint("Reproducción de voz jurídica")
                                                        onToggleTts(msg.id, msg.text)
                                                    },
                                                    onCopy = {
                                                        clipboard.setText(AnnotatedString(msg.text))
                                                        showTemporaryHint("Respuesta copiada al portapapeles.")
                                                    },
                                                    onSaveCitation = {
                                                        showTemporaryHint("Guardando cita en tu biblioteca…")
                                                        onSaveCitation(
                                                            msg.text.lineSequence().firstOrNull().orEmpty().take(90)
                                                                .ifBlank { "Consulta jurídica" },
                                                            selectedFuero,
                                                            msg.citations.firstOrNull() ?: "LexIAPY (${msg.modelUsed})",
                                                            "https://www.bacn.gov.py/leyes-paraguayas",
                                                            msg.text.take(2500)
                                                        )
                                                    },
                                                    onVerifyCitations = {
                                                        showTemporaryHint("Verificando citas y vigencia normativa…")
                                                        onVerifyCitations(msg)
                                                    },
                                                    onSaveAsDraft = {
                                                        onSaveAsDraft(msg)
                                                    },
                                                    onCreateTask = {
                                                        taskDialogSeed = msg.text.lineSequence().firstOrNull().orEmpty().take(90)
                                                            .ifBlank { "Seguimiento jurídico" }
                                                    },
                                                    onShareText = {
                                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                            type = "text/plain"
                                                            putExtra(Intent.EXTRA_SUBJECT, "LexIAPY Paraguay · Consulta")
                                                            putExtra(Intent.EXTRA_TEXT, msg.text)
                                                        }
                                                        context.startActivity(Intent.createChooser(sendIntent, "Exportar análisis jurídico"))
                                                    }
                                                )
                                            }
                                        }

                                        when (streamingState) {
                                            is StreamingChatState.Preparing -> {
                                                item(key = "streaming_preparing") {
                                                    StreamingStatusCard(
                                                        label = "${selectedAnalysisOption.label} · Consultando derecho paraguayo…",
                                                        text = "",
                                                        sources = emptyList()
                                                    )
                                                }
                                            }

                                            is StreamingChatState.Streaming -> {
                                                item(key = "streaming_active") {
                                                    StreamingStatusCard(
                                                        label = "${selectedAnalysisOption.label} · Redactando respuesta…",
                                                        text = streamingState.text,
                                                        sources = streamingState.sources
                                                    )
                                                }
                                            }

                                            is StreamingChatState.Error -> {
                                                item(key = "streaming_error") {
                                                    Surface(
                                                        color = extra.errorBg,
                                                        shape = RoundedCornerShape(16.dp),
                                                        border = BorderStroke(1.dp, extra.errorText.copy(alpha = 0.35f)),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("chat_error_card")
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(14.dp),
                                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Text(
                                                                text = streamingState.message,
                                                                color = extra.errorText,
                                                                style = MaterialTheme.typography.bodyMedium
                                                            )
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.End,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                TextButton(
                                                                    onClick = onDismissError,
                                                                    modifier = Modifier.testTag("chat_dismiss_error_button")
                                                                ) {
                                                                    Text("Descartar", color = extra.muted)
                                                                }
                                                                if (streamingState.isConfigError) {
                                                                    TextButton(
                                                                        onClick = { showBackendConfigDialog = true },
                                                                        modifier = Modifier.testTag("chat_configure_backend_button")
                                                                    ) {
                                                                        Text(stringResource(R.string.chat_configure_backend), color = extra.bronze)
                                                                    }
                                                                }
                                                                if (streamingState.canRetry) {
                                                                    TextButton(
                                                                        onClick = onRetryLastPrompt,
                                                                        modifier = Modifier.testTag("chat_retry_button")
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Outlined.Refresh,
                                                                            contentDescription = null,
                                                                            modifier = Modifier.size(16.dp),
                                                                            tint = extra.errorText
                                                                        )
                                                                        Spacer(modifier = Modifier.width(4.dp))
                                                                        Text("Reintentar", color = extra.errorText)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            StreamingChatState.Idle -> Unit
                                        }
                                    }
                                }
                            }
                        }

                        // Aviso temporal flotante de interacciones
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !temporaryHint.isNullOrBlank(),
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Surface(
                                color = extra.navy,
                                shape = CircleShape,
                                shadowElevation = 4.dp
                            ) {
                                Text(
                                    text = temporaryHint.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = extra.line, thickness = 1.dp)

                    // Dock de formulario inferior dentro de la tarjeta (idéntico al HTML)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extra.paper)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Chip del adjunto pendiente
                        if (pendingAttachment != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = extra.warningBg,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, extra.line)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AttachFile,
                                            contentDescription = null,
                                            tint = extra.warningText,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = pendingAttachment.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = extra.warningText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 220.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                onClearAttachment()
                                                showTemporaryHint("Adjunto eliminado.")
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Quitar adjunto",
                                                tint = extra.warningText,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Caja de texto redondeada 16dp (--input-bg) + botón circular bronce de envío
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = {
                                    Text(
                                        text = "Preguntá sobre la Constitución, códigos o jerarquía…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extra.placeholder,
                                        maxLines = 2
                                    )
                                },
                                minLines = 1,
                                maxLines = 5,
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { sendCurrentPrompt() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = extra.inputBg,
                                    unfocusedContainerColor = extra.inputBg,
                                    focusedBorderColor = extra.steel,
                                    unfocusedBorderColor = extra.line,
                                    focusedTextColor = extra.text,
                                    unfocusedTextColor = extra.text,
                                    cursorColor = extra.bronze
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("chat_prompt_input")
                            )

                            val canSend = inputText.isNotBlank() || pendingAttachment != null
                            IconButton(
                                onClick = {
                                    if (isBusy) {
                                        if (isStructuredMode) onCancelStructured() else onCancelGeneration()
                                    } else {
                                        sendCurrentPrompt()
                                    }
                                },
                                enabled = isBusy || canSend,
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = if (isBusy) extra.errorText else extra.bronze,
                                    contentColor = if (isBusy) Color.White else extra.onBronze,
                                    disabledContainerColor = extra.bronze.copy(alpha = 0.40f),
                                    disabledContentColor = extra.onBronze.copy(alpha = 0.70f)
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .testTag("chat_send_button")
                            ) {
                                if (isBusy) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = stringResource(R.string.chat_stop_generation),
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = stringResource(R.string.chat_send),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }

                        // Fila compacta de herramientas (Adjuntar, Analizar, Más opciones, Micrófono circular negro)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Izquierda: Botón Adjuntar (solo icono clip)
                            Box {
                                IconButton(
                                    onClick = {
                                        attachMenuExpanded = true
                                        showTemporaryHint("Adjuntar archivo o imagen para analizar")
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("chat_attach_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AttachFile,
                                        contentDescription = stringResource(R.string.chat_attach_button),
                                        tint = extra.muted
                                    )
                                }

                                DropdownMenu(
                                    expanded = attachMenuExpanded,
                                    onDismissRequest = { attachMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.chat_attach_device)) },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.Smartphone, contentDescription = null)
                                        },
                                        onClick = {
                                            attachMenuExpanded = false
                                            showTemporaryHint("Selecciona una imagen desde tu dispositivo")
                                            deviceImagePicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.chat_attach_storage)) },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                                        },
                                        onClick = {
                                            attachMenuExpanded = false
                                            showTemporaryHint("Selecciona un PDF o documento del almacenamiento")
                                            storageDocumentPicker.launch(
                                                arrayOf("application/pdf", "text/*", "application/json")
                                            )
                                        }
                                    )
                                }
                            }

                            // Centro: Botón Analizar + Botón Más Opciones (...)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box {
                                    val analyzeIcon = when (selectedAnalysisOption) {
                                        AnalysisOption.WEB_SEARCH -> Icons.Outlined.Public
                                        AnalysisOption.EXPLAIN -> Icons.Outlined.School
                                        AnalysisOption.DEEP_RESEARCH -> Icons.Outlined.Psychology
                                        AnalysisOption.CONTRACT_REVIEW -> Icons.Outlined.Policy
                                        AnalysisOption.DRAFT_PREP -> Icons.Outlined.EditNote
                                        AnalysisOption.CASE_SUMMARY -> Icons.Outlined.Summarize
                                    }
                                    IconButton(
                                        onClick = {
                                            analyzeMenuExpanded = true
                                            showTemporaryHint("Analizar: elige el modo de trabajo jurídico")
                                        },
                                        colors = IconButtonDefaults.iconButtonColors(
                                            containerColor = extra.ivory,
                                            contentColor = extra.bronze
                                        ),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .border(1.dp, extra.line, CircleShape)
                                            .testTag("chat_analyze_button")
                                    ) {
                                        Icon(
                                            imageVector = analyzeIcon,
                                            contentDescription = stringResource(R.string.chat_analyze_button)
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = analyzeMenuExpanded,
                                        onDismissRequest = { analyzeMenuExpanded = false }
                                    ) {
                                        AnalysisOption.entries.forEach { option ->
                                            val icon = when (option) {
                                                AnalysisOption.WEB_SEARCH -> Icons.Outlined.Public
                                                AnalysisOption.EXPLAIN -> Icons.Outlined.School
                                                AnalysisOption.DEEP_RESEARCH -> Icons.Outlined.Psychology
                                                AnalysisOption.CONTRACT_REVIEW -> Icons.Outlined.Policy
                                                AnalysisOption.DRAFT_PREP -> Icons.Outlined.EditNote
                                                AnalysisOption.CASE_SUMMARY -> Icons.Outlined.Summarize
                                            }
                                            DropdownMenuItem(
                                                text = { Text(option.label) },
                                                leadingIcon = { Icon(icon, contentDescription = null) },
                                                trailingIcon = if (selectedAnalysisOption == option) {
                                                    { Icon(Icons.Outlined.Check, contentDescription = null) }
                                                } else {
                                                    null
                                                },
                                                onClick = {
                                                    analyzeMenuExpanded = false
                                                    onToggleStructuredMode(false)
                                                    onSelectAnalysisOption(option)
                                                    showTemporaryHint("${option.label}: ${option.description}")
                                                }
                                            )
                                        }
                                    }
                                }

                                Box {
                                    IconButton(
                                        onClick = {
                                            moreMenuExpanded = true
                                            showTemporaryHint("Más opciones: fuero, dictamen, nueva consulta o tema")
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("chat_more_options_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.MoreHoriz,
                                            contentDescription = stringResource(R.string.chat_more_options),
                                            tint = extra.muted
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = moreMenuExpanded,
                                        onDismissRequest = {
                                            moreMenuExpanded = false
                                            fueroSubmenuExpanded = false
                                        }
                                    ) {
                                        if (!fueroSubmenuExpanded) {
                                            DropdownMenuItem(
                                                text = { Text("Fuero: $selectedFuero") },
                                                leadingIcon = {
                                                    Icon(Icons.Outlined.Gavel, contentDescription = null)
                                                },
                                                onClick = { fueroSubmenuExpanded = true }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (isStructuredMode) {
                                                            "Salir de Dictamen estructurado"
                                                        } else {
                                                            "Dictamen estructurado"
                                                        }
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(Icons.Outlined.Article, contentDescription = null)
                                                },
                                                onClick = {
                                                    moreMenuExpanded = false
                                                    val next = !isStructuredMode
                                                    onToggleStructuredMode(next)
                                                    showTemporaryHint(
                                                        if (next) {
                                                            "Dictamen estructurado activado: respuestas en secciones jurídicas."
                                                        } else {
                                                            "Modo conversación continua activado."
                                                        }
                                                    )
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.chat_new_thread)) },
                                                leadingIcon = {
                                                    Icon(Icons.Outlined.AddComment, contentDescription = null)
                                                },
                                                onClick = {
                                                    moreMenuExpanded = false
                                                    if (isStructuredMode) {
                                                        onClearStructuredConversation()
                                                    } else {
                                                        onNewConversation()
                                                    }
                                                    showTemporaryHint("Nueva consulta iniciada.")
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(if (isDarkTheme) "Cambiar a modo claro" else "Cambiar a modo oscuro")
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                                        contentDescription = null
                                                    )
                                                },
                                                onClick = {
                                                    moreMenuExpanded = false
                                                    onToggleTheme()
                                                    showTemporaryHint(
                                                        if (isDarkTheme) "Modo claro activado" else "Modo oscuro activado"
                                                    )
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (backendBaseUrl.isBlank()) {
                                                            "Servidor FastAPI (sin configurar)"
                                                        } else {
                                                            "Servidor FastAPI (conectado)"
                                                        }
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(Icons.Outlined.CloudQueue, contentDescription = null)
                                                },
                                                onClick = {
                                                    moreMenuExpanded = false
                                                    showBackendConfigDialog = true
                                                },
                                                modifier = Modifier.testTag("menu_configure_backend")
                                            )
                                        } else {
                                            fueroOptions.forEach { fuero ->
                                                DropdownMenuItem(
                                                    text = { Text(fuero) },
                                                    trailingIcon = if (selectedFuero == fuero) {
                                                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                                                    } else {
                                                        null
                                                    },
                                                    onClick = {
                                                        fueroSubmenuExpanded = false
                                                        moreMenuExpanded = false
                                                        onSelectFuero(fuero)
                                                        showTemporaryHint("Fuero seleccionado: $fuero")
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Derecha: Botón de micrófono circular negro (solo icono)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MicCircleBlack)
                                    .clickable {
                                        showTemporaryHint("Dictado por voz en castellano (Paraguay)")
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                            )
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-PY")
                                            putExtra(
                                                RecognizerIntent.EXTRA_PROMPT,
                                                "Formula tu consulta jurídica paraguaya"
                                            )
                                        }
                                        try {
                                            speechLauncher.launch(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            showTemporaryHint("Dictado por voz no disponible en este dispositivo; escribe tu consulta.")
                                        }
                                    }
                                    .testTag("chat_mic_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = stringResource(R.string.chat_mic_button),
                                    tint = OnMicCircleBlack,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        if (isWide) {
                            Text(
                                text = "El índice responde primero. Si no alcanza, LexIAPY verifica fuentes oficiales BACN/PJ/CSJ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extra.muted
                            )
                        }
                    }
                }
            }
        }
    }

    if (citationVerificationState != null) {
        CitationVerificationDialog(
            state = citationVerificationState,
            onDismiss = onDismissCitationVerification,
            onReportIssue = onReportCitationIssue,
            onOpenUrl = { url ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        )
    }

    if (taskDialogSeed != null) {
        QuickChatTaskDialog(
            initialTitle = taskDialogSeed.orEmpty(),
            fuero = selectedFuero,
            onDismiss = { taskDialogSeed = null },
            onConfirm = { title, days ->
                onCreateTaskFromChat(title, days, selectedFuero, "Plazo originado en Consulta ($selectedFuero)")
                taskDialogSeed = null
            }
        )
    }

    if (showBackendConfigDialog) {
        BackendUrlConfigDialog(
            currentUrl = backendBaseUrl,
            onDismiss = { showBackendConfigDialog = false },
            onSave = { candidate ->
                val result = onConfigureBackendUrl(candidate)
                if (result.isSuccess) {
                    showBackendConfigDialog = false
                }
                result
            }
        )
    }
}

@Composable
fun BackendUrlConfigDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Result<Unit>
) {
    val extra = MaterialTheme.lexiaColors
    var urlInput by rememberSaveable(currentUrl) { mutableStateOf(currentUrl) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .widthIn(max = 520.dp),
        containerColor = extra.paper,
        titleContentColor = extra.text,
        textContentColor = extra.text,
        title = {
            Text(
                text = stringResource(R.string.chat_configure_backend),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "LexIAPY procesa las consultas jurídicas mediante FastAPI, autenticación Firebase, Gemini y PostgreSQL + pgvector.",
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.muted
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        validationError = null
                    },
                    label = { Text("URL base de FastAPI") },
                    placeholder = { Text("https://api.tudominio.com") },
                    singleLine = true,
                    isError = validationError != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backend_url_input")
                )
                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError.orEmpty(),
                        color = extra.errorText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = onSave(urlInput)
                    if (res.isFailure) {
                        validationError = res.exceptionOrNull()?.localizedMessage
                            ?: "URL inválida."
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.bronze,
                    contentColor = extra.onBronze
                ),
                modifier = Modifier.testTag("save_backend_url_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = extra.muted)
            }
        }
    )
}

@Composable
private fun ChatEmptyState(
    selectedAnalysisOption: AnalysisOption,
    selectedFuero: String,
    isTemporaryChat: Boolean,
    onPickStarter: (String) -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    val starters = listOf(
        "Explica el orden de prelación normativa según el Art. 137 de la Constitución Nacional del Paraguay.",
        "¿Cuáles son los requisitos del Art. 215 del Código Procesal Civil para interponer una demanda?",
        "Diferencia entre usucapión larga (Art. 1989) y corta (Art. 1990) en el Código Civil Paraguayo.",
        "¿Qué establece el Art. 81 del Código del Trabajo sobre el despido justificado en Paraguay?"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = extra.successBg,
                    shape = CircleShape
                ) {
                    Text(
                        text = if (isTemporaryChat) {
                            "Chat temporal · ${selectedAnalysisOption.label}"
                        } else {
                            "${selectedAnalysisOption.label} · Fuero $selectedFuero"
                        },
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = extra.successText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Text(
                    text = if (isTemporaryChat) "Conversación temporal" else "Consultas con respaldo normativo",
                    style = TextStyle(
                        fontFamily = LibreBaskervilleFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = extra.text,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Text(
                    text = if (isTemporaryChat) {
                        "Conversación efímera: los mensajes no se almacenan en Firestore y se descartan al salir."
                    } else {
                        "Preguntá sobre la Constitución Nacional de 1992, códigos vigentes o jurisprudencia de la CSJ."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.muted
                )
            }
        }

        items(starters.size) { index ->
            val prompt = starters[index]
            Surface(
                color = extra.ivory,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, extra.line),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onPickStarter(prompt) }
                    .testTag("starter_prompt_$index")
            ) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.text,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun UserMessageBubble(
    text: String,
    timestampLabel: String
) {
    val extra = MaterialTheme.lexiaColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            color = extra.userBubbleBg,
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
            modifier = Modifier.widthIn(min = 100.dp, max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text(
                    text = "VOS",
                    style = TextStyle(
                        fontFamily = SourceSans3FontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp
                    ),
                    color = extra.userBubbleText.copy(alpha = 0.72f)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = extra.userBubbleText,
                    modifier = Modifier.padding(top = 4.dp)
                )
                HorizontalDivider(
                    color = extra.userBubbleText.copy(alpha = 0.20f),
                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                )
                Text(
                    text = timestampLabel,
                    style = TextStyle(
                        fontFamily = SourceSans3FontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    color = extra.userBubbleText.copy(alpha = 0.80f),
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun AssistantMessageCard(
    message: ChatMessageRecord,
    timestampLabel: String,
    ttsState: TtsPlaybackState,
    onToggleTts: () -> Unit,
    onCopy: () -> Unit,
    onSaveCitation: () -> Unit,
    onVerifyCitations: () -> Unit,
    onSaveAsDraft: () -> Unit,
    onCreateTask: () -> Unit,
    onShareText: () -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    var showThinking by remember { mutableStateOf(false) }
    val isThisAudioActive = ttsState.activeMessageId == message.id && (ttsState.isPlaying || ttsState.isLoading)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            color = extra.assistantBubbleBg,
            shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
            border = BorderStroke(1.dp, extra.line),
            modifier = Modifier.widthIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LEXIAPY · ${message.modelUsed}".uppercase(),
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp
                        ),
                        color = extra.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!message.thinkingSummary.isNullOrBlank()) {
                            IconButton(
                                onClick = { showThinking = !showThinking },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (showThinking) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = "Ver razonamiento",
                                    modifier = Modifier.size(18.dp),
                                    tint = extra.bronze
                                )
                            }
                        }
                        Text(
                            text = timestampLabel,
                            style = TextStyle(
                                fontFamily = SourceSans3FontFamily,
                                fontSize = 12.sp
                            ),
                            color = extra.muted
                        )
                    }
                }

                AnimatedVisibility(visible = showThinking && !message.thinkingSummary.isNullOrBlank()) {
                    Surface(
                        color = extra.paper,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, extra.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = message.thinkingSummary.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = extra.muted,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = extra.text
                )

                if (message.citations.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.citations.forEach { source ->
                            Surface(
                                color = extra.paper,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, extra.line)
                            ) {
                                Text(
                                    text = source,
                                    style = TextStyle(
                                        fontFamily = SourceSans3FontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    ),
                                    color = extra.bronze,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .widthIn(max = 220.dp)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = extra.line, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (message.citations.isNotEmpty()) {
                            "Fuente: ${message.citations.first()}"
                        } else {
                            "Orientación jurídica · Paraguay"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = extra.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onVerifyCitations,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("verify_citations_button_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FactCheck,
                                contentDescription = "Verificar citas",
                                tint = extra.bronze
                            )
                        }

                        IconButton(
                            onClick = onSaveAsDraft,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("save_draft_from_chat_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PostAdd,
                                contentDescription = "Guardar como borrador",
                                tint = extra.muted
                            )
                        }

                        IconButton(
                            onClick = onCreateTask,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("create_task_from_chat_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventAvailable,
                                contentDescription = "Crear plazo o tarea",
                                tint = extra.muted
                            )
                        }

                        IconButton(
                            onClick = onToggleTts,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("tts_button_${message.id}")
                        ) {
                            if (ttsState.activeMessageId == message.id && ttsState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = extra.bronze
                                )
                            } else {
                                Icon(
                                    imageVector = if (isThisAudioActive) Icons.Outlined.StopCircle else Icons.Outlined.VolumeUp,
                                    contentDescription = if (isThisAudioActive) {
                                        stringResource(R.string.chat_stop_tts)
                                    } else {
                                        stringResource(R.string.chat_listen_tts)
                                    },
                                    tint = if (isThisAudioActive) extra.bronze else extra.muted
                                )
                            }
                        }

                        IconButton(
                            onClick = onSaveCitation,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("save_citation_button_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkAdd,
                                contentDescription = stringResource(R.string.chat_save_citation),
                                tint = extra.muted
                            )
                        }

                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.lexiapy_copy_response),
                                tint = extra.muted
                            )
                        }

                        IconButton(
                            onClick = onShareText,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "Exportar / Compartir",
                                tint = extra.muted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CitationVerificationDialog(
    state: CitationVerificationDialogState,
    onDismiss: () -> Unit,
    onReportIssue: (VerifiedCitationItem, String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extra.paper,
        titleContentColor = extra.text,
        textContentColor = extra.text,
        title = {
            Text(
                text = "Auditoría y Verificación de Citas",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.items) { item ->
                    val (badgeBg, badgeText) = when (item.status) {
                        CitationVerificationStatus.VERIFICADA_CORPUS,
                        CitationVerificationStatus.RESPALDO_WEB_OFICIAL -> extra.successBg to extra.successText
                        CitationVerificationStatus.NORMA_CON_REFORMA -> extra.warningBg to extra.warningText
                        CitationVerificationStatus.REQUIERE_VERIFICACION -> extra.errorBg to extra.errorText
                    }
                    Surface(
                        color = extra.ivory,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, extra.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.detectedReference,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extra.text,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(color = badgeBg, shape = CircleShape) {
                                    Text(
                                        text = item.status.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${item.matchedDocumentTitle} · Vigencia: ${item.vigenciaStatus}",
                                style = MaterialTheme.typography.labelMedium,
                                color = extra.bronze
                            )
                            Text(
                                text = item.excerpt,
                                style = MaterialTheme.typography.bodySmall,
                                color = extra.muted,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.diagnosticNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = extra.text
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { onReportIssue(item, "Cita incompleta o dudosa") }) {
                                    Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(15.dp), tint = extra.errorText)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reportar", color = extra.errorText)
                                }
                                if (item.officialUrl.startsWith("http")) {
                                    TextButton(onClick = { onOpenUrl(item.officialUrl) }) {
                                        Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp), tint = extra.bronze)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Fuente oficial", color = extra.bronze)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze)
            ) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun QuickChatTaskDialog(
    initialTitle: String,
    fuero: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, days: Int) -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    var title by remember { mutableStateOf(initialTitle) }
    var daysText by remember { mutableStateOf("5") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extra.paper,
        titleContentColor = extra.text,
        textContentColor = extra.text,
        title = { Text("Crear plazo o tarea ($fuero)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Descripción del plazo / tarea") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { daysText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Días hábiles judiciales en Paraguay") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(title, daysText.toIntOrNull()?.coerceIn(1, 3650) ?: 5)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze)
            ) {
                Text("Guardar plazo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = extra.muted) }
        }
    )
}

@Composable
private fun StreamingStatusCard(
    label: String,
    text: String,
    sources: List<String>
) {
    val extra = MaterialTheme.lexiaColors
    Surface(
        color = extra.assistantBubbleBg,
        shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
        border = BorderStroke(1.dp, extra.bronze.copy(alpha = 0.55f)),
        modifier = Modifier.widthIn(max = 620.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = extra.bronze
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = extra.bronze
                )
            }
            if (text.isNotBlank()) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = extra.text
                )
            }
            if (sources.isNotEmpty()) {
                Text(
                    text = "Fuentes detectadas: ${sources.joinToString(" · ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.muted
                )
            }
        }
    }
}

private fun formatMessageTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
}

private fun resolveFileName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
}

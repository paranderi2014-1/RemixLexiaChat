package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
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
import com.example.R
import com.example.data.catalog.ParaguayLegalCatalog
import com.example.data.remote.ConversationRecord
import com.example.ui.LexIapyChatMessage
import com.example.ui.ParaguayanLawChatUiState
import com.example.ui.components.FueroPillRow
import com.example.ui.components.SectionHeaderBlock
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.SourceSans3FontFamily
import com.example.ui.theme.lexiaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LexIapyChatScreen(
    uiState: ParaguayanLawChatUiState,
    selectedFuero: String,
    onSelectFuero: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onRetry: () -> Unit,
    onClearConversation: () -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
    backendBaseUrl: String = "",
    conversations: List<ConversationRecord> = emptyList(),
    activeConversationId: String? = null,
    onSelectConversation: (ConversationRecord) -> Unit = {},
    onRenameConversation: (String, String) -> Unit = { _, _ -> },
    onDeleteConversation: (String) -> Unit = {},
    onCancelQuery: () -> Unit = {},
    onOpenBackendConfig: (() -> Unit)? = null
) {
    val extra = MaterialTheme.lexiaColors
    var inputText by rememberSaveable { mutableStateOf("") }
    var showHistoryDialog by rememberSaveable { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ConversationRecord?>(null) }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    val messages = when (uiState) {
        is ParaguayanLawChatUiState.Idle -> emptyList()
        is ParaguayanLawChatUiState.Loading -> uiState.messages
        is ParaguayanLawChatUiState.Streaming -> uiState.messages
        is ParaguayanLawChatUiState.Success -> uiState.messages
        is ParaguayanLawChatUiState.Error -> uiState.messages
    }

    val isBusy = uiState is ParaguayanLawChatUiState.Loading ||
        uiState is ParaguayanLawChatUiState.Streaming

    LaunchedEffect(messages.size, uiState) {
        val extraItem = if (uiState is ParaguayanLawChatUiState.Loading ||
            uiState is ParaguayanLawChatUiState.Streaming ||
            uiState is ParaguayanLawChatUiState.Error
        ) {
            1
        } else {
            0
        }
        val total = messages.size + extraItem
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val sendCurrentInput = {
        val prompt = inputText.trim()
        if (prompt.isNotEmpty() && !isBusy) {
            inputText = ""
            onSendMessage(prompt)
        }
    }

    val fueros = remember {
        listOf("General") + ParaguayLegalCatalog.fueros.filter { it != "Todos" }
    }

    BoxWithConstraints(
        modifier = modifier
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
            SectionHeaderBlock(
                eyebrow = "Consulta Directa",
                title = stringResource(R.string.lexiapy_chat_title),
                subtitle = if (isWide) stringResource(R.string.lexiapy_chat_subtitle) else "",
                compactTitle = !isWide,
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (conversations.isNotEmpty()) {
                            Surface(
                                color = extra.paper,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, extra.line),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { showHistoryDialog = true }
                                    .testTag("lexiapy_history_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.History,
                                        contentDescription = null,
                                        tint = extra.bronze,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${conversations.size}",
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

                        if (messages.isNotEmpty()) {
                            Surface(
                                color = extra.paper,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, extra.line),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isBusy, role = Role.Button, onClick = onClearConversation)
                                    .testTag("lexiapy_clear_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteSweep,
                                        contentDescription = null,
                                        tint = extra.text,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.lexiapy_clear_chat),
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
                }
            )

            FueroPillRow(
                fueros = fueros,
                selectedFuero = selectedFuero,
                onSelectFuero = onSelectFuero,
                showActiveIndexBadge = isWide,
                testTagPrefix = "lexiapy_fuero_chip"
            )

            // Tarjeta principal de conversación redondeada 22dp (idéntica al HTML)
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
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (uiState is ParaguayanLawChatUiState.Idle && messages.isEmpty()) {
                            LexIapyEmptyState(
                                selectedFuero = selectedFuero,
                                backendConfigured = backendBaseUrl.isNotBlank(),
                                onOpenBackendConfig = onOpenBackendConfig,
                                onPickStarter = { starter ->
                                    inputText = starter
                                }
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("lexiapy_message_list"),
                                contentPadding = PaddingValues(
                                    horizontal = if (isWide) 24.dp else 14.dp,
                                    vertical = 16.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(messages, key = { it.id }) { msg ->
                                    if (msg.isFromUser) {
                                        LexIapyUserBubble(message = msg)
                                    } else {
                                        LexIapyAssistantCard(
                                            message = msg,
                                            onCopy = {
                                                clipboard.setText(AnnotatedString(msg.text))
                                                onFeedback("Respuesta copiada al portapapeles.")
                                            }
                                        )
                                    }
                                }

                                when (uiState) {
                                    is ParaguayanLawChatUiState.Loading -> {
                                        item(key = "lexiapy_loading_item") {
                                            LexIapyStreamingCard(
                                                partialText = "",
                                                sources = emptyList()
                                            )
                                        }
                                    }

                                    is ParaguayanLawChatUiState.Streaming -> {
                                        item(key = "lexiapy_streaming_item") {
                                            LexIapyStreamingCard(
                                                partialText = uiState.partialText,
                                                sources = uiState.sources
                                            )
                                        }
                                    }

                                    is ParaguayanLawChatUiState.Error -> {
                                        item(key = "lexiapy_error_item") {
                                            Surface(
                                                color = extra.errorBg,
                                                shape = RoundedCornerShape(16.dp),
                                                border = BorderStroke(1.dp, extra.errorText.copy(alpha = 0.35f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("lexiapy_error_card")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = uiState.errorMessage,
                                                        color = extra.errorText,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.End,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        if (uiState.isConfigError && onOpenBackendConfig != null) {
                                                            TextButton(
                                                                onClick = onOpenBackendConfig,
                                                                modifier = Modifier.testTag("lexiapy_configure_backend_button")
                                                            ) {
                                                                Text("Configurar FastAPI", color = extra.bronze)
                                                            }
                                                        }
                                                        TextButton(
                                                            onClick = onRetry,
                                                            modifier = Modifier.testTag("lexiapy_retry_button")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.Refresh,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp),
                                                                tint = extra.errorText
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                text = stringResource(R.string.lexiapy_retry),
                                                                color = extra.errorText
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    ParaguayanLawChatUiState.Idle,
                                    is ParaguayanLawChatUiState.Success -> Unit
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = extra.line, thickness = 1.dp)

                    // Campo de entrada y botón circular bronce (idéntico al HTML)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extra.paper)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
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
                                        text = stringResource(R.string.lexiapy_input_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extra.placeholder,
                                        maxLines = 2
                                    )
                                },
                                maxLines = 4,
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { sendCurrentInput() }),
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
                                    .testTag("lexiapy_chat_input")
                            )

                            FilledIconButton(
                                onClick = {
                                    if (isBusy) onCancelQuery() else sendCurrentInput()
                                },
                                enabled = isBusy || inputText.isNotBlank(),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = if (isBusy) extra.errorText else extra.bronze,
                                    contentColor = if (isBusy) Color.White else extra.onBronze,
                                    disabledContainerColor = extra.bronze.copy(alpha = 0.40f),
                                    disabledContentColor = extra.onBronze.copy(alpha = 0.70f)
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .testTag("lexiapy_chat_send_button")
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
                    }
                }
            }
        }
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            containerColor = extra.paper,
            titleContentColor = extra.text,
            textContentColor = extra.text,
            title = { Text("Historial sincronizado (${conversations.size})") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(conversations, key = { it.id }) { conv ->
                        val isCurrent = conv.id == activeConversationId
                        Surface(
                            color = if (isCurrent) extra.successBg else extra.ivory,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, extra.line),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectConversation(conv)
                                    showHistoryDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.title.ifBlank { "Consulta jurídica" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = extra.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${conv.fuero} · ${conv.messageCount} mensajes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extra.muted
                                    )
                                }
                                IconButton(
                                    onClick = { renameTarget = conv },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.chat_rename_conversation),
                                        tint = extra.muted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteConversation(conv.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.chat_delete_conversation),
                                        tint = extra.errorText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) {
                    Text("Cerrar", color = extra.bronze)
                }
            }
        )
    }

    renameTarget?.let { target ->
        var newTitle by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = extra.paper,
            titleContentColor = extra.text,
            textContentColor = extra.text,
            title = { Text(stringResource(R.string.chat_rename_conversation)) },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Título de la consulta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameConversation(target.id, newTitle)
                        renameTarget = null
                    },
                    enabled = newTitle.isNotBlank(),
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
}

@Composable
private fun LexIapyEmptyState(
    selectedFuero: String,
    backendConfigured: Boolean,
    onOpenBackendConfig: (() -> Unit)?,
    onPickStarter: (String) -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    val starters = listOf(
        "¿Qué establece el Art. 137 de la Constitución Nacional del Paraguay sobre la supremacía constitucional?",
        "¿Cuáles son los plazos y requisitos de la apelación en el Código Procesal Civil paraguayo?",
        "¿Cómo regula el Código del Trabajo (Ley 213/93) la indemnización por despido injustificado?",
        "Diferencias entre legítima defensa y estado de necesidad en el Código Penal Paraguayo (Ley 1160/97)."
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = extra.successBg,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "Fuero: $selectedFuero · FastAPI + Gemini",
                            style = TextStyle(
                                fontFamily = SourceSans3FontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = extra.successText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    if (!backendConfigured && onOpenBackendConfig != null) {
                        Surface(
                            color = extra.warningBg,
                            shape = CircleShape,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onOpenBackendConfig)
                                .testTag("lexiapy_empty_configure_backend")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudQueue,
                                    contentDescription = null,
                                    tint = extra.warningText,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Configurar FastAPI",
                                    style = TextStyle(
                                        fontFamily = SourceSans3FontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = extra.warningText
                                )
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.lexiapy_empty_title),
                    style = TextStyle(
                        fontFamily = LibreBaskervilleFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = extra.text,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    text = "Conectado al backend FastAPI (Gemini + PostgreSQL/pgvector) con respaldo oficial del Paraguay.",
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
                    .testTag("lexiapy_starter_$index")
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
private fun LexIapyUserBubble(message: LexIapyChatMessage) {
    val extra = MaterialTheme.lexiaColors
    val timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault())
        .format(Date(message.timestampMillis))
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
                    text = "VOS · ${message.fuero.uppercase()}",
                    style = TextStyle(
                        fontFamily = SourceSans3FontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp
                    ),
                    color = extra.userBubbleText.copy(alpha = 0.72f)
                )
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = extra.userBubbleText,
                    modifier = Modifier.padding(top = 4.dp)
                )
                HorizontalDivider(
                    color = extra.userBubbleText.copy(alpha = 0.20f),
                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                )
                Text(
                    text = timeLabel,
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
private fun LexIapyAssistantCard(
    message: LexIapyChatMessage,
    onCopy: () -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    val timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault())
        .format(Date(message.timestampMillis))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            color = extra.assistantBubbleBg,
            border = BorderStroke(1.dp, extra.line),
            shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
            modifier = Modifier
                .widthIn(max = 620.dp)
                .testTag("lexiapy_assistant_card_${message.id}")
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
                        text = "LEXIAPY · ${message.fuero.uppercase()}",
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp
                        ),
                        color = extra.muted
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = extra.muted
                        )
                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.lexiapy_copy_response),
                                modifier = Modifier.size(18.dp),
                                tint = extra.muted
                            )
                        }
                    }
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = extra.text
                )

                if (message.sources.isNotEmpty()) {
                    HorizontalDivider(color = extra.line, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.sources.forEach { source ->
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
            }
        }
    }
}

@Composable
private fun LexIapyStreamingCard(
    partialText: String,
    sources: List<String>
) {
    val extra = MaterialTheme.lexiaColors
    Surface(
        color = extra.assistantBubbleBg,
        border = BorderStroke(1.dp, extra.bronze.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
        modifier = Modifier
            .widthIn(max = 620.dp)
            .testTag("lexiapy_streaming_card")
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
                    text = stringResource(R.string.lexiapy_loading_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = extra.bronze
                )
            }

            if (partialText.isNotBlank()) {
                Text(
                    text = partialText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = extra.text
                )
            }

            if (sources.isNotEmpty()) {
                Text(
                    text = "Fuentes: ${sources.joinToString(" · ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.muted
                )
            }
        }
    }
}

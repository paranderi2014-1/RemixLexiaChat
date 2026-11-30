package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.ChatUiState
import com.example.ui.StructuredLegalAnswer
import com.example.ui.TtsPlaybackState
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.SourceSans3FontFamily
import com.example.ui.theme.lexiaColors

@Composable
fun StructuredChatPanel(
    uiState: ChatUiState,
    ttsState: TtsPlaybackState,
    onPickStarter: (String) -> Unit,
    onRetry: () -> Unit,
    onToggleTts: (String, String) -> Unit,
    onSaveCitation: (title: String, sourceName: String, excerpt: String) -> Unit,
    modifier: Modifier = Modifier,
    onConfigureBackend: () -> Unit = {}
) {
    val extra = MaterialTheme.lexiaColors
    val listState = rememberLazyListState()
    val messages = when (uiState) {
        is ChatUiState.Idle -> emptyList()
        is ChatUiState.Loading -> uiState.pendingMessages
        is ChatUiState.Success -> uiState.messages
        is ChatUiState.Error -> uiState.previousMessages
    }

    LaunchedEffect(messages.size, uiState) {
        val total = messages.size + if (uiState is ChatUiState.Loading || uiState is ChatUiState.Error) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (uiState is ChatUiState.Idle && messages.isEmpty()) {
            StructuredEmptyState(onPickStarter = onPickStarter)
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    if (msg.isFromUser) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                color = extra.userBubbleBg,
                                shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
                                modifier = Modifier.widthIn(max = 520.dp)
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
                                        text = msg.rawText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = extra.userBubbleText,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        val answer = msg.structuredAnswer
                        if (answer != null) {
                            StructuredLegalResponseCard(
                                messageId = msg.id,
                                answer = answer,
                                rawText = msg.rawText,
                                ttsState = ttsState,
                                onToggleTts = { onToggleTts(msg.id, msg.rawText) },
                                onSaveCitation = {
                                    onSaveCitation(
                                        answer.titulo,
                                        answer.fuentesOficiales.firstOrNull() ?: "Dictamen LexIAPY",
                                        msg.rawText
                                    )
                                }
                            )
                        }
                    }
                }

                if (uiState is ChatUiState.Loading) {
                    item(key = "structured_loading") {
                        Surface(
                            color = extra.assistantBubbleBg,
                            border = BorderStroke(1.dp, extra.bronze.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("structured_loading_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = extra.bronze
                                )
                                Column {
                                    Text(
                                        text = "Estructurando dictamen jurídico…",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = extra.text
                                    )
                                    Text(
                                        text = "Organizando normativa aplicable, análisis doctrinal y fuentes oficiales.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extra.muted
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState is ChatUiState.Error) {
                    item(key = "structured_error") {
                        Surface(
                            color = extra.errorBg,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, extra.errorText.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("structured_error_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = uiState.message,
                                    color = extra.errorText,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (uiState.isConfigError) {
                                        TextButton(
                                            onClick = onConfigureBackend,
                                            modifier = Modifier.testTag("structured_configure_backend_button")
                                        ) {
                                            Text("Configurar FastAPI", color = extra.bronze)
                                        }
                                    }
                                    TextButton(
                                        onClick = onRetry,
                                        modifier = Modifier.testTag("structured_retry_button")
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = extra.errorText)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reintentar", color = extra.errorText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StructuredEmptyState(onPickStarter: (String) -> Unit) {
    val extra = MaterialTheme.lexiaColors
    val starters = listOf(
        "Estructura los requisitos y plazos de la acción de inconstitucionalidad en Paraguay (Art. 132 CN y Art. 550 CPC).",
        "Resume las causales de nulidad del acto jurídico en el Código Civil Paraguayo.",
        "Explica los pasos de la etapa preparatoria en el Código Procesal Penal (Ley 1286/98)."
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Article,
                        contentDescription = null,
                        tint = extra.bronze
                    )
                    Column {
                        Text(
                            text = "Dictamen Jurídico Estructurado",
                            style = TextStyle(
                                fontFamily = LibreBaskervilleFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp
                            ),
                            color = extra.text
                        )
                        Text(
                            text = "RESUMEN EJECUTIVO · NORMATIVA · ANÁLISIS · FUENTES",
                            style = TextStyle(
                                fontFamily = SourceSans3FontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.4.sp
                            ),
                            color = extra.bronze
                        )
                    }
                }
                Text(
                    text = "Cada respuesta se organiza automáticamente en secciones jurídicas verificables.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.muted
                )
            }
        }

        items(starters.size) { idx ->
            val prompt = starters[idx]
            Surface(
                color = extra.ivory,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, extra.line),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onPickStarter(prompt) }
                    .testTag("structured_starter_$idx")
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
private fun StructuredLegalResponseCard(
    messageId: String,
    answer: StructuredLegalAnswer,
    rawText: String,
    ttsState: TtsPlaybackState,
    onToggleTts: () -> Unit,
    onSaveCitation: () -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    val isThisAudioActive = ttsState.activeMessageId == messageId && (ttsState.isPlaying || ttsState.isLoading)

    Surface(
        color = extra.assistantBubbleBg,
        border = BorderStroke(1.dp, extra.line),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("structured_answer_card_$messageId")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(extra.bronze)
            )
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Balance,
                        contentDescription = null,
                        tint = extra.bronze,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = answer.titulo,
                        style = TextStyle(
                            fontFamily = LibreBaskervilleFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = extra.text
                    )
                }

                Surface(
                    color = extra.paper,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, extra.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "RESUMEN EJECUTIVO",
                            style = TextStyle(
                                fontFamily = SourceSans3FontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 1.4.sp
                            ),
                            color = extra.bronze
                        )
                        Text(
                            text = answer.resumenEjecutivo,
                            style = MaterialTheme.typography.bodyMedium,
                            color = extra.text,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                if (answer.normativaAplicable.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "NORMATIVA APLICABLE",
                            style = TextStyle(
                                fontFamily = SourceSans3FontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 1.4.sp
                            ),
                            color = extra.bronze
                        )
                        answer.normativaAplicable.forEach { norma ->
                            Surface(
                                color = extra.paper,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, extra.line),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "• $norma",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extra.text,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "ANÁLISIS JURÍDICO",
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp
                        ),
                        color = extra.bronze
                    )
                    Text(
                        text = answer.analisisJuridico,
                        style = MaterialTheme.typography.bodyLarge,
                        color = extra.text
                    )
                }

                if (answer.fuentesOficiales.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        answer.fuentesOficiales.forEach { fuente ->
                            Surface(
                                color = extra.successBg,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = fuente,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extra.successText,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                if (answer.advertenciaAcademica.isNotBlank()) {
                    HorizontalDivider(color = extra.line)
                    Text(
                        text = answer.advertenciaAcademica,
                        style = MaterialTheme.typography.bodySmall,
                        color = extra.muted
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(onClick = onToggleTts) {
                        if (ttsState.activeMessageId == messageId && ttsState.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = extra.bronze)
                        } else {
                            Icon(
                                imageVector = if (isThisAudioActive) Icons.Outlined.StopCircle else Icons.Outlined.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = extra.bronze
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isThisAudioActive) {
                                stringResource(R.string.chat_stop_tts)
                            } else {
                                stringResource(R.string.chat_listen_tts)
                            },
                            color = extra.text
                        )
                    }

                    TextButton(onClick = onSaveCitation) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = extra.bronze
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.chat_save_citation), color = extra.text)
                    }
                }
            }
        }
    }
}

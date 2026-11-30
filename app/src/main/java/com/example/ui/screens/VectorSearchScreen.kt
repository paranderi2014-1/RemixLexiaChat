package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.R
import com.example.data.catalog.ParaguayLegalCatalog
import com.example.data.local.VectorSearchMatch
import com.example.data.remote.CustomDocumentRecord
import com.example.data.remote.SavedCitationRecord
import com.example.ui.UiState
import com.example.ui.VectorSearchUiState
import com.example.ui.components.SearchPillField
import com.example.ui.components.SectionHeaderBlock
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.SourceSans3FontFamily
import com.example.ui.theme.lexiaColors
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.roundToInt

@Composable
fun VectorSearchScreen(
    searchState: VectorSearchUiState,
    savedCitationsState: UiState<List<SavedCitationRecord>>,
    customDocumentsState: UiState<List<CustomDocumentRecord>>,
    onSearch: (query: String, fuero: String, onlyCustom: Boolean, aiExpansion: Boolean) -> Unit,
    onImportDocument: (title: String, fuero: String, text: String, sourceType: String) -> Unit,
    onAskInChat: (String) -> Unit,
    onSaveCitation: (title: String, fuero: String, sourceName: String, sourceUrl: String, excerpt: String) -> Unit,
    onDeleteCitation: (String) -> Unit,
    onFeedback: (String) -> Unit,
    onSearchWithFilters: ((query: String, fuero: String, onlyCustom: Boolean, aiExpansion: Boolean, vigencia: String, sourceCategory: String) -> Unit)? = null,
    onDeleteCustomDocument: (documentId: String, title: String) -> Unit = { _, _ -> }
) {
    val extra = MaterialTheme.lexiaColors
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }
    var searchInput by rememberSaveable { mutableStateOf(searchState.query) }
    var showPasteDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BufferedReader(InputStreamReader(stream)).readText()
                }.orEmpty()
                if (text.isBlank()) {
                    onFeedback("El archivo seleccionado no contiene texto legible.")
                } else {
                    val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "Documento adjunto"
                    val fuero = if (searchState.fueroFilter == "Todos") "General" else searchState.fueroFilter
                    onImportDocument(fileName, fuero, text, "IMPORTADO")
                }
            } catch (e: Exception) {
                onFeedback("No se pudo leer el archivo: ${e.localizedMessage ?: "error de lectura"}")
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 640.dp
        val horizontalPad = if (isWide) 28.dp else 12.dp
        val verticalPad = if (isWide) 20.dp else 10.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPad, vertical = verticalPad),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeaderBlock(
                eyebrow = "Índice de trabajo",
                title = if (selectedSubTab == 0) "Índice de trabajo" else "Citas guardadas",
                subtitle = if (isWide) {
                    "Corpus normativo paraguayo controlado y sincronizado con tus propios documentos."
                } else {
                    ""
                },
                compactTitle = !isWide
            )

            // Subtabs estilo pill del HTML
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IndexSubTabPill(
                    label = "Índice Vectorial",
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    modifier = Modifier.testTag("subtab_vector_index")
                )
                IndexSubTabPill(
                    label = "Citas Guardadas",
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    modifier = Modifier.testTag("subtab_saved_citations")
                )
            }

            if (selectedSubTab == 0) {
                val customDocsCount = (customDocumentsState as? UiState.Success)?.data?.size ?: 0

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SearchPillField(
                        value = searchInput,
                        onValueChange = {
                            searchInput = it
                            onSearch(
                                it,
                                searchState.fueroFilter,
                                searchState.onlyCustom,
                                searchState.aiExpansionEnabled
                            )
                        },
                        placeholder = stringResource(R.string.vector_search_hint),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vector_search_input")
                    )

                    if (isWide) {
                        Text(
                            text = "${searchState.matches.size} fragmentos · $customDocsCount propios",
                            style = MaterialTheme.typography.bodySmall,
                            color = extra.muted
                        )
                    }
                }

                // Tira horizontal de filtros estilo pill del HTML
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IndexFilterPill(
                        label = "Expansión IA",
                        selected = searchState.aiExpansionEnabled,
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = {
                            onSearch(
                                searchInput,
                                searchState.fueroFilter,
                                searchState.onlyCustom,
                                !searchState.aiExpansionEnabled
                            )
                        },
                        modifier = Modifier.testTag("vector_ai_expansion_chip")
                    )

                    IndexFilterPill(
                        label = "Mis documentos",
                        selected = searchState.onlyCustom,
                        icon = null,
                        onClick = {
                            onSearch(
                                searchInput,
                                searchState.fueroFilter,
                                !searchState.onlyCustom,
                                searchState.aiExpansionEnabled
                            )
                        },
                        modifier = Modifier.testTag("vector_only_custom_chip")
                    )

                    ParaguayLegalCatalog.fueros.forEach { fuero ->
                        IndexFilterPill(
                            label = fuero,
                            selected = searchState.fueroFilter == fuero,
                            icon = null,
                            onClick = {
                                onSearch(
                                    searchInput,
                                    fuero,
                                    searchState.onlyCustom,
                                    searchState.aiExpansionEnabled
                                )
                            }
                        )
                    }
                }

                // Tira adicional de Control de Vigencia y Fuentes Oficiales
                if (onSearchWithFilters != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ParaguayLegalCatalog.sourceCategories.forEach { srcCat ->
                            IndexFilterPill(
                                label = if (srcCat == "Todas") "Fuente: Todas" else srcCat,
                                selected = searchState.sourceCategoryFilter == srcCat,
                                icon = null,
                                onClick = {
                                    onSearchWithFilters.invoke(
                                        searchInput,
                                        searchState.fueroFilter,
                                        searchState.onlyCustom,
                                        searchState.aiExpansionEnabled,
                                        searchState.vigenciaFilter,
                                        srcCat
                                    )
                                }
                            )
                        }
                        listOf("Todas", "VIGENTE", "MODIFICADA", "REGLAMENTADA").forEach { vig ->
                            IndexFilterPill(
                                label = if (vig == "Todas") "Vigencia: Todas" else vig,
                                selected = searchState.vigenciaFilter == vig,
                                icon = null,
                                onClick = {
                                    onSearchWithFilters.invoke(
                                        searchInput,
                                        searchState.fueroFilter,
                                        searchState.onlyCustom,
                                        searchState.aiExpansionEnabled,
                                        vig,
                                        searchState.sourceCategoryFilter
                                    )
                                },
                                modifier = Modifier.testTag("vector_vigencia_filter_$vig")
                            )
                        }
                    }
                }

                // Botones de carga documental fieles al estilo pill del HTML
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            documentPicker.launch(arrayOf("text/plain", "text/markdown", "text/csv", "application/json"))
                        },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, extra.line),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = extra.paper,
                            contentColor = extra.text
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("import_document_button")
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp), tint = extra.bronze)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.vector_import_doc),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Button(
                        onClick = { showPasteDialog = true },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extra.bronze,
                            contentColor = extra.onBronze
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("paste_document_button")
                    ) {
                        Icon(Icons.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.vector_paste_doc),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (searchState.isSearching) {
                    LinearProgressIndicator(
                        color = extra.bronze,
                        trackColor = extra.line,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (searchState.expandedTerms.isNotBlank()) {
                    Text(
                        text = "Sinónimos jurídicos: ${searchState.expandedTerms}",
                        style = MaterialTheme.typography.labelMedium,
                        color = extra.bronze
                    )
                }

                if (!isWide) {
                    Text(
                        text = "${searchState.matches.size} fragmentos · $customDocsCount documentos propios sincronizados",
                        style = MaterialTheme.typography.bodySmall,
                        color = extra.muted
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (searchState.matches.isEmpty()) {
                        item {
                            Surface(
                                color = extra.paper,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, extra.line),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = extra.bronze,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = "Sin coincidencias",
                                        style = TextStyle(
                                            fontFamily = LibreBaskervilleFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp
                                        ),
                                        color = extra.text
                                    )
                                    Text(
                                        text = "Probá otro término jurídico, limpiá los filtros o importá tu propio documento.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extra.muted
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(searchState.matches, key = { _, m -> m.chunk.id }) { index, match ->
                            VectorMatchCard(
                                match = match,
                                isFeatured = index == 0,
                                onAskInChat = {
                                    onAskInChat(
                                        "Analiza jurídicamente el siguiente precepto (${match.chunk.documentTitle} - ${match.chunk.articleRef}): ${match.chunk.content}"
                                    )
                                },
                                onSaveCitation = {
                                    onSaveCitation(
                                        "${match.chunk.documentTitle} · ${match.chunk.articleRef}",
                                        match.chunk.fuero,
                                        match.chunk.sourceName,
                                        match.chunk.sourceUrl,
                                        match.chunk.content
                                    )
                                },
                                onDeleteCustom = if (match.chunk.customDoc) {
                                    { onDeleteCustomDocument(match.chunk.documentId, match.chunk.documentTitle) }
                                } else {
                                    null
                                }
                            )
                        }
                    }

                    // 3 tarjetas informativas idénticas al grid inferior de Índice en el HTML
                    item {
                        IndexFeatureTriad(isWide = isWide)
                    }
                }
            } else {
                SavedCitationsTab(
                    savedCitationsState = savedCitationsState,
                    onAskInChat = onAskInChat,
                    onDeleteCitation = onDeleteCitation,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }

    if (showPasteDialog) {
        PasteLegalDocumentDialog(
            onDismiss = { showPasteDialog = false },
            onConfirm = { title, fuero, text ->
                showPasteDialog = false
                onImportDocument(title, fuero, text, "ESTRUCTURA")
            }
        )
    }
}

@Composable
private fun IndexSubTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = MaterialTheme.lexiaColors
    Surface(
        color = if (selected) extra.chipActiveBg else extra.paper,
        shape = CircleShape,
        border = if (selected) null else BorderStroke(1.dp, extra.line),
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(CircleShape)
            .clickable(role = Role.Tab, onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = SourceSans3FontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = if (selected) extra.chipActiveText else extra.text
            )
        }
    }
}

@Composable
private fun IndexFilterPill(
    label: String,
    selected: Boolean,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = MaterialTheme.lexiaColors
    Surface(
        color = if (selected) extra.chipActiveBg else extra.paper,
        shape = CircleShape,
        border = if (selected) null else BorderStroke(1.dp, extra.line),
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) extra.chipActiveText else extra.bronze,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = SourceSans3FontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                ),
                color = if (selected) extra.chipActiveText else extra.text,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VectorMatchCard(
    match: VectorSearchMatch,
    isFeatured: Boolean,
    onAskInChat: () -> Unit,
    onSaveCitation: () -> Unit,
    onDeleteCustom: (() -> Unit)? = null
) {
    val extra = MaterialTheme.lexiaColors
    val chunk = match.chunk
    val pct = (match.score * 100).roundToInt().coerceIn(1, 100)
    val (vigBg, vigText) = when (chunk.vigenciaStatus) {
        "VIGENTE" -> extra.successBg to extra.successText
        "MODIFICADA", "REGLAMENTADA" -> extra.warningBg to extra.warningText
        else -> extra.errorBg to extra.errorText
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = extra.paper),
        border = BorderStroke(1.dp, extra.line),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isFeatured) 2.dp else 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            if (isFeatured) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(extra.bronze)
                )
            }

            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append(chunk.fuero.uppercase())
                            if (chunk.normNumber.isNotBlank()) append(" · ${chunk.normNumber}")
                        },
                        style = TextStyle(
                            fontFamily = SourceSans3FontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp
                        ),
                        color = extra.bronze,
                        modifier = Modifier.weight(1f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(color = vigBg, shape = CircleShape) {
                            Text(
                                text = chunk.vigenciaStatus,
                                style = TextStyle(
                                    fontFamily = SourceSans3FontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = vigText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = extra.successBg,
                            shape = CircleShape
                        ) {
                            Text(
                                text = if (chunk.customDoc) "Propio · $pct%" else "Rel. $pct%",
                                style = TextStyle(
                                    fontFamily = SourceSans3FontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = extra.successText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Text(
                    text = chunk.documentTitle,
                    style = TextStyle(
                        fontFamily = LibreBaskervilleFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isFeatured) 21.sp else 18.sp,
                        lineHeight = 25.sp
                    ),
                    color = extra.text
                )
                Text(
                    text = "${chunk.articleRef} · ${chunk.sourceName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = extra.muted
                )
                if (chunk.relatedNorms.isNotBlank()) {
                    Text(
                        text = "Concordancias / Reformas: ${chunk.relatedNorms}",
                        style = MaterialTheme.typography.labelMedium,
                        color = extra.bronze
                    )
                }
                Text(
                    text = chunk.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.muted
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onDeleteCustom != null) {
                        TextButton(onClick = onDeleteCustom) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar documento", modifier = Modifier.size(16.dp), tint = extra.errorText)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Eliminar", color = extra.errorText)
                        }
                    }
                    TextButton(onClick = onSaveCitation) {
                        Icon(Icons.Outlined.BookmarkAdded, contentDescription = null, modifier = Modifier.size(16.dp), tint = extra.bronze)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Guardar", color = extra.text)
                    }
                    TextButton(onClick = onAskInChat) {
                        Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(16.dp), tint = extra.bronze)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Consultar en Chat", color = extra.bronze, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun IndexFeatureTriad(isWide: Boolean) {
    val items = listOf(
        Triple(Icons.Outlined.Description, "Cita verificable", "Cada respuesta indica de qué fragmento proviene."),
        Triple(Icons.Outlined.VerifiedUser, "Corpus controlado", "Semilla oficial complementada con tus documentos."),
        Triple(Icons.Outlined.Public, "Fuentes oficiales", "Vinculado con BACN, PJ y CSJ del Paraguay.")
    )

    if (isWide) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items.forEach { (icon, title, desc) ->
                IndexTriadCard(
                    icon = icon,
                    title = title,
                    description = desc,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items.forEach { (icon, title, desc) ->
                IndexTriadCard(
                    icon = icon,
                    title = title,
                    description = desc,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun IndexTriadCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    val extra = MaterialTheme.lexiaColors
    Surface(
        color = extra.paper,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, extra.line),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = extra.bronze,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = extra.text
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = extra.muted
            )
        }
    }
}

@Composable
private fun SavedCitationsTab(
    savedCitationsState: UiState<List<SavedCitationRecord>>,
    onAskInChat: (String) -> Unit,
    onDeleteCitation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = MaterialTheme.lexiaColors
    Box(modifier = modifier) {
    when (savedCitationsState) {
        is UiState.Loading -> {
            LinearProgressIndicator(
                color = extra.bronze,
                trackColor = extra.line,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        }
        is UiState.Error -> {
            Surface(
                color = extra.errorBg,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = savedCitationsState.message,
                    color = extra.errorText,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        is UiState.Success -> {
            val items = savedCitationsState.data
            if (items.isEmpty()) {
                Surface(
                    color = extra.paper,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, extra.line),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkAdded,
                            contentDescription = null,
                            tint = extra.bronze,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Aún no guardaste citas normativas.",
                            style = TextStyle(
                                fontFamily = LibreBaskervilleFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = extra.text
                        )
                        Text(
                            text = "Guarda artículos desde el buscador vectorial o respuestas del chat para sincronizarlos en tu cuenta.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extra.muted
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items, key = { it.id }) { cit ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = extra.paper),
                            border = BorderStroke(1.dp, extra.line),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${cit.fuero} · ${cit.sourceName}".uppercase(),
                                        style = TextStyle(
                                            fontFamily = SourceSans3FontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            letterSpacing = 1.2.sp
                                        ),
                                        color = extra.bronze,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { onDeleteCitation(cit.id) }) {
                                        Icon(
                                            Icons.Outlined.BookmarkRemove,
                                            contentDescription = "Eliminar cita",
                                            modifier = Modifier.size(18.dp),
                                            tint = extra.errorText
                                        )
                                    }
                                }
                                Text(
                                    text = cit.title,
                                    style = TextStyle(
                                        fontFamily = LibreBaskervilleFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    ),
                                    color = extra.text
                                )
                                Text(
                                    text = cit.excerpt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extra.muted,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = {
                                        onAskInChat("Profundiza el alcance académico de: ${cit.title}\n\n${cit.excerpt.take(600)}")
                                    }) {
                                        Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(16.dp), tint = extra.bronze)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Analizar en Chat", color = extra.bronze, fontWeight = FontWeight.Bold)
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
}

@Composable
private fun PasteLegalDocumentDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, fuero: String, text: String) -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    var title by remember { mutableStateOf("") }
    var fuero by remember { mutableStateOf("Constitucional") }
    var bodyText by remember { mutableStateOf("") }
    var fueroExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extra.paper,
        titleContentColor = extra.text,
        textContentColor = extra.text,
        title = {
            Text(
                text = "Indexar documento o estructura",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título del cuerpo legal o estructura") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Fuero:", style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(onClick = { fueroExpanded = true }) {
                        Text(fuero)
                    }
                    DropdownMenu(
                        expanded = fueroExpanded,
                        onDismissRequest = { fueroExpanded = false }
                    ) {
                        ParaguayLegalCatalog.fueros.filter { it != "Todos" }.forEach { f ->
                            DropdownMenuItem(
                                text = { Text(f) },
                                onClick = {
                                    fuero = f
                                    fueroExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = bodyText,
                    onValueChange = { bodyText = it },
                    label = { Text("Contenido (se fragmentará por artículos/secciones)") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, fuero, bodyText) },
                enabled = bodyText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.bronze,
                    contentColor = extra.onBronze
                )
            ) {
                Text("Indexar ahora")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = extra.muted)
            }
        }
    )
}

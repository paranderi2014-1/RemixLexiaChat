package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.catalog.ParaguayLegalCatalog
import com.example.data.remote.CaseActionRecord
import com.example.data.remote.LegalCaseRecord
import com.example.ui.DespachoViewModel
import com.example.ui.UiState
import com.example.ui.components.SearchPillField
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.lexiaColors
import java.io.BufferedReader
import java.io.InputStreamReader

@Composable
fun DespachoExpedientesTab(
    casesState: UiState<List<LegalCaseRecord>>,
    caseActionsState: UiState<List<CaseActionRecord>>,
    activeCaseId: String?,
    despachoViewModel: DespachoViewModel,
    onActivateCaseInChat: (String?) -> Unit,
    onImportCaseDocument: (title: String, fuero: String, rawText: String, caseId: String, confidentiality: String) -> Unit,
    onAskInChat: (String) -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var editingCase by remember { mutableStateOf<LegalCaseRecord?>(null) }
    var showCaseEditor by remember { mutableStateOf(false) }
    var actionTargetCaseId by remember { mutableStateOf<String?>(null) }
    var docImportTargetCase by remember { mutableStateOf<LegalCaseRecord?>(null) }

    val selectedTimelineId by despachoViewModel.selectedTimelineCaseId.collectAsStateWithLifecycle()
    val extractionReport by despachoViewModel.extractionReport.collectAsStateWithLifecycle()
    val analogousResult by despachoViewModel.analogousResult.collectAsStateWithLifecycle()

    val caseDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val target = docImportTargetCase
        if (uri != null && target != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use { s ->
                    BufferedReader(InputStreamReader(s)).readText()
                }.orEmpty()
                if (text.isNotBlank()) {
                    val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "Documento del expediente"
                    onImportCaseDocument(fileName, target.fuero, text, target.id, target.confidentiality)
                    despachoViewModel.runFactExtraction(fileName, text, target.fuero)
                }
            }
        }
        docImportTargetCase = null
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchPillField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Buscar expediente, cliente o N°…",
                modifier = Modifier
                    .weight(1f)
                    .testTag("cases_search_input")
            )
            Button(
                onClick = {
                    editingCase = null
                    showCaseEditor = true
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("create_case_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Nuevo")
            }
        }

        when (casesState) {
            is UiState.Loading -> {
                LinearProgressIndicator(color = extra.bronze, trackColor = extra.line, modifier = Modifier.fillMaxWidth())
            }
            is UiState.Error -> {
                Surface(color = extra.errorBg, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(casesState.message, color = extra.errorText, modifier = Modifier.padding(16.dp))
                }
            }
            is UiState.Success -> {
                val filtered = casesState.data.filter { c ->
                    searchQuery.isBlank() ||
                        c.caratula.contains(searchQuery, ignoreCase = true) ||
                        c.clientName.contains(searchQuery, ignoreCase = true) ||
                        c.caseNumber.contains(searchQuery, ignoreCase = true)
                }

                if (filtered.isEmpty()) {
                    Surface(
                        color = extra.paper,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, extra.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Sin expedientes registrados",
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = LibreBaskervilleFontFamily),
                                color = extra.text
                            )
                            Text(
                                text = "Creá tu primer expediente digital con cliente, contraparte, hechos, pruebas, control de conflictos y documentos aislados por caso.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = extra.muted
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (extractionReport != null) {
                            item {
                                Surface(
                                    color = extra.warningBg,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, extra.line),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Extracción Estructurada de Entidades IA", fontWeight = FontWeight.Bold, color = extra.warningText)
                                        Text("Partes: ${extractionReport!!.parties.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = extra.text)
                                        Text("Fechas/Plazos: ${extractionReport!!.keyDatesAndDeadlines.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = extra.text)
                                        Text("Obligaciones/Montos: ${extractionReport!!.monetaryAmountsAndObligations.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = extra.text)
                                        Text("Riesgos: ${extractionReport!!.proceduralRisks.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = extra.errorText)
                                    }
                                }
                            }
                        }

                        if (!analogousResult.isNullOrBlank()) {
                            item {
                                Surface(
                                    color = extra.paper,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, extra.bronze.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Jurisprudencia Análoga CSJ / Precedentes", fontWeight = FontWeight.Bold, color = extra.bronze)
                                        Text(analogousResult.orEmpty(), style = MaterialTheme.typography.bodySmall, color = extra.text)
                                    }
                                }
                            }
                        }

                        items(filtered, key = { it.id }) { legalCase ->
                            val isActiveInChat = legalCase.id == activeCaseId
                            val isTimelineOpen = legalCase.id == selectedTimelineId
                            Card(
                                colors = CardDefaults.cardColors(containerColor = extra.paper),
                                border = BorderStroke(1.dp, if (isActiveInChat) extra.bronze else extra.line),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${legalCase.fuero} · ${legalCase.status}".uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = extra.bronze,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(color = extra.warningBg, shape = CircleShape) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = extra.warningText)
                                                Text(legalCase.confidentiality, style = MaterialTheme.typography.labelSmall, color = extra.warningText)
                                            }
                                        }
                                    }

                                    Text(
                                        text = legalCase.caratula,
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = LibreBaskervilleFontFamily),
                                        color = extra.text
                                    )
                                    Text(
                                        text = "Cliente: ${legalCase.clientName} | Contraparte: ${legalCase.counterparty.ifBlank { "No consignada" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extra.muted
                                    )
                                    if (legalCase.court.isNotBlank() || legalCase.caseNumber.isNotBlank()) {
                                        Text(
                                            text = "Juzgado: ${legalCase.court.ifBlank { "-" }} · Exp. ${legalCase.caseNumber.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = extra.text
                                        )
                                    }
                                    if (legalCase.conflictCheckNote.contains("conflicto", ignoreCase = true) && !legalCase.conflictCheckNote.startsWith("Sin conflicto")) {
                                        Surface(color = extra.errorBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = legalCase.conflictCheckNote,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extra.errorText,
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                    }
                                    if (legalCase.factsSummary.isNotBlank()) {
                                        Text(
                                            text = legalCase.factsSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = extra.muted,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    HorizontalDivider(color = extra.line)

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                onActivateCaseInChat(if (isActiveInChat) null else legalCase.id)
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = if (isActiveInChat) "Memoria Activa" else "Usar en Chat",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                despachoViewModel.selectTimelineCase(if (isTimelineOpen) null else legalCase.id)
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Actuaciones", maxLines = 1)
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        TextButton(onClick = {
                                            docImportTargetCase = legalCase
                                            caseDocPicker.launch(arrayOf("text/plain", "text/markdown", "text/csv"))
                                        }) {
                                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Doc. privado")
                                        }
                                        TextButton(onClick = {
                                            despachoViewModel.runAnalogousCaseSearch(
                                                "${legalCase.caratula}\n${legalCase.factsSummary}\n${legalCase.claims}",
                                                legalCase.fuero,
                                                legalCase
                                            )
                                        }) {
                                            Icon(Icons.Outlined.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Análogos CSJ")
                                        }
                                        TextButton(onClick = {
                                            editingCase = legalCase
                                            showCaseEditor = true
                                        }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Editar", modifier = Modifier.size(16.dp))
                                        }
                                        TextButton(onClick = {
                                            despachoViewModel.deleteLegalCase(legalCase.id, legalCase.caratula)
                                        }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar", modifier = Modifier.size(16.dp), tint = extra.errorText)
                                        }
                                    }

                                    if (isTimelineOpen) {
                                        HorizontalDivider(color = extra.line)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Línea de tiempo procesal", style = MaterialTheme.typography.titleSmall, color = extra.text)
                                            TextButton(onClick = { actionTargetCaseId = legalCase.id }) {
                                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Text("Agregar actuación")
                                            }
                                        }
                                        val actions = (caseActionsState as? UiState.Success)?.data.orEmpty()
                                        if (actions.isEmpty()) {
                                            Text("Sin actuaciones cargadas aún.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                                        } else {
                                            actions.forEach { act ->
                                                Surface(
                                                    color = extra.ivory,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp)) {
                                                        Text("${act.actionDateLabel} · ${act.actionType}", style = MaterialTheme.typography.labelSmall, color = extra.bronze, fontWeight = FontWeight.Bold)
                                                        Text(act.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = extra.text)
                                                        if (act.notes.isNotBlank()) {
                                                            Text(act.notes, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        TextButton(onClick = {
                                            onActivateCaseInChat(legalCase.id)
                                            onAskInChat("Analiza la estrategia procesal completa del expediente '${legalCase.caratula}' según las actuaciones recientes.")
                                        }) {
                                            Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(16.dp), tint = extra.bronze)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Consultar este caso en Chat", color = extra.bronze, fontWeight = FontWeight.Bold)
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

    if (showCaseEditor) {
        CaseEditorDialog(
            initial = editingCase,
            onDismiss = { showCaseEditor = false },
            onCheckConflict = { cli, contra -> despachoViewModel.checkConflict(cli, contra, editingCase?.id) },
            onSave = { caratula, client, contra, court, num, fuero, status, conf, facts, claims, defenses, evidence ->
                despachoViewModel.saveLegalCase(
                    existingCaseId = editingCase?.id,
                    caratula = caratula,
                    clientName = client,
                    counterparty = contra,
                    court = court,
                    caseNumber = num,
                    fuero = fuero,
                    status = status,
                    confidentiality = conf,
                    factsSummary = facts,
                    claims = claims,
                    defenses = defenses,
                    evidenceNotes = evidence
                )
                showCaseEditor = false
            }
        )
    }

    if (actionTargetCaseId != null) {
        CaseActionDialog(
            onDismiss = { actionTargetCaseId = null },
            onSave = { type, title, notes, dateLabel ->
                despachoViewModel.addCaseAction(actionTargetCaseId!!, type, title, notes, dateLabel)
                actionTargetCaseId = null
            }
        )
    }
}

@Composable
private fun CaseEditorDialog(
    initial: LegalCaseRecord?,
    onDismiss: () -> Unit,
    onCheckConflict: (client: String, counterparty: String) -> com.example.data.domain.ConflictCheckResult,
    onSave: (String, String, String, String, String, String, String, String, String, String, String, String) -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    var caratula by remember { mutableStateOf(initial?.caratula.orEmpty()) }
    var client by remember { mutableStateOf(initial?.clientName.orEmpty()) }
    var counterparty by remember { mutableStateOf(initial?.counterparty.orEmpty()) }
    var court by remember { mutableStateOf(initial?.court.orEmpty()) }
    var caseNumber by remember { mutableStateOf(initial?.caseNumber.orEmpty()) }
    var fuero by remember { mutableStateOf(initial?.fuero ?: "Civil y Comercial") }
    var status by remember { mutableStateOf(initial?.status ?: "ACTIVO") }
    var confidentiality by remember { mutableStateOf(initial?.confidentiality ?: "CONFIDENCIAL") }
    var facts by remember { mutableStateOf(initial?.factsSummary.orEmpty()) }
    var claims by remember { mutableStateOf(initial?.claims.orEmpty()) }
    var defenses by remember { mutableStateOf(initial?.defenses.orEmpty()) }
    var evidence by remember { mutableStateOf(initial?.evidenceNotes.orEmpty()) }
    var fueroMenu by remember { mutableStateOf(false) }

    val conflictPreview = remember(client, counterparty) { onCheckConflict(client, counterparty) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extra.paper,
        title = { Text(if (initial == null) "Nuevo Expediente Digital" else "Editar Expediente") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(value = caratula, onValueChange = { caratula = it }, label = { Text("Carátula*") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Cliente*") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = counterparty, onValueChange = { counterparty = it }, label = { Text("Contraparte") }, modifier = Modifier.fillMaxWidth())
                    if (conflictPreview.hasConflict) {
                        Surface(color = extra.errorBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            Text(conflictPreview.warnings.joinToString("\n"), color = extra.errorText, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = court, onValueChange = { court = it }, label = { Text("Juzgado") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = caseNumber, onValueChange = { caseNumber = it }, label = { Text("N° Exp.") }, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { fueroMenu = true }) { Text("Fuero: $fuero") }
                        DropdownMenu(expanded = fueroMenu, onDismissRequest = { fueroMenu = false }) {
                            ParaguayLegalCatalog.fueros.filter { it != "Todos" }.forEach { f ->
                                DropdownMenuItem(text = { Text(f) }, onClick = { fuero = f; fueroMenu = false })
                            }
                        }
                        OutlinedButton(onClick = {
                            confidentiality = when (confidentiality) {
                                "ESTANDAR" -> "CONFIDENCIAL"
                                "CONFIDENCIAL" -> "RESERVADO"
                                else -> "ESTANDAR"
                            }
                        }) { Text(confidentiality) }
                    }
                    OutlinedTextField(value = facts, onValueChange = { facts = it }, label = { Text("Hechos clave") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = claims, onValueChange = { claims = it }, label = { Text("Pretensiones") }, minLines = 2, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = defenses, onValueChange = { defenses = it }, label = { Text("Defensas / Excepciones") }, minLines = 2, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = evidence, onValueChange = { evidence = it }, label = { Text("Pruebas inventariadas") }, minLines = 2, maxLines = 3, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(caratula, client, counterparty, court, caseNumber, fuero, status, confidentiality, facts, claims, defenses, evidence) },
                enabled = caratula.isNotBlank() && client.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze)
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = extra.muted) }
        }
    )
}

@Composable
private fun CaseActionDialog(
    onDismiss: () -> Unit,
    onSave: (type: String, title: String, notes: String, dateLabel: String) -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    var actionType by remember { mutableStateOf("ACTUACION") }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var dateLabel by remember { mutableStateOf("Hoy") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extra.paper,
        title = { Text("Nueva Actuación Procesal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ACTUACION", "ESCRITO", "AUDIENCIA", "NOTIFICACION", "RESOLUCION").take(3).forEach { t ->
                        OutlinedButton(onClick = { actionType = t }) { Text(t.take(6)) }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título de actuación*") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dateLabel, onValueChange = { dateLabel = it }, label = { Text("Fecha (ej. 27/11/2026)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Detalle / Providencia") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(actionType, title, notes, dateLabel) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze)
            ) { Text("Registrar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = extra.muted) }
        }
    )
}

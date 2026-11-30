package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.catalog.LegalTemplateSpec
import com.example.data.catalog.ParaguayLegalCatalog
import com.example.data.remote.LegalCaseRecord
import com.example.data.remote.LegalDraftRecord
import com.example.ui.DespachoViewModel
import com.example.ui.UiState
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.lexiaColors

@Composable
fun DespachoProductividadTab(
    draftsState: UiState<List<LegalDraftRecord>>,
    activeCase: LegalCaseRecord?,
    casesList: List<LegalCaseRecord>,
    despachoViewModel: DespachoViewModel,
    isBusyAi: Boolean
) {
    val extra = MaterialTheme.lexiaColors
    val context = LocalContext.current
    var modeIndex by rememberSaveable { mutableIntStateOf(0) }

    val contractReport by despachoViewModel.contractReport.collectAsStateWithLifecycle()
    val comparisonReport by despachoViewModel.comparisonReport.collectAsStateWithLifecycle()
    val diffSegments by despachoViewModel.diffSegments.collectAsStateWithLifecycle()
    val hearingReport by despachoViewModel.hearingReport.collectAsStateWithLifecycle()

    var selectedTemplate by remember { mutableStateOf(ParaguayLegalCatalog.legalTemplates.first()) }
    var draftInstructions by rememberSaveable { mutableStateOf("") }
    var editingDraft by remember { mutableStateOf<LegalDraftRecord?>(null) }

    var contractText by rememberSaveable { mutableStateOf("") }
    var versionAText by rememberSaveable { mutableStateOf("") }
    var versionBText by rememberSaveable { mutableStateOf("") }
    var hearingTopic by rememberSaveable { mutableStateOf("") }

    val modes = listOf("Plantillas y Borradores", "Contratos", "Comparador", "Audiencias")

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            modes.forEachIndexed { idx, label ->
                val selected = modeIndex == idx
                Surface(
                    color = if (selected) extra.chipActiveBg else extra.paper,
                    shape = CircleShape,
                    border = if (selected) null else BorderStroke(1.dp, extra.line),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { modeIndex = idx }
                        .testTag("productivity_mode_$idx")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) extra.chipActiveText else extra.text,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (modeIndex) {
                0 -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = extra.paper),
                            border = BorderStroke(1.dp, extra.line),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Redacción Jurídica Guiada (10 Plantillas Paraguay)",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = LibreBaskervilleFontFamily),
                                    color = extra.text
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ParaguayLegalCatalog.legalTemplates.forEach { tpl ->
                                        val active = tpl.key == selectedTemplate.key
                                        Surface(
                                            color = if (active) extra.bronze else extra.ivory,
                                            shape = CircleShape,
                                            border = BorderStroke(1.dp, if (active) extra.bronze else extra.line),
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { selectedTemplate = tpl }
                                        ) {
                                            Text(
                                                text = tpl.title.substringBefore("(").trim(),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (active) extra.onBronze else extra.text,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(color = extra.ivory, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("${selectedTemplate.title} · ${selectedTemplate.fuero}", fontWeight = FontWeight.Bold, color = extra.bronze)
                                        Text("Datos sugeridos: ${selectedTemplate.requiredFactsHint}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                                        Text("Normativa: ${selectedTemplate.normativeRefs}", style = MaterialTheme.typography.labelSmall, color = extra.text)
                                    }
                                }

                                OutlinedTextField(
                                    value = draftInstructions,
                                    onValueChange = { draftInstructions = it },
                                    label = { Text("Hechos, partes, montos e instrucciones del escrito") },
                                    minLines = 3,
                                    maxLines = 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("draft_instructions_input")
                                )

                                Button(
                                    onClick = {
                                        despachoViewModel.generateDraftFromTemplate(
                                            selectedTemplate,
                                            draftInstructions.ifBlank { selectedTemplate.requiredFactsHint },
                                            activeCase
                                        )
                                    },
                                    enabled = !isBusyAi,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("generate_draft_button")
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Generar Borrador con IA (Estado: BORRADOR)")
                                }
                            }
                        }
                    }

                    val drafts = (draftsState as? UiState.Success)?.data.orEmpty()
                    items(drafts, key = { it.id }) { draft ->
                        val (stBg, stText) = when (draft.status) {
                            "APROBADO" -> extra.successBg to extra.successText
                            "EN_REVISION" -> extra.warningBg to extra.warningText
                            else -> extra.ivory to extra.bronze
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = extra.paper),
                            border = BorderStroke(1.dp, extra.line),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${draft.fuero} · v${draft.version}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extra.bronze,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(color = stBg, shape = CircleShape) {
                                        Text(
                                            text = draft.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = stText,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Text(draft.title, style = MaterialTheme.typography.titleMedium, color = extra.text)
                                Text(
                                    text = draft.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extra.muted,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (draft.sourcesSummary.isNotBlank()) {
                                    Text("Fuentes: ${draft.sourcesSummary}", style = MaterialTheme.typography.labelSmall, color = extra.bronze)
                                }
                                HorizontalDivider(color = extra.line)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TextButton(onClick = { editingDraft = draft }) {
                                        Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Editar / Revisar")
                                    }
                                    if (draft.status != "APROBADO") {
                                        TextButton(onClick = {
                                            despachoViewModel.updateDraftRevision(
                                                draft = draft,
                                                newContent = draft.content,
                                                newStatus = "APROBADO",
                                                reviewNotes = "Aprobado por profesional matriculado.",
                                                incrementVersion = false
                                            )
                                        }) {
                                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = extra.successText)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Aprobar", color = extra.successText)
                                        }
                                    }
                                    TextButton(onClick = {
                                        despachoViewModel.logExportAction(draft.title, draft.id)
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, draft.title)
                                            putExtra(Intent.EXTRA_TEXT, "${draft.title}\n\n${draft.content}")
                                        }
                                        context.startActivity(Intent.createChooser(send, "Exportar borrador"))
                                    }) {
                                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = extra.bronze)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Exportar", color = extra.bronze)
                                    }
                                    TextButton(onClick = { despachoViewModel.deleteDraft(draft.id, draft.title) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar", modifier = Modifier.size(16.dp), tint = extra.errorText)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = extra.paper),
                            border = BorderStroke(1.dp, extra.line),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Revisor de Contratos y Riesgos (Paraguay)", style = MaterialTheme.typography.titleMedium.copy(fontFamily = LibreBaskervilleFontFamily), color = extra.text)
                                OutlinedTextField(
                                    value = contractText,
                                    onValueChange = { contractText = it },
                                    label = { Text("Pega aquí las cláusulas del contrato a auditar") },
                                    minLines = 5,
                                    maxLines = 9,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = { despachoViewModel.runContractAnalysis(contractText, activeCase?.fuero ?: "Civil y Comercial", activeCase) },
                                    enabled = !isBusyAi && contractText.isNotBlank(),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Outlined.Policy, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Detectar Cláusulas Riesgosas y Omisiones")
                                }
                            }
                        }
                    }

                    contractReport?.let { rep ->
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = extra.paper),
                                border = BorderStroke(1.dp, extra.bronze.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Dictamen Contractual · Riesgo Global: ${rep.overallRiskLevel}", fontWeight = FontWeight.Bold, color = extra.bronze)
                                    Text(rep.executiveSummary, style = MaterialTheme.typography.bodyMedium, color = extra.text)
                                    if (rep.missingClauses.isNotEmpty()) {
                                        Text("Cláusulas faltantes:", fontWeight = FontWeight.Bold, color = extra.text)
                                        rep.missingClauses.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = extra.muted) }
                                    }
                                    rep.riskyClauses.forEach { cl ->
                                        val (bg, fg) = when (cl.severity) {
                                            "CRITICO", "ALTO" -> extra.errorBg to extra.errorText
                                            "MEDIO" -> extra.warningBg to extra.warningText
                                            else -> extra.successBg to extra.successText
                                        }
                                        Surface(color = bg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text("${cl.clauseName} [${cl.severity}]", fontWeight = FontWeight.Bold, color = fg)
                                                Text(cl.legalFinding, style = MaterialTheme.typography.bodySmall, color = extra.text)
                                                if (cl.paraguayReference.isNotBlank()) {
                                                    Text("Base: ${cl.paraguayReference}", style = MaterialTheme.typography.labelSmall, color = extra.bronze)
                                                }
                                                if (cl.suggestedRedline.isNotBlank()) {
                                                    Text("Redacción sugerida: ${cl.suggestedRedline}", style = MaterialTheme.typography.bodySmall, color = extra.text)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = extra.paper),
                            border = BorderStroke(1.dp, extra.line),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Comparador de Versiones e Impacto Legal", style = MaterialTheme.typography.titleMedium.copy(fontFamily = LibreBaskervilleFontFamily), color = extra.text)
                                OutlinedTextField(
                                    value = versionAText,
                                    onValueChange = { versionAText = it },
                                    label = { Text("Versión A (texto original)") },
                                    minLines = 4,
                                    maxLines = 7,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = versionBText,
                                    onValueChange = { versionBText = it },
                                    label = { Text("Versión B (texto modificado / contrapropuesta)") },
                                    minLines = 4,
                                    maxLines = 7,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        despachoViewModel.runDocumentComparison(
                                            "Versión A", versionAText, "Versión B", versionBText,
                                            activeCase?.fuero ?: "Civil y Comercial"
                                        )
                                    },
                                    enabled = !isBusyAi && versionAText.isNotBlank() && versionBText.isNotBlank(),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Comparar Diferencias e Impacto Jurídico")
                                }
                            }
                        }
                    }

                    comparisonReport?.let { comp ->
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = extra.paper),
                                border = BorderStroke(1.dp, extra.bronze.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Impacto Jurídico de los Cambios", fontWeight = FontWeight.Bold, color = extra.bronze)
                                    Text(comp.summary, style = MaterialTheme.typography.bodyMedium, color = extra.text)
                                    Text(comp.legalImpact, style = MaterialTheme.typography.bodySmall, color = extra.text)
                                    if (diffSegments.any { it.changeType != "UNCHANGED" }) {
                                        Text("Diferencias textuales detectadas:", fontWeight = FontWeight.Bold, color = extra.text)
                                        diffSegments.filter { it.changeType != "UNCHANGED" }.take(12).forEach { seg ->
                                            val prefix = if (seg.changeType == "ADDED") "+ " else "- "
                                            val color = if (seg.changeType == "ADDED") extra.successText else extra.errorText
                                            Text("$prefix${seg.lineText}", style = MaterialTheme.typography.bodySmall, color = color)
                                        }
                                    }
                                    if (comp.actionChecklist.isNotEmpty()) {
                                        Text("Lista de verificación:", fontWeight = FontWeight.Bold, color = extra.text)
                                        comp.actionChecklist.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = extra.muted) }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = extra.paper),
                            border = BorderStroke(1.dp, extra.line),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Preparación Estratégica de Audiencias", style = MaterialTheme.typography.titleMedium.copy(fontFamily = LibreBaskervilleFontFamily), color = extra.text)
                                OutlinedTextField(
                                    value = hearingTopic,
                                    onValueChange = { hearingTopic = it },
                                    label = { Text("Tipo de audiencia, objetivo y puntos controvertidos") },
                                    minLines = 3,
                                    maxLines = 6,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = { despachoViewModel.runHearingPrep(hearingTopic, activeCase?.fuero ?: "Civil y Comercial", activeCase) },
                                    enabled = !isBusyAi && hearingTopic.isNotBlank(),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Outlined.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Generar Guion y Preguntas de Audiencia")
                                }
                            }
                        }
                    }

                    hearingReport?.let { rep ->
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = extra.paper),
                                border = BorderStroke(1.dp, extra.bronze.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Estrategia para Audiencia", fontWeight = FontWeight.Bold, color = extra.bronze)
                                    Text(rep.strategySummary, style = MaterialTheme.typography.bodyMedium, color = extra.text)
                                    Text("Argumentos clave:", fontWeight = FontWeight.Bold, color = extra.text)
                                    rep.keyArguments.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = extra.muted) }
                                    Text("Preguntas estratégicas:", fontWeight = FontWeight.Bold, color = extra.text)
                                    rep.strategicQuestions.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = extra.text) }
                                    Text("Objeciones anticipadas:", fontWeight = FontWeight.Bold, color = extra.errorText)
                                    rep.anticipatedObjections.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = extra.muted) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingDraft != null) {
        val target = editingDraft!!
        var draftBody by remember(target.id) { mutableStateOf(target.content) }
        var notes by remember(target.id) { mutableStateOf(target.reviewNotes) }
        AlertDialog(
            onDismissRequest = { editingDraft = null },
            containerColor = extra.paper,
            title = { Text("Revisión Humana · v${target.version}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftBody,
                        onValueChange = { draftBody = it },
                        label = { Text("Contenido del documento") },
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Observaciones de revisión letrada") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        despachoViewModel.updateDraftRevision(target, draftBody, "EN_REVISION", notes, incrementVersion = true)
                        editingDraft = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze)
                ) { Text("Guardar v${target.version + 1}") }
            },
            dismissButton = {
                TextButton(onClick = { editingDraft = null }) { Text("Cancelar", color = extra.muted) }
            }
        )
    }
}

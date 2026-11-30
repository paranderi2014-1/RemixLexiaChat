package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Security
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.catalog.ParaguayLegalCatalog
import com.example.data.remote.AuditLogRecord
import com.example.data.remote.ClientLeadRecord
import com.example.ui.DespachoViewModel
import com.example.ui.UiState
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.lexiaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DespachoAuditoriaYCaptacionTab(
    auditLogsState: UiState<List<AuditLogRecord>>,
    leadsState: UiState<List<ClientLeadRecord>>,
    despachoViewModel: DespachoViewModel,
    isBusyAi: Boolean
) {
    val extra = MaterialTheme.lexiaColors
    var sectionIndex by rememberSaveable { mutableIntStateOf(0) } // 0=Captación CRM, 1=Auditoría y Seguridad
    var showPurgeConfirm by remember { mutableStateOf(false) }

    var clientName by rememberSaveable { mutableStateOf("") }
    var contactInfo by rememberSaveable { mutableStateOf("") }
    var legalArea by rememberSaveable { mutableStateOf("Civil y Comercial") }
    var description by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Captación de Clientes", "Auditoría y Confidencialidad").forEachIndexed { idx, label ->
                val active = sectionIndex == idx
                Surface(
                    color = if (active) extra.chipActiveBg else extra.paper,
                    shape = CircleShape,
                    border = if (active) null else BorderStroke(1.dp, extra.line),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { sectionIndex = idx }
                        .testTag("audit_crm_section_$idx")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) extra.chipActiveText else extra.text,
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
            if (sectionIndex == 0) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = extra.paper),
                        border = BorderStroke(1.dp, extra.line),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Admisión Preliminar de Consultantes",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = LibreBaskervilleFontFamily),
                                color = extra.text
                            )
                            Text(
                                text = "Clasifica urgencia y genera un resumen estructurado para evaluación del estudio sin emitir dictamen definitivo ni prometer resultados.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extra.muted
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ParaguayLegalCatalog.fueros.filter { it != "Todos" }.forEach { area ->
                                    val selected = legalArea == area
                                    Surface(
                                        color = if (selected) extra.bronze else extra.ivory,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, if (selected) extra.bronze else extra.line),
                                        modifier = Modifier.clip(CircleShape).clickable { legalArea = area }
                                    ) {
                                        Text(
                                            text = area,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) extra.onBronze else extra.text,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = clientName,
                                onValueChange = { clientName = it },
                                label = { Text("Nombre del consultante*") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = contactInfo,
                                onValueChange = { contactInfo = it },
                                label = { Text("Teléfono o correo") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Relato breve de la situación jurídica*") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    despachoViewModel.submitClientLead(clientName, contactInfo, legalArea, description)
                                    clientName = ""
                                    contactInfo = ""
                                    description = ""
                                },
                                enabled = !isBusyAi && clientName.isNotBlank() && description.isNotBlank(),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("submit_client_lead_button")
                            ) {
                                Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Evaluar Triaje y Registrar Prospecto")
                            }
                        }
                    }
                }

                val leads = (leadsState as? UiState.Success)?.data.orEmpty()
                items(leads, key = { it.id }) { lead ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = extra.paper),
                        border = BorderStroke(1.dp, extra.line),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${lead.legalArea} · ${lead.urgency}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = extra.bronze)
                                Surface(color = extra.successBg, shape = CircleShape) {
                                    Text(lead.status, style = MaterialTheme.typography.labelSmall, color = extra.successText, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                            Text("${lead.clientName} (${lead.contactInfo.ifBlank { "Sin contacto" }})", style = MaterialTheme.typography.titleMedium, color = extra.text)
                            if (lead.aiSummary.isNotBlank()) {
                                Text("Resumen estudio: ${lead.aiSummary}", style = MaterialTheme.typography.bodySmall, color = extra.text)
                            }
                            if (lead.aiGuidance.isNotBlank()) {
                                Text("Orientación preliminar: ${lead.aiGuidance}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                            }
                            HorizontalDivider(color = extra.line)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (lead.status != "CONVERTIDO") {
                                    OutlinedButton(
                                        onClick = { despachoViewModel.convertLeadToCase(lead) },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.FolderShared, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Convertir a Expediente")
                                    }
                                    TextButton(onClick = { despachoViewModel.updateLeadStatus(lead.id, "AGENDADO") }) {
                                        Text("Agendar")
                                    }
                                }
                                TextButton(onClick = { despachoViewModel.deleteLead(lead.id) }) {
                                    Text("Descartar", color = extra.errorText)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = extra.paper),
                        border = BorderStroke(1.dp, extra.line),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Security, contentDescription = null, tint = extra.bronze)
                                Text(
                                    text = "Gobernanza, Confidencialidad y Retención",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = LibreBaskervilleFontFamily),
                                    color = extra.text
                                )
                            }
                            Text(
                                text = "• Aislamiento estricto: cada documento privado y consulta vinculada queda encapsulada en tu UID y filtrada por expediente activo.\n• Trazabilidad inalterable: todas las verificaciones de citas, análisis de contratos, aprobaciones y exportaciones se registran en bitácora.\n• Control de retención: podés purgar en cualquier momento los documentos locales y el historial de auditoría.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extra.muted
                            )
                            OutlinedButton(
                                onClick = { showPurgeConfirm = true },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, extra.errorText.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth().testTag("purge_retention_button")
                            ) {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = extra.errorText, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Purgar documentos locales y bitácora", color = extra.errorText)
                            }
                        }
                    }
                }

                val logs = (auditLogsState as? UiState.Success)?.data.orEmpty()
                items(logs, key = { it.id }) { log ->
                    val timeStr = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                        .format(log.createdAt?.toDate() ?: Date())
                    Surface(
                        color = extra.paper,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, extra.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(log.actionType, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = extra.bronze)
                                Text(timeStr, style = MaterialTheme.typography.labelSmall, color = extra.muted)
                            }
                            Text(log.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = extra.text)
                            if (log.details.isNotBlank()) {
                                Text(log.details, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                            }
                            if (log.sourceRefs.isNotBlank()) {
                                Text("Fuentes: ${log.sourceRefs}", style = MaterialTheme.typography.labelSmall, color = extra.bronze)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPurgeConfirm) {
        AlertDialog(
            onDismissRequest = { showPurgeConfirm = false },
            containerColor = extra.paper,
            title = { Text("Confirmar purga de retención") },
            text = { Text("Se eliminarán los fragmentos de documentos propios almacenados localmente en Room y los eventos previos de auditoría.") },
            confirmButton = {
                Button(
                    onClick = {
                        showPurgeConfirm = false
                        despachoViewModel.purgeLocalAndAuditRetention()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extra.errorText, contentColor = extra.paper)
                ) { Text("Purgar ahora") }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeConfirm = false }) { Text("Cancelar") }
            }
        )
    }
}

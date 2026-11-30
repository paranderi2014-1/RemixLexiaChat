package com.example.ui.screens

import android.content.Intent
import android.provider.CalendarContract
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
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.catalog.DeadlineDayType
import com.example.data.catalog.ParaguayLegalCatalog
import com.example.data.domain.ParaguayDeadlineCalculator
import com.example.data.remote.LegalCaseRecord
import com.example.data.remote.LegalTaskRecord
import com.example.ui.DespachoViewModel
import com.example.ui.UiState
import com.example.ui.theme.LibreBaskervilleFontFamily
import com.example.ui.theme.lexiaColors

@Composable
fun DespachoPlazosYAudienciasTab(
    tasksState: UiState<List<LegalTaskRecord>>,
    activeCase: LegalCaseRecord?,
    casesList: List<LegalCaseRecord>,
    despachoViewModel: DespachoViewModel
) {
    val extra = MaterialTheme.lexiaColors
    val context = LocalContext.current

    var selectedRule by remember { mutableStateOf(ParaguayLegalCatalog.deadlineRules.first()) }
    var useCustomRule by remember { mutableStateOf(false) }
    var customTitle by remember { mutableStateOf("Vencimiento procesal") }
    var customDaysText by remember { mutableStateOf("5") }
    var customDayType by remember { mutableStateOf(DeadlineDayType.HABILES) }
    var baseOffsetDays by remember { mutableIntStateOf(0) } // 0=hoy, -1=ayer, -2=hace 2 días
    var taskType by remember { mutableStateOf("PLAZO") }
    var taskNotes by remember { mutableStateOf("") }

    val baseEpochMs = remember(baseOffsetDays) {
        System.currentTimeMillis() + baseOffsetDays * 24L * 60L * 60L * 1000L
    }

    val preview by despachoViewModel.deadlinePreview.collectAsStateWithLifecycle()

    LaunchedEffect(selectedRule, useCustomRule, customDaysText, customDayType, baseOffsetDays, customTitle) {
        despachoViewModel.previewDeadline(
            rule = if (useCustomRule) null else selectedRule,
            customDays = customDaysText.toIntOrNull()?.coerceIn(1, 3650) ?: 5,
            dayType = customDayType,
            baseDateMs = baseEpochMs,
            customTitle = customTitle
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = extra.paper),
                border = BorderStroke(1.dp, extra.line),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Calculadora de Plazos Procesales (Paraguay)",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = LibreBaskervilleFontFamily),
                            color = extra.text,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = { useCustomRule = !useCustomRule }, shape = CircleShape) {
                            Text(if (useCustomRule) "Usar Regla CPC/CPP" else "Plazo Manual")
                        }
                    }

                    if (!useCustomRule) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ParaguayLegalCatalog.deadlineRules.forEach { rule ->
                                val active = rule.key == selectedRule.key
                                Surface(
                                    color = if (active) extra.bronze else extra.ivory,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, if (active) extra.bronze else extra.line),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { selectedRule = rule }
                                ) {
                                    Text(
                                        text = "${rule.title} (${rule.days}d)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) extra.onBronze else extra.text,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${selectedRule.codeRef} · ${selectedRule.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extra.muted
                        )
                    } else {
                        OutlinedTextField(
                            value = customTitle,
                            onValueChange = { customTitle = it },
                            label = { Text("Concepto del plazo o audiencia") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = customDaysText,
                                onValueChange = { customDaysText = it.filter(Char::isDigit).take(4) },
                                label = { Text("Días") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = {
                                customDayType = if (customDayType == DeadlineDayType.HABILES) DeadlineDayType.CORRIDOS else DeadlineDayType.HABILES
                            }) {
                                Text(customDayType.label)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Notificación:", style = MaterialTheme.typography.labelMedium, color = extra.muted)
                        listOf(0 to "Hoy", -1 to "Ayer", -3 to "Hace 3 días", -7 to "Hace 7 días").forEach { (offset, label) ->
                            val active = baseOffsetDays == offset
                            Surface(
                                color = if (active) extra.chipActiveBg else extra.ivory,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, extra.line),
                                modifier = Modifier.clip(CircleShape).clickable { baseOffsetDays = offset }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) extra.chipActiveText else extra.text,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    preview?.let { calc ->
                        Surface(
                            color = extra.successBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, extra.successText.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.Calculate, contentDescription = null, tint = extra.successText, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Vence: ${calc.formattedDueDate}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = extra.successText
                                    )
                                }
                                Text(
                                    text = "Notificación base: ${calc.formattedBaseDate} · Faltan ${calc.remainingCalendarDays} días · Urgencia: ${calc.urgency}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extra.text
                                )
                                if (calc.skippedHolidaysAndWeekends.isNotEmpty()) {
                                    Text(
                                        text = "Excluidos (inhábiles/feriados PY): ${calc.skippedHolidaysAndWeekends.take(4).joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extra.muted
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("PLAZO", "AUDIENCIA", "TAREA").forEach { t ->
                                OutlinedButton(
                                    onClick = { taskType = t },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (taskType == t) extra.chipActiveBg else extra.paper,
                                        contentColor = if (taskType == t) extra.chipActiveText else extra.text
                                    )
                                ) { Text(t) }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    despachoViewModel.saveCalculatedTask(
                                        caseId = activeCase?.id,
                                        title = if (useCustomRule) customTitle else selectedRule.title,
                                        taskType = taskType,
                                        calc = calc,
                                        notes = taskNotes
                                    )
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = extra.bronze, contentColor = extra.onBronze),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("save_deadline_button")
                            ) {
                                Icon(Icons.Outlined.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Guardar en Agenda")
                            }
                            OutlinedButton(
                                onClick = {
                                    val calIntent = Intent(Intent.ACTION_INSERT).apply {
                                        data = CalendarContract.Events.CONTENT_URI
                                        putExtra(CalendarContract.Events.TITLE, "LexIAPY · ${calc.ruleTitle}")
                                        putExtra(CalendarContract.Events.DESCRIPTION, "${calc.codeRef}\nCaso: ${activeCase?.caratula ?: "General"}")
                                        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, calc.dueDateEpochMs)
                                        putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
                                    }
                                    runCatching { context.startActivity(calIntent) }
                                },
                                shape = CircleShape,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.CalendarMonth, contentDescription = "Exportar a Calendario", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        when (tasksState) {
            is UiState.Success -> {
                if (tasksState.data.isEmpty()) {
                    item {
                        Surface(
                            color = extra.paper,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, extra.line),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No hay plazos ni audiencias agendadas todavía.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = extra.muted,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(tasksState.data, key = { it.id }) { task ->
                        val linkedCase = casesList.firstOrNull { it.id == task.caseId }
                        val (urgBg, urgText) = when (task.urgency) {
                            "CRITICA" -> extra.errorBg to extra.errorText
                            "ALTA" -> extra.warningBg to extra.warningText
                            else -> extra.successBg to extra.successText
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = extra.paper),
                            border = BorderStroke(1.dp, extra.line),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = { despachoViewModel.toggleTaskCompleted(task.id, !task.completed) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (task.completed) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                        contentDescription = "Marcar completado",
                                        tint = if (task.completed) extra.successText else extra.bronze
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = urgBg, shape = CircleShape) {
                                            Text(
                                                text = "${task.taskType} · ${task.urgency}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = urgText,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = ParaguayDeadlineCalculator.formatShortDate(task.dueDateEpochMs),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = extra.bronze
                                        )
                                    }
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                                        color = extra.text
                                    )
                                    if (linkedCase != null) {
                                        Text("Expediente: ${linkedCase.caratula}", style = MaterialTheme.typography.labelSmall, color = extra.bronze)
                                    }
                                    if (task.notes.isNotBlank()) {
                                        Text(task.notes, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                                    }
                                }
                                TextButton(onClick = { despachoViewModel.deleteTask(task.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar plazo", modifier = Modifier.size(18.dp), tint = extra.errorText)
                                }
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

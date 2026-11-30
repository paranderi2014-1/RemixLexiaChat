package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.LegalCaseRecord
import com.example.ui.DespachoViewModel
import com.example.ui.UiState
import com.example.ui.components.SectionHeaderBlock
import com.example.ui.theme.SourceSans3FontFamily
import com.example.ui.theme.lexiaColors

@Composable
fun DespachoWorkspaceScreen(
    despachoViewModel: DespachoViewModel,
    activeCase: LegalCaseRecord?,
    onSelectActiveCaseForChat: (String?) -> Unit,
    onImportCaseDocument: (title: String, fuero: String, rawText: String, caseId: String, confidentiality: String) -> Unit,
    onAskInChat: (String) -> Unit
) {
    val extra = MaterialTheme.lexiaColors
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }

    val casesState by despachoViewModel.casesState.collectAsStateWithLifecycle()
    val caseActionsState by despachoViewModel.caseActionsState.collectAsStateWithLifecycle()
    val draftsState by despachoViewModel.draftsState.collectAsStateWithLifecycle()
    val tasksState by despachoViewModel.tasksState.collectAsStateWithLifecycle()
    val auditLogsState by despachoViewModel.auditLogsState.collectAsStateWithLifecycle()
    val leadsState by despachoViewModel.leadsState.collectAsStateWithLifecycle()
    val isBusyAi by despachoViewModel.isBusyAi.collectAsStateWithLifecycle()

    val subTabs = listOf(
        Triple("Expedientes", Icons.Outlined.FolderShared, "despacho_tab_cases"),
        Triple("Productividad", Icons.Outlined.AutoAwesome, "despacho_tab_productivity"),
        Triple("Plazos y Tareas", Icons.Outlined.EventNote, "despacho_tab_deadlines"),
        Triple("Auditoría y Captación", Icons.Outlined.VerifiedUser, "despacho_tab_audit_crm")
    )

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
                eyebrow = "Despacho Paraguay",
                title = subTabs[selectedSubTab].first,
                subtitle = if (isWide) {
                    "Expedientes digitales con memoria de caso, redacción guiada, revisión contractual, plazos procesales, auditoría y captación."
                } else {
                    ""
                },
                compactTitle = !isWide
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                subTabs.forEachIndexed { index, (label, icon, tag) ->
                    DespachoSubTabPill(
                        label = label,
                        icon = icon,
                        selected = selectedSubTab == index,
                        onClick = { selectedSubTab = index },
                        modifier = Modifier.testTag(tag)
                    )
                }
            }

            if (activeCase != null) {
                Surface(
                    color = extra.successBg,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, extra.successText.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Caso activo en Chat/RAG: ${activeCase.caratula} (${activeCase.confidentiality})",
                            style = MaterialTheme.typography.labelMedium,
                            color = extra.successText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Desactivar",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = extra.bronze,
                            modifier = Modifier
                                .clickable { onSelectActiveCaseForChat(null) }
                                .padding(start = 10.dp)
                        )
                    }
                }
            }

            if (isBusyAi) {
                LinearProgressIndicator(
                    color = extra.bronze,
                    trackColor = extra.line,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (selectedSubTab) {
                    0 -> DespachoExpedientesTab(
                        casesState = casesState,
                        caseActionsState = caseActionsState,
                        activeCaseId = activeCase?.id,
                        despachoViewModel = despachoViewModel,
                        onActivateCaseInChat = onSelectActiveCaseForChat,
                        onImportCaseDocument = onImportCaseDocument,
                        onAskInChat = onAskInChat
                    )

                    1 -> DespachoProductividadTab(
                        draftsState = draftsState,
                        activeCase = activeCase,
                        casesList = (casesState as? UiState.Success)?.data.orEmpty(),
                        despachoViewModel = despachoViewModel,
                        isBusyAi = isBusyAi
                    )

                    2 -> DespachoPlazosYAudienciasTab(
                        tasksState = tasksState,
                        activeCase = activeCase,
                        casesList = (casesState as? UiState.Success)?.data.orEmpty(),
                        despachoViewModel = despachoViewModel
                    )

                    else -> DespachoAuditoriaYCaptacionTab(
                        auditLogsState = auditLogsState,
                        leadsState = leadsState,
                        despachoViewModel = despachoViewModel,
                        isBusyAi = isBusyAi
                    )
                }
            }
        }
    }
}

@Composable
private fun DespachoSubTabPill(
    label: String,
    icon: ImageVector,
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
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Tab, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) extra.chipActiveText else extra.bronze,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = SourceSans3FontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = if (selected) extra.chipActiveText else extra.text,
                maxLines = 1
            )
        }
    }
}

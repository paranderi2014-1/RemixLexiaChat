package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.CaseExtractionReport
import com.example.data.ai.ContractReviewReport
import com.example.data.ai.DocumentComparisonReport
import com.example.data.ai.HearingPrepReport
import com.example.data.ai.LegalAiService
import com.example.data.catalog.DeadlineDayType
import com.example.data.catalog.DeadlineRuleSpec
import com.example.data.catalog.LegalTemplateSpec
import com.example.data.domain.CitationVerificationService
import com.example.data.domain.ConflictCheckResult
import com.example.data.domain.DeadlineCalculationResult
import com.example.data.domain.DiffSegment
import com.example.data.domain.ParaguayDeadlineCalculator
import com.example.data.local.LegalVectorRepository
import com.example.data.remote.AuditLogRecord
import com.example.data.remote.CaseActionRecord
import com.example.data.remote.ClientLeadRecord
import com.example.data.remote.LegalCaseRecord
import com.example.data.remote.LegalDraftRecord
import com.example.data.remote.LegalFirestoreRepository
import com.example.data.remote.LegalTaskRecord
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class DespachoViewModel(
    private val firestoreRepo: LegalFirestoreRepository,
    private val vectorRepo: LegalVectorRepository,
    private val aiService: LegalAiService,
    private val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "DespachoViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun Throwable.unwrapFirestoreError(): Throwable {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        return firestoreError ?: this
    }

    val casesState: StateFlow<UiState<List<LegalCaseRecord>>> =
        firestoreRepo.observeCases(currentUserId)
            .map<List<LegalCaseRecord>, UiState<List<LegalCaseRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                Log.w(TAG, "Error observing cases", root)
                emit(UiState.Error(root.message ?: "Error al cargar expedientes."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _selectedTimelineCaseId = MutableStateFlow<String?>(null)
    val selectedTimelineCaseId: StateFlow<String?> = _selectedTimelineCaseId.asStateFlow()

    val caseActionsState: StateFlow<UiState<List<CaseActionRecord>>> =
        _selectedTimelineCaseId
            .flatMapLatest { caseId ->
                if (caseId.isNullOrBlank()) {
                    flowOf<UiState<List<CaseActionRecord>>>(UiState.Success(emptyList()))
                } else {
                    firestoreRepo.observeCaseActions(currentUserId, caseId)
                        .map<List<CaseActionRecord>, UiState<List<CaseActionRecord>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = error.unwrapFirestoreError()
                            emit(UiState.Error(root.message ?: "Error al cargar actuaciones."))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    val draftsState: StateFlow<UiState<List<LegalDraftRecord>>> =
        firestoreRepo.observeLegalDrafts(currentUserId)
            .map<List<LegalDraftRecord>, UiState<List<LegalDraftRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                emit(UiState.Error(root.message ?: "Error al cargar borradores."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val tasksState: StateFlow<UiState<List<LegalTaskRecord>>> =
        firestoreRepo.observeLegalTasks(currentUserId)
            .map<List<LegalTaskRecord>, UiState<List<LegalTaskRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                emit(UiState.Error(root.message ?: "Error al cargar plazos y tareas."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val auditLogsState: StateFlow<UiState<List<AuditLogRecord>>> =
        firestoreRepo.observeAuditLogs(currentUserId)
            .map<List<AuditLogRecord>, UiState<List<AuditLogRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                emit(UiState.Error(root.message ?: "Error al cargar auditoría."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val leadsState: StateFlow<UiState<List<ClientLeadRecord>>> =
        firestoreRepo.observeClientLeads(currentUserId)
            .map<List<ClientLeadRecord>, UiState<List<ClientLeadRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                emit(UiState.Error(root.message ?: "Error al cargar prospectos."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Productivity UI states
    private val _isBusyAi = MutableStateFlow(false)
    val isBusyAi: StateFlow<Boolean> = _isBusyAi.asStateFlow()

    private val _contractReport = MutableStateFlow<ContractReviewReport?>(null)
    val contractReport: StateFlow<ContractReviewReport?> = _contractReport.asStateFlow()

    private val _comparisonReport = MutableStateFlow<DocumentComparisonReport?>(null)
    val comparisonReport: StateFlow<DocumentComparisonReport?> = _comparisonReport.asStateFlow()

    private val _diffSegments = MutableStateFlow<List<DiffSegment>>(emptyList())
    val diffSegments: StateFlow<List<DiffSegment>> = _diffSegments.asStateFlow()

    private val _hearingReport = MutableStateFlow<HearingPrepReport?>(null)
    val hearingReport: StateFlow<HearingPrepReport?> = _hearingReport.asStateFlow()

    private val _extractionReport = MutableStateFlow<CaseExtractionReport?>(null)
    val extractionReport: StateFlow<CaseExtractionReport?> = _extractionReport.asStateFlow()

    private val _analogousResult = MutableStateFlow<String?>(null)
    val analogousResult: StateFlow<String?> = _analogousResult.asStateFlow()

    private val _deadlinePreview = MutableStateFlow<DeadlineCalculationResult?>(null)
    val deadlinePreview: StateFlow<DeadlineCalculationResult?> = _deadlinePreview.asStateFlow()

    private val _despachoFeedback = MutableStateFlow<String?>(null)
    val despachoFeedback: StateFlow<String?> = _despachoFeedback.asStateFlow()

    fun clearFeedback() {
        _despachoFeedback.value = null
    }

    fun selectTimelineCase(caseId: String?) {
        _selectedTimelineCaseId.value = caseId
    }

    fun checkConflict(clientName: String, counterparty: String, ignoreCaseId: String? = null): ConflictCheckResult {
        val cases = (casesState.value as? UiState.Success)?.data.orEmpty()
        val leads = (leadsState.value as? UiState.Success)?.data.orEmpty()
        return CitationVerificationService.detectConflictOfInterest(
            proposedClient = clientName,
            proposedCounterparty = counterparty,
            existingCases = cases,
            existingLeads = leads,
            ignoreCaseId = ignoreCaseId
        )
    }

    fun saveLegalCase(
        existingCaseId: String? = null,
        caratula: String,
        clientName: String,
        counterparty: String,
        court: String,
        caseNumber: String,
        fuero: String,
        status: String,
        confidentiality: String,
        factsSummary: String,
        claims: String,
        defenses: String,
        evidenceNotes: String
    ) {
        viewModelScope.launch {
            val conflict = checkConflict(clientName, counterparty, existingCaseId)
            val conflictNote = if (conflict.hasConflict) {
                conflict.warnings.joinToString(" | ").take(480)
            } else {
                "Sin conflicto de interés detectado"
            }
            val result = firestoreRepo.saveLegalCase(
                existingCaseId = existingCaseId,
                caratula = caratula,
                clientName = clientName,
                counterparty = counterparty,
                court = court,
                caseNumber = caseNumber,
                fuero = fuero,
                status = status,
                confidentiality = confidentiality,
                factsSummary = factsSummary,
                claims = claims,
                defenses = defenses,
                evidenceNotes = evidenceNotes,
                conflictCheckNote = conflictNote
            )
            if (result.isSuccess) {
                val id = result.getOrNull().orEmpty()
                _selectedTimelineCaseId.value = id
                firestoreRepo.logAuditEvent(
                    actionType = "EXPEDIENTE",
                    summary = "${if (existingCaseId == null) "Creado" else "Actualizado"} expediente: ${caratula.take(100)}",
                    details = "Fuero: $fuero | Confidencialidad: $confidentiality | $conflictNote",
                    targetId = id
                )
                _despachoFeedback.value = if (conflict.hasConflict) {
                    "Expediente guardado con alerta de conflicto de interés."
                } else {
                    "Expediente guardado correctamente."
                }
            } else {
                _despachoFeedback.value = result.exceptionOrNull()?.localizedMessage ?: "No se pudo guardar el expediente."
            }
        }
    }

    fun deleteLegalCase(caseId: String, caratula: String) {
        viewModelScope.launch {
            vectorRepo.deleteCustomDocumentsByCase(caseId)
            val result = firestoreRepo.deleteLegalCase(caseId)
            if (result.isSuccess) {
                if (_selectedTimelineCaseId.value == caseId) _selectedTimelineCaseId.value = null
                firestoreRepo.logAuditEvent(
                    actionType = "ELIMINACION_DATOS",
                    summary = "Expediente eliminado con aislamiento documental: ${caratula.take(100)}",
                    targetId = caseId
                )
                _despachoFeedback.value = "Expediente y documentos privados asociados eliminados."
            } else {
                _despachoFeedback.value = result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar expediente."
            }
        }
    }

    fun addCaseAction(
        caseId: String,
        actionType: String,
        title: String,
        notes: String,
        actionDateLabel: String
    ) {
        viewModelScope.launch {
            val result = firestoreRepo.addCaseAction(caseId, actionType, title, notes, actionDateLabel)
            if (result.isSuccess) {
                firestoreRepo.logAuditEvent(
                    actionType = "EXPEDIENTE",
                    summary = "Actuación registrada ($actionType): ${title.take(100)}",
                    targetId = caseId
                )
                _despachoFeedback.value = "Actuación incorporada al historial procesal."
            } else {
                _despachoFeedback.value = result.exceptionOrNull()?.localizedMessage ?: "Error al registrar actuación."
            }
        }
    }

    fun generateDraftFromTemplate(
        template: LegalTemplateSpec,
        instructions: String,
        activeCase: LegalCaseRecord?
    ) {
        if (_isBusyAi.value) return
        viewModelScope.launch {
            _isBusyAi.value = true
            try {
                val matches = vectorRepo.searchHybrid(
                    query = "${template.title} $instructions",
                    fueroFilter = template.fuero,
                    activeCaseId = activeCase?.id,
                    limit = 4
                )
                val generated = aiService.generateLegalDraft(
                    template = template,
                    factsAndInstructions = instructions,
                    fuero = template.fuero,
                    activeCase = activeCase,
                    vectorContext = matches
                )
                val saveRes = firestoreRepo.saveLegalDraft(
                    caseId = activeCase?.id,
                    templateKey = template.key,
                    title = generated.title,
                    fuero = template.fuero,
                    content = generated.content,
                    status = "BORRADOR",
                    version = 1L,
                    sourcesSummary = generated.sourcesSummary,
                    reviewNotes = "Checklist revisión: " + generated.humanReviewChecklist.joinToString(" | ")
                )
                if (saveRes.isSuccess) {
                    firestoreRepo.logAuditEvent(
                        actionType = "BORRADOR_GENERADO",
                        summary = "Borrador IA (${template.title})",
                        sourceRefs = generated.sourcesSummary,
                        targetId = saveRes.getOrNull()
                    )
                    _despachoFeedback.value = "Borrador generado en estado BORRADOR. Revisalo antes de aprobar."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _despachoFeedback.value = e.localizedMessage ?: "No se pudo generar el borrador."
            } finally {
                _isBusyAi.value = false
            }
        }
    }

    fun updateDraftRevision(
        draft: LegalDraftRecord,
        newContent: String,
        newStatus: String,
        reviewNotes: String,
        incrementVersion: Boolean
    ) {
        viewModelScope.launch {
            val nextVer = if (incrementVersion) draft.version + 1L else draft.version
            val result = firestoreRepo.saveLegalDraft(
                existingDraftId = draft.id,
                caseId = draft.caseId,
                templateKey = draft.templateKey,
                title = draft.title,
                fuero = draft.fuero,
                content = newContent,
                status = newStatus,
                version = nextVer,
                sourcesSummary = draft.sourcesSummary,
                reviewNotes = reviewNotes
            )
            if (result.isSuccess) {
                if (newStatus == "APROBADO") {
                    firestoreRepo.logAuditEvent(
                        actionType = "BORRADOR_APROBADO",
                        summary = "Borrador aprobado v$nextVer: ${draft.title}",
                        details = reviewNotes,
                        sourceRefs = draft.sourcesSummary,
                        targetId = draft.id
                    )
                }
                _despachoFeedback.value = "Borrador actualizado (v$nextVer · $newStatus)."
            } else {
                _despachoFeedback.value = result.exceptionOrNull()?.localizedMessage ?: "No se pudo actualizar el borrador."
            }
        }
    }

    fun deleteDraft(draftId: String, title: String) {
        viewModelScope.launch {
            val res = firestoreRepo.deleteLegalDraft(draftId)
            if (res.isSuccess) {
                firestoreRepo.logAuditEvent(
                    actionType = "ELIMINACION_DATOS",
                    summary = "Borrador eliminado: ${title.take(100)}",
                    targetId = draftId
                )
            }
        }
    }

    fun logExportAction(title: String, targetId: String?) {
        viewModelScope.launch {
            firestoreRepo.logAuditEvent(
                actionType = "EXPORTACION",
                summary = "Exportación/Compartido de documento: ${title.take(120)}",
                targetId = targetId
            )
        }
    }

    fun runContractAnalysis(contractText: String, fuero: String, activeCase: LegalCaseRecord?) {
        if (_isBusyAi.value || contractText.isBlank()) return
        viewModelScope.launch {
            _isBusyAi.value = true
            try {
                val report = aiService.analyzeContractRisks(contractText, fuero, activeCase)
                _contractReport.value = report
                firestoreRepo.logAuditEvent(
                    actionType = "ANALISIS_CONTRATO",
                    summary = "Análisis contractual · Riesgo ${report.overallRiskLevel}",
                    details = report.executiveSummary.take(400),
                    targetId = activeCase?.id
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _despachoFeedback.value = e.localizedMessage ?: "Error al analizar contrato."
            } finally {
                _isBusyAi.value = false
            }
        }
    }

    fun runDocumentComparison(
        versionATitle: String,
        versionAText: String,
        versionBTitle: String,
        versionBText: String,
        fuero: String
    ) {
        if (_isBusyAi.value || versionAText.isBlank() || versionBText.isBlank()) return
        viewModelScope.launch {
            _isBusyAi.value = true
            try {
                _diffSegments.value = CitationVerificationService.computeTextDiffSummary(versionAText, versionBText)
                val report = aiService.compareLegalDocuments(
                    versionATitle.ifBlank { "Versión A" },
                    versionAText,
                    versionBTitle.ifBlank { "Versión B" },
                    versionBText,
                    fuero
                )
                _comparisonReport.value = report
                firestoreRepo.logAuditEvent(
                    actionType = "COMPARACION_DOC",
                    summary = "Comparación jurídica ($versionATitle vs $versionBTitle)",
                    details = report.legalImpact.take(400)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _despachoFeedback.value = e.localizedMessage ?: "Error al comparar versiones."
            } finally {
                _isBusyAi.value = false
            }
        }
    }

    fun runHearingPrep(topic: String, fuero: String, activeCase: LegalCaseRecord?) {
        if (_isBusyAi.value || topic.isBlank()) return
        viewModelScope.launch {
            _isBusyAi.value = true
            try {
                val matches = vectorRepo.searchHybrid(topic, fueroFilter = fuero, activeCaseId = activeCase?.id, limit = 3)
                val report = aiService.prepareHearingBrief(topic, fuero, activeCase, matches)
                _hearingReport.value = report
                firestoreRepo.logAuditEvent(
                    actionType = "AUDIENCIA_PREP",
                    summary = "Preparación de audiencia ($fuero)",
                    details = report.strategySummary.take(400),
                    targetId = activeCase?.id
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _despachoFeedback.value = e.localizedMessage ?: "Error al preparar audiencia."
            } finally {
                _isBusyAi.value = false
            }
        }
    }

    fun runFactExtraction(title: String, rawText: String, fuero: String) {
        if (_isBusyAi.value || rawText.isBlank()) return
        viewModelScope.launch {
            _isBusyAi.value = true
            try {
                _extractionReport.value = aiService.extractCaseFactsFromText(
                    documentTitle = title.ifBlank { "Documento del caso" },
                    rawText = rawText,
                    fuero = fuero
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _despachoFeedback.value = e.localizedMessage ?: "Error al extraer entidades."
            } finally {
                _isBusyAi.value = false
            }
        }
    }

    fun runAnalogousCaseSearch(querySummary: String, fuero: String, activeCase: LegalCaseRecord?) {
        if (_isBusyAi.value || querySummary.isBlank()) return
        viewModelScope.launch {
            _isBusyAi.value = true
            try {
                val matches = vectorRepo.searchHybrid(querySummary, fueroFilter = fuero, activeCaseId = activeCase?.id, limit = 4)
                _analogousResult.value = aiService.findAnalogousCases(querySummary, fuero, matches)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _despachoFeedback.value = e.localizedMessage ?: "Error en búsqueda de casos análogos."
            } finally {
                _isBusyAi.value = false
            }
        }
    }

    fun previewDeadline(rule: DeadlineRuleSpec?, customDays: Int, dayType: DeadlineDayType, baseDateMs: Long, customTitle: String) {
        _deadlinePreview.value = if (rule != null) {
            ParaguayDeadlineCalculator.calculateDeadline(rule, baseDateMs)
        } else {
            ParaguayDeadlineCalculator.calculateCustomDeadline(
                title = customTitle.ifBlank { "Plazo procesal" },
                codeRef = "Cómputo manual (${dayType.label})",
                days = customDays,
                dayType = dayType,
                baseDateEpochMs = baseDateMs
            )
        }
    }

    fun saveCalculatedTask(
        caseId: String?,
        title: String,
        taskType: String,
        calc: DeadlineCalculationResult,
        notes: String
    ) {
        viewModelScope.launch {
            val res = firestoreRepo.saveLegalTask(
                caseId = caseId,
                title = title.ifBlank { calc.ruleTitle },
                taskType = taskType,
                ruleName = calc.codeRef,
                baseDateEpochMs = calc.baseDateEpochMs,
                dueDateEpochMs = calc.dueDateEpochMs,
                businessDays = calc.daysRequested.toLong(),
                urgency = calc.urgency,
                notes = notes.ifBlank { "Vence ${calc.formattedDueDate} (${calc.dayType.label})" }
            )
            _despachoFeedback.value = if (res.isSuccess) {
                "Plazo guardado: vence ${calc.formattedDueDate}."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "No se pudo guardar el plazo."
            }
        }
    }

    fun toggleTaskCompleted(taskId: String, completed: Boolean) {
        viewModelScope.launch {
            firestoreRepo.toggleTaskCompleted(taskId, completed)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteLegalTask(taskId)
        }
    }

    fun submitClientLead(clientName: String, contactInfo: String, legalArea: String, description: String) {
        if (_isBusyAi.value || clientName.isBlank() || description.isBlank()) return
        viewModelScope.launch {
            _isBusyAi.value = true
            try {
                val triage = aiService.classifyClientLead(clientName, legalArea, description)
                val fullGuidance = buildString {
                    appendLine(triage.informativeGuidance)
                    if (triage.followUpQuestions.isNotEmpty()) {
                        appendLine("\nPreguntas de entrevista:")
                        triage.followUpQuestions.forEach { appendLine("• $it") }
                    }
                }.trim()
                val res = firestoreRepo.saveClientLead(
                    clientName = clientName,
                    contactInfo = contactInfo,
                    legalArea = legalArea,
                    description = description,
                    urgency = triage.urgency,
                    aiSummary = triage.lawyerSummary,
                    aiGuidance = fullGuidance,
                    status = "DIAGNOSTICADO"
                )
                if (res.isSuccess) {
                    firestoreRepo.logAuditEvent(
                        actionType = "CAPTACION",
                        summary = "Triaje inicial: $clientName ($legalArea · ${triage.urgency})",
                        targetId = res.getOrNull()
                    )
                    _despachoFeedback.value = "Consulta clasificada (${triage.urgency}) y registrada en Captación."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _despachoFeedback.value = e.localizedMessage ?: "No se pudo diagnosticar la consulta inicial."
            } finally {
                _isBusyAi.value = false
            }
        }
    }

    fun updateLeadStatus(leadId: String, status: String) {
        viewModelScope.launch {
            firestoreRepo.updateClientLeadStatus(leadId, status)
        }
    }

    fun convertLeadToCase(lead: ClientLeadRecord) {
        viewModelScope.launch {
            val conflict = checkConflict(lead.clientName, "")
            val conflictNote = if (conflict.hasConflict) {
                conflict.warnings.joinToString(" | ").take(480)
            } else {
                "Convertido desde Captación sin conflicto detectado"
            }
            val caseRes = firestoreRepo.saveLegalCase(
                caratula = "${lead.clientName} — Consulta ${lead.legalArea}",
                clientName = lead.clientName,
                counterparty = "A definir",
                court = "Por asignar",
                caseNumber = "Ingreso inicial",
                fuero = lead.legalArea,
                status = "ACTIVO",
                confidentiality = "CONFIDENCIAL",
                factsSummary = "${lead.description}\n\nResumen triaje IA:\n${lead.aiSummary}",
                claims = "",
                defenses = "",
                evidenceNotes = "",
                conflictCheckNote = conflictNote
            )
            if (caseRes.isSuccess) {
                val caseId = caseRes.getOrNull().orEmpty()
                firestoreRepo.updateClientLeadStatus(lead.id, "CONVERTIDO", linkedCaseId = caseId)
                _selectedTimelineCaseId.value = caseId
                firestoreRepo.logAuditEvent(
                    actionType = "CAPTACION",
                    summary = "Prospecto convertido a Expediente: ${lead.clientName}",
                    targetId = caseId
                )
                _despachoFeedback.value = "Prospecto convertido en Expediente activo."
            } else {
                _despachoFeedback.value = caseRes.exceptionOrNull()?.localizedMessage ?: "Error al convertir prospecto."
            }
        }
    }

    fun deleteLead(leadId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteClientLead(leadId)
        }
    }

    fun purgeLocalAndAuditRetention() {
        viewModelScope.launch {
            vectorRepo.purgeAllCustomDocuments()
            val deletedLogs = firestoreRepo.purgeAuditLogs().getOrDefault(0)
            firestoreRepo.logAuditEvent(
                actionType = "ELIMINACION_DATOS",
                summary = "Purga de retención ejecutada por el usuario",
                details = "Documentos locales purgados y $deletedLogs registros anteriores depurados."
            )
            _despachoFeedback.value = "Depuración de retención completada."
        }
    }
}

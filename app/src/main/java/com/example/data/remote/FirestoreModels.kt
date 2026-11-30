package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LegalQueryMode(val label: String, val modelLabel: String) {
    SEARCH_GROUNDING("Fuentes Web CSJ/BACN", "gemini-4-hydrogen"),
    HIGH_THINKING("Pensamiento Profundo", "gemini-4-carbon");

    companion object {
        fun safeFrom(raw: String): LegalQueryMode =
            entries.firstOrNull { it.name == raw } ?: SEARCH_GROUNDING
    }
}

@Keep
@IgnoreExtraProperties
data class ConversationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val fuero: String = "General",
    val mode: String = LegalQueryMode.SEARCH_GROUNDING.name,
    val lastPreview: String = "",
    val messageCount: Long = 0L,
    val caseId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = "USER",
    val text: String = "",
    val thinkingSummary: String? = null,
    val modelUsed: String = "",
    val citations: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedCitationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val fuero: String = "",
    val sourceName: String = "",
    val sourceUrl: String = "",
    val excerpt: String = "",
    val academicNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomDocumentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val fuero: String = "",
    val sourceType: String = "IMPORTADO",
    val chunkCount: Long = 1L,
    val charCount: Long = 0L,
    val summary: String = "",
    val caseId: String? = null,
    val confidentiality: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LegalCaseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val caratula: String = "",
    val clientName: String = "",
    val counterparty: String = "",
    val court: String = "",
    val caseNumber: String = "",
    val fuero: String = "Civil y Comercial",
    val status: String = "ACTIVO",
    val confidentiality: String = "CONFIDENCIAL",
    val factsSummary: String = "",
    val claims: String = "",
    val defenses: String = "",
    val evidenceNotes: String = "",
    val conflictCheckNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CaseActionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val caseId: String = "",
    val actionType: String = "ACTUACION",
    val title: String = "",
    val notes: String = "",
    val actionDateLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LegalDraftRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val caseId: String? = null,
    val templateKey: String = "demanda_civil",
    val title: String = "",
    val fuero: String = "Civil y Comercial",
    val content: String = "",
    val status: String = "BORRADOR",
    val version: Long = 1L,
    val sourcesSummary: String = "",
    val reviewNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LegalTaskRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val caseId: String? = null,
    val title: String = "",
    val taskType: String = "PLAZO",
    val ruleName: String = "",
    val baseDateEpochMs: Long = 0L,
    val dueDateEpochMs: Long = 0L,
    val businessDays: Long = 0L,
    val urgency: String = "MEDIA",
    val completed: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actionType: String = "CONSULTA_RAG",
    val summary: String = "",
    val details: String = "",
    val sourceRefs: String = "",
    val targetId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ClientLeadRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clientName: String = "",
    val contactInfo: String = "",
    val legalArea: String = "Civil y Comercial",
    val description: String = "",
    val urgency: String = "NORMAL",
    val aiSummary: String = "",
    val aiGuidance: String = "",
    val status: String = "NUEVO",
    val linkedCaseId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

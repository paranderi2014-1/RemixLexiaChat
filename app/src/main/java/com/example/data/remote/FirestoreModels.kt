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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

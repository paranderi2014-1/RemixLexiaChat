package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LegalFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de acceder a Firestore.")
    }

    fun observeConversations(userId: String): Flow<List<ConversationRecord>> = flow {
        require(userId.isNotBlank()) { "El identificador de usuario no puede estar vacío." }
        val path = "users/$userId/conversations"
        emitAll(
            db.collection("users").document(userId).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ConversationRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessageRecord>> = flow {
        require(userId.isNotBlank() && conversationId.isNotBlank())
        val path = "users/$userId/conversations/$conversationId/messages"
        emitAll(
            db.collection("users").document(userId)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessageRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSavedCitations(userId: String): Flow<List<SavedCitationRecord>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/savedCitations"
        emitAll(
            db.collection("users").document(userId).collection("savedCitations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedCitationRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomDocuments(userId: String): Flow<List<CustomDocumentRecord>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/customDocuments"
        emitAll(
            db.collection("users").document(userId).collection("customDocuments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomDocumentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createConversation(
        title: String,
        fuero: String,
        mode: LegalQueryMode,
        lastPreview: String = ""
    ): Result<String> {
        var docPath = "users/unauthenticated/conversations"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("conversations").document()
            docPath = docRef.path
            val safeTitle = title.trim().ifEmpty { "Consulta jurídica" }.take(140)
            val safeFuero = fuero.trim().ifEmpty { "General" }.take(60)
            val safePreview = lastPreview.trim().take(300)
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "fuero" to safeFuero,
                "mode" to mode.name,
                "lastPreview" to safePreview,
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        conversationId: String,
        role: String,
        text: String,
        modelUsed: String,
        citations: List<String>,
        thinkingSummary: String? = null
    ): Result<String> {
        var docPath = "users/unauthenticated/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            require(conversationId.isNotBlank())
            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val cleanText = text.trim().ifEmpty { "Sin contenido" }.take(20000)
            val cleanCitations = citations.map { it.trim().take(500) }.filter { it.isNotEmpty() }.take(15)
            val cleanThinking = thinkingSummary?.trim()?.takeIf { it.isNotEmpty() }?.take(8000)
            val payload = mapOf(
                "userId" to uid,
                "conversationId" to conversationId,
                "role" to if (role == "ASSISTANT") "ASSISTANT" else "USER",
                "text" to cleanText,
                "thinkingSummary" to cleanThinking,
                "modelUsed" to modelUsed.trim().ifEmpty { "gemini-4-hydrogen" }.take(80),
                "citations" to cleanCitations,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            msgRef.set(payload).await()
            convRef.update(
                mapOf(
                    "lastPreview" to cleanText.take(280),
                    "messageCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateConversationMode(
        conversationId: String,
        mode: LegalQueryMode,
        fuero: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
            docPath = convRef.path
            convRef.update(
                mapOf(
                    "mode" to mode.name,
                    "fuero" to fuero.trim().ifEmpty { "General" }.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCitation(
        title: String,
        fuero: String,
        sourceName: String,
        sourceUrl: String,
        excerpt: String,
        academicNote: String = ""
    ): Result<String> {
        var docPath = "users/unauthenticated/savedCitations"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("savedCitations").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifEmpty { "Cita jurídica" }.take(180),
                "fuero" to fuero.trim().ifEmpty { "General" }.take(60),
                "sourceName" to sourceName.trim().ifEmpty { "LexIAPY" }.take(120),
                "sourceUrl" to sourceUrl.trim().take(500),
                "excerpt" to excerpt.trim().ifEmpty { "Sin extracto" }.take(4000),
                "academicNote" to academicNote.trim().take(2000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCitation(citationId: String): Result<Unit> {
        var docPath = "users/unauthenticated/savedCitations/$citationId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("savedCitations").document(citationId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCustomDocumentMetadata(
        documentId: String,
        title: String,
        fuero: String,
        sourceType: String,
        chunkCount: Long,
        charCount: Long,
        summary: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/customDocuments/$documentId"
        return try {
            val uid = requireUserId()
            val safeId = documentId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            val docRef = db.collection("users").document(uid)
                .collection("customDocuments").document(safeId)
            docPath = docRef.path
            val safeSourceType = if (sourceType in listOf("IMPORTADO", "TEXTO", "ESTRUCTURA")) {
                sourceType
            } else {
                "IMPORTADO"
            }
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifEmpty { "Documento jurídico" }.take(180),
                "fuero" to fuero.trim().ifEmpty { "General" }.take(60),
                "sourceType" to safeSourceType,
                "chunkCount" to chunkCount.coerceIn(1L, 500L),
                "charCount" to charCount.coerceIn(1L, 2_000_000L),
                "summary" to summary.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}

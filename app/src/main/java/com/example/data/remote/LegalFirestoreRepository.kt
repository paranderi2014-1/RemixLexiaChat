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

    private fun <T> observeUserCollection(
        userId: String,
        collectionName: String,
        orderField: String = "updatedAt",
        direction: Query.Direction = Query.Direction.DESCENDING,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        require(userId.isNotBlank()) { "El identificador de usuario no puede estar vacío." }
        val path = "users/$userId/$collectionName"
        emitAll(
            db.collection("users").document(userId).collection(collectionName)
                .orderBy(orderField, direction)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        clazz,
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

    fun observeConversations(userId: String): Flow<List<ConversationRecord>> =
        observeUserCollection(userId, "conversations", "updatedAt", Query.Direction.DESCENDING, ConversationRecord::class.java)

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

    fun observeSavedCitations(userId: String): Flow<List<SavedCitationRecord>> =
        observeUserCollection(userId, "savedCitations", "createdAt", Query.Direction.DESCENDING, SavedCitationRecord::class.java)

    fun observeCustomDocuments(userId: String): Flow<List<CustomDocumentRecord>> =
        observeUserCollection(userId, "customDocuments", "createdAt", Query.Direction.DESCENDING, CustomDocumentRecord::class.java)

    fun observeCases(userId: String): Flow<List<LegalCaseRecord>> =
        observeUserCollection(userId, "cases", "updatedAt", Query.Direction.DESCENDING, LegalCaseRecord::class.java)

    fun observeCaseActions(userId: String, caseId: String): Flow<List<CaseActionRecord>> = flow {
        require(userId.isNotBlank() && caseId.isNotBlank())
        val path = "users/$userId/cases/$caseId/actions"
        emitAll(
            db.collection("users").document(userId)
                .collection("cases").document(caseId)
                .collection("actions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CaseActionRecord::class.java,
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

    fun observeLegalDrafts(userId: String): Flow<List<LegalDraftRecord>> =
        observeUserCollection(userId, "legalDrafts", "updatedAt", Query.Direction.DESCENDING, LegalDraftRecord::class.java)

    fun observeLegalTasks(userId: String): Flow<List<LegalTaskRecord>> =
        observeUserCollection(userId, "legalTasks", "dueDateEpochMs", Query.Direction.ASCENDING, LegalTaskRecord::class.java)

    fun observeAuditLogs(userId: String): Flow<List<AuditLogRecord>> =
        observeUserCollection(userId, "auditLogs", "createdAt", Query.Direction.DESCENDING, AuditLogRecord::class.java)

    fun observeClientLeads(userId: String): Flow<List<ClientLeadRecord>> =
        observeUserCollection(userId, "clientLeads", "updatedAt", Query.Direction.DESCENDING, ClientLeadRecord::class.java)

    suspend fun createConversation(
        title: String,
        fuero: String,
        mode: LegalQueryMode,
        lastPreview: String = "",
        caseId: String? = null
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
                "caseId" to caseId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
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

    suspend fun renameConversation(
        conversationId: String,
        newTitle: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val safeTitle = newTitle.trim().ifEmpty { "Consulta jurídica" }.take(140)
            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
            docPath = convRef.path
            convRef.update(
                mapOf(
                    "title" to safeTitle,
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

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var docPath = "users/unauthenticated/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
            docPath = convRef.path
            val messagesSnap = convRef.collection("messages").get().await()
            messagesSnap.documents.forEach { it.reference.delete().await() }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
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
        summary: String,
        caseId: String? = null,
        confidentiality: String? = null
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
            val safeConf = confidentiality?.takeIf { it in listOf("ESTANDAR", "CONFIDENCIAL", "RESERVADO") }
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifEmpty { "Documento jurídico" }.take(180),
                "fuero" to fuero.trim().ifEmpty { "General" }.take(60),
                "sourceType" to safeSourceType,
                "chunkCount" to chunkCount.coerceIn(1L, 500L),
                "charCount" to charCount.coerceIn(1L, 2_000_000L),
                "summary" to summary.trim().take(1000),
                "caseId" to caseId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
                "confidentiality" to safeConf,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomDocumentMetadata(documentId: String): Result<Unit> {
        var docPath = "users/unauthenticated/customDocuments/$documentId"
        return try {
            val uid = requireUserId()
            val safeId = documentId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            val docRef = db.collection("users").document(uid)
                .collection("customDocuments").document(safeId)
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

    suspend fun saveLegalCase(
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
        evidenceNotes: String,
        conflictCheckNote: String
    ): Result<String> {
        var docPath = "users/unauthenticated/cases"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("cases")
            val isUpdate = !existingCaseId.isNullOrBlank()
            val docRef = if (isUpdate) col.document(existingCaseId!!) else col.document()
            docPath = docRef.path

            val safeStatus = if (status in listOf("ACTIVO", "EN_TRAMITE", "PROBATORIA", "PARA_SENTENCIA", "ARCHIVADO")) status else "ACTIVO"
            val safeConf = if (confidentiality in listOf("ESTANDAR", "CONFIDENCIAL", "RESERVADO")) confidentiality else "CONFIDENCIAL"

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "caratula" to caratula.trim().ifEmpty { "Expediente sin carátula" }.take(200),
                        "clientName" to clientName.trim().ifEmpty { "Cliente" }.take(140),
                        "counterparty" to counterparty.trim().take(140),
                        "court" to court.trim().take(140),
                        "caseNumber" to caseNumber.trim().take(80),
                        "fuero" to fuero.trim().ifEmpty { "Civil y Comercial" }.take(60),
                        "status" to safeStatus,
                        "confidentiality" to safeConf,
                        "factsSummary" to factsSummary.trim().take(8000),
                        "claims" to claims.trim().take(4000),
                        "defenses" to defenses.trim().take(4000),
                        "evidenceNotes" to evidenceNotes.trim().take(4000),
                        "conflictCheckNote" to conflictCheckNote.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "caratula" to caratula.trim().ifEmpty { "Expediente sin carátula" }.take(200),
                        "clientName" to clientName.trim().ifEmpty { "Cliente" }.take(140),
                        "counterparty" to counterparty.trim().take(140),
                        "court" to court.trim().take(140),
                        "caseNumber" to caseNumber.trim().take(80),
                        "fuero" to fuero.trim().ifEmpty { "Civil y Comercial" }.take(60),
                        "status" to safeStatus,
                        "confidentiality" to safeConf,
                        "factsSummary" to factsSummary.trim().take(8000),
                        "claims" to claims.trim().take(4000),
                        "defenses" to defenses.trim().take(4000),
                        "evidenceNotes" to evidenceNotes.trim().take(4000),
                        "conflictCheckNote" to conflictCheckNote.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLegalCase(caseId: String): Result<Unit> {
        var docPath = "users/unauthenticated/cases/$caseId"
        return try {
            val uid = requireUserId()
            val caseRef = db.collection("users").document(uid).collection("cases").document(caseId)
            docPath = caseRef.path
            val actionsSnap = caseRef.collection("actions").get().await()
            actionsSnap.documents.forEach { it.reference.delete().await() }
            caseRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCaseAction(
        caseId: String,
        actionType: String,
        title: String,
        notes: String,
        actionDateLabel: String
    ): Result<String> {
        var docPath = "users/unauthenticated/cases/$caseId/actions"
        return try {
            val uid = requireUserId()
            require(caseId.isNotBlank())
            val actionRef = db.collection("users").document(uid)
                .collection("cases").document(caseId)
                .collection("actions").document()
            docPath = actionRef.path
            val safeType = if (actionType in listOf("ACTUACION", "ESCRITO", "AUDIENCIA", "NOTIFICACION", "RESOLUCION")) actionType else "ACTUACION"
            actionRef.set(
                mapOf(
                    "userId" to uid,
                    "caseId" to caseId,
                    "actionType" to safeType,
                    "title" to title.trim().ifEmpty { "Actuación procesal" }.take(180),
                    "notes" to notes.trim().take(4000),
                    "actionDateLabel" to actionDateLabel.trim().ifEmpty { "Hoy" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(actionRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveLegalDraft(
        existingDraftId: String? = null,
        caseId: String? = null,
        templateKey: String,
        title: String,
        fuero: String,
        content: String,
        status: String,
        version: Long,
        sourcesSummary: String,
        reviewNotes: String
    ): Result<String> {
        var docPath = "users/unauthenticated/legalDrafts"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("legalDrafts")
            val isUpdate = !existingDraftId.isNullOrBlank()
            val docRef = if (isUpdate) col.document(existingDraftId!!) else col.document()
            docPath = docRef.path

            val safeStatus = if (status in listOf("BORRADOR", "EN_REVISION", "APROBADO")) status else "BORRADOR"
            val safeCaseId = caseId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
            val safeContent = content.trim().ifEmpty { "Contenido en preparación" }.take(30000)

            if (isUpdate) {
                val updateMap = mutableMapOf<String, Any>(
                    "templateKey" to templateKey.trim().ifEmpty { "libre" }.take(80),
                    "title" to title.trim().ifEmpty { "Borrador jurídico" }.take(180),
                    "fuero" to fuero.trim().ifEmpty { "Civil y Comercial" }.take(60),
                    "content" to safeContent,
                    "status" to safeStatus,
                    "version" to version.coerceIn(1L, 500L),
                    "sourcesSummary" to sourcesSummary.trim().take(3000),
                    "reviewNotes" to reviewNotes.trim().take(2000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeCaseId != null) updateMap["caseId"] = safeCaseId
                docRef.update(updateMap).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "caseId" to safeCaseId,
                    "templateKey" to templateKey.trim().ifEmpty { "libre" }.take(80),
                    "title" to title.trim().ifEmpty { "Borrador jurídico" }.take(180),
                    "fuero" to fuero.trim().ifEmpty { "Civil y Comercial" }.take(60),
                    "content" to safeContent,
                    "status" to safeStatus,
                    "version" to version.coerceIn(1L, 500L),
                    "sourcesSummary" to sourcesSummary.trim().take(3000),
                    "reviewNotes" to reviewNotes.trim().take(2000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDraftStatus(draftId: String, status: String, reviewNotes: String): Result<Unit> {
        var docPath = "users/unauthenticated/legalDrafts/$draftId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("legalDrafts").document(draftId)
            docPath = docRef.path
            val safeStatus = if (status in listOf("BORRADOR", "EN_REVISION", "APROBADO")) status else "EN_REVISION"
            docRef.update(
                mapOf(
                    "status" to safeStatus,
                    "reviewNotes" to reviewNotes.trim().take(2000),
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

    suspend fun deleteLegalDraft(draftId: String): Result<Unit> {
        var docPath = "users/unauthenticated/legalDrafts/$draftId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("legalDrafts").document(draftId)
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

    suspend fun saveLegalTask(
        caseId: String? = null,
        title: String,
        taskType: String,
        ruleName: String,
        baseDateEpochMs: Long,
        dueDateEpochMs: Long,
        businessDays: Long,
        urgency: String,
        notes: String
    ): Result<String> {
        var docPath = "users/unauthenticated/legalTasks"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("legalTasks").document()
            docPath = docRef.path
            val safeType = if (taskType in listOf("PLAZO", "TAREA", "AUDIENCIA")) taskType else "TAREA"
            val safeUrgency = if (urgency in listOf("CRITICA", "ALTA", "MEDIA", "BAJA")) urgency else "MEDIA"
            val payload = mapOf(
                "userId" to uid,
                "caseId" to caseId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
                "title" to title.trim().ifEmpty { "Plazo / Tarea jurídica" }.take(180),
                "taskType" to safeType,
                "ruleName" to ruleName.trim().take(120),
                "baseDateEpochMs" to baseDateEpochMs.coerceAtLeast(0L),
                "dueDateEpochMs" to dueDateEpochMs.coerceAtLeast(0L),
                "businessDays" to businessDays.coerceIn(0L, 3650L),
                "urgency" to safeUrgency,
                "completed" to false,
                "notes" to notes.trim().take(2000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated/legalTasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("legalTasks").document(taskId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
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

    suspend fun deleteLegalTask(taskId: String): Result<Unit> {
        var docPath = "users/unauthenticated/legalTasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("legalTasks").document(taskId)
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

    suspend fun logAuditEvent(
        actionType: String,
        summary: String,
        details: String = "",
        sourceRefs: String = "",
        targetId: String? = null
    ): Result<String> {
        var docPath = "users/unauthenticated/auditLogs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("auditLogs").document()
            docPath = docRef.path
            val allowedTypes = setOf(
                "CONSULTA_RAG", "VERIFICACION_CITA", "REPORTE_CITA",
                "BORRADOR_GENERADO", "BORRADOR_APROBADO", "ANALISIS_CONTRATO",
                "COMPARACION_DOC", "AUDIENCIA_PREP", "EXPORTACION",
                "ELIMINACION_DATOS", "EXPEDIENTE", "CAPTACION"
            )
            val safeType = if (actionType in allowedTypes) actionType else "CONSULTA_RAG"
            val payload = mapOf(
                "userId" to uid,
                "actionType" to safeType,
                "summary" to summary.trim().ifEmpty { "Evento de auditoría" }.take(240),
                "details" to details.trim().take(2000),
                "sourceRefs" to sourceRefs.trim().take(1500),
                "targetId" to targetId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveClientLead(
        clientName: String,
        contactInfo: String,
        legalArea: String,
        description: String,
        urgency: String,
        aiSummary: String,
        aiGuidance: String,
        status: String
    ): Result<String> {
        var docPath = "users/unauthenticated/clientLeads"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("clientLeads").document()
            docPath = docRef.path
            val safeUrgency = if (urgency in listOf("URGENTE", "NORMAL", "CONSULTIVA")) urgency else "NORMAL"
            val safeStatus = if (status in listOf("NUEVO", "DIAGNOSTICADO", "AGENDADO", "CONVERTIDO", "DESCARTADO")) status else "DIAGNOSTICADO"
            val payload = mapOf(
                "userId" to uid,
                "clientName" to clientName.trim().ifEmpty { "Consultante" }.take(140),
                "contactInfo" to contactInfo.trim().take(140),
                "legalArea" to legalArea.trim().ifEmpty { "Civil y Comercial" }.take(60),
                "description" to description.trim().ifEmpty { "Consulta inicial" }.take(6000),
                "urgency" to safeUrgency,
                "aiSummary" to aiSummary.trim().take(4000),
                "aiGuidance" to aiGuidance.trim().take(4000),
                "status" to safeStatus,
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

    suspend fun updateClientLeadStatus(
        leadId: String,
        status: String,
        linkedCaseId: String? = null
    ): Result<Unit> {
        var docPath = "users/unauthenticated/clientLeads/$leadId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("clientLeads").document(leadId)
            docPath = docRef.path
            val safeStatus = if (status in listOf("NUEVO", "DIAGNOSTICADO", "AGENDADO", "CONVERTIDO", "DESCARTADO")) status else "DIAGNOSTICADO"
            val updateMap = mutableMapOf<String, Any>(
                "status" to safeStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanCase = linkedCaseId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
            if (cleanCase != null) updateMap["linkedCaseId"] = cleanCase
            docRef.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteClientLead(leadId: String): Result<Unit> {
        var docPath = "users/unauthenticated/clientLeads/$leadId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("clientLeads").document(leadId)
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

    suspend fun purgeAuditLogs(): Result<Int> {
        var docPath = "users/unauthenticated/auditLogs"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("auditLogs")
            docPath = col.path
            val snap = col.get().await()
            snap.documents.forEach { it.reference.delete().await() }
            Result.success(snap.size())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

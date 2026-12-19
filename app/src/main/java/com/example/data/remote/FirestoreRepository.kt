package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.ChatMessageDoc
import com.example.domain.ConversationDoc
import com.example.domain.MemoryCategory
import com.example.domain.MemoryDoc
import com.example.domain.NovaAdminConfig
import com.example.domain.NovaSettingsState
import com.example.domain.ReminderDoc
import com.example.domain.RepeatRule
import com.example.domain.SubscriptionPlan
import com.example.domain.SubscriptionStatus
import com.example.domain.UserProfileDoc
import com.example.domain.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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
import org.json.JSONArray
import org.json.JSONObject

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google للوصول إلى السحابة.")

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return if (cleaned.isBlank()) "doc_${System.currentTimeMillis()}" else cleaned.take(120)
    }

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session mismatch" }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(
        userId: String,
        displayName: String,
        email: String?,
        settings: NovaSettingsState
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected" }
            val docRef = db.collection("users").document(uid)
            val existingSnap = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "صديق NOVA" }.take(80)
            val isBootstrapAdmin = NovaAdminConfig.isBootstrapAdminEmail(email)
            val nowMs = System.currentTimeMillis()
            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(160),
                    "preferredDialect" to settings.dialect.apiKey,
                    "selectedVoice" to settings.voice.voiceId,
                    "personalityMode" to settings.personality.apiKey,
                    "proactiveEnabled" to settings.proactiveEnabled,
                    "proactiveFrequency" to settings.proactiveFrequency.apiKey,
                    "afterDarkEnabled" to settings.afterDarkEnabled,
                    "afterDarkLevel" to settings.afterDarkLevel.apiKey,
                    "ageVerified" to settings.ageVerified,
                    "themePalette" to settings.themePalette.apiKey,
                    "speechRate" to settings.speechRate.toDouble().coerceIn(0.5, 2.0),
                    "memoryEnabled" to settings.memoryEnabled,
                    "role" to if (isBootstrapAdmin) UserRole.ADMIN.apiKey else UserRole.USER.apiKey,
                    "plan" to if (isBootstrapAdmin) SubscriptionPlan.ULTRA.apiKey else SubscriptionPlan.FREE.apiKey,
                    "subscriptionStatus" to SubscriptionStatus.ACTIVE.apiKey,
                    "subscriptionExpiresAtMillis" to 0L,
                    "bonusTokens" to 0L,
                    "requestsToday" to 0L,
                    "requestsDayKey" to NovaAdminConfig.currentDayKey(nowMs),
                    "requestsTotal" to 0L,
                    "tokensUsedTotal" to 0L,
                    "imagesGeneratedTotal" to 0L,
                    "conversationsCount" to 0L,
                    "messagesCount" to 0L,
                    "estimatedDataBytes" to 0L,
                    "suspended" to false,
                    "lastActiveAtMillis" to nowMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "preferredDialect" to settings.dialect.apiKey,
                    "selectedVoice" to settings.voice.voiceId,
                    "personalityMode" to settings.personality.apiKey,
                    "proactiveEnabled" to settings.proactiveEnabled,
                    "proactiveFrequency" to settings.proactiveFrequency.apiKey,
                    "afterDarkEnabled" to settings.afterDarkEnabled,
                    "afterDarkLevel" to settings.afterDarkLevel.apiKey,
                    "ageVerified" to settings.ageVerified,
                    "themePalette" to settings.themePalette.apiKey,
                    "speechRate" to settings.speechRate.toDouble().coerceIn(0.5, 2.0),
                    "memoryEnabled" to settings.memoryEnabled,
                    "lastActiveAtMillis" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!email.isNullOrBlank()) {
                    updates["email"] = email.take(160)
                }
                docRef.update(updates).await()
                if (isBootstrapAdmin) {
                    val curRole = existingSnap.getString("role")
                    val curPlan = existingSnap.getString("plan")
                    val curStatus = existingSnap.getString("subscriptionStatus")
                    val curSuspended = existingSnap.getBoolean("suspended") == true
                    val curExpires = existingSnap.getLong("subscriptionExpiresAtMillis") ?: 0L
                    if (curRole != UserRole.ADMIN.apiKey ||
                        curPlan != SubscriptionPlan.ULTRA.apiKey ||
                        curStatus != SubscriptionStatus.ACTIVE.apiKey ||
                        curSuspended ||
                        curExpires != 0L
                    ) {
                        runCatching {
                            docRef.update(
                                mapOf(
                                    "role" to UserRole.ADMIN.apiKey,
                                    "plan" to SubscriptionPlan.ULTRA.apiKey,
                                    "subscriptionStatus" to SubscriptionStatus.ACTIVE.apiKey,
                                    "subscriptionExpiresAtMillis" to 0L,
                                    "suspended" to false,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }.onFailure { err ->
                            Log.w("FirestoreRepository", "Bootstrap admin sync skipped: ${err.message}")
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeConversations(userId: String): Flow<List<ConversationDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConversationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { !it.archived }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createOrUpdateConversation(
        conversationId: String,
        title: String,
        dialect: String,
        lastPreview: String,
        messageCount: Long
    ): Result<Unit> {
        val safeId = sanitizeId(conversationId)
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/conversations/$safeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("conversations").document(safeId)
            path = docRef.path
            val snap = docRef.get().await()
            val cleanTitle = title.trim().ifBlank { "محادثة NOVA" }.take(120)
            val cleanPreview = lastPreview.trim().take(300)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "dialect" to dialect,
                    "lastMessagePreview" to cleanPreview,
                    "messageCount" to messageCount.coerceAtLeast(0L),
                    "archived" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "dialect" to dialect,
                        "lastMessagePreview" to cleanPreview,
                        "messageCount" to messageCount.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun renameConversation(conversationId: String, newTitle: String): Result<Unit> {
        val safeId = sanitizeId(conversationId)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid/conversations/$safeId"
        return try {
            db.document(path).update(
                mapOf(
                    "title" to newTitle.trim().ifBlank { "محادثة NOVA" }.take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val safeId = sanitizeId(conversationId)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid/conversations/$safeId"
        return try {
            val messagesSnap = db.document(path).collection("messages").get().await()
            for (doc in messagesSnap.documents) {
                doc.reference.delete().await()
            }
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessageDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val safeConvId = sanitizeId(conversationId)
        val path = "users/$uid/conversations/$safeConvId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("conversations").document(safeConvId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMessage(
        conversationId: String,
        messageId: String,
        role: String,
        text: String,
        modality: String,
        attachmentSummary: String?,
        sensitive: Boolean
    ): Result<Unit> {
        val safeConvId = sanitizeId(conversationId)
        val safeMsgId = sanitizeId(messageId)
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/conversations/$safeConvId/messages/$safeMsgId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("conversations").document(safeConvId)
                .collection("messages").document(safeMsgId)
            path = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "conversationId" to safeConvId,
                    "role" to role,
                    "text" to text.take(20000),
                    "modality" to modality,
                    "attachmentSummary" to attachmentSummary?.take(500),
                    "sensitive" to sensitive,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "text" to text.take(20000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!attachmentSummary.isNullOrBlank()) {
                    updates["attachmentSummary"] = attachmentSummary.take(500)
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageText(
        conversationId: String,
        messageId: String,
        newText: String
    ): Result<Unit> {
        val safeConvId = sanitizeId(conversationId)
        val safeMsgId = sanitizeId(messageId)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid/conversations/$safeConvId/messages/$safeMsgId"
        return try {
            db.document(path).update(
                mapOf(
                    "text" to newText.take(20000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessagesByIds(
        conversationId: String,
        messageIds: List<String>
    ): Result<Unit> {
        if (messageIds.isEmpty()) return Result.success(Unit)
        val safeConvId = sanitizeId(conversationId)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val basePath = "users/$uid/conversations/$safeConvId/messages"
        return try {
            messageIds.forEach { rawId ->
                val safeMsgId = sanitizeId(rawId)
                db.document("$basePath/$safeMsgId").delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, basePath)
            Result.failure(e)
        }
    }

    fun observeMemories(userId: String): Flow<List<MemoryDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/memories"
        emitAll(
            db.collection("users").document(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MemoryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveMemory(
        memoryId: String,
        category: MemoryCategory,
        content: String,
        source: String = "USER_REQUEST"
    ): Result<Unit> {
        val safeId = sanitizeId(memoryId)
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/memories/$safeId"
        return try {
            val uid = requireUserId()
            val cleanContent = content.trim().take(1000)
            require(cleanContent.isNotEmpty()) { "Memory content cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("memories").document(safeId)
            path = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "category" to category.apiKey,
                        "content" to cleanContent,
                        "source" to source,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "category" to category.apiKey,
                        "content" to cleanContent,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        val safeId = sanitizeId(memoryId)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid/memories/$safeId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeReminders(userId: String): Flow<List<ReminderDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/reminders"
        emitAll(
            db.collection("users").document(uid).collection("reminders")
                .orderBy("dueAtMillis", Query.Direction.ASCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ReminderDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveReminder(
        reminderId: String,
        title: String,
        notes: String?,
        dueAtMillis: Long,
        repeatRule: RepeatRule,
        completed: Boolean,
        calendarSynced: Boolean
    ): Result<Unit> {
        val safeId = sanitizeId(reminderId)
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/reminders/$safeId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Reminder title cannot be empty" }
            val docRef = db.collection("users").document(uid).collection("reminders").document(safeId)
            path = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "notes" to notes?.take(1000),
                    "dueAtMillis" to dueAtMillis.coerceAtLeast(0L),
                    "repeatRule" to repeatRule.apiKey,
                    "completed" to completed,
                    "calendarSynced" to calendarSynced,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "title" to cleanTitle,
                    "dueAtMillis" to dueAtMillis.coerceAtLeast(0L),
                    "repeatRule" to repeatRule.apiKey,
                    "completed" to completed,
                    "calendarSynced" to calendarSynced,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (notes != null) updates["notes"] = notes.take(1000)
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReminder(reminderId: String): Result<Unit> {
        val safeId = sanitizeId(reminderId)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid/reminders/$safeId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun exportUserDataJson(): Result<String> {
        return try {
            val uid = requireUserId()
            val profile = db.collection("users").document(uid).get().await().data ?: emptyMap<String, Any>()
            val conversations = db.collection("users").document(uid).collection("conversations").get().await()
            val memories = db.collection("users").document(uid).collection("memories").get().await()
            val reminders = db.collection("users").document(uid).collection("reminders").get().await()

            val root = JSONObject().apply {
                put("exportedAt", Timestamp.now().toDate().toString())
                put("userId", uid)
                put("profile", JSONObject(profile.mapValues { it.value.toString() }))
                put("conversationsCount", conversations.size())
                put("memories", JSONArray(memories.documents.map { doc ->
                    JSONObject(doc.data.orEmpty().mapValues { it.value.toString() })
                }))
                put("reminders", JSONArray(reminders.documents.map { doc ->
                    JSONObject(doc.data.orEmpty().mapValues { it.value.toString() })
                }))
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/export")
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            val convs = userDoc.collection("conversations").get().await()
            for (conv in convs.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                for (msg in msgs.documents) msg.reference.delete().await()
                conv.reference.delete().await()
            }
            val memories = userDoc.collection("memories").get().await()
            for (mem in memories.documents) mem.reference.delete().await()
            val reminders = userDoc.collection("reminders").get().await()
            for (rem in reminders.documents) rem.reference.delete().await()
            userDoc.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/deleteAll")
            Result.failure(e)
        }
    }

    suspend fun checkFirestoreHealth(): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return try {
            db.collection("users").document(uid).get().await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("FirestoreRepository", "Firestore health check failed", e)
            false
        }
    }
}

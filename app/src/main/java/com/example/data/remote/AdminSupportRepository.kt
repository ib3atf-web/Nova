package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.ConversationDoc
import com.example.domain.NovaAdminConfig
import com.example.domain.PlatformConfigDoc
import com.example.domain.SubscriptionPlan
import com.example.domain.SubscriptionStatus
import com.example.domain.SupportCategory
import com.example.domain.SupportStatus
import com.example.domain.SupportTicketDoc
import com.example.domain.UserProfileDoc
import com.example.domain.UserRole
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
import java.util.UUID

class AdminSupportRepository(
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
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return if (cleaned.isBlank()) "doc_${System.currentTimeMillis()}" else cleaned.take(120)
    }

    fun observePlatformConfig(): Flow<PlatformConfigDoc> = flow {
        val uid = requireUserId()
        val ref = db.collection("app_config").document(NovaAdminConfig.PLATFORM_CONFIG_DOC_ID)
        emitAll(
            ref.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PlatformConfigDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: PlatformConfigDoc()
                    } else {
                        PlatformConfigDoc()
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, ref.path)
                    }
                    emit(PlatformConfigDoc())
                }
        )
    }

    suspend fun savePlatformConfig(config: PlatformConfigDoc): Result<Unit> {
        val path = "app_config/${NovaAdminConfig.PLATFORM_CONFIG_DOC_ID}"
        return try {
            val uid = requireUserId()
            val cleanEmail = config.supportEmail.trim().lowercase()
            require(NovaAdminConfig.isValidEmail(cleanEmail)) {
                "يرجى إدخال بريد إلكتروني صحيح لاستقبال رسائل الدعم."
            }
            val cleanSignature = config.creatorSignature.trim().ifBlank { NovaAdminConfig.CREATOR_SIGNATURE }.take(100)
            val updatedBy = (auth.currentUser?.email ?: uid).take(160)
            val payload = mapOf(
                "supportEmail" to cleanEmail,
                "freeDailyQuestions" to config.freeDailyQuestions.coerceIn(0L, 10_000L),
                "freeDailyImages" to config.freeDailyImages.coerceIn(0L, 1_000L),
                "freeMonthlyTokens" to config.freeMonthlyTokens.coerceIn(0L, 10_000_000L),
                "freeMaxDataMb" to config.freeMaxDataMb.coerceIn(1L, 10_000L),
                "proDailyQuestions" to config.proDailyQuestions.coerceIn(0L, 100_000L),
                "proDailyImages" to config.proDailyImages.coerceIn(0L, 1_000L),
                "proMonthlyTokens" to config.proMonthlyTokens.coerceIn(0L, 50_000_000L),
                "proMaxDataMb" to config.proMaxDataMb.coerceIn(1L, 100_000L),
                "ultraDailyQuestions" to config.ultraDailyQuestions.coerceIn(0L, 1_000_000L),
                "ultraDailyImages" to config.ultraDailyImages.coerceIn(0L, 10_000L),
                "ultraMonthlyTokens" to config.ultraMonthlyTokens.coerceIn(0L, 100_000_000L),
                "ultraMaxDataMb" to config.ultraMaxDataMb.coerceIn(1L, 100_000L),
                "creatorSignature" to cleanSignature,
                "maintenanceMessage" to config.maintenanceMessage.trim().take(300),
                "updatedBy" to updatedBy,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncUserUsageTelemetry(
        userId: String,
        requestsToday: Long,
        requestsDayKey: String,
        requestsTotal: Long,
        tokensUsedTotal: Long,
        imagesGeneratedTotal: Long,
        conversationsCount: Long,
        messagesCount: Long,
        estimatedDataBytes: Long,
        bonusTokensAfterSpend: Long? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Session mismatch" }
            val updates = mutableMapOf<String, Any>(
                "requestsToday" to requestsToday.coerceAtLeast(0L),
                "requestsDayKey" to requestsDayKey.take(16),
                "requestsTotal" to requestsTotal.coerceAtLeast(0L),
                "tokensUsedTotal" to tokensUsedTotal.coerceAtLeast(0L),
                "imagesGeneratedTotal" to imagesGeneratedTotal.coerceAtLeast(0L),
                "conversationsCount" to conversationsCount.coerceAtLeast(0L),
                "messagesCount" to messagesCount.coerceAtLeast(0L),
                "estimatedDataBytes" to estimatedDataBytes.coerceAtLeast(0L),
                "lastActiveAtMillis" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (bonusTokensAfterSpend != null) {
                updates["bonusTokens"] = bonusTokensAfterSpend.coerceAtLeast(0L)
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllUsers(): Flow<List<UserProfileDoc>> = flow {
        val uid = requireUserId()
        val ref = db.collection("users")
        emitAll(
            ref.limit(250)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastActiveAtMillis }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, ref.path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserByAdmin(
        targetUserId: String,
        role: UserRole? = null,
        plan: SubscriptionPlan? = null,
        status: SubscriptionStatus? = null,
        expiresAtMillis: Long? = null,
        bonusTokens: Long? = null,
        resetDailyRequests: Boolean = false,
        suspended: Boolean? = null
    ): Result<Unit> {
        val safeTarget = sanitizeId(targetUserId)
        val path = "users/$safeTarget"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (role != null) updates["role"] = role.apiKey
            if (plan != null) updates["plan"] = plan.apiKey
            if (status != null) updates["subscriptionStatus"] = status.apiKey
            if (expiresAtMillis != null) updates["subscriptionExpiresAtMillis"] = expiresAtMillis.coerceAtLeast(0L)
            if (bonusTokens != null) updates["bonusTokens"] = bonusTokens.coerceAtLeast(0L)
            if (resetDailyRequests) {
                updates["requestsToday"] = 0L
                updates["requestsDayKey"] = NovaAdminConfig.currentDayKey()
            }
            if (suspended != null) {
                updates["suspended"] = suspended
                if (suspended) {
                    updates["subscriptionStatus"] = SubscriptionStatus.SUSPENDED.apiKey
                } else if (status == null) {
                    updates["subscriptionStatus"] = SubscriptionStatus.ACTIVE.apiKey
                }
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun listUserConversationsForAdmin(targetUserId: String): Result<List<ConversationDoc>> {
        val safeTarget = sanitizeId(targetUserId)
        val path = "users/$safeTarget/conversations"
        return try {
            requireUserId()
            val snap = db.collection("users").document(safeTarget)
                .collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .await()
            Result.success(
                snap.toObjects(ConversationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserConversationForAdmin(
        targetUserId: String,
        conversationId: String
    ): Result<Unit> {
        val safeTarget = sanitizeId(targetUserId)
        val safeConv = sanitizeId(conversationId)
        val path = "users/$safeTarget/conversations/$safeConv"
        return try {
            requireUserId()
            val msgs = db.document(path).collection("messages").get().await()
            for (doc in msgs.documents) {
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

    suspend fun createSupportTicket(
        userDisplayName: String,
        userEmail: String,
        userPlan: SubscriptionPlan,
        category: SupportCategory,
        subject: String,
        message: String,
        targetEmail: String
    ): Result<String> {
        val ticketId = "tkt_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "support_tickets/$ticketId"
        return try {
            val uid = requireUserId()
            val cleanSubject = subject.trim().take(120)
            val cleanMessage = message.trim().take(2000)
            require(cleanSubject.isNotEmpty()) { "يرجى كتابة عنوان الرسالة." }
            require(cleanMessage.isNotEmpty()) { "يرجى كتابة تفاصيل الرسالة أو الملاحظة." }

            val payload = mapOf(
                "userId" to uid,
                "userEmail" to userEmail.trim().take(160),
                "userDisplayName" to userDisplayName.trim().ifBlank { "مستخدم NOVA" }.take(80),
                "userPlan" to userPlan.apiKey,
                "category" to category.apiKey,
                "subject" to cleanSubject,
                "message" to cleanMessage,
                "targetEmail" to targetEmail.trim().take(160),
                "status" to SupportStatus.OPEN.apiKey,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            Result.success(ticketId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMySupportTickets(userId: String): Flow<List<SupportTicketDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val ref = db.collection("support_tickets")
        emitAll(
            ref.whereEqualTo("userId", uid)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicketDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, ref.path)
                    }
                    throw error
                }
        )
    }

    fun observeAllSupportTickets(): Flow<List<SupportTicketDoc>> = flow {
        val uid = requireUserId()
        val ref = db.collection("support_tickets")
        emitAll(
            ref.limit(150)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicketDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, ref.path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateSupportTicketAsAdmin(
        ticketId: String,
        status: SupportStatus,
        adminReply: String?
    ): Result<Unit> {
        val safeId = sanitizeId(ticketId)
        val path = "support_tickets/$safeId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to status.apiKey,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!adminReply.isNullOrBlank()) {
                updates["adminReply"] = adminReply.trim().take(1500)
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSupportTicketAsAdmin(ticketId: String): Result<Unit> {
        val safeId = sanitizeId(ticketId)
        val path = "support_tickets/$safeId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

package com.example.usage

import android.util.Log
import com.example.data.local.NovaDao
import com.example.data.remote.AdminSupportRepository
import com.example.data.remote.FirestoreRepository
import com.example.domain.AccountEntitlementState
import com.example.domain.AdminPlatformSummary
import com.example.domain.ConversationDoc
import com.example.domain.NovaAdminConfig
import com.example.domain.PlatformConfigDoc
import com.example.domain.SubscriptionPlan
import com.example.domain.SubscriptionPolicyEngine
import com.example.domain.SubscriptionStatus
import com.example.domain.SupportCategory
import com.example.domain.SupportStatus
import com.example.domain.SupportTicketDoc
import com.example.domain.UserProfileDoc
import com.example.domain.UserRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NovaPlatformCtrl"

class NovaPlatformController(
    private val firestore: FirestoreRepository?,
    private val adminRepo: AdminSupportRepository?,
    private val dao: NovaDao,
    private val userId: String,
    private val userEmail: String?,
    private val isCloudAuthenticated: Boolean,
    private val isForegroundFlow: StateFlow<Boolean>,
    private val scope: CoroutineScope,
    private val onStatusBanner: (String) -> Unit
) {
    private val _localDayKey = MutableStateFlow(NovaAdminConfig.currentDayKey())
    private val _localRequestsToday = MutableStateFlow(0L)
    private val _upgradePromptMessage = MutableStateFlow<String?>(null)
    val upgradePromptMessage: StateFlow<String?> = _upgradePromptMessage.asStateFlow()

    private val _adminInspectedUserId = MutableStateFlow<String?>(null)
    val adminInspectedUserId: StateFlow<String?> = _adminInspectedUserId.asStateFlow()

    private val _adminInspectedConversations = MutableStateFlow<List<ConversationDoc>>(emptyList())
    val adminInspectedConversations: StateFlow<List<ConversationDoc>> = _adminInspectedConversations.asStateFlow()

    private val _adminContentLoading = MutableStateFlow(false)
    val adminContentLoading: StateFlow<Boolean> = _adminContentLoading.asStateFlow()

    @Suppress("OPT_IN_USAGE")
    val platformConfig: StateFlow<PlatformConfigDoc> = isForegroundFlow
        .flatMapLatest { fg ->
            if (fg && isCloudAuthenticated && adminRepo != null) {
                adminRepo.observePlatformConfig().catch { e ->
                    if (e is CancellationException) throw e
                    emit(PlatformConfigDoc())
                }
            } else {
                emptyFlow()
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, PlatformConfigDoc())

    @Suppress("OPT_IN_USAGE")
    val userProfile: StateFlow<UserProfileDoc?> = isForegroundFlow
        .flatMapLatest { fg ->
            if (fg && isCloudAuthenticated && firestore != null) {
                firestore.observeUserProfile(userId).catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Profile observe error", e)
                    emit(null)
                }
            } else {
                emptyFlow()
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    val entitlement: StateFlow<AccountEntitlementState> = combine(
        userProfile,
        platformConfig,
        _localRequestsToday,
        _localDayKey
    ) { profile, config, localReqs, dayKey ->
        SubscriptionPolicyEngine.evaluateEntitlement(
            profile = profile,
            email = userEmail,
            config = config,
            localRequestsToday = localReqs,
            todayKey = dayKey
        )
    }.stateIn(
        scope,
        SharingStarted.Eagerly,
        SubscriptionPolicyEngine.evaluateEntitlement(
            profile = null,
            email = userEmail,
            config = PlatformConfigDoc()
        )
    )

    @Suppress("OPT_IN_USAGE")
    val myTickets: StateFlow<List<SupportTicketDoc>> = isForegroundFlow
        .flatMapLatest { fg ->
            if (fg && isCloudAuthenticated && adminRepo != null) {
                adminRepo.observeMySupportTickets(userId).catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "My tickets observe error", e)
                    emit(emptyList())
                }
            } else {
                emptyFlow()
            }
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @Suppress("OPT_IN_USAGE")
    val allUsersForAdmin: StateFlow<List<UserProfileDoc>> = combine(
        isForegroundFlow,
        entitlement
    ) { fg, ent -> fg && ent.isAdmin }
        .flatMapLatest { activeAdmin ->
            if (activeAdmin && isCloudAuthenticated && adminRepo != null) {
                adminRepo.observeAllUsers().catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Admin users list error", e)
                    emit(emptyList())
                }
            } else {
                emptyFlow()
            }
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @Suppress("OPT_IN_USAGE")
    val allTicketsForAdmin: StateFlow<List<SupportTicketDoc>> = combine(
        isForegroundFlow,
        entitlement
    ) { fg, ent -> fg && ent.isAdmin }
        .flatMapLatest { activeAdmin ->
            if (activeAdmin && isCloudAuthenticated && adminRepo != null) {
                adminRepo.observeAllSupportTickets().catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Admin tickets list error", e)
                    emit(emptyList())
                }
            } else {
                emptyFlow()
            }
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminSummary: StateFlow<AdminPlatformSummary> = combine(
        allUsersForAdmin,
        allTicketsForAdmin
    ) { users, tickets ->
        SubscriptionPolicyEngine.computeAdminSummary(users, tickets)
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000L), AdminPlatformSummary())

    fun dismissUpgradePrompt() {
        _upgradePromptMessage.value = null
    }

    fun showUpgradeInfo() {
        val ent = entitlement.value
        val cfg = platformConfig.value
        _upgradePromptMessage.value = if (ent.isAdmin) {
            "حساب مسؤول أساسي\n\nالتوكن والأسئلة والصور: بلا حدود ∞\nجميع العمليات والأدوات مفعّلة بالكامل."
        } else buildString {
            append("خطتك الحالية: ${ent.effectivePlan.labelAr}\n")
            if (ent.hasUnlimitedQuestions) {
                append("الأسئلة اليومية: غير محدود")
            } else {
                append("الاستخدام اليومي: ${ent.dailyQuestionsUsed} / ${ent.dailyQuestionsLimit} سؤال")
            }
            if (ent.bonusTokens > 0L) {
                append("\nرصيد التوكن الإضافي: ${ent.formattedBonusTokens}")
            }
            append("\n\nالخطط المتاحة:\n")
            append("• مجانية: ${cfg.freeDailyQuestions} أسئلة يومياً\n")
            append("• برو PRO: ${if (cfg.proDailyQuestions <= 0) "غير محدود" else "${cfg.proDailyQuestions} سؤال/يوم"}\n")
            append("• ألترا ULTRA: ${if (cfg.ultraDailyQuestions <= 0) "غير محدود" else "${cfg.ultraDailyQuestions} سؤال/يوم"}")
        }
    }

    fun checkCanSendQuestion(): QuotaCheckResult {
        rollDayIfNeeded()
        val ent = entitlement.value
        if (ent.isAdmin) return QuotaCheckResult.Allowed
        if (ent.isSuspended) {
            val msg = "تم إيقاف هذا الحساب مؤقتاً من قِبل الإدارة. يمكنك التواصل مع الدعم الفني للمراجعة."
            _upgradePromptMessage.value = msg
            return QuotaCheckResult.Blocked(msg)
        }
        if (!ent.canSendQuestion) {
            val msg = "استهلكت حدك اليومي في الخطة ${ent.effectivePlan.shortBadgeAr} (${ent.dailyQuestionsLimit} أسئلة/يوم). تواصل مع الدعم الفني لترقية حسابك إلى برو أو ألترا أو الحصول على توكن إضافي."
            _upgradePromptMessage.value = msg
            return QuotaCheckResult.Blocked(msg)
        }
        return QuotaCheckResult.Allowed
    }

    fun checkCanGenerateImage(): QuotaCheckResult {
        val ent = entitlement.value
        if (ent.isAdmin) return QuotaCheckResult.Allowed
        if (ent.isSuspended) {
            val msg = "تم إيقاف هذا الحساب مؤقتاً من قِبل الإدارة."
            _upgradePromptMessage.value = msg
            return QuotaCheckResult.Blocked(msg)
        }
        val base = checkCanSendQuestion()
        if (base is QuotaCheckResult.Blocked) return base
        return QuotaCheckResult.Allowed
    }

    fun recordQuestionConsumed(estimatedTokens: Long, isImage: Boolean = false) {
        if (!isCloudAuthenticated || adminRepo == null) return
        scope.launch(Dispatchers.IO) {
            rollDayIfNeeded()
            val todayKey = _localDayKey.value
            val currentEnt = entitlement.value
            val currentProfile = userProfile.value
            val prevCloudToday = if (currentProfile?.requestsDayKey == todayKey) currentProfile.requestsToday else 0L
            val nextToday = maxOf(prevCloudToday, _localRequestsToday.value) + 1L
            _localRequestsToday.value = nextToday

            val spendingBonus = !currentEnt.isAdmin && currentEnt.usingBonusTokensNow
            val nextBonus: Long? = if (spendingBonus) {
                (currentEnt.bonusTokens - estimatedTokens.coerceAtLeast(150L)).coerceAtLeast(0L)
            } else null

            val convs = runCatching { dao.getConversationsOnce(userId) }.getOrDefault(emptyList())
            var msgCount = 0L
            var dataBytes = 0L
            for (c in convs) {
                dataBytes += c.title.toByteArray().size + c.lastMessagePreview.toByteArray().size
                val msgs = runCatching { dao.getMessagesOnce(userId, c.id) }.getOrDefault(emptyList())
                msgCount += msgs.size
                for (m in msgs) {
                    dataBytes += m.text.toByteArray().size + (m.attachmentSummary?.toByteArray()?.size ?: 0)
                }
            }
            val memories = runCatching { dao.getMemoriesOnce(userId) }.getOrDefault(emptyList())
            for (mem in memories) {
                dataBytes += mem.content.toByteArray().size
            }
            val reminders = runCatching { dao.getRemindersOnce(userId) }.getOrDefault(emptyList())
            for (rem in reminders) {
                dataBytes += rem.title.toByteArray().size + (rem.notes?.toByteArray()?.size ?: 0)
            }

            adminRepo.syncUserUsageTelemetry(
                userId = userId,
                requestsToday = nextToday,
                requestsDayKey = todayKey,
                requestsTotal = (currentProfile?.requestsTotal ?: 0L) + 1L,
                tokensUsedTotal = (currentProfile?.tokensUsedTotal ?: 0L) + estimatedTokens.coerceAtLeast(0L),
                imagesGeneratedTotal = (currentProfile?.imagesGeneratedTotal ?: 0L) + if (isImage) 1L else 0L,
                conversationsCount = convs.size.toLong(),
                messagesCount = msgCount,
                estimatedDataBytes = dataBytes.coerceAtLeast(0L),
                bonusTokensAfterSpend = nextBonus
            )
        }
    }

    private fun rollDayIfNeeded() {
        val nowKey = NovaAdminConfig.currentDayKey()
        if (_localDayKey.value != nowKey) {
            _localDayKey.value = nowKey
            _localRequestsToday.value = 0L
        }
    }

    fun submitSupportTicket(
        displayName: String,
        category: SupportCategory,
        subject: String,
        message: String,
        onResult: (Result<String>) -> Unit
    ) {
        if (!isCloudAuthenticated || adminRepo == null) {
            onResult(Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب Google لإرسال طلب الدعم.")))
            return
        }
        scope.launch(Dispatchers.IO) {
            val res = adminRepo.createSupportTicket(
                userDisplayName = displayName,
                userEmail = userEmail.orEmpty(),
                userPlan = entitlement.value.effectivePlan,
                category = category,
                subject = subject,
                message = message,
                targetEmail = platformConfig.value.supportEmail
            )
            if (res.isSuccess) {
                onStatusBanner("تم إرسال رسالتك إلى فريق الدعم وحفظها برقم متابعة.")
            } else {
                onStatusBanner(res.exceptionOrNull()?.localizedMessage ?: "تعذّر إرسال الرسالة.")
            }
            onResult(res)
        }
    }

    fun savePlatformConfig(updated: PlatformConfigDoc, onResult: (Result<Unit>) -> Unit = {}) {
        if (adminRepo == null || !entitlement.value.isAdmin) {
            val err = IllegalStateException("هذه العملية متاحة لحساب المسؤول فقط.")
            onResult(Result.failure(err))
            return
        }
        scope.launch(Dispatchers.IO) {
            val res = adminRepo.savePlatformConfig(updated)
            if (res.isSuccess) {
                onStatusBanner("تم حفظ إعدادات المنصة وإيميل الدعم بنجاح.")
            } else {
                onStatusBanner(res.exceptionOrNull()?.localizedMessage ?: "تعذّر حفظ إعدادات المنصة.")
            }
            onResult(res)
        }
    }

    fun renewUserPlan(target: UserProfileDoc, newPlan: SubscriptionPlan, durationDays: Int) {
        if (adminRepo == null || !entitlement.value.isAdmin) return
        scope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val base = if (target.subscriptionExpiresAtMillis > now && target.plan == newPlan.apiKey) {
                target.subscriptionExpiresAtMillis
            } else now
            val newExpiry = when {
                newPlan == SubscriptionPlan.FREE -> 0L
                durationDays <= 0 -> 0L
                else -> base + (durationDays.toLong() * 86_400_000L)
            }
            val res = adminRepo.updateUserByAdmin(
                targetUserId = target.userId,
                plan = newPlan,
                status = SubscriptionStatus.ACTIVE,
                expiresAtMillis = newExpiry,
                suspended = false
            )
            onStatusBanner(
                if (res.isSuccess) "تم تحديث اشتراك ${target.displayName} إلى ${newPlan.shortBadgeAr}."
                else res.exceptionOrNull()?.localizedMessage ?: "فشل تحديث الاشتراك."
            )
        }
    }

    fun grantBonusTokens(target: UserProfileDoc, tokensToAdd: Long) {
        if (adminRepo == null || !entitlement.value.isAdmin || tokensToAdd <= 0L) return
        scope.launch(Dispatchers.IO) {
            val nextTotal = (target.bonusTokens.coerceAtLeast(0L) + tokensToAdd)
            val res = adminRepo.updateUserByAdmin(
                targetUserId = target.userId,
                bonusTokens = nextTotal
            )
            onStatusBanner(
                if (res.isSuccess) "تم منح ${SubscriptionPolicyEngine.formatTokens(tokensToAdd)} توكن إضافي لـ ${target.displayName}."
                else res.exceptionOrNull()?.localizedMessage ?: "تعذّر منح التوكن الإضافي."
            )
        }
    }

    fun resetUserDailyQuestions(target: UserProfileDoc) {
        if (adminRepo == null || !entitlement.value.isAdmin) return
        scope.launch(Dispatchers.IO) {
            val res = adminRepo.updateUserByAdmin(
                targetUserId = target.userId,
                resetDailyRequests = true
            )
            onStatusBanner(
                if (res.isSuccess) "تم تصفير عداد الأسئلة اليومية لـ ${target.displayName}."
                else res.exceptionOrNull()?.localizedMessage ?: "تعذّر تصفير العداد."
            )
        }
    }

    fun toggleUserSuspension(target: UserProfileDoc) {
        if (adminRepo == null || !entitlement.value.isAdmin) return
        if (NovaAdminConfig.isBootstrapAdminEmail(target.email)) {
            onStatusBanner("لا يمكن إيقاف حساب المسؤول الأساسي.")
            return
        }
        scope.launch(Dispatchers.IO) {
            val nextSuspended = !target.suspended
            val res = adminRepo.updateUserByAdmin(
                targetUserId = target.userId,
                suspended = nextSuspended
            )
            onStatusBanner(
                if (res.isSuccess) {
                    if (nextSuspended) "تم إيقاف حساب ${target.displayName}."
                    else "تم إعادة تفعيل حساب ${target.displayName}."
                } else res.exceptionOrNull()?.localizedMessage ?: "تعذّر تغيير حالة الحساب."
            )
        }
    }

    fun toggleUserAdminRole(target: UserProfileDoc) {
        if (adminRepo == null || !entitlement.value.isAdmin) return
        if (NovaAdminConfig.isBootstrapAdminEmail(target.email)) {
            onStatusBanner("لا يمكن إزالة صلاحية المسؤول عن الحساب الأساسي.")
            return
        }
        scope.launch(Dispatchers.IO) {
            val nextRole = if (UserRole.fromKey(target.role) == UserRole.ADMIN) UserRole.USER else UserRole.ADMIN
            val res = adminRepo.updateUserByAdmin(
                targetUserId = target.userId,
                role = nextRole
            )
            onStatusBanner(
                if (res.isSuccess) "تم تحديث صلاحية ${target.displayName} إلى ${nextRole.labelAr}."
                else res.exceptionOrNull()?.localizedMessage ?: "تعذّر تحديث الصلاحية."
            )
        }
    }

    fun inspectUserConversations(targetUserId: String) {
        if (adminRepo == null || !entitlement.value.isAdmin) return
        _adminInspectedUserId.value = targetUserId
        _adminContentLoading.value = true
        scope.launch(Dispatchers.IO) {
            val res = adminRepo.listUserConversationsForAdmin(targetUserId)
            _adminInspectedConversations.value = res.getOrDefault(emptyList())
            _adminContentLoading.value = false
            if (res.isFailure) {
                onStatusBanner("تعذّر جلب محتويات هذا الحساب.")
            }
        }
    }

    fun deleteUserConversationAsAdmin(targetUserId: String, conversationId: String) {
        if (adminRepo == null || !entitlement.value.isAdmin) return
        scope.launch(Dispatchers.IO) {
            val res = adminRepo.deleteUserConversationForAdmin(targetUserId, conversationId)
            if (res.isSuccess) {
                _adminInspectedConversations.value = _adminInspectedConversations.value.filterNot { it.id == conversationId }
                onStatusBanner("تم حذف المحادثة بنجاح.")
            } else {
                onStatusBanner("تعذّر حذف المحادثة.")
            }
        }
    }

    fun clearInspectedUser() {
        _adminInspectedUserId.value = null
        _adminInspectedConversations.value = emptyList()
    }

    fun updateTicketAsAdmin(ticketId: String, status: SupportStatus, reply: String?) {
        if (adminRepo == null || !entitlement.value.isAdmin) return
        scope.launch(Dispatchers.IO) {
            val res = adminRepo.updateSupportTicketAsAdmin(ticketId, status, reply)
            onStatusBanner(
                if (res.isSuccess) "تم تحديث حالة التذكرة والرد."
                else res.exceptionOrNull()?.localizedMessage ?: "تعذّر تحديث التذكرة."
            )
        }
    }

    fun deleteTicketAsAdmin(ticketId: String) {
        if (adminRepo == null || !entitlement.value.isAdmin) return
        scope.launch(Dispatchers.IO) {
            val res = adminRepo.deleteSupportTicketAsAdmin(ticketId)
            onStatusBanner(
                if (res.isSuccess) "تم حذف الرسالة."
                else "تعذّر حذف الرسالة."
            )
        }
    }
}

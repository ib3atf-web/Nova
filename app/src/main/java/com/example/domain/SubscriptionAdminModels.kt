package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NovaAdminConfig {
    const val CREATOR_NAME = "ibrahim abdalfatah"
    const val CREATOR_SIGNATURE = "إنشاء ibrahim abdalfatah"
    const val DEFAULT_SUPPORT_EMAIL = "ib3atf@gmail.com"
    const val PLATFORM_CONFIG_DOC_ID = "platform"

    val BOOTSTRAP_ADMIN_EMAILS: Set<String> = setOf(
        "ib3atf@gmail.com",
        "eng.ahmedown11@gmail.com"
    )

    private val EMAIL_REGEX = Regex("^[^\\s@\\r\\n]+@[^\\s@\\r\\n]+\\.[^\\s@\\r\\n]+$")

    fun isBootstrapAdminEmail(email: String?): Boolean {
        val clean = email?.trim()?.lowercase(Locale.ROOT) ?: return false
        return clean in BOOTSTRAP_ADMIN_EMAILS
    }

    fun isValidEmail(email: String): Boolean {
        val clean = email.trim()
        return clean.length in 3..160 && EMAIL_REGEX.matches(clean)
    }

    fun currentDayKey(nowMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
}

enum class UserRole(val apiKey: String, val labelAr: String) {
    USER("USER", "مستخدم"),
    ADMIN("ADMIN", "مسؤول");

    companion object {
        fun fromKey(raw: String?): UserRole =
            entries.firstOrNull { it.apiKey.equals(raw, ignoreCase = true) } ?: USER
    }
}

enum class SubscriptionPlan(
    val apiKey: String,
    val labelAr: String,
    val shortBadgeAr: String,
    val descriptionAr: String
) {
    FREE(
        "FREE",
        "مجانية (Free)",
        "مجاني",
        "عدد أسئلة يومي محدود لتجربة المنصة"
    ),
    PRO(
        "PRO",
        "برو (Pro)",
        "برو PRO",
        "سعة يومية كبيرة، صور أكثر، وتخزين سحابي أوسع"
    ),
    ULTRA(
        "ULTRA",
        "ألترا (Ultra)",
        "ألترا ULTRA",
        "وصول غير محدود تقريباً، أولوية عالية، وتخزين ضخم"
    );

    companion object {
        fun fromKey(raw: String?): SubscriptionPlan =
            entries.firstOrNull { it.apiKey.equals(raw, ignoreCase = true) } ?: FREE
    }
}

enum class SubscriptionStatus(val apiKey: String, val labelAr: String) {
    ACTIVE("ACTIVE", "نشط"),
    EXPIRED("EXPIRED", "منتهي"),
    SUSPENDED("SUSPENDED", "موقوف");

    companion object {
        fun fromKey(raw: String?): SubscriptionStatus =
            entries.firstOrNull { it.apiKey.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class SupportCategory(val apiKey: String, val labelAr: String) {
    SUBSCRIPTION("SUBSCRIPTION", "ترقية أو تجديد اشتراك"),
    TECH_ISSUE("TECH_ISSUE", "مشكلة تقنية"),
    SUGGESTION("SUGGESTION", "اقتراح أو ميزة جديدة"),
    FEEDBACK("FEEDBACK", "ملاحظة عامة");

    companion object {
        fun fromKey(raw: String?): SupportCategory =
            entries.firstOrNull { it.apiKey.equals(raw, ignoreCase = true) } ?: FEEDBACK
    }
}

enum class SupportStatus(val apiKey: String, val labelAr: String) {
    OPEN("OPEN", "جديد"),
    IN_REVIEW("IN_REVIEW", "قيد المراجعة"),
    RESOLVED("RESOLVED", "تم الحل");

    companion object {
        fun fromKey(raw: String?): SupportStatus =
            entries.firstOrNull { it.apiKey.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class PlatformConfigDoc(
    @DocumentId val id: String = "",
    val supportEmail: String = NovaAdminConfig.DEFAULT_SUPPORT_EMAIL,
    val freeDailyQuestions: Long = 5L,
    val freeDailyImages: Long = 1L,
    val freeMonthlyTokens: Long = 10_000L,
    val freeMaxDataMb: Long = 5L,
    val proDailyQuestions: Long = 100L,
    val proDailyImages: Long = 25L,
    val proMonthlyTokens: Long = 300_000L,
    val proMaxDataMb: Long = 100L,
    val ultraDailyQuestions: Long = 0L,
    val ultraDailyImages: Long = 0L,
    val ultraMonthlyTokens: Long = 2_000_000L,
    val ultraMaxDataMb: Long = 1024L,
    val creatorSignature: String = NovaAdminConfig.CREATOR_SIGNATURE,
    val maintenanceMessage: String = "",
    val updatedBy: String = NovaAdminConfig.DEFAULT_SUPPORT_EMAIL,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicketDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userDisplayName: String = "",
    val userPlan: String = SubscriptionPlan.FREE.apiKey,
    val category: String = SupportCategory.FEEDBACK.apiKey,
    val subject: String = "",
    val message: String = "",
    val targetEmail: String = NovaAdminConfig.DEFAULT_SUPPORT_EMAIL,
    val status: String = SupportStatus.OPEN.apiKey,
    val adminReply: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PlanLimits(
    val dailyQuestions: Long,
    val dailyImages: Long,
    val monthlyTokens: Long,
    val maxDataMb: Long
) {
    val hasUnlimitedQuestions: Boolean get() = dailyQuestions <= 0L
    val hasUnlimitedImages: Boolean get() = dailyImages <= 0L
}

data class AccountEntitlementState(
    val isAdmin: Boolean = false,
    val isSuspended: Boolean = false,
    val rawPlan: SubscriptionPlan = SubscriptionPlan.FREE,
    val effectivePlan: SubscriptionPlan = SubscriptionPlan.FREE,
    val subscriptionStatus: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val expiresAtMillis: Long = 0L,
    val isExpired: Boolean = false,
    val dailyQuestionsUsed: Long = 0L,
    val dailyQuestionsLimit: Long = 5L,
    val bonusTokens: Long = 0L,
    val estimatedDataBytes: Long = 0L,
    val maxDataMb: Long = 5L
) {
    val hasUnlimitedTokens: Boolean
        get() = isAdmin

    val hasUnlimitedQuestions: Boolean
        get() = isAdmin || dailyQuestionsLimit <= 0L

    val remainingDailyQuestions: Long
        get() = if (hasUnlimitedQuestions) Long.MAX_VALUE else (dailyQuestionsLimit - dailyQuestionsUsed).coerceAtLeast(0L)

    val canSendQuestion: Boolean
        get() = isAdmin || (!isSuspended && (hasUnlimitedQuestions || dailyQuestionsUsed < dailyQuestionsLimit || bonusTokens > 0L))

    val usingBonusTokensNow: Boolean
        get() = !isAdmin && !hasUnlimitedQuestions && dailyQuestionsUsed >= dailyQuestionsLimit && bonusTokens > 0L

    val formattedDataSize: String
        get() = SubscriptionPolicyEngine.formatBytesAr(estimatedDataBytes)

    val formattedBonusTokens: String
        get() = if (isAdmin) "بلا حدود ∞" else SubscriptionPolicyEngine.formatTokens(bonusTokens)
}

data class AdminPlatformSummary(
    val totalUsers: Int = 0,
    val freeUsers: Int = 0,
    val proUsers: Int = 0,
    val ultraUsers: Int = 0,
    val adminUsers: Int = 0,
    val suspendedUsers: Int = 0,
    val totalRequests: Long = 0L,
    val totalTokensUsed: Long = 0L,
    val totalBonusTokensGranted: Long = 0L,
    val totalDataBytes: Long = 0L,
    val openTicketsCount: Int = 0
)

object SubscriptionPolicyEngine {

    fun isSubscriptionExpired(
        plan: SubscriptionPlan,
        expiresAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (plan == SubscriptionPlan.FREE) return false
        if (expiresAtMillis <= 0L) return false
        return nowMillis > expiresAtMillis
    }

    fun limitsFor(plan: SubscriptionPlan, config: PlatformConfigDoc): PlanLimits = when (plan) {
        SubscriptionPlan.FREE -> PlanLimits(
            dailyQuestions = config.freeDailyQuestions.coerceAtLeast(0L),
            dailyImages = config.freeDailyImages.coerceAtLeast(0L),
            monthlyTokens = config.freeMonthlyTokens.coerceAtLeast(0L),
            maxDataMb = config.freeMaxDataMb.coerceAtLeast(1L)
        )
        SubscriptionPlan.PRO -> PlanLimits(
            dailyQuestions = config.proDailyQuestions.coerceAtLeast(0L),
            dailyImages = config.proDailyImages.coerceAtLeast(0L),
            monthlyTokens = config.proMonthlyTokens.coerceAtLeast(0L),
            maxDataMb = config.proMaxDataMb.coerceAtLeast(1L)
        )
        SubscriptionPlan.ULTRA -> PlanLimits(
            dailyQuestions = config.ultraDailyQuestions.coerceAtLeast(0L),
            dailyImages = config.ultraDailyImages.coerceAtLeast(0L),
            monthlyTokens = config.ultraMonthlyTokens.coerceAtLeast(0L),
            maxDataMb = config.ultraMaxDataMb.coerceAtLeast(1L)
        )
    }

    fun isUserAdmin(profile: UserProfileDoc?, email: String?): Boolean {
        if (NovaAdminConfig.isBootstrapAdminEmail(email)) return true
        return UserRole.fromKey(profile?.role) == UserRole.ADMIN
    }

    fun evaluateEntitlement(
        profile: UserProfileDoc?,
        email: String?,
        config: PlatformConfigDoc,
        localRequestsToday: Long = 0L,
        todayKey: String = NovaAdminConfig.currentDayKey(),
        nowMillis: Long = System.currentTimeMillis()
    ): AccountEntitlementState {
        val admin = isUserAdmin(profile, email)
        val rawPlan = if (admin) SubscriptionPlan.ULTRA else SubscriptionPlan.fromKey(profile?.plan)
        val expiresAt = profile?.subscriptionExpiresAtMillis ?: 0L
        val expired = !admin && isSubscriptionExpired(rawPlan, expiresAt, nowMillis)
        val effectivePlan = when {
            admin -> SubscriptionPlan.ULTRA
            expired -> SubscriptionPlan.FREE
            else -> rawPlan
        }
        val suspended = !admin && (profile?.suspended == true ||
            SubscriptionStatus.fromKey(profile?.subscriptionStatus) == SubscriptionStatus.SUSPENDED)
        val status = when {
            suspended -> SubscriptionStatus.SUSPENDED
            expired -> SubscriptionStatus.EXPIRED
            else -> SubscriptionStatus.fromKey(profile?.subscriptionStatus)
        }
        val limits = limitsFor(effectivePlan, config)
        val cloudToday = if (profile?.requestsDayKey == todayKey) profile.requestsToday else 0L
        val usedToday = maxOf(cloudToday, localRequestsToday).coerceAtLeast(0L)
        return AccountEntitlementState(
            isAdmin = admin,
            isSuspended = suspended,
            rawPlan = rawPlan,
            effectivePlan = effectivePlan,
            subscriptionStatus = status,
            expiresAtMillis = if (admin) 0L else expiresAt,
            isExpired = expired,
            dailyQuestionsUsed = usedToday,
            dailyQuestionsLimit = if (admin) 0L else limits.dailyQuestions,
            bonusTokens = (profile?.bonusTokens ?: 0L).coerceAtLeast(0L),
            estimatedDataBytes = (profile?.estimatedDataBytes ?: 0L).coerceAtLeast(0L),
            maxDataMb = if (admin) 0L else limits.maxDataMb
        )
    }

    fun computeAdminSummary(
        users: List<UserProfileDoc>,
        tickets: List<SupportTicketDoc>
    ): AdminPlatformSummary {
        var free = 0
        var pro = 0
        var ultra = 0
        var admins = 0
        var suspended = 0
        var reqs = 0L
        var tokens = 0L
        var bonus = 0L
        var bytes = 0L
        for (u in users) {
            val isAdmin = isUserAdmin(u, u.email)
            if (isAdmin) admins++
            if (u.suspended) suspended++
            when (SubscriptionPlan.fromKey(u.plan)) {
                SubscriptionPlan.FREE -> free++
                SubscriptionPlan.PRO -> pro++
                SubscriptionPlan.ULTRA -> ultra++
            }
            reqs += u.requestsTotal.coerceAtLeast(0L)
            tokens += u.tokensUsedTotal.coerceAtLeast(0L)
            bonus += u.bonusTokens.coerceAtLeast(0L)
            bytes += u.estimatedDataBytes.coerceAtLeast(0L)
        }
        val openTickets = tickets.count { SupportStatus.fromKey(it.status) != SupportStatus.RESOLVED }
        return AdminPlatformSummary(
            totalUsers = users.size,
            freeUsers = free,
            proUsers = pro,
            ultraUsers = ultra,
            adminUsers = admins,
            suspendedUsers = suspended,
            totalRequests = reqs,
            totalTokensUsed = tokens,
            totalBonusTokensGranted = bonus,
            totalDataBytes = bytes,
            openTicketsCount = openTickets
        )
    }

    fun formatBytesAr(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe بايت"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f ك.ب", safe / 1024.0)
            else -> String.format(Locale.US, "%.2f م.ب", safe / (1024.0 * 1024.0))
        }
    }

    fun formatTokens(tokens: Long): String {
        val safe = tokens.coerceAtLeast(0L)
        return when {
            safe >= 1_000_000L -> String.format(Locale.US, "%.2fM", safe / 1_000_000.0)
            safe >= 1_000L -> String.format(Locale.US, "%.1fK", safe / 1_000.0)
            else -> safe.toString()
        }
    }

    fun formatExpiryDateAr(expiresAtMillis: Long): String {
        if (expiresAtMillis <= 0L) return "مفتوح / غير محدد"
        return SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(expiresAtMillis))
    }

    fun buildSupportMailtoUri(targetEmail: String, subject: String, body: String): String {
        val cleanEmail = targetEmail.trim().replace("\r", "").replace("\n", "")
        val safeSubject = URLEncoder.encode(subject.replace("\r", " ").replace("\n", " "), StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        val safeBody = URLEncoder.encode(body, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        return "mailto:$cleanEmail?subject=$safeSubject&body=$safeBody"
    }
}

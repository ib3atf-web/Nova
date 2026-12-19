package com.example

import com.example.domain.NovaAdminConfig
import com.example.domain.PlatformConfigDoc
import com.example.domain.SubscriptionPlan
import com.example.domain.SubscriptionPolicyEngine
import com.example.domain.SubscriptionStatus
import com.example.domain.SupportStatus
import com.example.domain.SupportTicketDoc
import com.example.domain.UserProfileDoc
import com.example.domain.UserRole
import com.example.usage.PlatformQuotaPolicy
import com.example.usage.PlatformUsageSnapshot
import com.example.usage.QuotaCheckResult
import com.example.usage.UsageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaSubscriptionAdminTest {

    @Test
    fun bootstrapAdminEmail_matchesCaseInsensitively() {
        assertTrue(NovaAdminConfig.isBootstrapAdminEmail("ib3atf@gmail.com"))
        assertTrue(NovaAdminConfig.isBootstrapAdminEmail("  IB3ATF@GMAIL.COM  "))
        assertTrue(NovaAdminConfig.isBootstrapAdminEmail("eng.ahmedown11@gmail.com"))
        assertTrue(NovaAdminConfig.isBootstrapAdminEmail("Eng.AhmedOwn11@Gmail.com"))
        assertFalse(NovaAdminConfig.isBootstrapAdminEmail("other@gmail.com"))
        assertFalse(NovaAdminConfig.isBootstrapAdminEmail(""))
        assertFalse(NovaAdminConfig.isBootstrapAdminEmail(null))
    }

    @Test
    fun isValidEmail_rejectsMalformedAndHeaderInjection() {
        assertTrue(NovaAdminConfig.isValidEmail("ib3atf@gmail.com"))
        assertTrue(NovaAdminConfig.isValidEmail("support@nova-app.io"))
        assertFalse(NovaAdminConfig.isValidEmail("not-an-email"))
        assertFalse(NovaAdminConfig.isValidEmail("a@b"))
        assertFalse(NovaAdminConfig.isValidEmail("test@example.com\r\nBcc:evil@x.com"))
        assertFalse(NovaAdminConfig.isValidEmail("   "))
    }

    @Test
    fun evaluateEntitlement_freePlanBlocksAtDailyLimitWithoutBonusTokens() {
        val cfg = PlatformConfigDoc(freeDailyQuestions = 5L)
        val day = "2026-12-18"

        val underLimit = SubscriptionPolicyEngine.evaluateEntitlement(
            profile = UserProfileDoc(
                userId = "u1",
                email = "user@example.com",
                plan = SubscriptionPlan.FREE.apiKey,
                requestsToday = 4L,
                requestsDayKey = day,
                bonusTokens = 0L
            ),
            email = "user@example.com",
            config = cfg,
            todayKey = day
        )
        assertTrue(underLimit.canSendQuestion)
        assertFalse(underLimit.usingBonusTokensNow)
        assertEquals(1L, underLimit.remainingDailyQuestions)

        val atLimit = SubscriptionPolicyEngine.evaluateEntitlement(
            profile = UserProfileDoc(
                userId = "u1",
                email = "user@example.com",
                plan = SubscriptionPlan.FREE.apiKey,
                requestsToday = 5L,
                requestsDayKey = day,
                bonusTokens = 0L
            ),
            email = "user@example.com",
            config = cfg,
            todayKey = day
        )
        assertFalse(atLimit.canSendQuestion)
        assertEquals(0L, atLimit.remainingDailyQuestions)
    }

    @Test
    fun evaluateEntitlement_allowsOverLimitWithBonusTokens() {
        val cfg = PlatformConfigDoc(freeDailyQuestions = 5L)
        val day = "2026-12-18"
        val ent = SubscriptionPolicyEngine.evaluateEntitlement(
            profile = UserProfileDoc(
                userId = "u2",
                email = "user2@example.com",
                plan = SubscriptionPlan.FREE.apiKey,
                requestsToday = 5L,
                requestsDayKey = day,
                bonusTokens = 10_000L
            ),
            email = "user2@example.com",
            config = cfg,
            todayKey = day
        )
        assertTrue(ent.canSendQuestion)
        assertTrue(ent.usingBonusTokensNow)
    }

    @Test
    fun evaluateEntitlement_expiredProFallsBackToFree() {
        val cfg = PlatformConfigDoc(freeDailyQuestions = 5L, proDailyQuestions = 100L)
        val now = 1_700_000_000_000L
        val ent = SubscriptionPolicyEngine.evaluateEntitlement(
            profile = UserProfileDoc(
                userId = "u3",
                email = "pro@example.com",
                plan = SubscriptionPlan.PRO.apiKey,
                subscriptionExpiresAtMillis = now - 60_000L
            ),
            email = "pro@example.com",
            config = cfg,
            nowMillis = now
        )
        assertTrue(ent.isExpired)
        assertEquals(SubscriptionPlan.FREE, ent.effectivePlan)
        assertEquals(SubscriptionStatus.EXPIRED, ent.subscriptionStatus)
        assertEquals(5L, ent.dailyQuestionsLimit)
    }

    @Test
    fun evaluateEntitlement_adminAndSuspendedRules() {
        val cfg = PlatformConfigDoc(
            freeDailyQuestions = 1L,
            ultraDailyQuestions = 1L,
            ultraMaxDataMb = 5L
        )
        val adminEnt = SubscriptionPolicyEngine.evaluateEntitlement(
            profile = UserProfileDoc(
                userId = "admin",
                email = "ib3atf@gmail.com",
                role = UserRole.USER.apiKey,
                plan = SubscriptionPlan.FREE.apiKey,
                bonusTokens = 0L,
                requestsToday = 999L,
                subscriptionExpiresAtMillis = 123L,
                suspended = true
            ),
            email = "ib3atf@gmail.com",
            config = cfg
        )
        assertTrue(adminEnt.isAdmin)
        assertFalse(adminEnt.isSuspended)
        assertEquals(SubscriptionPlan.ULTRA, adminEnt.effectivePlan)
        assertTrue(adminEnt.hasUnlimitedQuestions)
        assertTrue(adminEnt.hasUnlimitedTokens)
        assertFalse(adminEnt.usingBonusTokensNow)
        assertEquals(0L, adminEnt.dailyQuestionsLimit)
        assertEquals(0L, adminEnt.maxDataMb)
        assertEquals(0L, adminEnt.expiresAtMillis)
        assertEquals("بلا حدود ∞", adminEnt.formattedBonusTokens)
        assertTrue(adminEnt.canSendQuestion)

        val suspendedEnt = SubscriptionPolicyEngine.evaluateEntitlement(
            profile = UserProfileDoc(
                userId = "u4",
                email = "blocked@example.com",
                plan = SubscriptionPlan.ULTRA.apiKey,
                suspended = true
            ),
            email = "blocked@example.com",
            config = cfg
        )
        assertTrue(suspendedEnt.isSuspended)
        assertFalse(suspendedEnt.canSendQuestion)
    }

    @Test
    fun computeAdminSummary_andFormattingAndMailto() {
        val users = listOf(
            UserProfileDoc(
                userId = "a1",
                email = "ib3atf@gmail.com",
                role = UserRole.ADMIN.apiKey,
                plan = SubscriptionPlan.ULTRA.apiKey,
                requestsTotal = 120L,
                tokensUsedTotal = 50_000L,
                bonusTokens = 0L,
                estimatedDataBytes = 2048L
            ),
            UserProfileDoc(
                userId = "u1",
                email = "u1@example.com",
                plan = SubscriptionPlan.PRO.apiKey,
                requestsTotal = 30L,
                tokensUsedTotal = 10_000L,
                bonusTokens = 25_000L,
                estimatedDataBytes = 1024L
            ),
            UserProfileDoc(
                userId = "u2",
                email = "u2@example.com",
                plan = SubscriptionPlan.FREE.apiKey,
                suspended = true,
                requestsTotal = 5L,
                tokensUsedTotal = 1_500L,
                bonusTokens = 5_000L,
                estimatedDataBytes = 512L
            )
        )
        val tickets = listOf(
            SupportTicketDoc(id = "t1", status = SupportStatus.OPEN.apiKey),
            SupportTicketDoc(id = "t2", status = SupportStatus.IN_REVIEW.apiKey),
            SupportTicketDoc(id = "t3", status = SupportStatus.RESOLVED.apiKey)
        )

        val summary = SubscriptionPolicyEngine.computeAdminSummary(users, tickets)
        assertEquals(3, summary.totalUsers)
        assertEquals(1, summary.freeUsers)
        assertEquals(1, summary.proUsers)
        assertEquals(1, summary.ultraUsers)
        assertEquals(1, summary.adminUsers)
        assertEquals(1, summary.suspendedUsers)
        assertEquals(155L, summary.totalRequests)
        assertEquals(61_500L, summary.totalTokensUsed)
        assertEquals(30_000L, summary.totalBonusTokensGranted)
        assertEquals(3584L, summary.totalDataBytes)
        assertEquals(2, summary.openTicketsCount)

        assertEquals("500 بايت", SubscriptionPolicyEngine.formatBytesAr(500L))
        assertEquals("2.0 ك.ب", SubscriptionPolicyEngine.formatBytesAr(2048L))
        assertEquals("1.5K", SubscriptionPolicyEngine.formatTokens(1500L))
        assertEquals("1.50M", SubscriptionPolicyEngine.formatTokens(1_500_000L))

        val uri = SubscriptionPolicyEngine.buildSupportMailtoUri(
            targetEmail = "ib3atf@gmail.com\r\n",
            subject = "طلب ترقية\nجديد",
            body = "أحتاج خطة برو"
        )
        assertTrue(uri.startsWith("mailto:ib3atf@gmail.com?subject="))
        assertFalse(uri.contains("\r"))
        assertFalse(uri.contains("\n"))
    }

    @Test
    fun usageManager_adminBypassesAllCapsImageToggleAndDuplicateGuard() {
        val strictPolicy = PlatformQuotaPolicy(
            maxRequestsPerDay = 1,
            maxMonthlyBudgetUsd = 0.01f,
            imageGenerationEnabled = false,
            duplicateGuardWindowMs = 60_000L
        )
        val exhaustedSnap = PlatformUsageSnapshot(
            requestsToday = 500,
            estimatedCostUsdMonth = 99.0
        )

        val adminManager = UsageManager(
            policyProvider = { strictPolicy },
            snapshotProvider = { exhaustedSnap },
            nowMs = { 10_000L },
            isAdminProvider = { true }
        )
        assertEquals(QuotaCheckResult.Allowed, adminManager.checkBeforeTextRequest("same"))
        assertEquals(QuotaCheckResult.Allowed, adminManager.checkBeforeTextRequest("same"))
        assertEquals(QuotaCheckResult.Allowed, adminManager.checkBeforeImageRequest())

        val userManager = UsageManager(
            policyProvider = { strictPolicy },
            snapshotProvider = { exhaustedSnap },
            nowMs = { 10_000L },
            isAdminProvider = { false }
        )
        assertTrue(userManager.checkBeforeTextRequest("same") is QuotaCheckResult.Blocked)
        assertTrue(userManager.checkBeforeImageRequest() is QuotaCheckResult.Blocked)
    }
}

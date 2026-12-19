package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.NovaPreferences
import com.example.domain.CloudSyncStatus
import com.example.domain.Dialect
import com.example.domain.PersonalityMode
import com.example.domain.SavedAccountCodec
import com.example.domain.SavedAccountRecord
import com.example.domain.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NovaMultiAccountTest {

    @Test
    fun savedAccountCodecRoundTripSortsDescendingAndResistsMalformedJson() {
        val older = SavedAccountRecord(
            uid = "uid_old",
            email = "old@example.com",
            displayName = "حساب قديم",
            photoUrl = "https://example.com/old.png",
            lastActiveAtMillis = 1_000L,
            lastCloudSyncAtMillis = 900L
        )
        val newer = SavedAccountRecord(
            uid = "uid_new",
            email = "new@example.com",
            displayName = "حساب جديد",
            photoUrl = null,
            lastActiveAtMillis = 5_000L,
            lastCloudSyncAtMillis = 4_500L
        )

        val encoded = SavedAccountCodec.encodeList(listOf(older, newer))
        val decoded = SavedAccountCodec.decodeList(encoded)

        assertEquals(2, decoded.size)
        assertEquals("uid_new", decoded[0].uid)
        assertEquals("uid_old", decoded[1].uid)
        assertEquals("old@example.com", decoded[1].email)
        assertEquals(4_500L, decoded[0].lastCloudSyncAtMillis)

        assertTrue(SavedAccountCodec.decodeList(null).isEmpty())
        assertTrue(SavedAccountCodec.decodeList("").isEmpty())
        assertTrue(SavedAccountCodec.decodeList("{invalid-json").isEmpty())
    }

    @Test
    fun savedAccountCodecUpsertDeduplicatesAndPreservesExistingSyncMetadata() {
        val existing = listOf(
            SavedAccountRecord(
                uid = "u1",
                email = "alpha@gmail.com",
                displayName = "أحمد",
                lastActiveAtMillis = 100L,
                lastCloudSyncAtMillis = 800L
            ),
            SavedAccountRecord(
                uid = "u2",
                email = "beta@gmail.com",
                displayName = "سارة",
                lastActiveAtMillis = 200L,
                lastCloudSyncAtMillis = 0L
            )
        )

        val updated = SavedAccountCodec.upsertRecord(
            existing = existing,
            incoming = SavedAccountRecord(
                uid = "u1",
                email = null,
                displayName = "صديق NOVA",
                lastActiveAtMillis = 999L,
                lastCloudSyncAtMillis = 0L
            )
        )

        assertEquals(2, updated.size)
        assertEquals("u1", updated[0].uid)
        assertEquals("alpha@gmail.com", updated[0].email)
        assertEquals("أحمد", updated[0].displayName)
        assertEquals(800L, updated[0].lastCloudSyncAtMillis)
        assertEquals("u2", updated[1].uid)
    }

    @Test
    fun preferencesIsolatePerAccountSettingsAndClearActiveAccountSafely() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = NovaPreferences(context)

        // Activate User A and customize their profile & dialect
        prefs.activateAccountScope(
            accountKey = "uid_alpha",
            displayNameHint = "إبراهيم",
            email = "alpha@gmail.com",
            photoUrl = null,
            isCloudAccount = true
        )
        prefs.updateSettings {
            it.copy(
                displayName = "إبراهيم",
                dialect = Dialect.EGYPTIAN,
                personality = PersonalityMode.ENERGETIC,
                themeMode = ThemeMode.DARK
            )
        }

        // Switch to User B -> clean account defaults with preserved visual theme
        prefs.activateAccountScope(
            accountKey = "uid_beta",
            displayNameHint = "عمر",
            email = "beta@gmail.com",
            photoUrl = null,
            isCloudAccount = true
        )
        val betaSettings = prefs.settingsFlow.first()
        assertEquals("عمر", betaSettings.displayName)
        assertEquals(Dialect.LEBANESE, betaSettings.dialect)
        assertEquals(PersonalityMode.BALANCED, betaSettings.personality)
        assertEquals(ThemeMode.DARK, betaSettings.themeMode)

        // Switch back to User A -> User A settings are restored intact
        prefs.activateAccountScope(
            accountKey = "uid_alpha",
            displayNameHint = null,
            email = "alpha@gmail.com",
            photoUrl = null,
            isCloudAccount = true
        )
        val restoredAlpha = prefs.settingsFlow.first()
        assertEquals("إبراهيم", restoredAlpha.displayName)
        assertEquals(Dialect.EGYPTIAN, restoredAlpha.dialect)
        assertEquals(PersonalityMode.ENERGETIC, restoredAlpha.personality)

        // Mark cloud sync timestamp and verify saved accounts list
        prefs.markAccountCloudSynced("uid_alpha", syncedAtMillis = 123_456L)
        val accountsAfterSync = prefs.savedAccountsFlow.first()
        assertEquals(2, accountsAfterSync.size)
        assertEquals(
            123_456L,
            accountsAfterSync.first { it.uid == "uid_alpha" }.lastCloudSyncAtMillis
        )

        // Delete active User A only -> User B stays saved on device
        prefs.clearActiveAccountDataOnly("uid_alpha")
        val remainingAccounts = prefs.savedAccountsFlow.first()
        assertEquals(1, remainingAccounts.size)
        assertEquals("uid_beta", remainingAccounts[0].uid)
        assertFalse(remainingAccounts.any { it.uid == "uid_alpha" })

        // Clean up remaining shortcut
        prefs.removeSavedAccount("uid_beta")
        assertTrue(prefs.savedAccountsFlow.first().isEmpty())

        val syncDefaults = CloudSyncStatus()
        assertFalse(syncDefaults.isSyncing)
        assertEquals(0, syncDefaults.pendingGuestItemsCount)
    }
}

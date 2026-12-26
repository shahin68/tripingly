package com.pindover.core.data.language

import com.pindover.core.common.result.AppResult
import com.pindover.core.data.account.AccountRepository
import com.pindover.core.data.account.FakeAccountBackend
import com.pindover.core.data.push.PushNotifications
import com.pindover.core.model.account.ProfileUpdate
import com.pindover.core.model.account.SessionState
import com.pindover.core.network.AppLanguage
import com.pindover.core.storage.LanguageStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class LanguageSyncTest {

    /** The phone speaks [phone]; a pick applies at once, as the platform stores do. */
    private class FakeLanguageStore(var phone: String = "en") : LanguageStore {
        var saved: String? = null
        val shown get() = saved ?: phone
        override fun read() = saved
        override fun write(tag: String?) {
            saved = tag
        }
    }

    private class FakePush : PushNotifications {
        var starts = 0
        override fun start() {
            starts++
        }
        override suspend fun opened(notificationId: String) = Unit
    }

    private val store = FakeLanguageStore()
    private val languages = DefaultAppLanguageRepository(store)
    private val push = FakePush()
    private val backend = FakeAccountBackend(today = { LocalDate(2026, 12, 26) })
    private val updates = mutableListOf<ProfileUpdate>()
    private val account = object : AccountRepository by backend {
        override suspend fun updateProfile(update: ProfileUpdate) = backend.updateProfile(update).also { updates += update }
    }

    /** Onboarded with the account's language "en". */
    private suspend fun signIn() {
        backend.signInForDevelopment("me", "Me")
        backend.updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
        backend.accept((backend.legalDocuments("en") as AppResult.Success).data)
    }

    private fun accountLocale() = (backend.session.value as SessionState.SignedIn).account.locale

    @Test
    fun theAccountAndPushFollowThePickedLanguage() = runTest {
        signIn()
        val sync = LanguageSync(languages, AppLanguage { store.shown }, backend, account, push, backgroundScope)
        sync.start()
        sync.start()
        runCurrent()
        // Same language as the account: nothing to send.
        assertEquals(emptyList<ProfileUpdate>(), updates)
        assertEquals(1, push.starts)

        languages.choose("fr")
        runCurrent()
        assertEquals(listOf(ProfileUpdate(locale = "fr")), updates)
        assertEquals("fr", accountLocale())
        assertEquals(2, push.starts)

        // Back to the phone's language.
        languages.choose(null)
        runCurrent()
        assertEquals(ProfileUpdate(locale = "en"), updates.last())
        assertEquals("en", accountLocale())
        assertNull(store.saved)
    }

    @Test
    fun theNextAccountAfterASignOutIsCheckedToo() = runTest {
        signIn()
        LanguageSync(languages, AppLanguage { store.shown }, backend, account, push, backgroundScope).start()
        runCurrent()
        backend.signOut()
        runCurrent()
        store.phone = "fr"
        signIn()
        runCurrent()
        assertEquals(listOf(ProfileUpdate(locale = "fr")), updates)
        assertEquals("fr", accountLocale())
    }

    @Test
    fun anAccountInAnotherLanguageIsCorrectedAtTheStart() = runTest {
        signIn()
        store.phone = "de-AT"
        LanguageSync(languages, AppLanguage { store.shown }, backend, account, push, backgroundScope).start()
        runCurrent()
        assertEquals(listOf(ProfileUpdate(locale = "de-AT")), updates)
        assertEquals("de-AT", accountLocale())
    }
}

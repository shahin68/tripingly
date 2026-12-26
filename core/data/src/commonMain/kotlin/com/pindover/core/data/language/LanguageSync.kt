package com.pindover.core.data.language

import com.pindover.core.data.account.AccountRepository
import com.pindover.core.data.account.SessionRepository
import com.pindover.core.data.push.PushNotifications
import com.pindover.core.model.account.ProfileUpdate
import com.pindover.core.model.account.SessionState
import com.pindover.core.network.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The server speaks the app's language everywhere (Shahin, 2026-12-26: "so that we don't have app in english and
 * suddenly server responding with french words"). Every call already carries it as `Accept-Language`; at the start
 * and after each pick in Settings, this device's push registration and the account's language (emails) follow too.
 */
internal class LanguageSync(
    private val languages: AppLanguageRepository,
    /** The language the app shows now: the picked one, or the phone's. */
    private val language: AppLanguage,
    private val session: SessionRepository,
    private val account: AccountRepository,
    private val push: PushNotifications,
    private val scope: CoroutineScope,
) {
    private var listening: Job? = null

    fun start() {
        if (listening != null) return
        listening = scope.launch {
            // Each pick, and each account signed in (also the next one after a sign-out, without a restart).
            val signedIn = session.session.map { (it as? SessionState.SignedIn)?.account?.id }.distinctUntilChanged()
            combine(languages.chosen, signedIn) { _, userId -> userId }.collect { userId ->
                // Registers again only when the language differs from the last registration.
                push.start()
                userId ?: return@collect
                val tag = language.tag()
                val saved = (session.session.value as? SessionState.SignedIn)?.account?.locale ?: return@collect
                if (saved != tag) account.updateProfile(ProfileUpdate(locale = tag))
            }
        }
    }
}

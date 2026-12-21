package com.pindover.feature.settings.presentation

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pindover.core.common.error.DataError
import com.pindover.core.common.result.AppResult
import com.pindover.core.data.account.AccountRepository
import com.pindover.core.data.account.SessionRepository
import com.pindover.core.data.billing.ProRepository
import com.pindover.core.data.account.SocialSignIn
import com.pindover.core.data.account.SocialSignInResult
import com.pindover.core.data.crash.CrashReports
import com.pindover.core.data.push.SystemNotificationChannels
import com.pindover.core.model.account.DataExport
import com.pindover.core.model.account.IdentityProof
import com.pindover.core.model.account.LegalDocument
import com.pindover.core.model.account.NotificationSettings
import com.pindover.core.model.account.NotificationType
import com.pindover.core.model.account.SessionState
import com.pindover.core.model.account.TripVisibility
import com.pindover.core.ui.UiText
import com.pindover.core.ui.toUiText
import com.pindover.feature.settings.generated.resources.Res
import com.pindover.feature.settings.generated.resources.settings_error_delete
import com.pindover.feature.settings.generated.resources.settings_error_export
import com.pindover.feature.settings.generated.resources.settings_error_notifications
import com.pindover.feature.settings.generated.resources.settings_error_reauth
import com.pindover.feature.settings.generated.resources.settings_error_visibility
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Settings: Pindover Pro, default trip visibility, which pushes arrive, crash reports, a copy of my data,
 * legal documents, sign-out and account deletion. The server holds every setting except crash reports,
 * which Crashlytics keeps on the device.
 */
class SettingsViewModel(
    private val sessionRepository: SessionRepository,
    /** Pro as the whole app has it. */
    private val proRepository: ProRepository,
    private val accountRepository: AccountRepository,
    /** Confirms who is deleting the account when the last sign-in is too old. */
    private val socialSignIn: SocialSignIn,
    /** The app's version, shown under About. */
    appVersion: String,
    private val languageTag: () -> String,
    /** The phone's own switch per kind (Android channels); null where the phone has none (iOS). */
    private val systemChannels: SystemNotificationChannels? = null,
    /** Null in builds without Firebase: no switch. */
    private val crashReports: CrashReports? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        State(appVersion = appVersion, appleAvailable = socialSignIn.appleAvailable, crashReports = crashReports?.isEnabled),
    )
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    /** The default the server last confirmed; the toggle falls back to it when a change fails. */
    private var savedVisibility = TripVisibility.PUBLIC
    private var visibilityJob: Job? = null

    /** The switches as the server last confirmed them, and the change on its way per switch. */
    private var savedNotifications = NotificationSettings()
    private val notificationJobs = mutableMapOf<NotificationType, Job>()

    init {
        viewModelScope.launch {
            sessionRepository.session.collect { session ->
                val account = (session as? SessionState.SignedIn)?.account ?: return@collect
                savedVisibility = account.defaultTripVisibility
                // While a change is on its way the toggle keeps showing the person's latest choice.
                val visibility = if (visibilityJob?.isActive == true) _uiState.value.defaultVisibility else savedVisibility
                _uiState.update { it.copy(username = account.username, defaultVisibility = visibility) }
            }
        }
        viewModelScope.launch { proRepository.isPro.collect { hasPro -> _uiState.update { it.copy(hasPro = hasPro) } } }
        loadNotifications()
        viewModelScope.launch {
            when (val result = accountRepository.dataExport()) {
                is AppResult.Success -> updateExport { it.copy(export = result.data, hasLoaded = true) }
                // Not worth a banner: the button to ask for a copy still works.
                is AppResult.Error -> updateExport { it.copy(hasLoaded = true) }
            }
        }
        viewModelScope.launch {
            val documents = accountRepository.legalDocuments(languageTag())
            if (documents is AppResult.Success) _uiState.update { it.copy(legalDocuments = documents.data.toImmutableList()) }
        }
    }

    fun onAction(action: Action) {
        when (action) {
            is Action.VisibilityChanged -> setVisibility(action.visibility)
            Action.RequestExport -> requestExport()
            Action.DismissMessage -> _uiState.update { it.copy(message = null) }
            Action.OpenCredits -> _uiState.update { it.copy(isCreditsOpen = true) }
            Action.CloseCredits -> _uiState.update { it.copy(isCreditsOpen = false) }
            is Action.CrashReportsChanged -> crashReports?.let { reports ->
                reports.setEnabled(action.enabled)
                _uiState.update { it.copy(crashReports = action.enabled) }
            }
            is Action.Notifications -> onNotificationsAction(action)
            is Action.Account -> onAccountAction(action)
        }
    }

    private fun onNotificationsAction(action: Action.Notifications) {
        when (action) {
            is Action.Notifications.Changed -> setNotification(action.type, action.enabled)
            Action.Notifications.Retry -> loadNotifications()
            // Read again each time Settings shows, since the person may come back from the phone's page.
            Action.Notifications.Resumed -> systemChannels?.let { channels ->
                updateNotifications { it.copy(blockedInPhone = channels.blocked().toImmutableSet()) }
            }
            is Action.Notifications.OpenPhoneSettings -> systemChannels?.open(action.type)
        }
    }

    private fun onAccountAction(action: Action.Account) {
        when (action) {
            Action.Account.SignOut -> _uiState.update { it.copy(account = AccountDialogState(AccountDialog.SignOut)) }
            Action.Account.ConfirmSignOut -> {
                _uiState.update { it.copy(account = null) }
                viewModelScope.launch { sessionRepository.signOut() }
            }
            Action.Account.Delete -> _uiState.update { it.copy(account = AccountDialogState(AccountDialog.Delete)) }
            Action.Account.ConfirmDelete -> deleteAccount()
            Action.Account.ConfirmWithGoogle -> confirmDeletion { socialSignIn.google() }
            Action.Account.ConfirmWithApple -> confirmDeletion { socialSignIn.apple() }
            // A deletion on its way can't be called off.
            Action.Account.Dismiss -> _uiState.update { if (it.account?.isDeleting == true) it else it.copy(account = null) }
        }
    }

    private fun updateNotifications(change: (NotificationsState) -> NotificationsState) =
        _uiState.update { it.copy(notifications = change(it.notifications)) }

    private fun updateExport(change: (ExportState) -> ExportState) = _uiState.update { it.copy(export = change(it.export)) }

    /** Changes the open account dialog; nothing once it's closed. */
    private fun updateAccount(change: (AccountDialogState) -> AccountDialogState?) =
        _uiState.update { state -> state.account?.let { state.copy(account = change(it)) } ?: state }

    private fun setVisibility(visibility: TripVisibility) {
        if (visibility == _uiState.value.defaultVisibility) return
        // Shown at once and kept; only a refusal moves it back. A newer tap replaces the change on its way.
        _uiState.update { it.copy(defaultVisibility = visibility) }
        visibilityJob?.cancel()
        visibilityJob = viewModelScope.launch {
            val result = accountRepository.setDefaultTripVisibility(visibility)
            if (result is AppResult.Error) {
                _uiState.update { it.copy(defaultVisibility = savedVisibility, message = result.error.toUiText(Res.string.settings_error_visibility)) }
            }
        }
    }

    private fun loadNotifications() {
        updateNotifications { it.copy(hasFailed = false) }
        viewModelScope.launch {
            when (val result = accountRepository.notificationSettings()) {
                is AppResult.Success -> {
                    savedNotifications = result.data
                    updateNotifications { it.copy(settings = result.data) }
                }
                is AppResult.Error -> updateNotifications { it.copy(hasFailed = true) }
            }
        }
    }

    private fun setNotification(type: NotificationType, enabled: Boolean) {
        fun NotificationSettings.with(on: Boolean) = NotificationSettings(if (on) this.enabled + type else this.enabled - type)
        // Like the visibility: shown at once and kept; a newer tap on the same switch replaces the change on its way.
        updateNotifications { it.copy(settings = it.settings?.with(enabled)) }
        notificationJobs[type]?.cancel()
        notificationJobs[type] = viewModelScope.launch {
            when (val result = accountRepository.setNotification(type, enabled)) {
                is AppResult.Success -> savedNotifications = result.data
                is AppResult.Error -> _uiState.update { state ->
                    state.copy(
                        notifications = state.notifications.copy(settings = state.notifications.settings?.with(type in savedNotifications.enabled)),
                        message = result.error.toUiText(Res.string.settings_error_notifications),
                    )
                }
            }
        }
    }

    private fun requestExport() {
        if (_uiState.value.export.isRequesting) return
        updateExport { it.copy(isRequesting = true) }
        viewModelScope.launch {
            when (val result = accountRepository.requestDataExport()) {
                is AppResult.Success -> updateExport { it.copy(export = result.data, isRequesting = false) }
                // Once a day: the server's message says when the next one can be made.
                is AppResult.Error -> _uiState.update {
                    it.copy(export = it.export.copy(isRequesting = false), message = result.error.toUiText(Res.string.settings_error_export))
                }
            }
        }
    }

    private fun deleteAccount() {
        if (_uiState.value.account?.isDeleting != false) return
        updateAccount { it.copy(isDeleting = true) }
        viewModelScope.launch {
            // On success the session ends and the app shows the sign-in screen.
            val result = accountRepository.deleteAccount()
            if (result is AppResult.Error) {
                val error = result.error
                if (error is DataError.Network.Api && error.code == REAUTH_REQUIRED) {
                    updateAccount { AccountDialogState(AccountDialog.Reauth) }
                } else {
                    updateAccount { it.copy(isDeleting = false) }
                    _uiState.update { it.copy(message = error.toUiText(Res.string.settings_error_delete)) }
                }
            }
        }
    }

    /**
     * Deleting can't be undone, so after `REAUTH_REQUIRED` the person signs in again with the
     * provider's sheet. Only that token goes to the server, which deletes if it is this account's;
     * the session is never switched, so picking another account changes nothing.
     */
    private fun confirmDeletion(signIn: suspend () -> SocialSignInResult) {
        if (_uiState.value.account?.isDeleting != false) return
        updateAccount { it.copy(isDeleting = true) }
        viewModelScope.launch {
            val proof = when (val result = signIn()) {
                is SocialSignInResult.Google -> IdentityProof.Google(result.idToken)
                is SocialSignInResult.Apple -> IdentityProof.Apple(result.identityToken)
                // Closed the sheet: the dialog stays for another try.
                SocialSignInResult.Cancelled -> {
                    updateAccount { it.copy(isDeleting = false) }
                    return@launch
                }
                SocialSignInResult.NotConfigured, SocialSignInResult.Failed -> {
                    _uiState.update { it.copy(account = null, message = UiText.Resource(Res.string.settings_error_reauth)) }
                    return@launch
                }
            }
            // On success the session ends and the app shows the sign-in screen.
            val result = accountRepository.confirmAccountDeletion(proof)
            if (result is AppResult.Error) {
                // REAUTH_FAILED (another account) carries the server's own message.
                _uiState.update { it.copy(account = null, message = result.error.toUiText(Res.string.settings_error_reauth)) }
            }
        }
    }

    @Immutable
    data class State(
        val appVersion: String,
        val username: String? = null,
        val hasPro: Boolean = false,
        val defaultVisibility: TripVisibility = TripVisibility.PUBLIC,
        val notifications: NotificationsState = NotificationsState(),
        val export: ExportState = ExportState(),
        val legalDocuments: ImmutableList<LegalDocument> = persistentListOf(),
        /** Sign-out or deletion being confirmed; null while neither dialog is open. */
        val account: AccountDialogState? = null,
        /** Sign in with Apple is offered on iOS only. */
        val appleAvailable: Boolean = false,
        /** The credits and licences sheet. */
        val isCreditsOpen: Boolean = false,
        /** The crash reports switch; null hides it (the build has no Crashlytics). */
        val crashReports: Boolean? = null,
        val message: UiText? = null,
    )

    @Immutable
    data class NotificationsState(
        /** Null until loaded. */
        val settings: NotificationSettings? = null,
        val hasFailed: Boolean = false,
        /** Turned off in the phone's settings: the switch shows off and opens the phone's page. */
        val blockedInPhone: ImmutableSet<NotificationType> = persistentSetOf(),
    )

    @Immutable
    data class ExportState(val export: DataExport? = null, val hasLoaded: Boolean = false, val isRequesting: Boolean = false)

    @Immutable
    data class AccountDialogState(val dialog: AccountDialog, val isDeleting: Boolean = false)

    enum class AccountDialog {
        SignOut,
        Delete,

        /** The server wants a fresh Google or Apple sign-in before it deletes the account. */
        Reauth,
    }

    sealed interface Action {
        data class VisibilityChanged(val visibility: TripVisibility) : Action
        data object RequestExport : Action
        data object DismissMessage : Action
        data object OpenCredits : Action
        data object CloseCredits : Action
        data class CrashReportsChanged(val enabled: Boolean) : Action

        sealed interface Notifications : Action {
            data class Changed(val type: NotificationType, val enabled: Boolean) : Notifications
            data object Retry : Notifications
            data object Resumed : Notifications
            data class OpenPhoneSettings(val type: NotificationType) : Notifications
        }

        sealed interface Account : Action {
            data object SignOut : Account
            data object ConfirmSignOut : Account
            data object Delete : Account
            data object ConfirmDelete : Account
            data object ConfirmWithGoogle : Account
            data object ConfirmWithApple : Account
            data object Dismiss : Account
        }
    }

    private companion object {
        const val REAUTH_REQUIRED = "REAUTH_REQUIRED"
    }
}

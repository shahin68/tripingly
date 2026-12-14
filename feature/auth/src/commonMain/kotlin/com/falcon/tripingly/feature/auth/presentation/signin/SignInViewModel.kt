package com.falcon.tripingly.feature.auth.presentation.signin

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.account.SessionRepository
import com.falcon.tripingly.core.data.account.SocialSignIn
import com.falcon.tripingly.core.data.account.SocialSignInResult
import com.falcon.tripingly.feature.auth.generated.resources.Res
import com.falcon.tripingly.feature.auth.generated.resources.signin_error_account_suspended
import com.falcon.tripingly.feature.auth.generated.resources.signin_error_deleted_while_suspended
import com.falcon.tripingly.feature.auth.generated.resources.signin_error_developer_refused
import com.falcon.tripingly.feature.auth.generated.resources.signin_error_failed
import com.falcon.tripingly.feature.auth.generated.resources.signin_error_not_configured
import com.falcon.tripingly.feature.auth.generated.resources.signin_error_sign_in
import com.falcon.tripingly.feature.auth.presentation.common.UiMessage
import com.falcon.tripingly.feature.auth.presentation.common.toUiMessage
import com.falcon.tripingly.feature.auth.presentation.suspended.Suspension
import com.falcon.tripingly.feature.auth.presentation.suspended.toSuspension
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class SignInViewModel(
    private val sessionRepository: SessionRepository,
    private val socialSignIn: SocialSignIn,
) : ViewModel() {

    /** Which button started the sign-in that is running: its spinner shows inside that button. */
    enum class Method { GOOGLE, APPLE, DEVELOPER }

    data class State(
        val signingIn: Method? = null,
        val error: UiMessage? = null,
        val appleAvailable: Boolean = false,
        val developerSignInAvailable: Boolean = false,
        /** A suspended account's sign-in: its screen instead of sign-in until Back. */
        val suspension: Suspension? = null,
    ) {
        val isLoading: Boolean get() = signingIn != null
    }

    sealed interface Action {
        data object OnGoogleClick : Action
        data object OnAppleClick : Action
        data object OnDeveloperSignInClick : Action
        data object OnDismissError : Action
        /** Back from the suspended account's screen. */
        data object OnCloseSuspension : Action
    }

    private val _uiState = MutableStateFlow(
        State(
            appleAvailable = socialSignIn.appleAvailable,
            developerSignInAvailable = sessionRepository.developerSignInAvailable,
        ),
    )
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    /** The developer sign-in's test subject field. */
    val developerSubject = TextFieldState()

    fun onAction(action: Action) {
        when (action) {
            Action.OnGoogleClick -> signIn(Method.GOOGLE) { exchange(socialSignIn.google()) }
            Action.OnAppleClick -> signIn(Method.APPLE) { exchange(socialSignIn.apple()) }
            Action.OnDeveloperSignInClick -> {
                val subject = developerSubject.text.toString().trim()
                if (subject.isNotEmpty()) {
                    signIn(Method.DEVELOPER) { sessionRepository.signInForDevelopment(subject, name = null).toDeveloperOutcome() }
                }
            }
            Action.OnDismissError -> _uiState.update { it.copy(error = null) }
            Action.OnCloseSuspension -> _uiState.update { it.copy(suspension = null) }
        }
    }

    /** Success needs no handling here: the session changes and the gate moves on. */
    private fun signIn(method: Method, block: suspend () -> UiMessage?) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(signingIn = method, error = null) }
        viewModelScope.launch {
            val error = block()
            _uiState.update { it.copy(signingIn = null, error = error) }
        }
    }

    /** A suspended account opens its own screen; nothing more is said on sign-in. */
    private fun suspended(suspension: Suspension): UiMessage? {
        _uiState.update { it.copy(suspension = suspension) }
        return null
    }

    private suspend fun exchange(result: SocialSignInResult): UiMessage? = when (result) {
        is SocialSignInResult.Google -> sessionRepository.signInWithGoogle(result.idToken).toOutcome()
        is SocialSignInResult.Apple -> sessionRepository.signInWithApple(
            identityToken = result.identityToken,
            authorizationCode = result.authorizationCode,
            givenName = result.givenName,
            familyName = result.familyName,
        ).toOutcome()
        SocialSignInResult.Cancelled -> null
        SocialSignInResult.NotConfigured -> UiMessage.Resource(Res.string.signin_error_not_configured)
        SocialSignInResult.Failed -> UiMessage.Resource(Res.string.signin_error_failed)
    }

    private fun AppResult<Unit, DataError.Network>.toOutcome(): UiMessage? = when (this) {
        is AppResult.Success -> null
        is AppResult.Error -> {
            val error = error
            when {
                // Without its appeal token (an older server) only a line says so.
                error is DataError.Network.Api && error.code == ACCOUNT_SUSPENDED -> when (val suspension = error.toSuspension()) {
                    null -> UiMessage.Resource(Res.string.signin_error_account_suspended)
                    else -> suspended(suspension)
                }
                // A new sign-up with an account deleted while suspended, within the year it is held.
                error is DataError.Network.Api && error.code == SUSPENDED_ACCOUNT_DELETED -> UiMessage.Resource(Res.string.signin_error_deleted_while_suspended)
                // The provider token was rejected (expired, wrong audience).
                error is DataError.Network.Unauthorized -> UiMessage.Resource(Res.string.signin_error_failed)
                else -> error.toUiMessage(Res.string.signin_error_sign_in)
            }
        }
    }

    // The backend answers 404 when developer sign-in is off or the secret doesn't match.
    private fun AppResult<Unit, DataError.Network>.toDeveloperOutcome(): UiMessage? =
        if (this is AppResult.Error && error.let { it is DataError.Network.Api && it.status == 404 }) {
            UiMessage.Resource(Res.string.signin_error_developer_refused)
        } else {
            toOutcome()
        }

    private companion object {
        const val ACCOUNT_SUSPENDED = "ACCOUNT_SUSPENDED"
        const val SUSPENDED_ACCOUNT_DELETED = "SUSPENDED_ACCOUNT_DELETED"
    }
}

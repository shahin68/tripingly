package com.falcon.tripingly.feature.auth.presentation.suspended

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.trips.hasCode
import com.falcon.tripingly.feature.auth.generated.resources.Res
import com.falcon.tripingly.feature.auth.generated.resources.suspended_deleting
import com.falcon.tripingly.feature.auth.generated.resources.suspended_error_appeal
import com.falcon.tripingly.feature.auth.generated.resources.suspended_error_delete
import com.falcon.tripingly.feature.auth.generated.resources.suspended_expired
import com.falcon.tripingly.feature.auth.presentation.common.UiMessage
import com.falcon.tripingly.feature.auth.presentation.common.toUiMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The suspended account's screen (board 6 of the spots flow): why, then Appeal, Back and Delete account; Appeal opens
 * the form, and once sent the screen says so. Back always returns to sign-in ([State.closing] with what to say there).
 */
internal class SuspendedViewModel(
    private val suspension: Suspension,
    private val spotRepository: SpotRepository,
) : ViewModel() {

    data class State(
        val appeal: SuspensionAppeal,
        val isAppealOpen: Boolean = false,
        val isSending: Boolean = false,
        val isConfirmingDelete: Boolean = false,
        val isDeleting: Boolean = false,
        val message: UiMessage? = null,
        /** Back to sign-in, with this said there (deleted, or the token ran out); null while the screen stays. */
        val closing: UiMessage? = null,
    )

    sealed interface Action {
        data object OpenAppeal : Action
        data object CloseAppeal : Action
        data object SendAppeal : Action
        data object Delete : Action
        data object ConfirmDelete : Action
        data object DismissDelete : Action
        data object DismissMessage : Action
        /** Back to sign-in: the typed appeal goes, as this view model stays in the app's store (sign-out wipes everything). */
        data object Leave : Action
    }

    val message = TextFieldState()

    private val _uiState = MutableStateFlow(State(appeal = suspension.appeal))
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    fun onAction(action: Action) {
        when (action) {
            Action.OpenAppeal -> _uiState.update { it.copy(isAppealOpen = it.appeal == SuspensionAppeal.NONE) }
            Action.CloseAppeal -> _uiState.update { it.copy(isAppealOpen = false) }
            Action.SendAppeal -> send()
            Action.Delete -> _uiState.update { it.copy(isConfirmingDelete = true) }
            Action.DismissDelete -> _uiState.update { it.copy(isConfirmingDelete = false) }
            Action.ConfirmDelete -> delete()
            Action.DismissMessage -> _uiState.update { it.copy(message = null) }
            Action.Leave -> message.clearText()
        }
    }

    private fun send() {
        if (_uiState.value.isSending) return
        _uiState.update { it.copy(isSending = true, message = null) }
        viewModelScope.launch {
            val result = spotRepository.appealSuspension(suspension.appealToken, message.text.toString())
            _uiState.update { state ->
                when {
                    // Sent, now or earlier on another device: the screen says it waits for our answer.
                    result is AppResult.Success || result.failedWith(SpotErrorCodes.ALREADY_APPEALED) ->
                        state.copy(isSending = false, isAppealOpen = false, appeal = SuspensionAppeal.OPEN)
                    result.tokenRanOut() -> state.copy(isSending = false, closing = UiMessage.Resource(Res.string.suspended_expired))
                    else -> state.copy(isSending = false, message = (result as AppResult.Error).error.toUiMessage(Res.string.suspended_error_appeal))
                }
            }
        }
    }

    private fun delete() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(isDeleting = true, message = null) }
        viewModelScope.launch {
            val result = spotRepository.deleteSuspendedAccount(suspension.appealToken)
            _uiState.update { state ->
                when {
                    result is AppResult.Success -> state.copy(isDeleting = false, isConfirmingDelete = false, closing = UiMessage.Resource(Res.string.suspended_deleting))
                    result.tokenRanOut() ->
                        state.copy(isDeleting = false, isConfirmingDelete = false, closing = UiMessage.Resource(Res.string.suspended_expired))
                    else -> state.copy(isDeleting = false, message = (result as AppResult.Error).error.toUiMessage(Res.string.suspended_error_delete))
                }
            }
        }
    }

    private fun AppResult<Unit, DataError.Network>.failedWith(code: String) = this is AppResult.Error && error.hasCode(code)

    /** 401 APPEAL_TOKEN_INVALID: these calls are signed out, so the network layer's [DataError.Network.Unauthorized] can only mean the token ran out. */
    private fun AppResult<Unit, DataError.Network>.tokenRanOut() = this is AppResult.Error && error is DataError.Network.Unauthorized
}

package com.pindover.feature.social.presentation.profile

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pindover.core.common.result.AppResult
import com.pindover.core.common.error.DataError
import com.pindover.core.data.account.AccountRepository
import com.pindover.core.data.account.SessionRepository
import com.pindover.core.model.account.Account
import com.pindover.core.model.account.ProfileUpdate
import com.pindover.core.model.account.SessionState
import com.pindover.core.model.photo.PickedImage
import com.pindover.core.model.trip.ProfilePhoto
import com.pindover.core.ui.UiText
import com.pindover.core.ui.toUiText
import com.pindover.feature.social.generated.resources.Res
import com.pindover.feature.social.generated.resources.social_error_change_name
import com.pindover.feature.social.generated.resources.social_error_profile_photo
import com.pindover.feature.social.generated.resources.social_error_profile_photo_remove
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * My profile photo and name on the Profile tab: the pen's menu changes the name, or changes or removes the photo; the
 * session's account is the photo and name shown.
 */
class MyProfilePhotoViewModel(
    private val accountRepository: AccountRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(State())
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionRepository.session.collect { session ->
                val account = (session as? SessionState.SignedIn)?.account
                _uiState.update { it.copy(photo = account?.photo, name = account?.displayName) }
            }
        }
    }

    fun onAction(action: Action) {
        when (action) {
            is Action.Choose -> save(Res.string.social_error_profile_photo) { accountRepository.setProfilePhoto(action.image) }
            Action.Remove -> save(Res.string.social_error_profile_photo_remove) { accountRepository.removeProfilePhoto() }
            Action.DismissMessage -> _uiState.update { it.copy(message = null) }
            Action.Rename.Open -> _uiState.update { it.copy(rename = Rename(TextFieldState(it.name.orEmpty()))) }
            Action.Rename.Dismiss -> _uiState.update { if (it.rename?.isSaving == true) it else it.copy(rename = null) }
            Action.Rename.Save -> saveName()
        }
    }

    private fun saveName() {
        val rename = _uiState.value.rename ?: return
        val name = rename.newName(_uiState.value.name) ?: return
        if (rename.isSaving) return
        _uiState.update { it.copy(rename = rename.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            val result = accountRepository.updateProfile(ProfileUpdate(displayName = name))
            _uiState.update {
                when (result) {
                    is AppResult.Success -> it.copy(rename = null)
                    is AppResult.Error -> it.copy(rename = it.rename?.copy(isSaving = false, error = result.error.toUiText(Res.string.social_error_change_name)))
                }
            }
        }
    }

    private fun save(failed: StringResource, call: suspend () -> AppResult<Account, DataError.Network>) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = call()
            _uiState.update {
                it.copy(isSaving = false, message = (result as? AppResult.Error)?.error?.toUiText(failed))
            }
        }
    }

    @Immutable
    data class State(
        val photo: ProfilePhoto? = null,
        /** A new photo is going up, or the old one is being removed. */
        val isSaving: Boolean = false,
        val message: UiText? = null,
        /** My display name; the header shows it, so a change shows at once. */
        val name: String? = null,
        /** The Change name dialog, while it's open. */
        val rename: Rename? = null,
    )

    /** The Change name dialog: its [field] starts at my name; [error] is the server's answer when saving failed. */
    @Immutable
    data class Rename(val field: TextFieldState, val isSaving: Boolean = false, val error: UiText? = null) {
        /** The trimmed new name, or null while it's empty or the same as [current]. */
        fun newName(current: String?): String? = field.text.toString().trim().takeIf { it.isNotEmpty() && it != current }
    }

    sealed interface Action {
        data class Choose(val image: PickedImage) : Action
        data object Remove : Action
        data object DismissMessage : Action

        sealed interface Rename : Action {
            data object Open : Rename
            data object Dismiss : Rename
            data object Save : Rename
        }
    }
}

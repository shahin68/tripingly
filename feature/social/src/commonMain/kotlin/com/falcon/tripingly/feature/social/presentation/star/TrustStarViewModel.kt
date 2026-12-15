package com.falcon.tripingly.feature.social.presentation.star

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.model.social.StarScreen
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_error_load_star
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The trusted star screen (Shahin 2026-12-13, picked "A · Big star"): what the server writes about my star, loaded once
 * when it opens. Every word comes from the server, so the list changes without an app update.
 */
class TrustStarViewModel(private val userRepository: UserRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(State())
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    init {
        load()
    }

    fun onAction(action: Action) {
        when (action) {
            Action.Retry -> load()
        }
    }

    private fun load() {
        // Try again keeps the error on screen until the answer comes: only the answer changes it.
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val result = userRepository.star()) {
                is AppResult.Success -> _uiState.update { State(isLoading = false, screen = result.data) }
                is AppResult.Error -> _uiState.update { State(isLoading = false, error = result.error.toUiText(Res.string.social_error_load_star)) }
            }
        }
    }

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val screen: StarScreen? = null,
        /** Why it couldn't load: the screen shows it with Retry. */
        val error: UiText? = null,
    )

    sealed interface Action {
        data object Retry : Action
    }
}

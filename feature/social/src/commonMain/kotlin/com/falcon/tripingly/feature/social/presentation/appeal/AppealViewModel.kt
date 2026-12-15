package com.falcon.tripingly.feature.social.presentation.appeal

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.trips.hasCode
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_appeal_already
import com.falcon.tripingly.feature.social.generated.resources.social_appeal_sent
import com.falcon.tripingly.feature.social.generated.resources.social_error_appeal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The appeal for my spot, photo, trip or stop hidden after reports (board 5; one screen for all, Shahin 2026-12-13): an
 * optional [message], then Send appeal. Once the server has it (or already had one, from another device) the screen
 * closes with a note; the item then shows Appealed. A spot without a photo in [item] takes its photo from its details,
 * for the card at the top (board 7 D of the custom spots canvas).
 */
class AppealViewModel(
    private val item: AppealItem,
    private val spotRepository: SpotRepository,
    private val placeRepository: PlaceRepository,
) : ViewModel() {

    val message = TextFieldState()

    private val _uiState = MutableStateFlow(State(photoUrl = item.photoUrl))
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    init {
        val target = item.target
        if (item.photoUrl == null && target is AppealTarget.Spot) {
            viewModelScope.launch {
                val details = (placeRepository.place(target.id) as? AppResult.Success)?.data ?: return@launch
                _uiState.update { it.copy(photoUrl = details.pin?.coverThumbUrl ?: details.images.firstOrNull()?.thumbUrl) }
            }
        }
    }

    fun onAction(action: Action) {
        when (action) {
            Action.Send -> send()
            Action.DismissMessage -> _uiState.update { it.copy(message = null) }
        }
    }

    private fun send() {
        if (_uiState.value.isSending) return
        _uiState.update { it.copy(isSending = true, message = null) }
        viewModelScope.launch {
            val result = spotRepository.appeal(item.target, message.text.toString())
            when {
                result is AppResult.Success -> _uiState.update { it.copy(sent = UiText.Note(UiText.Resource(Res.string.social_appeal_sent))) }
                // Sent meanwhile from another device: one appeal per item, and it waits for our answer either way.
                result is AppResult.Error && result.error.hasCode(SpotErrorCodes.ALREADY_APPEALED) ->
                    _uiState.update { it.copy(sent = UiText.Note(UiText.Resource(Res.string.social_appeal_already))) }
                result is AppResult.Error -> _uiState.update { it.copy(isSending = false, message = result.error.toUiText(Res.string.social_error_appeal)) }
            }
        }
    }

    @Immutable
    data class State(
        /** The item's photo (a spot's once its details load); a soft circle until then or without one. */
        val photoUrl: String? = null,
        val isSending: Boolean = false,
        /** Why it couldn't be sent: the banner; the screen stays. */
        val message: UiText? = null,
        /** The server has the appeal: this note shows and the screen closes, back on the item (it stays spinning meanwhile). */
        val sent: UiText? = null,
    )

    sealed interface Action {
        data object Send : Action
        data object DismissMessage : Action
    }
}

package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.tips.Tip
import com.falcon.tripingly.core.data.tips.TipRepository
import com.falcon.tripingly.core.data.trips.hasCode
import com.falcon.tripingly.core.model.place.ProfileSpot
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_error_load_spots
import com.falcon.tripingly.feature.social.generated.resources.social_error_spot_retry
import com.falcon.tripingly.feature.social.generated.resources.social_spot_back_on_map
import com.falcon.tripingly.feature.social.generated.resources.social_spot_cooldown_retry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * A profile's Spots segment, a page at a time: [username] null is mine, every spot of mine ever shared with where it
 * stands (Retry on one off the map); someone else's are their spots on the map. My list is live (Shahin, 2026-11-30): any
 * change to one of my spots (its state, an edit, flames, photos, a new or deleted spot, from any device) refreshes it
 * quietly, a burst once. Someone else's refreshes quietly each time their profile shows again ([Action.Shown]).
 */
@OptIn(FlowPreview::class)
class ProfileSpotsViewModel(
    private val username: String?,
    private val spotRepository: SpotRepository,
    private val tipRepository: TipRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(State())
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private var cursor: String? = null
    private var loading: Job? = null

    init {
        load(first = true)
        if (username == null) {
            viewModelScope.launch { spotRepository.changes.debounce(CHANGES_SETTLE).collect { refresh() } }
            // My note stays until its ✕ (Shahin, 2026-11-30), then never shows again on this device.
            tipRepository.isDismissed(Tip.ProfileSpots)
                .onEach { dismissed -> _uiState.update { it.copy(isNoteShown = !dismissed) } }
                .launchIn(viewModelScope)
        }
    }

    fun onAction(action: Action) {
        when (action) {
            Action.LoadMore -> if (cursor != null) load(first = false)
            Action.Reload -> load(first = true)
            Action.Shown -> if (username != null && _uiState.value.hasLoaded) refresh()
            Action.DismissMessage -> _uiState.update { it.copy(message = null) }
            // Retry asks first, saying what it does (Shahin, 2026-11-30); only Retry in the dialog sends it.
            is Action.RetrySpot -> _uiState.update { it.copy(retryAsk = action.spot) }
            Action.ConfirmRetry -> _uiState.value.retryAsk?.let { spot ->
                _uiState.update { it.copy(retryAsk = null) }
                retry(spot.place.id)
            }
            Action.DismissRetry -> _uiState.update { it.copy(retryAsk = null) }
            // Hidden at once; the store's answer only confirms it.
            Action.DismissNote -> {
                _uiState.update { it.copy(isNoteShown = false) }
                viewModelScope.launch { tipRepository.dismiss(Tip.ProfileSpots) }
            }
        }
    }

    /** The row spins until the server answers (board 3); the spot then shows where it stands now. */
    private fun retry(placeId: String) {
        if (placeId in _uiState.value.retrying) return
        _uiState.update { it.copy(retrying = (it.retrying + placeId).toImmutableSet()) }
        viewModelScope.launch {
            val result = spotRepository.retry(placeId)
            _uiState.update { state ->
                val retrying = (state.retrying - placeId).toImmutableSet()
                when (result) {
                    is AppResult.Success -> state.copy(
                        spots = state.spots.map { spot ->
                            if (spot.place.id == placeId) spot.copy(place = spot.place.copy(name = result.data.name), mySpot = result.data.mySpot ?: spot.mySpot) else spot
                        }.toImmutableList(),
                        retrying = retrying,
                        message = UiText.Note(UiText.Resource(Res.string.social_spot_back_on_map, result.data.name)),
                    )
                    is AppResult.Error -> state.copy(
                        retrying = retrying,
                        message = if (result.error.hasCode(SpotErrorCodes.SPOT_MAP_COOLDOWN)) {
                            UiText.Note(UiText.Resource(Res.string.social_spot_cooldown_retry))
                        } else {
                            result.error.toUiText(Res.string.social_error_spot_retry)
                        },
                    )
                }
            }
            // Used meanwhile, on another device: the list shows it without Retry.
            if (result is AppResult.Error && result.error.hasCode(SpotErrorCodes.RETRIAL_USED)) load(first = true)
        }
    }

    /**
     * The first page again without the loading state: its rows replace theirs, the rows loaded after it stay (with the
     * cursor they came with), so a refresh never jumps the list back to its start.
     */
    private fun refresh() {
        if (loading?.isActive == true) return
        loading = viewModelScope.launch {
            val result = if (username == null) spotRepository.mySpots(null) else spotRepository.spotsOf(username, null)
            if (result !is AppResult.Success) return@launch
            val fresh = result.data.items
            val ids = fresh.mapTo(HashSet()) { it.place.id }
            _uiState.update { state ->
                val later = state.spots.drop(fresh.size).filterNot { it.place.id in ids }
                if (later.isEmpty()) cursor = result.data.nextCursor
                state.copy(spots = (fresh + later).toImmutableList(), hasLoaded = true, loadError = null)
            }
        }
    }

    /** A first page replaces any load on its way; a next page waits for it. */
    private fun load(first: Boolean) {
        if (first) loading?.cancel() else if (loading?.isActive == true) return
        loading = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            val page = if (first) null else cursor
            val result = if (username == null) spotRepository.mySpots(page) else spotRepository.spotsOf(username, page)
            when (result) {
                is AppResult.Success -> {
                    cursor = result.data.nextCursor
                    _uiState.update { state ->
                        val spots = if (first) result.data.items else state.spots + result.data.items.filterNot { new -> state.spots.any { it.place.id == new.place.id } }
                        state.copy(spots = spots.toImmutableList(), isLoading = false, hasLoaded = true)
                    }
                }
                is AppResult.Error -> _uiState.update {
                    // Nothing shown yet: the error line with a retry; spots already shown stay, with a banner.
                    val message = result.error.toUiText(Res.string.social_error_load_spots)
                    if (it.spots.isEmpty()) it.copy(isLoading = false, loadError = message) else it.copy(isLoading = false, message = message)
                }
            }
        }
    }

    @Immutable
    data class State(
        val spots: ImmutableList<ProfileSpot> = persistentListOf(),
        val isLoading: Boolean = false,
        val hasLoaded: Boolean = false,
        /** Why the list couldn't load when none is shown: the error line with a retry. */
        val loadError: UiText? = null,
        /** My spots whose Retry waits for the server. */
        val retrying: ImmutableSet<String> = persistentSetOf(),
        /** The spot whose Retry was tapped: the Retry dialog asks about it. */
        val retryAsk: ProfileSpot? = null,
        /** My note on how spots stay on the map, until I dismiss it. */
        val isNoteShown: Boolean = false,
        val message: UiText? = null,
    )

    private companion object {
        /** A burst of changes (flames coming in) refreshes once, this long after the last. */
        val CHANGES_SETTLE = 500.milliseconds
    }

    sealed interface Action {
        data object LoadMore : Action
        data object Reload : Action
        /** Someone else's profile shows again (opened or returned to): their spots refresh quietly. */
        data object Shown : Action
        data object DismissMessage : Action
        /** Retry tapped on a row: opens the Retry dialog. */
        data class RetrySpot(val spot: ProfileSpot) : Action
        data object ConfirmRetry : Action
        data object DismissRetry : Action
        /** The note's ✕: gone for good. */
        data object DismissNote : Action
    }
}

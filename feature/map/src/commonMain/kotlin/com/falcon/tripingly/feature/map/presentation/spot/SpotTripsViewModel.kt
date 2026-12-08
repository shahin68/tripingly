package com.falcon.tripingly.feature.map.presentation.spot

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.model.social.LikeState
import com.falcon.tripingly.core.model.social.LikeTarget
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_error_like
import com.falcon.tripingly.feature.map.generated.resources.map_spot_trips_error
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * "In N trips": every public trip with the spot, most liked first, a page at a time, each with its heart. A like shows at
 * once and stays: a newer tap on the same trip cancels the one on its way, and only a refusal puts back what the server
 * last confirmed, with a message.
 */
class SpotTripsViewModel(
    private val placeId: String,
    /** The trip on screen, left out of the list; null on the spot map. */
    private val tripId: String?,
    private val spotRepository: SpotRepository,
    private val socialRepository: SocialRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(State())
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private var cursor: String? = null
    private var loading: Job? = null
    private val likeJobs = mutableMapOf<String, Job>()

    /** As the server last confirmed them: what the row showed before the first tap of a burst. */
    private val confirmedLikes = mutableMapOf<String, LikeState>()

    init {
        load()
        // A like from another screen shows here too; a tap still on its way here wins.
        viewModelScope.launch {
            socialRepository.myLikes.filter { it.target == LikeTarget.Trip }.collect { change ->
                if (likeJobs[change.targetId]?.isActive != true) {
                    updateTrip(change.targetId) { it.copy(likedByMe = change.state.liked, likeCount = change.state.likeCount) }
                }
            }
        }
    }

    /** The heart on someone else's trip. */
    fun toggleLike(tripId: String) {
        val shown = _uiState.value.trips?.firstOrNull { it.trip.id == tripId } ?: return
        if (likeJobs[tripId]?.isActive != true) confirmedLikes[tripId] = LikeState(shown.likedByMe, shown.likeCount)
        likeJobs[tripId]?.cancel()
        val liked = !shown.likedByMe
        updateTrip(tripId) { it.copy(likedByMe = liked, likeCount = (it.likeCount + if (liked) 1 else -1).coerceAtLeast(0)) }
        likeJobs[tripId] = viewModelScope.launch {
            val result = socialRepository.setLiked(LikeTarget.Trip, tripId, liked)
            if (result is AppResult.Error) {
                val before = confirmedLikes.getValue(tripId)
                updateTrip(tripId) { it.copy(likedByMe = before.liked, likeCount = before.likeCount) }
                _uiState.update { it.copy(message = result.error.toUiText(Res.string.map_error_like)) }
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }

    private fun updateTrip(tripId: String, change: (PublicTrip) -> PublicTrip) = _uiState.update { state ->
        state.copy(trips = state.trips?.map { if (it.trip.id == tripId) change(it) else it }?.toImmutableList())
    }

    /** The sheet opened (again): the view model outlives a closed sheet, so a first page that failed loads again. */
    fun onShown() {
        if (_uiState.value.loadError == null) return
        _uiState.update { it.copy(loadError = null) }
        load()
    }

    /** The end of the list came into view: the next page, if there is one. */
    fun loadMore() {
        if (cursor != null && loading?.isActive != true) load()
    }

    private fun load() {
        loading = viewModelScope.launch {
            when (val result = spotRepository.trips(placeId, cursor, tripId)) {
                is AppResult.Success -> {
                    cursor = result.data.nextCursor
                    _uiState.update { state ->
                        val trips = (state.trips.orEmpty() + result.data.items).distinctBy { it.trip.id }
                        state.copy(trips = trips.toImmutableList(), hasMore = cursor != null)
                    }
                }
                // Only a line, as in the other lists in sheets: opening the sheet again loads it again (onShown).
                is AppResult.Error -> _uiState.update { state ->
                    val message = result.error.toUiText(Res.string.map_spot_trips_error)
                    if (state.trips == null) state.copy(loadError = message) else state.copy(hasMore = false)
                }
            }
        }
    }

    @Immutable
    data class State(
        /** Null until the first page arrives. */
        val trips: ImmutableList<PublicTrip>? = null,
        val hasMore: Boolean = false,
        val loadError: UiText? = null,
        /** A refused like, shown once. */
        val message: UiText? = null,
    )
}

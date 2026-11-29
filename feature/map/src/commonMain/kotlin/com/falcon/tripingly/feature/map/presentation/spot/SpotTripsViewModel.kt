package com.falcon.tripingly.feature.map.presentation.spot

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_spot_trips_error
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** "In N trips": every public trip with the spot, most liked first, a page at a time. */
class SpotTripsViewModel(private val placeId: String, private val spotRepository: SpotRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(State())
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private var cursor: String? = null
    private var loading: Job? = null

    init {
        load()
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
            when (val result = spotRepository.trips(placeId, cursor)) {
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
    )
}

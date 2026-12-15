package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.places.RecentPlaceRepository
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Explore's Where sheet (Shahin, 2026-12-03): Near me, Worldwide and the places picked last ([RecentPlaceRepository]) while
 * the field is empty; typed, the cities, regions and countries it finds (only those with a box Explore can filter by).
 * What's picked goes to [ExploreViewModel]; this one only searches and remembers.
 */
class WhereViewModel(
    private val placeRepository: PlaceRepository,
    private val recentPlaces: RecentPlaceRepository,
) : ViewModel() {

    val queryField = TextFieldState()

    private val _uiState = MutableStateFlow(State())
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private var searching: Job? = null

    init {
        recentPlaces.recents.onEach { recents -> _uiState.update { it.copy(recents = recents.toImmutableList()) } }.launchIn(viewModelScope)
    }

    fun onAction(action: Action) {
        when (action) {
            is Action.QueryChanged -> search(action.query)
            is Action.Picked -> {
                viewModelScope.launch { recentPlaces.add(action.place) }
                reset()
            }
            Action.Closed -> reset()
        }
    }

    /** Once typing pauses; the latest text wins. An empty field shows the rows again at once. */
    private fun search(query: String) {
        searching?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(isTyped = false, results = persistentListOf(), isSearching = false, hasFailed = false) }
            return
        }
        _uiState.update { it.copy(isTyped = true, isSearching = true) }
        searching = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE)
            // Our own places come at once, Photon's with the full answer; a failure fails only when nothing came.
            var hasAnswer = false
            placeRepository.searchDestinations(query).collect { part ->
                when (part) {
                    is AppResult.Success -> {
                        hasAnswer = true
                        // Only what Explore can filter by (a country, or a box), and one row per name and address (the rows' keys).
                        val places = part.data
                            .filter { it.countryCode != null || it.bounds != null }
                            .distinctBy { it.name to it.address }
                        _uiState.update { it.copy(results = places.toImmutableList(), hasFailed = false) }
                    }
                    is AppResult.Error -> if (!hasAnswer) _uiState.update { it.copy(results = persistentListOf(), hasFailed = true) }
                }
            }
            _uiState.update { it.copy(isSearching = false) }
        }
    }

    /** The sheet opens empty the next time. */
    private fun reset() {
        searching?.cancel()
        queryField.clearText()
        _uiState.update { it.copy(isTyped = false, results = persistentListOf(), isSearching = false, hasFailed = false) }
    }

    @Immutable
    data class State(
        val recents: ImmutableList<PlaceSearchResult> = persistentListOf(),
        /** Something is typed: the results show instead of Near me, Worldwide and the recent places. */
        val isTyped: Boolean = false,
        val results: ImmutableList<PlaceSearchResult> = persistentListOf(),
        /** From the first key until the answer: the field's icon spins. */
        val isSearching: Boolean = false,
        /** The last search failed: a line says so instead of "nothing found". */
        val hasFailed: Boolean = false,
    )

    sealed interface Action {
        data class QueryChanged(val query: String) : Action
        data class Picked(val place: PlaceSearchResult) : Action

        /** The sheet closed without a place. */
        data object Closed : Action
    }

    private companion object {
        val SEARCH_DEBOUNCE = 300.milliseconds
    }
}

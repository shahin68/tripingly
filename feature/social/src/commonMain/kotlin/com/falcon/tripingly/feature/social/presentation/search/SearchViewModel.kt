package com.falcon.tripingly.feature.social.presentation.search

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.data.config.AppConfigRepository
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.data.tips.Tip
import com.falcon.tripingly.core.data.tips.TipRepository
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.model.social.Person
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.presentation.nearme.NearMe
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The Search tab (Shahin, 2026-11-23): spots in a grid ([PopularSpots]), around me while Near me is on ([NearMe], the tab
 * shell's button, shared with the Explore tab), the most popular everywhere while it's off; and the search for people and spots
 * from the shell's top bar ([TypedSearch]); the people it finds show as their top three rows and a sheet of all ([FoundPeople],
 * only while searching, Shahin 2026-11-24). A tip card on top of the spots says people can be searched too, until it is
 * dismissed. A spot opens its own map.
 */
class SearchViewModel(
    socialRepository: SocialRepository,
    placeRepository: PlaceRepository,
    userRepository: UserRepository,
    nearMe: NearMe,
    appConfigRepository: AppConfigRepository,
    private val tipRepository: TipRepository,
) : ViewModel() {

    /** The search field in the shell's top bar; each change comes back as [Action.QueryChanged]. */
    val queryField = TextFieldState()

    /** The grid's scroll, shared with the shell's Near me button, which folds to its icon once the grid is scrolled. */
    val grid = LazyGridState()

    private val _uiState = MutableStateFlow(State(isOsmCreditShown = appConfigRepository.config.value.osmPinsEnabled))
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private val _events = Channel<Event>(capacity = Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val places = PopularSpots(viewModelScope, _uiState, placeRepository, socialRepository, ::showMessage)

    private val people = FoundPeople(viewModelScope, _uiState, userRepository, { places.point }, ::showMessage)

    private val search = TypedSearch(viewModelScope, _uiState, userRepository, placeRepository, { places.point }, people, ::showMessage)

    /** The pager has settled on this tab ([Action.Shown]). */
    private val isShown = MutableStateFlow(false)

    init {
        // Loads only on this tab, once the pager has settled on it, and again only when Near me changed since (Shahin,
        // 2026-12-02): the first time here loads around me if Near me is on, else from everywhere; a Near me change made on
        // the Explore tab waits until I come here. A search on the screen asks again. The grid stays where it is; its keyed
        // items glide to the new list.
        viewModelScope.launch {
            nearMe.pointWhile(isShown).collect { point ->
                places.near(point)
                search.reload()
            }
        }
        tipRepository.isDismissed(Tip.SearchPeople)
            .onEach { dismissed -> _uiState.update { it.copy(isPeopleTipShown = !dismissed) } }
            .launchIn(viewModelScope)
    }

    fun onAction(action: Action) {
        when (action) {
            is Action.Shown -> isShown.value = action.isShown
            Action.Refresh -> if (_uiState.value.search.isSearching) search.refresh() else places.refresh()
            Action.LoadMore -> if (_uiState.value.search.isSearching) search.loadMore() else places.loadMore()
            is Action.QueryChanged -> search.onQuery(action.query)
            Action.OpenPeople -> _uiState.update { it.copy(isPeopleSheetOpen = true) }
            Action.ClosePeople -> _uiState.update { it.copy(isPeopleSheetOpen = false) }
            Action.LoadMorePeople -> people.loadMore()
            is Action.ToggleFollow -> people.toggleFollow(action.person)
            Action.DismissPeopleTip -> dismissPeopleTip()
            Action.SearchPeople -> {
                dismissPeopleTip()
                sendEvent(Event.OpenSearch)
            }
            Action.DismissMessage -> _uiState.update { it.copy(message = null) }
        }
    }

    /** Hidden at once; the store's answer only confirms it. */
    private fun dismissPeopleTip() {
        _uiState.update { it.copy(isPeopleTipShown = false) }
        viewModelScope.launch { tipRepository.dismiss(Tip.SearchPeople) }
    }

    private fun showMessage(message: UiText) = _uiState.update { it.copy(message = message) }

    private fun sendEvent(event: Event) {
        viewModelScope.launch { _events.send(event) }
    }

    /** The people a search found, in the row and the sheet, with how many there are in all (up to 999, "999+"). */
    @Immutable
    data class PeopleState(
        val people: ImmutableList<Person> = persistentListOf(),
        val total: Int = 0,
        val hasLoaded: Boolean = false,
        /** The people whose Follow or Unfollow tap waits for the server: their button spins. */
        val pendingFollows: PersistentSet<String> = persistentSetOf(),
    )

    /** What the search found for [query]; it replaces the grid while [isSearching]. */
    @Immutable
    data class SearchState(
        val query: String = "",
        val people: PeopleState = PeopleState(),
        val spots: ImmutableList<NearbyPlace> = persistentListOf(),
        val isLoading: Boolean = false,
        /** The first answer for a query came; until then the last results stay (no flash of an empty screen). */
        val hasLoaded: Boolean = false,
    ) {
        /** Long enough to search: the results replace the grid. */
        val isSearching: Boolean get() = query.trim().removePrefix("@").length >= UserRepository.MIN_SEARCH_LENGTH
    }

    @Immutable
    data class State(
        val places: ImmutableList<NearbyPlace> = persistentListOf(),
        /** The [places] are around me (Near me was on when they loaded), else the most popular everywhere. */
        val isAroundMe: Boolean = false,
        val isLoading: Boolean = false,
        /** The first spots came (or failed); until then the skeleton shows. */
        val hasLoaded: Boolean = false,
        /** Why the places couldn't load when there are none to show: the error screen with a retry. */
        val loadError: UiText? = null,
        val search: SearchState = SearchState(),
        /**
         * The people sheet, of those the search found. It stays open while a profile opened from it covers the Search tab: the
         * sheet slides away and comes back on the way back.
         */
        val isPeopleSheetOpen: Boolean = false,
        val message: UiText? = null,
        /**
         * The user pulled to refresh (the spots, or the search): its spinner shows until the answer. Only a pull
         * shows it, never a load of its own such as typing (Shahin, 2026-11-24).
         */
        val isRefreshing: Boolean = false,
        /** The "Travel with friends" tip on top of the spots; false until the device says it wasn't dismissed, so it never flashes. */
        val isPeopleTipShown: Boolean = false,
        /** The server lists OpenStreetMap places (OSM_PINS_ENABLED); off, the Search tab has only users' places and no OSM credit. */
        val isOsmCreditShown: Boolean = true,
    )

    sealed interface Action {
        /** The pager settled on this tab, or left it. */
        data class Shown(val isShown: Boolean) : Action
        data object Refresh : Action
        data object LoadMore : Action
        data class QueryChanged(val query: String) : Action
        data object OpenPeople : Action
        data object ClosePeople : Action
        data object LoadMorePeople : Action
        data class ToggleFollow(val person: Person) : Action

        /** The tip's ✕. */
        data object DismissPeopleTip : Action

        /** The tip's Search people: it goes away and the search field opens. */
        data object SearchPeople : Action
        data object DismissMessage : Action
    }

    sealed interface Event {
        /** Open the tab's search field in the shell's top bar, with the keyboard. */
        data object OpenSearch : Event
    }
}

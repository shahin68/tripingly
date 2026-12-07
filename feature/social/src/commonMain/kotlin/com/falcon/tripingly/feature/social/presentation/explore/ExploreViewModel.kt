package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.data.config.AppConfigRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.data.tips.Tip
import com.falcon.tripingly.core.data.tips.TipRepository
import com.falcon.tripingly.core.data.trips.TripRepository
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.location.GetCurrentLocationUseCase
import com.falcon.tripingly.core.model.social.ExploreFilter
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.ExploreKind
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.model.social.Person
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.presentation.component.PublicTripActions
import com.falcon.tripingly.feature.social.presentation.component.ReportState
import com.falcon.tripingly.feature.social.presentation.component.sendReport
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The Explore tab (Shahin, 2026-12-03): one list of public trips and spots ([ExploreFeed]) under three static filters,
 * Where (worldwide, [NearMeLocation] or a picked place), Kind and Time (trips only), and the top bar's search, sent together.
 * A search also finds people ([FoundPeople]); trips are liked, saved and reported here ([PublicTripActions]).
 */
class ExploreViewModel(
    private val socialRepository: SocialRepository,
    userRepository: UserRepository,
    tripRepository: TripRepository,
    getCurrentLocation: GetCurrentLocationUseCase,
    appConfigRepository: AppConfigRepository,
    private val tipRepository: TipRepository,
) : ViewModel() {

    /** The search field in the shell's top bar; each change comes back as [Action.QueryChanged]. */
    val queryField = TextFieldState()

    /** The list's scroll: the view model keeps it while another tab shows. */
    val grid = LazyStaggeredGridState()

    private val _uiState = MutableStateFlow(
        State(
            filters = FiltersState().withPeriods(appConfigRepository.config.value.explorePeriods),
            isOsmCreditShown = appConfigRepository.config.value.osmPinsEnabled,
        ),
    )
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private val _events = Channel<Event>(capacity = Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val feed = ExploreFeed(viewModelScope, _uiState, socialRepository, userRepository.blocks, ::showMessage)

    private val nearMe = NearMeLocation(viewModelScope, _uiState, getCurrentLocation, ::showMessage, onLocated = ::load)

    private val people = FoundPeople(viewModelScope, _uiState, userRepository, ::showMessage)

    private val tripActions = PublicTripActions(
        scope = viewModelScope,
        socialRepository = socialRepository,
        tripRepository = tripRepository,
        trip = { id -> _uiState.value.feed.items.firstNotNullOfOrNull { (it as? ExploreItem.TripItem)?.trip?.takeIf { trip -> trip.trip.id == id } } },
        updateTrip = { id, change -> feed.update { if (it is ExploreItem.TripItem && it.trip.trip.id == id) ExploreItem.TripItem(change(it.trip)) else it } },
        showMessage = ::showMessage,
    )

    /** The search phrase sent with the filters: two characters or more, else none. */
    private var phrase: String? = null
    private var typing: Job? = null
    private var hasStarted = false

    init {
        // The periods come from the server, labelled in the app's language: a new language relabels them.
        appConfigRepository.config.map { it.explorePeriods }.distinctUntilChanged().drop(1).onEach { periods ->
            val before = _uiState.value.filters.period
            _uiState.update { it.copy(filters = it.filters.withPeriods(periods)) }
            if (_uiState.value.filters.isTimeShown && _uiState.value.filters.period != before) load()
        }.launchIn(viewModelScope)
        tipRepository.isDismissed(Tip.SearchPeople)
            .onEach { dismissed -> _uiState.update { it.copy(isPeopleTipShown = !dismissed) } }
            .launchIn(viewModelScope)
    }

    fun onAction(action: Action) {
        when (action) {
            // The list loads once the pager has settled on this tab (Shahin, 2026-12-02); after that, only taps load it.
            is Action.Shown -> if (action.isShown && !hasStarted) {
                hasStarted = true
                load()
            }
            is Action.KindPicked -> pickKind(action.kind)
            is Action.PeriodPicked -> pick(ExploreChip.Time, isSame = action.period == _uiState.value.filters.period) { it.copy(period = action.period) }
            is Action.WherePicked -> pickWhere(action.where)
            is Action.LocationChecked -> onLocationChecked(action.need)
            Action.OpenWhere -> _uiState.update { it.copy(isWhereSheetOpen = true) }
            Action.CloseWhere -> _uiState.update { it.copy(isWhereSheetOpen = false) }
            is Action.QueryChanged -> onQuery(action.query)
            Action.Refresh -> refresh()
            Action.LoadMore -> feed.loadMore()
            is Action.TripClick -> sendEvent(Event.OpenTrip(action.trip.trip.id))
            is Action.SpotClick -> sendEvent(Event.OpenSpot(action.spot.id))
            is Action.OwnerClick -> sendEvent(Event.OpenProfile(action.owner.username))
            is Action.LikeTrip -> tripActions.toggleLike(action.trip.trip.id)
            is Action.ToggleSaveTrip -> tripActions.toggleSave(action.trip.trip.id)
            is Action.AskToJoin -> tripActions.requestToJoin(action.trip.trip.id)
            is Action.ReportTrip -> _uiState.update { it.copy(report = ReportState(ReportTarget.Trip, action.trip.trip.id, action.trip.trip.name)) }
            is Action.SendReport -> sendReport(action.reason)
            Action.DismissReport -> _uiState.update { it.copy(report = null) }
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

    /** A filter tap: the value at once, a loader on its chip, the list as it is until the answer (Shahin, 2026-12-03). */
    private fun pick(chip: ExploreChip, isSame: Boolean, change: (FiltersState) -> FiltersState) {
        if (isSame) return
        _uiState.update { it.copy(filters = change(it.filters).copy(loadingChip = chip)) }
        load()
    }

    /**
     * All looks everywhere, for people, trips and spots; Trips and Spots only for their kind, where Where and (under Trips)
     * Time can change (Shahin, 2026-12-07). Back to All puts Where and Time back to their start, so nothing hidden keeps
     * filtering; Trips to Spots keeps the picked place. People are searched only under All.
     */
    private fun pickKind(kind: ExploreKind) {
        if (kind == _uiState.value.filters.kind) return
        if (kind == ExploreKind.All) {
            nearMe.forget()
            _uiState.update { it.copy(locationNeed = null) }
            phrase?.let { viewModelScope.launch { people.find(it) } }
        } else {
            people.clear()
        }
        pick(ExploreChip.Kind, isSame = false) { filters ->
            if (kind == ExploreKind.All) filters.copy(kind = kind, where = Where.Worldwide).withDefaultPeriod() else filters.copy(kind = kind)
        }
    }

    /** Near me forgets where I was and waits for the screen's location check ([Action.LocationChecked]). Not under All. */
    private fun pickWhere(where: Where) {
        _uiState.update { it.copy(isWhereSheetOpen = false) }
        if (where == _uiState.value.filters.where || !_uiState.value.filters.isWhereShown) return
        nearMe.forget()
        _uiState.update { it.copy(locationNeed = null) }
        pick(ExploreChip.Where, isSame = false) { it.copy(where = where) }
    }

    /** The screen's check while Near me is picked: without the location the list stops, and Near me stays picked. */
    private fun onLocationChecked(need: LocationNeed?) {
        if (_uiState.value.filters.where != Where.NearMe) return
        if (need != null) feed.stop()
        nearMe.checked(need)
    }

    /**
     * The first page for the filters as they are. Near me loads only once the location is known: until then a tap keeps
     * its value for later, without a loader while the Allow location screen shows (it fixes the location first).
     */
    private fun load() {
        val state = _uiState.value
        val filters = state.filters
        val point = nearMe.point
        if (filters.where == Where.NearMe && point == null) {
            _uiState.update {
                it.copy(
                    filters = if (it.locationNeed != null) it.filters.copy(loadingChip = null) else it.filters,
                    search = it.search.copy(isLoading = false),
                )
            }
            return
        }
        feed.load(
            ExploreFilter(
                kind = filters.kind,
                period = filters.period,
                near = point.takeIf { filters.where == Where.NearMe },
                place = (filters.where as? Where.Place)?.place,
                query = phrase,
            ),
        )
    }

    /** A pull (or Try again): the same filters again, Near me from where I am now. Never while the location is missing. */
    private fun refresh() {
        if (_uiState.value.locationNeed != null) return
        _uiState.update { it.copy(feed = it.feed.copy(isRefreshing = true)) }
        if (_uiState.value.filters.where == Where.NearMe) nearMe.locate() else load()
    }

    /**
     * Typing (Shahin, 2026-11-24): the list asks again once typing pauses, from two characters, with the filters as they
     * are; the latest phrase wins. Under All, people are searched beside it.
     */
    private fun onQuery(query: String) {
        if (query == _uiState.value.search.query) return
        _uiState.update { it.copy(search = it.search.copy(query = query)) }
        val next = query.trim().takeIf { it.length >= MIN_QUERY_LENGTH }
        if (next == phrase) return
        phrase = next
        typing?.cancel()
        // The field's icon spins from the key on, until the list's answer.
        _uiState.update { it.copy(search = it.search.copy(isLoading = true)) }
        typing = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE)
            if (next == null || _uiState.value.filters.kind != ExploreKind.All) people.clear() else launch { people.find(next) }
            load()
        }
    }

    private fun dismissPeopleTip() {
        _uiState.update { it.copy(isPeopleTipShown = false) }
        viewModelScope.launch { tipRepository.dismiss(Tip.SearchPeople) }
    }

    private fun sendReport(reason: String) {
        val report = _uiState.value.report?.takeUnless { it.isSending } ?: return
        _uiState.update { it.copy(report = report.copy(isSending = true)) }
        viewModelScope.launch {
            val sent = socialRepository.sendReport(report, reason, ::showMessage)
            _uiState.update { it.copy(report = if (sent) null else it.report?.copy(isSending = false)) }
        }
    }

    private fun showMessage(message: UiText) = _uiState.update { it.copy(message = message) }

    private fun sendEvent(event: Event) {
        viewModelScope.launch { _events.send(event) }
    }

    /** The screen, one part per element: the list, the filter row, the search with the people it found. */
    @Immutable
    data class State(
        val feed: FeedState = FeedState(),
        val filters: FiltersState = FiltersState(),
        /** Near me is picked without a location: the Allow location screen instead of the list. */
        val locationNeed: LocationNeed? = null,
        val isWhereSheetOpen: Boolean = false,
        val search: SearchState = SearchState(),
        /**
         * The "Travel with friends" tip: null until the phone's saved answer is read (a moment after start), so the tip shows
         * at once then and blooms only on later changes (Shahin 2026-12-05).
         */
        val isPeopleTipShown: Boolean? = null,
        /** The sheet of everyone the search found; it stays open under a profile opened from it. */
        val isPeopleSheetOpen: Boolean = false,
        val report: ReportState? = null,
        val message: UiText? = null,
        /** The server lists OpenStreetMap places (OSM_PINS_ENABLED): the credit shows under a list with spots. */
        val isOsmCreditShown: Boolean = true,
    )

    sealed interface Action {
        /** The pager settled on this tab, or left it. */
        data class Shown(val isShown: Boolean) : Action
        data class KindPicked(val kind: ExploreKind) : Action
        data class PeriodPicked(val period: String) : Action
        data class WherePicked(val where: Where) : Action

        /** The screen's location check while Near me is picked: what's missing, or null when the location can be read. */
        data class LocationChecked(val need: LocationNeed?) : Action
        data object OpenWhere : Action
        data object CloseWhere : Action
        data class QueryChanged(val query: String) : Action
        data object Refresh : Action
        data object LoadMore : Action
        data class TripClick(val trip: PublicTrip) : Action
        data class SpotClick(val spot: NearbyPlace) : Action
        data class OwnerClick(val owner: UserSummary) : Action
        data class LikeTrip(val trip: PublicTrip) : Action
        data class ToggleSaveTrip(val trip: PublicTrip) : Action
        data class AskToJoin(val trip: PublicTrip) : Action
        data class ReportTrip(val trip: PublicTrip) : Action
        data class SendReport(val reason: String) : Action
        data object DismissReport : Action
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
        data class OpenTrip(val tripId: String) : Event
        data class OpenSpot(val placeId: String) : Event
        data class OpenProfile(val username: String) : Event

        /** Open the tab's search field in the shell's top bar, with the keyboard. */
        data object OpenSearch : Event
    }

    private companion object {
        val SEARCH_DEBOUNCE = 300.milliseconds

        /** The server's shortest phrase. */
        const val MIN_QUERY_LENGTH = 2
    }
}

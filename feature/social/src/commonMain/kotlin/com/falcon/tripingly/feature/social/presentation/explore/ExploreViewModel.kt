package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.config.AppConfigRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.data.tips.Tip
import com.falcon.tripingly.core.data.tips.TipRepository
import com.falcon.tripingly.core.data.trips.TripRepository
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.location.GetCurrentLocationUseCase
import com.falcon.tripingly.core.model.config.ConfigItem
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.social.ExploreFilter
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.ExploreKind
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.model.social.Person
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_nearby_location_unavailable
import com.falcon.tripingly.feature.social.presentation.component.PublicTripActions
import com.falcon.tripingly.feature.social.presentation.component.ReportState
import com.falcon.tripingly.feature.social.presentation.component.sendReport
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The Explore tab (Shahin, 2026-12-03): one list of public trips and spots ([ExploreFeed]) with three filters, Where
 * (worldwide, Near me or a picked place), Kind (all, trips or spots) and Time (trips only), and the search from the shell's
 * top bar, whose phrase goes to the server together with the filters. The filters are static: they start as Worldwide, All
 * and the server's default time, and only a tap changes them. A tap shows a small loader on its chip while the list keeps
 * what it shows until the answer. A search also finds people ([FoundPeople]), shown above the list; until dismissed, a tip
 * card says people can be searched. Trips are liked, saved and reported here ([PublicTripActions]); a spot opens its map.
 */
class ExploreViewModel(
    private val socialRepository: SocialRepository,
    userRepository: UserRepository,
    tripRepository: TripRepository,
    private val getCurrentLocation: GetCurrentLocationUseCase,
    appConfigRepository: AppConfigRepository,
    private val tipRepository: TipRepository,
) : ViewModel() {

    /** The search field in the shell's top bar; each change comes back as [Action.QueryChanged]. */
    val queryField = TextFieldState()

    /** The list's scroll: the view model keeps it while another tab shows. */
    val grid = LazyStaggeredGridState()

    private val _uiState = MutableStateFlow(
        State(isOsmCreditShown = appConfigRepository.config.value.osmPinsEnabled).withPeriods(appConfigRepository.config.value.explorePeriods),
    )
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private val _events = Channel<Event>(capacity = Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val feed = ExploreFeed(viewModelScope, _uiState, socialRepository, ::showMessage)

    private val people = FoundPeople(viewModelScope, _uiState, userRepository, { point }, ::showMessage)

    private val tripActions = PublicTripActions(
        scope = viewModelScope,
        socialRepository = socialRepository,
        tripRepository = tripRepository,
        trip = { id -> _uiState.value.items.firstNotNullOfOrNull { (it as? ExploreItem.TripItem)?.trip?.takeIf { trip -> trip.trip.id == id } } },
        updateTrip = { id, change -> updateItems { if (it is ExploreItem.TripItem && it.trip.trip.id == id) ExploreItem.TripItem(change(it.trip)) else it } },
        showMessage = ::showMessage,
    )

    /** Where I am while Near me is picked, read once for each new list; in memory only. */
    private var point: GeoPoint? = null

    /** Near me was picked (or the list pulled) and waits for the location: the screen checks the permission first. */
    private var needsLocation = false
    private var locating: Job? = null

    /** The search phrase sent with the filters: two characters or more, else none. */
    private var phrase: String? = null
    private var typing: Job? = null
    private var hasStarted = false

    init {
        // The periods come from the server, labelled in the app's language: a new language relabels them.
        appConfigRepository.config.map { it.explorePeriods }.distinctUntilChanged().drop(1).onEach { periods ->
            val before = _uiState.value.period
            _uiState.update { it.withPeriods(periods) }
            if (_uiState.value.kind == ExploreKind.Trips && _uiState.value.period != before) load()
        }.launchIn(viewModelScope)
        // Someone blocked here leaves the list at once.
        userRepository.blocks.onEach { userId ->
            updateItems { item -> item.takeUnless { it is ExploreItem.TripItem && it.trip.trip.owner.id == userId } }
        }.launchIn(viewModelScope)
        // A flame changed on another screen (a spot's map), or a count the server sends live, shows here too.
        socialRepository.hotChanges.onEach { change ->
            updateItems { item ->
                if (item is ExploreItem.SpotItem && item.spot.id == change.placeId) {
                    ExploreItem.SpotItem(item.spot.copy(hotByMe = change.hotByMe ?: item.spot.hotByMe, hotCount = change.hotCount))
                } else {
                    item
                }
            }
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
            is Action.KindPicked -> pick(FilterChip.Kind, isSame = action.kind == _uiState.value.kind) { it.copy(kind = action.kind) }
            is Action.PeriodPicked -> pick(FilterChip.Time, isSame = action.period == _uiState.value.period) { it.copy(period = action.period) }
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
    private fun pick(chip: FilterChip, isSame: Boolean, change: (State) -> State) {
        if (isSame) return
        _uiState.update { change(it).copy(loadingChip = chip) }
        load()
    }

    /** Near me waits for the screen's permission check ([Action.LocationChecked]) and then for the location. */
    private fun pickWhere(where: Where) {
        _uiState.update { it.copy(isWhereSheetOpen = false) }
        if (where == _uiState.value.where) return
        locating?.cancel()
        point = null
        needsLocation = where == Where.NearMe
        pick(FilterChip.Where, isSame = false) { it.copy(where = where, locationNeed = null) }
    }

    /**
     * The screen checked the location while Near me is picked: on its pick, on every return to the app and after the
     * Allow location screen's button. Missing ([need]), Near me stays picked and the screen asks for it (Shahin, 2026-12-03).
     */
    private fun onLocationChecked(need: LocationNeed?) {
        if (_uiState.value.where != Where.NearMe) return
        if (need != null) {
            locating?.cancel()
            feed.stop()
            needsLocation = true
            _uiState.update { it.copy(locationNeed = need, loadingChip = null, isRefreshing = false) }
            return
        }
        _uiState.update { it.copy(locationNeed = null) }
        if (needsLocation) locate()
    }

    /** The location once, then the list around it; a location that doesn't come says so and leaves the list as it is. */
    private fun locate() {
        needsLocation = false
        locating?.cancel()
        locating = viewModelScope.launch {
            val location = withTimeoutOrNull(LOCATE_TIMEOUT) { getCurrentLocation().first() }
            val found = (location as? AppResult.Success)?.data
            if (found == null) {
                _uiState.update { it.copy(loadingChip = null, isRefreshing = false) }
                showMessage(UiText.Resource(Res.string.social_nearby_location_unavailable))
                return@launch
            }
            point = GeoPoint(found.latitude, found.longitude)
            load()
        }
    }

    /** The first page for the filters as they are; with Near me only once the location is known. */
    private fun load() {
        val state = _uiState.value
        if (state.where == Where.NearMe && point == null) {
            // The location comes first; a phrase typed meanwhile goes with it.
            _uiState.update { it.copy(search = it.search.copy(isLoading = false)) }
            return
        }
        feed.load(
            ExploreFilter(
                kind = state.kind,
                period = state.period,
                near = point.takeIf { state.where == Where.NearMe },
                bounds = (state.where as? Where.Place)?.place?.bounds,
                query = phrase,
            ),
        )
    }

    /** A pull (or Try again): the same filters again, Near me from where I am now. Never while the location is missing. */
    private fun refresh() {
        if (_uiState.value.locationNeed != null) return
        _uiState.update { it.copy(isRefreshing = true) }
        if (_uiState.value.where == Where.NearMe) locate() else load()
    }

    /**
     * Typing (Shahin, 2026-11-24): the list asks again once typing pauses, from two characters, with the filters as they
     * are; the latest phrase wins. People are searched beside it.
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
            if (next == null) people.clear() else launch { people.find(next) }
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

    /** Each item changed or, for null, taken out. */
    private fun updateItems(change: (ExploreItem) -> ExploreItem?) =
        _uiState.update { state -> state.copy(items = state.items.mapNotNull(change).toImmutableList()) }

    private fun showMessage(message: UiText) = _uiState.update { it.copy(message = message) }

    private fun sendEvent(event: Event) {
        viewModelScope.launch { _events.send(event) }
    }

    /** Where Explore looks: everywhere, around me, or in a picked city, region or country. */
    sealed interface Where {
        data object Worldwide : Where
        data object NearMe : Where
        data class Place(val place: PlaceSearchResult) : Where
    }

    /** The chips of the filter row. */
    enum class FilterChip { Where, Kind, Time }

    /** What Near me is missing: the permission (asked, or only in Settings), or the phone's location being on. */
    enum class LocationNeed { Allow, OpenSettings, TurnOn }

    /** The people a search found, in the rows and the sheet, with how many there are in all (up to 999, "999+"). */
    @Immutable
    data class PeopleState(
        val people: ImmutableList<Person> = persistentListOf(),
        val total: Int = 0,
        val hasLoaded: Boolean = false,
        /** The people whose Follow or Unfollow tap waits for the server: their button spins. */
        val pendingFollows: PersistentSet<String> = persistentSetOf(),
    )

    /** The search field's text and the people it found. */
    @Immutable
    data class SearchState(
        val query: String = "",
        val people: PeopleState = PeopleState(),
        /** From the first key until the list's answer: the field's icon spins. */
        val isLoading: Boolean = false,
    ) {
        /** Long enough to search people: their rows show above the list. */
        val isSearching: Boolean get() = query.trim().removePrefix("@").length >= UserRepository.MIN_SEARCH_LENGTH
    }

    @Immutable
    data class State(
        val items: ImmutableList<ExploreItem> = persistentListOf(),
        val where: Where = Where.Worldwide,
        val kind: ExploreKind = ExploreKind.All,
        /** The periods to pick from under Trips: the server's list, in its order. */
        val periods: ImmutableList<ConfigItem> = persistentListOf(),
        /** The picked period's key; the server's default one at start. */
        val period: String? = null,
        /** The chip whose change is loading: a small loader on its icon until the answer. */
        val loadingChip: FilterChip? = null,
        /** Near me is picked without a location: the Allow location screen instead of the list. */
        val locationNeed: LocationNeed? = null,
        val isWhereSheetOpen: Boolean = false,
        val search: SearchState = SearchState(),
        /** The first page came (or failed); until then the skeleton shows. */
        val hasLoaded: Boolean = false,
        /** Why the first page couldn't load when there's nothing to show: the error screen. */
        val loadError: UiText? = null,
        /** The user pulled to refresh: its spinner shows until the answer. Only a pull shows it. */
        val isRefreshing: Boolean = false,
        /** The "Travel with friends" tip; false until the device says it wasn't dismissed, so it never flashes. */
        val isPeopleTipShown: Boolean = false,
        /** The sheet of everyone the search found; it stays open under a profile opened from it. */
        val isPeopleSheetOpen: Boolean = false,
        val report: ReportState? = null,
        val message: UiText? = null,
        /** The server lists OpenStreetMap places (OSM_PINS_ENABLED): the credit shows under a list with spots. */
        val isOsmCreditShown: Boolean = true,
    ) {
        /** Time shows only under Trips, where it applies (Shahin, 2026-12-03: it slides in and out). */
        val isTimeShown: Boolean get() = kind == ExploreKind.Trips

        val pickedPeriod: ConfigItem? get() = periods.firstOrNull { it.key == period }

        /** The server's [periods], keeping the picked one while it's still offered, else its default one. */
        internal fun withPeriods(periods: List<ConfigItem>) = copy(
            periods = periods.toImmutableList(),
            period = period?.takeIf { key -> periods.any { it.key == key } } ?: (periods.firstOrNull { it.isDefault } ?: periods.firstOrNull())?.key,
        )
    }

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

        /** Long enough for a first fix outdoors; past it Near me says the location isn't available. */
        val LOCATE_TIMEOUT = 15.seconds
    }
}

package com.falcon.tripingly.feature.trips.presentation.screen

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.account.SessionRepository
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.trips.TripErrorCodes
import com.falcon.tripingly.core.data.trips.TripRepository
import com.falcon.tripingly.core.data.trips.hasFieldError
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.trip.Trip
import com.falcon.tripingly.core.model.trip.TripDates
import com.falcon.tripingly.core.model.trip.TripUpdate
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.trips.generated.resources.Res
import com.falcon.tripingly.feature.trips.generated.resources.home_error_load_trips
import com.falcon.tripingly.feature.trips.generated.resources.home_error_make_private
import com.falcon.tripingly.feature.trips.generated.resources.home_error_make_public
import com.falcon.tripingly.feature.trips.generated.resources.home_error_remove_saved
import com.falcon.tripingly.feature.trips.generated.resources.home_offline_cached
import com.falcon.tripingly.feature.trips.generated.resources.reschedule_error_days_not_empty
import com.falcon.tripingly.feature.trips.generated.resources.trip_error_too_many_days
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/**
 * My Trips, the Trips tab. The list comes from the cache and is reloaded from the server on start and on
 * pull-to-refresh; changes wait for the server's answer. The trips are shown as a [TripTimeline] around
 * [today]. The New trip sheet's form is its own part ([HomeCreateTrip]).
 */
class HomeViewModel(
    private val tripRepository: TripRepository,
    placeRepository: PlaceRepository,
    userRepository: UserRepository,
    sessionRepository: SessionRepository,
    private val today: () -> LocalDate,
) : ViewModel() {

    /** The search field in the top bar; each change comes back as [Action.SearchQueryChanged]. */
    val searchField = TextFieldState()

    /** The trips list's scroll, shared with the shell's New trip button ([rememberAddTripFab]), which shrinks to its icon once the list is scrolled. */
    val tripList = LazyListState()

    /** Everything but the trips, which come from the cache and are filled in below. */
    private val ui = MutableStateFlow(State())

    val uiState: StateFlow<State> = combine(tripRepository.observeMyTrips(), ui) { trips, ui ->
        val matching = trips.filter { it.matches(ui.searchQuery) }
        ui.copy(
            trips = matching.toImmutableList(),
            timeline = matching.toTimeline(today()),
            hasTrips = trips.isNotEmpty(),
            hasLoaded = ui.hasLoaded || trips.isNotEmpty(),
            loadError = ui.loadError.takeIf { trips.isEmpty() },
            dialog = ui.dialog?.let { state -> state.dialog.withTrip(trips)?.let { state.copy(dialog = it) } },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), State())

    private val _events = Channel<Event>(capacity = Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** The refresh from the server on its way, the quiet one or a pull's. */
    private var refreshing: Job? = null

    private val createTrip = HomeCreateTrip(viewModelScope, ui, tripRepository, placeRepository, userRepository, sessionRepository, ::save)

    init {
        refresh(isPull = false)
    }

    fun onAction(action: Action) {
        when (action) {
            is Action.SearchQueryChanged -> ui.update { it.copy(searchQuery = action.query) }
            Action.DismissMessage -> ui.update { it.copy(message = null) }
            is Action.Trips -> onTrips(action)
            is Action.TripDialog -> onTripDialog(action)
            is Action.CreateTrip -> createTrip.onAction(action)
        }
    }

    private fun onTrips(action: Action.Trips) {
        when (action) {
            Action.Trips.Refresh -> refresh(isPull = true)
            is Action.Trips.Click -> sendEvent(Event.NavigateToMap(action.tripId))
            Action.Trips.Add -> createTrip.open()
            is Action.Trips.Rename -> withTrip(action.tripId) { openDialog(Dialog.Rename(it)) }
            is Action.Trips.Reschedule -> withTrip(action.tripId) { openDialog(Dialog.Reschedule(it)) }
            is Action.Trips.Delete -> withTrip(action.tripId) { openDialog(Dialog.ConfirmDelete(it)) }
            is Action.Trips.Leave -> withTrip(action.tripId) { openDialog(Dialog.ConfirmLeave(it)) }
            // Going public first says what that shows (Shahin, 2026-12-03); going private needs no confirm.
            is Action.Trips.ToggleVisibility -> withTrip(action.tripId) {
                if (it.visibility == TripVisibility.PRIVATE) openDialog(Dialog.ConfirmMakePublic(it)) else toggleVisibility(it)
            }
            is Action.Trips.RemoveSaved -> withTrip(action.tripId) { removeSavedTrip(it) }
            is Action.Trips.Share -> withTrip(action.tripId) { sendEvent(Event.ShareTrip(it)) }
            is Action.Trips.ManageMembers -> ui.update { it.copy(membersTripId = action.tripId) }
            Action.Trips.DismissMembers -> ui.update { it.copy(membersTripId = null) }
        }
    }

    private fun onTripDialog(action: Action.TripDialog) {
        when (action) {
            Action.TripDialog.Dismiss -> if (ui.value.dialog?.isSaving != true) {
                createTrip.clearSearches()
                ui.update { it.copy(dialog = null) }
            }
            is Action.TripDialog.ConfirmRename -> renameName()?.let { name -> save { tripRepository.updateTrip(action.tripId, TripUpdate(name = name)) } }
            is Action.TripDialog.ConfirmReschedule -> save {
                tripRepository.updateTrip(action.tripId, TripUpdate(dates = TripDates(action.startDate, action.endDate)))
            }
            is Action.TripDialog.ConfirmDelete -> save { tripRepository.deleteTrip(action.tripId) }
            is Action.TripDialog.ConfirmLeave -> save { tripRepository.leaveTrip(action.tripId) }
            is Action.TripDialog.ConfirmMakePublic -> withTrip(action.tripId) {
                ui.update { state -> state.copy(dialog = null) }
                toggleVisibility(it)
            }
        }
    }

    private fun renameName(): String? =
        (ui.value.dialog?.dialog as? Dialog.Rename)?.name?.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * The trips from the server. Only a pull (or Try again, [isPull]) shows the spinner; the one as the tab opens runs
     * quietly behind the cached trips (Shahin, 2026-11-24). A pull while it runs shows the spinner until it ends.
     */
    private fun refresh(isPull: Boolean) {
        if (isPull) ui.update { it.copy(isRefreshing = true) }
        if (refreshing?.isActive == true) return
        // A retry from the error screen leaves it as it is until the answer; failing again also says why in the banner
        // (Shahin, 2026-11-22).
        val isRetry = ui.value.loadError != null
        refreshing = viewModelScope.launch {
            val error = (tripRepository.refreshMyTrips() as? AppResult.Error)?.error
            // With trips on screen a failed refresh is a banner; with nothing to show it's the error screen.
            val hasTrips = tripRepository.observeMyTrips().first().isNotEmpty()
            ui.update {
                it.copy(
                    isRefreshing = false,
                    hasLoaded = true,
                    loadError = error?.takeUnless { hasTrips }?.toUiText(Res.string.home_error_load_trips),
                    message = error?.let { if (hasTrips) refreshMessage(it) else it.toUiText(Res.string.home_error_load_trips).takeIf { isRetry } },
                )
            }
        }
    }

    private fun refreshMessage(error: DataError.Network): UiText =
        if (error == DataError.Network.NoInternet) UiText.Note(UiText.Resource(Res.string.home_offline_cached)) else error.toUiText(Res.string.home_error_load_trips)

    private fun openDialog(dialog: Dialog) {
        createTrip.clearSearches()
        ui.update { it.copy(dialog = DialogState(dialog)) }
    }

    /** Runs a dialog's change; the dialog stays open with the error if the server refuses it. */
    private fun save(
        refused: (DialogState, DataError.Network) -> DialogState = { state, error -> state.copy(error = error.toDialogError()) },
        change: suspend () -> AppResult<*, DataError.Network>,
    ) {
        val dialog = ui.value.dialog?.takeUnless { it.isSaving } ?: return
        ui.update { it.copy(dialog = dialog.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            val result = change()
            ui.update { state ->
                when (result) {
                    is AppResult.Success -> state.copy(dialog = null)
                    is AppResult.Error -> {
                        val dialog = state.dialog?.let { refused(it.copy(isSaving = false), result.error) }
                        // The New trip sheet says why in the error banner over it, not in a line under its fields (Shahin, 2026-12-01).
                        if (dialog?.dialog is Dialog.Create) state.copy(dialog = dialog.copy(error = null), message = dialog.error) else state.copy(dialog = dialog)
                    }
                }
            }
            if (result is AppResult.Success) sendEvent(Event.Saved)
        }
    }

    private fun toggleVisibility(trip: Trip) {
        val visibility = if (trip.visibility == TripVisibility.PUBLIC) TripVisibility.PRIVATE else TripVisibility.PUBLIC
        viewModelScope.launch {
            val result = tripRepository.updateTrip(trip.id, TripUpdate(visibility = visibility))
            val failed = if (visibility == TripVisibility.PUBLIC) Res.string.home_error_make_public else Res.string.home_error_make_private
            if (result is AppResult.Error) ui.update { it.copy(message = result.error.toUiText(failed)) }
        }
    }

    /** Someone else's saved trip leaves My Trips once the server agreed; it can be saved again any time. */
    private fun removeSavedTrip(trip: Trip) {
        viewModelScope.launch {
            val result = tripRepository.setSaved(trip, saved = false)
            if (result is AppResult.Error) ui.update { it.copy(message = result.error.toUiText(Res.string.home_error_remove_saved)) }
        }
    }

    private fun withTrip(tripId: String, block: (Trip) -> Unit) {
        uiState.value.trips.firstOrNull { it.id == tripId }?.let(block)
    }

    private fun sendEvent(event: Event) {
        viewModelScope.launch { _events.send(event) }
    }

    @Immutable
    data class State(
        val searchQuery: String = "",
        /** My Trips matching [searchQuery]. */
        val trips: ImmutableList<Trip> = persistentListOf(),
        /** [trips] as the screen shows them: coming up, then past. */
        val timeline: TripTimeline = TripTimeline(),
        /** False only when the user has no trips at all (not just none matching the search). */
        val hasTrips: Boolean = false,
        /** The user pulled (or tapped Try again): the pull's spinner, until the server answers. Never for the opening refresh. */
        val isRefreshing: Boolean = false,
        /** False until the first load answered or cached trips exist; shows the loading skeleton instead of "no trips". */
        val hasLoaded: Boolean = false,
        /** Why the trips couldn't load when there are none to show: the error screen with a retry. */
        val loadError: UiText? = null,
        /** A banner, e.g. offline or an error the user should see. */
        val message: UiText? = null,
        /** The open dialog or New trip sheet. */
        val dialog: DialogState? = null,
        /** The trip whose members sheet is open. */
        val membersTripId: String? = null,
    )

    /** A dialog, and its change on its way to the server or refused. */
    @Immutable
    data class DialogState(
        val dialog: Dialog,
        val isSaving: Boolean = false,
        val error: UiText? = null,
    )

    @Immutable
    sealed interface Dialog {
        /** The New trip sheet. */
        data class Create(val form: CreateTripForm) : Dialog
        /** [name] is the dialog's field, starting at the trip's name. */
        data class Rename(val trip: Trip, val name: TextFieldState = TextFieldState(trip.name)) : Dialog
        data class Reschedule(val trip: Trip) : Dialog
        data class ConfirmDelete(val trip: Trip) : Dialog
        data class ConfirmLeave(val trip: Trip) : Dialog
        data class ConfirmMakePublic(val trip: Trip) : Dialog
    }

    sealed interface Event {
        data class NavigateToMap(val tripId: String) : Event
        data class ShareTrip(val trip: Trip) : Event

        /** A trip was created, renamed or moved to other dates: felt as done. */
        data object Saved : Event
    }

    /** Grouped by the part of the screen they come from. */
    sealed interface Action {
        data class SearchQueryChanged(val query: String) : Action
        data object DismissMessage : Action

        /** The My Trips list, its New trip button and each trip's long-press menu. */
        sealed interface Trips : Action {
            data object Refresh : Trips
            data class Click(val tripId: String) : Trips
            data object Add : Trips
            data class Rename(val tripId: String) : Trips
            data class Reschedule(val tripId: String) : Trips
            data class Delete(val tripId: String) : Trips
            data class Leave(val tripId: String) : Trips
            data class ToggleVisibility(val tripId: String) : Trips
            data class RemoveSaved(val tripId: String) : Trips
            data class Share(val tripId: String) : Trips
            data class ManageMembers(val tripId: String) : Trips
            data object DismissMembers : Trips
        }

        /** The rename, reschedule, delete, leave and make public dialogs (and closing the New trip sheet). */
        sealed interface TripDialog : Action {
            data object Dismiss : TripDialog
            data class ConfirmRename(val tripId: String) : TripDialog
            data class ConfirmReschedule(val tripId: String, val startDate: LocalDate, val endDate: LocalDate) : TripDialog
            data class ConfirmDelete(val tripId: String) : TripDialog
            data class ConfirmLeave(val tripId: String) : TripDialog
            data class ConfirmMakePublic(val tripId: String) : TripDialog
        }

        /** The New trip sheet's fields. */
        sealed interface CreateTrip : Action {
            data class DatesChanged(val startDate: LocalDate?, val endDate: LocalDate?) : CreateTrip
            data class DestinationQueryChanged(val query: String) : CreateTrip
            data class DestinationSelected(val result: PlaceSearchResult) : CreateTrip
            data class VisibilityChanged(val visibility: TripVisibility) : CreateTrip
            data class FriendToggled(val user: UserSummary) : CreateTrip
            data object Confirm : CreateTrip
        }
    }
}

/** A dialog's refusal; a reschedule that would drop days with stops says so, and dates longer than a trip may be say how long it may be. */
internal fun DataError.Network.toDialogError(): UiText {
    val maxDays = (this as? DataError.Network.Api)?.takeIf { it.code == TripErrorCodes.LIMIT_REACHED && it.details["resource"] == "days" }?.details?.get("max")?.toIntOrNull()
    return when {
        hasFieldError("endDate", TripErrorCodes.DAYS_NOT_EMPTY) -> UiText.Resource(Res.string.reschedule_error_days_not_empty)
        maxDays != null -> UiText.Plural(Res.plurals.trip_error_too_many_days, maxDays, maxDays)
        else -> toUiText()
    }
}

private fun Trip.matches(query: String): Boolean = query.isBlank() || name.contains(query.trim(), ignoreCase = true)

/** Keeps a dialog's trip current (e.g. renamed elsewhere); closes it when the trip is gone. */
private fun HomeViewModel.Dialog.withTrip(trips: List<Trip>): HomeViewModel.Dialog? {
    fun current(trip: Trip) = trips.firstOrNull { it.id == trip.id }
    return when (this) {
        is HomeViewModel.Dialog.Create -> this
        is HomeViewModel.Dialog.Rename -> current(trip)?.let { copy(trip = it) }
        is HomeViewModel.Dialog.Reschedule -> current(trip)?.let { copy(trip = it) }
        is HomeViewModel.Dialog.ConfirmDelete -> current(trip)?.let { copy(trip = it) }
        is HomeViewModel.Dialog.ConfirmLeave -> current(trip)?.let { copy(trip = it) }
        is HomeViewModel.Dialog.ConfirmMakePublic -> current(trip)?.let { copy(trip = it) }
    }
}

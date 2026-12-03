package com.falcon.tripingly.feature.notifications.presentation

import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.trips.hasCode
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.push.CenterChange
import com.falcon.tripingly.core.data.push.NotificationCenterRepository
import com.falcon.tripingly.core.model.notification.NotificationEntry
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.notifications.generated.resources.Res
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_error_clear
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_error_load
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_error_remove
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_error_spot_retry
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_spot_back_on_map
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_spot_cooldown_retry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The notification center: everything the server told me, newest first, a page at a time. Arrivals come in on top
 * live (a group growing moves up); entries read or removed anywhere else (a stop's comments, another device) change
 * here too. While it is shown everything in it counts as seen, which turns off the red indicators; a tap marks its
 * entry read and opens what it's about. An entry can be removed (only the entry, never what it is about), or all of
 * them cleared. A notice that my spot is off the map has Retry while it has one.
 */
class NotificationCenterViewModel(
    private val repository: NotificationCenterRepository,
    private val spotRepository: SpotRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(State())
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private var isShown = false

    init {
        load(cursor = null)
        viewModelScope.launch {
            repository.arrivals.collect { entry ->
                update { entries -> listOf(entry) + entries.filterNot { it.id == entry.id } }
                if (isShown) repository.markSeen()
            }
        }
        viewModelScope.launch {
            repository.changes.collect { change ->
                when (change) {
                    is CenterChange.Read -> update { entries -> entries.map { if (it.id in change.ids) it.copy(isRead = true) else it } }
                    is CenterChange.Removed -> update { entries -> entries.filterNot { it.id in change.ids } }
                    CenterChange.Cleared -> _uiState.update { it.copy(entries = persistentListOf(), nextCursor = null) }
                }
            }
        }
    }

    fun onAction(action: Action) {
        when (action) {
            is Action.OnShown -> {
                isShown = true
                viewModelScope.launch { repository.markSeen() }
                // What came while the connection was down shows up too.
                if (_uiState.value.hasLoaded) load(cursor = null)
            }
            is Action.OnHidden -> isShown = false
            is Action.OnLoadMore -> _uiState.value.nextCursor?.takeUnless { _uiState.value.isLoading }?.let { load(it) }
            // A pull to refresh or Try again; only these show the pull's spinner, not a page loading at the end.
            is Action.OnRetry -> {
                _uiState.update { it.copy(isRefreshing = true) }
                load(cursor = null)
            }
            // The link it opens marks it read on the server.
            is Action.OnOpen -> update { entries -> entries.map { if (it.id == action.entry.id) it.copy(isRead = true) else it } }
            is Action.OnRemove -> remove(action.entry)
            // Retry asks first, saying what it does (Shahin, 2026-11-30); only Retry in the dialog sends it.
            is Action.OnRetrySpot -> if (action.entry.spot?.canRetry == true) _uiState.update { it.copy(retryAsk = action.entry) }
            is Action.OnConfirmRetry -> _uiState.value.retryAsk?.let { entry ->
                _uiState.update { it.copy(retryAsk = null) }
                retrySpot(entry)
            }
            is Action.OnDismissRetry -> _uiState.update { it.copy(retryAsk = null) }
            is Action.OnClearAll -> _uiState.update { it.copy(isConfirmingClear = true) }
            is Action.OnConfirm -> clearAll()
            is Action.OnDismissConfirm -> _uiState.update { it.copy(isConfirmingClear = false) }
            is Action.OnMessageShown -> _uiState.update { it.copy(message = null) }
        }
    }

    /**
     * Retry for my spot off the map: the button spins until the server answers, on every notice about that spot (board
     * 6); then it goes, or it comes back if the server refuses (the error says why: the week after my first spot, the
     * share break, or the connection).
     */
    private fun retrySpot(entry: NotificationEntry) {
        val spot = entry.spot?.takeIf { it.canRetry } ?: return
        if (spot.placeId in _uiState.value.retrying) return
        _uiState.update { it.copy(retrying = (it.retrying + spot.placeId).toImmutableSet()) }
        viewModelScope.launch {
            val result = spotRepository.retry(spot.placeId)
            _uiState.update { it.copy(retrying = (it.retrying - spot.placeId).toImmutableSet()) }
            when (result) {
                is AppResult.Success -> {
                    setCanRetry(spot.placeId, canRetry = false)
                    _uiState.update { it.copy(message = UiText.Note(UiText.Resource(Res.string.notifications_spot_back_on_map, result.data.name))) }
                }
                is AppResult.Error -> {
                    // Used meanwhile, on another device: it stays without Retry.
                    if (result.error.hasCode(SpotErrorCodes.RETRIAL_USED)) setCanRetry(spot.placeId, canRetry = false)
                    val message = if (result.error.hasCode(SpotErrorCodes.SPOT_MAP_COOLDOWN)) {
                        UiText.Note(UiText.Resource(Res.string.notifications_spot_cooldown_retry))
                    } else {
                        result.error.toUiText(Res.string.notifications_error_spot_retry)
                    }
                    _uiState.update { it.copy(message = message) }
                }
            }
        }
    }

    private fun setCanRetry(placeId: String, canRetry: Boolean) = update { entries ->
        entries.map { entry -> entry.spot?.takeIf { it.placeId == placeId }?.let { entry.copy(spot = it.copy(canRetry = canRetry)) } ?: entry }
    }

    /** Goes at once; comes back where it was if the server refuses. */
    private fun remove(entry: NotificationEntry) {
        val index = _uiState.value.entries.indexOfFirst { it.id == entry.id }.takeIf { it >= 0 } ?: return
        update { entries -> entries - entry }
        viewModelScope.launch {
            val result = repository.remove(entry.id)
            if (result is AppResult.Error) {
                update { entries -> entries.toMutableList().apply { add(index.coerceAtMost(size), entry) } }
                _uiState.update { it.copy(message = result.error.toUiText(Res.string.notifications_error_remove)) }
            }
        }
    }

    private fun clearAll() {
        if (!_uiState.value.isConfirmingClear) return
        val before = _uiState.value.entries
        _uiState.update { it.copy(isConfirmingClear = false, entries = persistentListOf()) }
        viewModelScope.launch {
            val result = repository.clear()
            if (result is AppResult.Error) {
                _uiState.update { it.copy(entries = before, message = result.error.toUiText(Res.string.notifications_error_clear)) }
            } else {
                _uiState.update { it.copy(nextCursor = null) }
            }
        }
    }

    private fun update(change: (List<NotificationEntry>) -> List<NotificationEntry>) =
        _uiState.update { it.copy(entries = change(it.entries).toImmutableList()) }

    private fun load(cursor: String?) {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val result = repository.entries(cursor)) {
                is AppResult.Success -> _uiState.update { state ->
                    val loaded = result.data.items
                    state.copy(
                        // A fresh first page replaces the list; later pages add what isn't there yet.
                        entries = (if (cursor == null) loaded else state.entries + loaded.filter { new -> state.entries.none { it.id == new.id } }).toImmutableList(),
                        nextCursor = result.data.nextCursor,
                        isLoading = false,
                        isRefreshing = false,
                        hasLoaded = true,
                        loadError = null,
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, loadError = result.error.toUiText(Res.string.notifications_error_load))
                }
            }
        }
    }

    @Immutable
    data class State(
        val entries: ImmutableList<NotificationEntry> = persistentListOf(),
        /** More (older) entries wait on the server. */
        val nextCursor: String? = null,
        val isLoading: Boolean = true,
        /** A pull to refresh (or Try again) reloading the first page. */
        val isRefreshing: Boolean = false,
        val hasLoaded: Boolean = false,
        /** Why the entries couldn't load; shown with a retry while there are none. */
        val loadError: UiText? = null,
        /** My spots whose Retry waits for the server: their Retry spins. */
        val retrying: ImmutableSet<String> = persistentSetOf(),
        /** The notice whose Retry was tapped: the Retry dialog asks about its spot. */
        val retryAsk: NotificationEntry? = null,
        /** Clear all asks first, since it can't be taken back. */
        val isConfirmingClear: Boolean = false,
        /** A failure, shown once. */
        val message: UiText? = null,
    )

    sealed interface Action {
        /** The center came on screen. */
        data object OnShown : Action
        data object OnHidden : Action
        data object OnLoadMore : Action
        data object OnRetry : Action
        data class OnOpen(val entry: NotificationEntry) : Action
        /** Swiped away: only the entry goes. */
        data class OnRemove(val entry: NotificationEntry) : Action
        /** The Retry on a notice that my spot is off the map: opens the Retry dialog. */
        data class OnRetrySpot(val entry: NotificationEntry) : Action
        data object OnConfirmRetry : Action
        data object OnDismissRetry : Action
        data object OnClearAll : Action
        data object OnConfirm : Action
        data object OnDismissConfirm : Action
        data object OnMessageShown : Action
    }
}

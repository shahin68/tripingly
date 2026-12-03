package com.falcon.tripingly.feature.social.presentation.search

import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_error_load_nearby
import com.falcon.tripingly.feature.social.presentation.search.SearchViewModel.State
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The Search tab's spots (Shahin, 2026-12-01): our users' hot spots around me first, then OpenStreetMap sights where we have
 * few (the server's order), while Near me is on ([point], the tab shell's button); the most popular spots everywhere while
 * it's off. Marked hot here. The point stays in memory only, for the next pages and the search.
 */
internal class PopularSpots(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<State>,
    private val placeRepository: PlaceRepository,
    private val socialRepository: SocialRepository,
    private val showMessage: (UiText) -> Unit,
) {
    private var cursor: String? = null

    /** Where I am while Near me is on; null while it's off. */
    var point: GeoPoint? = null
        private set
    private var loading: Job? = null
    private var loadingMore: Job? = null

    init {
        // A flame changed on another screen (a stop on the trip map), or a count the server sends live, shows here too.
        scope.launch {
            socialRepository.hotChanges.collect { change ->
                updatePlace(change.placeId) { it.copy(hotByMe = change.hotByMe ?: it.hotByMe, hotCount = change.hotCount) }
            }
        }
    }

    private fun update(change: (State) -> State) = state.update(change)

    /** Near me changed ([point] while on, null while off): the spots reload around it, or from everywhere. */
    fun near(point: GeoPoint?) {
        this.point = point
        load()
    }

    /** A pull to refresh: its spinner shows until the answer. */
    fun refresh() {
        update { it.copy(isRefreshing = true) }
        load()
    }

    /** The first page; replaces a load still on its way, and stops loading more of the old list. */
    private fun load() {
        loading?.cancel()
        loadingMore?.cancel()
        // A retry from the error screen leaves it as it is until the answer; failing again also says why in the banner
        // (Shahin, 2026-11-22).
        val isRetry = state.value.loadError != null
        val near = point
        loading = scope.launch {
            update { it.copy(isLoading = true) }
            when (val result = placeRepository.popularSpots(near, cursor = null)) {
                is AppResult.Success -> {
                    cursor = result.data.nextCursor
                    update {
                        it.copy(
                            places = result.data.items.toImmutableList(),
                            isAroundMe = near != null,
                            isLoading = false,
                            isRefreshing = false,
                            hasLoaded = true,
                            loadError = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    // Nothing to show yet: the error screen; places already shown stay, with a banner.
                    val message = result.error.toUiText(Res.string.social_error_load_nearby)
                    val isEmpty = state.value.places.isEmpty()
                    update { it.copy(isLoading = false, isRefreshing = false, hasLoaded = true, loadError = message.takeIf { isEmpty }) }
                    if (!isEmpty || isRetry) showMessage(message)
                }
            }
        }
    }

    /** The next page; one request at a time, and none while the first page is loading. */
    fun loadMore() {
        if (loadingMore?.isActive == true || loading?.isActive == true) return
        val cursor = cursor ?: return
        loadingMore = scope.launch {
            val result = placeRepository.popularSpots(point, cursor)
            if (result is AppResult.Success) {
                this@PopularSpots.cursor = result.data.nextCursor
                update { spots ->
                    val known = spots.places.map { it.id }.toSet()
                    spots.copy(places = (spots.places + result.data.items.filterNot { it.id in known }).toImmutableList())
                }
            }
        }
    }

    private fun updatePlace(placeId: String, change: (NearbyPlace) -> NearbyPlace) = update { spots ->
        val changed: (List<NearbyPlace>) -> List<NearbyPlace> = { list -> list.map { if (it.id == placeId) change(it) else it } }
        spots.copy(places = changed(spots.places).toImmutableList(), search = spots.search.copy(spots = changed(spots.search.spots).toImmutableList()))
    }
}

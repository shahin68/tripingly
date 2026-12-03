package com.falcon.tripingly.feature.social.presentation.explore

import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.model.social.ExploreFilter
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_error_load_explore
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.State
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Explore's list: public trips for the period, a page at a time; only those near [point] while Near me is on (the tab
 * shell's button, [com.falcon.tripingly.feature.social.presentation.nearme.NearMe]), which keeps it in memory only.
 */
internal class ExploreFeed(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<State>,
    private val socialRepository: SocialRepository,
    private val showMessage: (UiText) -> Unit,
) {
    private var cursor: String? = null
    private var point: GeoPoint? = null
    private var loading: Job? = null
    private var loadingMore: Job? = null

    private fun update(change: (State) -> State) = state.update(change)

    /** A pull to refresh: its spinner shows until the answer. Only a pull shows it, never a load of its own (Near me, a period). */
    fun refresh() {
        update { it.copy(isRefreshing = true) }
        load()
    }

    /** The first page for the current filters; replaces a load still on its way, and stops loading more of the old list. */
    fun load() {
        loading?.cancel()
        loadingMore?.cancel()
        // A retry from the error screen leaves it as it is until the answer; failing again also says why in the banner
        // (Shahin, 2026-11-22).
        val isRetry = state.value.loadError != null
        loading = scope.launch {
            update { it.copy(isLoading = true) }
            when (val result = socialRepository.explore(filter(), cursor = null)) {
                is AppResult.Success -> {
                    cursor = result.data.nextCursor
                    update { it.copy(trips = result.data.items.toImmutableList(), isLoading = false, isRefreshing = false, hasLoaded = true, loadError = null) }
                }
                is AppResult.Error -> {
                    // Nothing to show yet: the error screen; trips already shown stay, with a banner.
                    val message = result.error.toUiText(Res.string.social_error_load_explore)
                    val isEmpty = state.value.trips.isEmpty()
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
            val result = socialRepository.explore(filter(), cursor)
            if (result is AppResult.Success) {
                this@ExploreFeed.cursor = result.data.nextCursor
                update { explore ->
                    val known = explore.trips.map { it.trip.id }.toSet()
                    explore.copy(trips = (explore.trips + result.data.items.filterNot { it.trip.id in known }).toImmutableList())
                }
            }
        }
    }

    private fun filter() = ExploreFilter(period = state.value.period, near = point)

    fun selectPeriod(period: String) {
        if (period == state.value.period) return
        update { it.copy(period = period) }
        load()
    }

    /** Near me changed ([point] while on, null while off): the list reloads around it, or from everywhere. */
    fun near(point: GeoPoint?) {
        this.point = point
        load()
    }
}

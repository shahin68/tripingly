package com.falcon.tripingly.feature.social.presentation.explore

import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.model.social.ExploreFilter
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_error_load_explore
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.State
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Explore's list: trips and spots for a filter, a page at a time, in the server's order (frozen from the first page on,
 * so pages never repeat or skip). A new filter replaces a load still on its way: the latest tap wins. Someone blocked
 * leaves it at once, and a flame changed elsewhere (or a count the server sends live) shows in it.
 */
internal class ExploreFeed(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<State>,
    private val socialRepository: SocialRepository,
    blocks: Flow<String>,
    private val showMessage: (UiText) -> Unit,
) {
    private var filter: ExploreFilter? = null
    private var cursor: String? = null
    private var loading: Job? = null
    private var loadingMore: Job? = null

    init {
        blocks.onEach { userId -> update { item -> item.takeUnless { it is ExploreItem.TripItem && it.trip.trip.owner.id == userId } } }
            .launchIn(scope)
        socialRepository.hotChanges.onEach { change ->
            update { item ->
                if (item is ExploreItem.SpotItem && item.spot.id == change.placeId) {
                    ExploreItem.SpotItem(item.spot.copy(hotByMe = change.hotByMe ?: item.spot.hotByMe, hotCount = change.hotCount))
                } else {
                    item
                }
            }
        }.launchIn(scope)
    }

    /**
     * The first page for [filter]. What shows stays until the answer, which ends every loader (the chip's, the search
     * field's, the pull's). A failure keeps the list with a banner; with nothing to show yet, the error screen.
     */
    fun load(filter: ExploreFilter) {
        stop()
        this.filter = filter
        // A retry from the error screen leaves it as it is until the answer; failing again also says why in the banner.
        val isRetry = state.value.feed.loadError != null
        loading = scope.launch {
            val result = socialRepository.explore(filter, cursor = null)
            val failure = (result as? AppResult.Error)?.error?.toUiText(Res.string.social_error_load_explore)
            val isEmpty = state.value.feed.items.isEmpty()
            if (result is AppResult.Success) cursor = result.data.nextCursor
            state.update {
                it.copy(
                    feed = FeedState(
                        items = if (result is AppResult.Success) result.data.items.toImmutableList() else it.feed.items,
                        hasLoaded = true,
                        loadError = failure?.takeIf { isEmpty },
                    ),
                    filters = it.filters.copy(loadingChip = null),
                    search = it.search.copy(isLoading = false),
                )
            }
            if (failure != null && (!isEmpty || isRetry)) showMessage(failure)
        }
    }

    /** Nothing more for the current filter: a load on its way stops, and so does loading more. */
    fun stop() {
        loading?.cancel()
        loadingMore?.cancel()
        cursor = null
    }

    /** The next page; one request at a time, and none while the first page is loading. Ids already shown are dropped. */
    fun loadMore() {
        if (loadingMore?.isActive == true || loading?.isActive == true) return
        val filter = filter ?: return
        val cursor = cursor ?: return
        loadingMore = scope.launch {
            val result = socialRepository.explore(filter, cursor)
            if (result !is AppResult.Success) return@launch
            this@ExploreFeed.cursor = result.data.nextCursor
            state.update { explore ->
                val known = explore.feed.items.map { it.key }.toSet()
                explore.copy(feed = explore.feed.copy(items = (explore.feed.items + result.data.items.filterNot { it.key in known }).toImmutableList()))
            }
        }
    }

    /** Each item changed or, for null, taken out. A change that touches none of them (another screen's trip) leaves the list as it is. */
    fun update(change: (ExploreItem) -> ExploreItem?) = state.update { explore ->
        val items = explore.feed.items.mapNotNull(change)
        if (items == explore.feed.items) explore else explore.copy(feed = explore.feed.copy(items = items.toImmutableList()))
    }
}

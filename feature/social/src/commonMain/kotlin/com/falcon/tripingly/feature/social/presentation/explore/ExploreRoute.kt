package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.AppBottomSheet
import com.falcon.tripingly.core.designsystem.component.AppPullToRefresh
import com.falcon.tripingly.core.designsystem.component.AppTextField
import com.falcon.tripingly.core.designsystem.component.AppTextFieldStyle
import com.falcon.tripingly.core.designsystem.component.BloomState
import com.falcon.tripingly.core.designsystem.component.EmptyState
import com.falcon.tripingly.core.designsystem.component.Illustration
import com.falcon.tripingly.core.designsystem.component.LoadStateContent
import com.falcon.tripingly.core.designsystem.component.OsmAttribution
import com.falcon.tripingly.core.designsystem.component.ReportSheet
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.rememberBloomState
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.ui.ObserveAsEvents
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_explore_empty
import com.falcon.tripingly.feature.social.generated.resources.social_explore_empty_hint
import com.falcon.tripingly.feature.social.generated.resources.social_search_hint
import com.falcon.tripingly.feature.social.generated.resources.social_search_none
import com.falcon.tripingly.feature.social.presentation.component.ExplorePreviewStates
import com.falcon.tripingly.feature.social.presentation.component.LoadMoreAtEnd
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Action
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Event
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.State
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The Explore tab (One Explore, Shahin 2026-12-03): trips and spots in one list under the filter chips. A trip opens its
 * map ([onOpenTrip]), a spot its own map ([onOpenSpot]), a person their profile ([onOpenProfile]); the people tip's
 * Search people opens the tab's search field in the shell's top bar ([onOpenSearch]).
 */
@Composable
fun ExploreRoute(
    onOpenTrip: (tripId: String) -> Unit,
    onOpenProfile: (username: String) -> Unit,
    onOpenSpot: (placeId: String) -> Unit,
    onOpenSearch: () -> Unit,
    /** The tab shell's pager has settled on this tab: only then does the list load (Shahin, 2026-12-02). */
    isShown: Boolean,
    /** The tab shell's floating top and bottom bars, which the list scrolls behind. */
    barsPadding: PaddingValues = PaddingValues(),
    viewModel: ExploreViewModel = koinViewModel(),
    whereViewModel: WhereViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(isShown) { viewModel.onAction(Action.Shown(isShown)) }
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is Event.OpenTrip -> onOpenTrip(event.tripId)
            is Event.OpenSpot -> onOpenSpot(event.placeId)
            is Event.OpenProfile -> onOpenProfile(event.username)
            Event.OpenSearch -> onOpenSearch()
        }
    }
    val location = rememberNearMeCheck(isNearMe = state.filters.where == Where.NearMe) { need -> viewModel.onAction(Action.LocationChecked(need)) }

    ExploreScreen(
        state = state,
        onAction = viewModel::onAction,
        onOpenProfile = onOpenProfile,
        onFixLocation = location::fix,
        barsPadding = barsPadding,
        gridState = viewModel.grid,
    )

    ReportSheet(
        target = state.report?.target,
        details = state.report?.details,
        onReport = { reason -> viewModel.onAction(Action.SendReport(reason)) },
        onDismiss = { viewModel.onAction(Action.DismissReport) },
        isSending = state.report?.isSending == true,
        name = state.report?.name,
    )

    // The people sheet keeps its scroll here: a profile opened from it covers the tab, the sheet slides away, and on the way
    // back it comes up again where it was (AppBottomSheet hides while its screen isn't on top). Nothing to type in it: it
    // doesn't rise over the search field's keyboard going away (Shahin, 2026-12-01).
    val sheetList = rememberLazyListState()
    AppBottomSheet(value = state.search.people.takeIf { state.isPeopleSheetOpen }, onDismiss = { viewModel.onAction(Action.ClosePeople) }, followsKeyboard = false) { people, close ->
        PeopleSheet(people, sheetList, onAction = viewModel::onAction, onOpenProfile = onOpenProfile, onClose = close)
    }

    val where by whereViewModel.uiState.collectAsStateWithLifecycle()
    AppBottomSheet(
        value = where.takeIf { state.isWhereSheetOpen },
        onDismiss = {
            whereViewModel.onAction(WhereViewModel.Action.Closed)
            viewModel.onAction(Action.CloseWhere)
        },
    ) { sheet, close ->
        WhereSheet(
            state = sheet,
            queryField = whereViewModel.queryField,
            onQueryChange = { whereViewModel.onAction(WhereViewModel.Action.QueryChanged(it)) },
            onPick = { picked ->
                whereViewModel.onAction(if (picked is Where.Place) WhereViewModel.Action.Picked(picked.place) else WhereViewModel.Action.Closed)
                viewModel.onAction(Action.WherePicked(picked))
            },
            onClose = close,
        )
    }
}

/** The Explore tab's part of the shell's top bar: the search, sent with the filters, on the tab's own view model. */
@Composable
fun ExploreSearchField(onClose: () -> Unit, modifier: Modifier = Modifier, viewModel: ExploreViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Only this flag recomposes the field: its icon spins from the first key until the list's answer.
    val isLoading by remember { derivedStateOf { state.search.isLoading } }
    AppTextField(
        isLoading = isLoading,
        state = viewModel.queryField,
        placeholder = stringResource(Res.string.social_search_hint),
        onTextChange = { viewModel.onAction(Action.QueryChanged(it)) },
        onClose = onClose,
        modifier = modifier.fillMaxWidth(),
        style = AppTextFieldStyle.Search,
    )
}

/**
 * The list under the bars with the filter chips on a row of their own after the tip and the people a search found; once
 * scrolled up to the top bar a pinned copy of them stays under it while the list goes on behind ([chipsRow], Shahin
 * 2026-12-05). The skeleton has the same rows above its own; the screens without the list (the error screen, and while
 * Near me has no location the Allow location screen, whose buttons fix it with [onFixLocation] or open the Where sheet)
 * keep the chips under the bar and start under them.
 */
@Composable
internal fun ExploreScreen(
    state: State,
    onAction: (Action) -> Unit,
    onOpenProfile: (String) -> Unit,
    onFixLocation: (LocationNeed) -> Unit,
    modifier: Modifier = Modifier,
    barsPadding: PaddingValues = PaddingValues(),
    gridState: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
) {
    val spacing = MaterialTheme.spacing
    val chipsTop = barsPadding.calculateTopPadding()
    val bottom = barsPadding.calculateBottomPadding()
    val listPadding = screenContentPadding(PaddingValues(top = chipsTop, bottom = bottom))
    val fixedPadding = screenContentPadding(PaddingValues(top = chipsTop + spacing.small + FilterChipHeight, bottom = bottom))
    // Where the list's first row starts: the pinned chips' place.
    val pinTop = listPadding.calculateTopPadding()
    val direction = LocalLayoutDirection.current
    val sides = PaddingValues(start = listPadding.calculateStartPadding(direction), end = listPadding.calculateEndPadding(direction))
    val search = state.search
    val people = search.people.takeIf { search.isSearching && it.hasLoaded }
    // Unknown until the phone's saved answer is read: then it shows at once, and blooms only on later changes.
    val tipBloom = key(state.isPeopleTipShown == null) { rememberBloomState(!search.isSearching && state.isPeopleTipShown == true) }
    val skeletonGrid = rememberLazyStaggeredGridState()
    ShowFromTopOnNewRows(
        grids = listOf(gridState, skeletonGrid),
        isTipShown = tipBloom.isShown,
        peopleShown = people?.people?.take(TOP_PEOPLE)?.size ?: 0,
        isSearchLoading = search.isLoading,
    )
    // One scroll for the list's chips and the pinned ones, so they always match. Only the filters, so other changes keep it.
    val chipScroll = rememberScrollState()
    val filters = state.filters
    val chips = @Composable { chipsModifier: Modifier ->
        ExploreFilters(filters = filters, onAction = onAction, sides = sides, modifier = chipsModifier, scroll = chipScroll)
    }
    val pinTopPx = with(LocalDensity.current) { pinTop.roundToPx() }
    val isPinned by remember(gridState, pinTopPx) { derivedStateOf { gridState.chipsPinned(pinTopPx) } }
    ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.DismissMessage) }, isError = state.message !is UiText.Note)
    Box(modifier.fillMaxSize()) {
        val need = state.locationNeed
        if (need != null) {
            AllowLocation(need, onFix = { onFixLocation(need) }, onPickPlace = { onAction(Action.OpenWhere) }, contentPadding = fixedPadding)
            chips(Modifier.stickyChips(null, top = pinTop, shadowRoom = spacing.small))
        } else {
            // Around everything, so the error and empty screens pull too, like Try again (Shahin, 2026-11-23).
            AppPullToRefresh(isRefreshing = state.feed.isRefreshing, onRefresh = { onAction(Action.Refresh) }, contentPadding = listPadding) {
                LoadStateContent(
                    isLoading = !state.feed.hasLoaded,
                    errorMessage = state.feed.loadError?.asString(),
                    onRetry = { onAction(Action.Refresh) },
                    contentPadding = fixedPadding,
                    loading = {
                        ExploreSkeleton(listPadding, skeletonGrid) {
                            peopleTip(tipBloom, onAction = {})
                            chipsRow()
                        }
                    },
                ) {
                    ExploreList(state.feed, search.isSearching, search.isLoading, people, state.isOsmCreditShown, gridState, tipBloom, onAction, onOpenProfile, listPadding) {
                        chipsRow(sides, spacing.small, isPinned = { isPinned }, chips = chips)
                    }
                }
                // In the pulled page, so the chips come down with it. The list's own row holds them until it's pinned.
                when {
                    state.feed.loadError != null -> chips(Modifier.stickyChips(null, top = pinTop, shadowRoom = spacing.small))
                    !state.feed.hasLoaded -> chips(Modifier.stickyChips(skeletonGrid, top = pinTop, shadowRoom = spacing.small))
                    // A vertical drag on the pinned row, on a chip or the free room beside it (landscape), scrolls the list
                    // under it; a sideways one scrolls the chips (Shahin 2026-12-05).
                    isPinned -> chips(
                        Modifier.stickyChips(null, top = pinTop, shadowRoom = spacing.small)
                            .scrollable(gridState, Orientation.Vertical, reverseDirection = true),
                    )
                }
            }
        }
    }
}

/**
 * Keeps new rows above the chips in sight (Shahin 2026-12-05): a lazy grid keeps the first row it shows in place when rows
 * come above it, and at the top that's the chips' row, so the tip or the people a search found would open out of sight
 * under the bar. So when the tip comes ([isTipShown]), more people cards come ([peopleShown]) or a search's answer comes
 * ([isSearchLoading] ending), the [grids] show from their first row on that same layout. No scroll math; never while
 * typing, nor on a return to the tab.
 */
@Composable
private fun ShowFromTopOnNewRows(grids: List<LazyStaggeredGridState>, isTipShown: Boolean, peopleShown: Int, isSearchLoading: Boolean) {
    val last = remember { LastTop(isTipShown, peopleShown, isSearchLoading) }
    SideEffect {
        val isNewRow = (isTipShown && !last.isTipShown) || peopleShown > last.peopleShown
        if (isNewRow || (last.isSearchLoading && !isSearchLoading)) grids.forEach { it.requestScrollToItem(0) }
        last.isTipShown = isTipShown
        last.peopleShown = peopleShown
        last.isSearchLoading = isSearchLoading
    }
}

/** What [ShowFromTopOnNewRows] saw last. */
private class LastTop(var isTipShown: Boolean, var peopleShown: Int, var isSearchLoading: Boolean)

/**
 * Until dismissed the people tip on top ([tipBloom]); while searching, the best [people] a search found; then the filter
 * chips' row ([filtersRow]), the trips and spots in rows ([arrange]), and the OpenStreetMap credit under a list with
 * spots. Every item animates in, out and to its new place. It takes only what it draws, so a menu, a chip's loader, a
 * banner, a report or a typed key ([isSearching] and [isSearchLoading] only, not the query) doesn't recompose it.
 */
@Composable
private fun ExploreList(
    feed: FeedState,
    isSearching: Boolean,
    isSearchLoading: Boolean,
    people: PeopleState?,
    isOsmCreditShown: Boolean,
    gridState: LazyStaggeredGridState,
    tipBloom: BloomState,
    onAction: (Action) -> Unit,
    onOpenProfile: (String) -> Unit,
    contentPadding: PaddingValues,
    filtersRow: LazyStaggeredGridScope.() -> Unit,
) {
    LoadMoreAtEnd(gridState) { onAction(Action.LoadMore) }
    ExploreGrid(contentPadding, gridState, Modifier.glassSource()) { lanes, sizes ->
        peopleTip(tipBloom, onAction)
        topPeople(people, lanes, onAction, onOpenProfile)
        filtersRow()
        if (feed.items.isEmpty() && !isSearchLoading) {
            when {
                !isSearching -> fullLine("empty") {
                    EmptyState(
                        illustration = Illustration.ExploreEmpty,
                        title = stringResource(Res.string.social_explore_empty),
                        message = stringResource(Res.string.social_explore_empty_hint),
                        modifier = Modifier.fillMaxWidth().animateItem(),
                    )
                }
                people?.people.isNullOrEmpty() -> fullLine("none") {
                    EmptyState(illustration = Illustration.SearchEmpty, title = stringResource(Res.string.social_search_none), modifier = Modifier.fillMaxWidth().animateItem())
                }
            }
        }
        items(feed.blocks, key = { it.key }) { block -> FeedBlockRow(block, sizes, onAction, Modifier.animateItem()) }
        if (isOsmCreditShown && feed.items.any { it is ExploreItem.SpotItem }) {
            fullLine("osm") { OsmAttribution(Modifier.animateItem().padding(vertical = MaterialTheme.spacing.small)) }
        }
    }
}

@Preview
@Composable
private fun ExploreScreenPreview(@PreviewParameter(ExplorePreviewStates::class) state: State) {
    TripinglyTheme { ExploreScreen(state = state, onAction = {}, onOpenProfile = {}, onFixLocation = {}) }
}

@Preview
@Composable
private fun ExploreScreenDarkPreview() {
    TripinglyTheme(darkTheme = true) { ExploreScreen(state = ExplorePreviewStates().values.first(), onAction = {}, onOpenProfile = {}, onFixLocation = {}) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun ExploreScreenLandscapePreview() {
    TripinglyTheme { ExploreScreen(state = ExplorePreviewStates().values.first(), onAction = {}, onOpenProfile = {}, onFixLocation = {}) }
}

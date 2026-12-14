package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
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
import com.falcon.tripingly.core.designsystem.component.TabFabAction
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.rememberBloomState
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.ExploreKind
import com.falcon.tripingly.core.ui.ObserveAsEvents
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_explore_empty
import com.falcon.tripingly.feature.social.generated.resources.social_explore_empty_hint
import com.falcon.tripingly.feature.social.generated.resources.social_search_hint
import com.falcon.tripingly.feature.social.generated.resources.social_search_none
import com.falcon.tripingly.feature.social.generated.resources.social_spotlight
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

/**
 * The tab shell's floating button on the Explore tab: Spotlight opens the map of every public spot, new ones too (two
 * worlds, Shahin 2026-12-13). Built as Trips' New trip is: it folds to its icon once the list is scrolled.
 */
@Composable
fun rememberSpotlightFab(onOpenSpotlight: () -> Unit, viewModel: ExploreViewModel = koinViewModel()): TabFabAction {
    val expanded by remember(viewModel) { derivedStateOf { viewModel.grid.firstVisibleItemIndex == 0 } }
    val label = stringResource(Res.string.social_spotlight)
    return TabFabAction(key = "spotlight", label = label, icon = Icons.Outlined.Map, expanded = expanded, onClick = onOpenSpotlight)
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
 * The list under the bars, with the filter chips fixed right under the top bar, drawn over it as the list goes on behind
 * (Shahin 2026-12-07: simple, no sticky row). The list, its skeleton and the screens without it (the error screen, and
 * while Near me has no location the Allow location screen, whose buttons fix it with [onFixLocation] or open the Where
 * sheet) start under the chips. The list keeps its own place as rows come and go: its first row never changes
 * ([topAnchor]), so new rows come in under it, in sight.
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
    // The bar already keeps a small gap under itself, so the chips' own shadow room goes into it: one small gap from the
    // bar to the chips, like from the chips to the list (Shahin 2026-12-07).
    val chipsTop = barsPadding.calculateTopPadding() - spacing.small
    val bottom = barsPadding.calculateBottomPadding()
    // The screens start a gap under the chips. The list one gap less: its
    // first row ([topAnchor]) is followed by its own gap.
    val fixedPadding = screenContentPadding(PaddingValues(top = chipsTop + FilterChipHeight + spacing.small, bottom = bottom))
    val listPadding = screenContentPadding(PaddingValues(top = chipsTop + FilterChipHeight, bottom = bottom))
    val direction = LocalLayoutDirection.current
    val sides = PaddingValues(start = listPadding.calculateStartPadding(direction), end = listPadding.calculateEndPadding(direction))
    val search = state.search
    val people = search.people.takeIf { search.isSearching && it.hasLoaded }
    // Unknown until the phone's saved answer is read: then it shows at once, and blooms only on later changes.
    // Only under All, where people are searched (Shahin 2026-12-07).
    val isTipShown = !search.isSearching && state.isPeopleTipShown == true && state.filters.kind == ExploreKind.All
    val tipBloom = key(state.isPeopleTipShown == null) { rememberBloomState(isTipShown) }
    ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.DismissMessage) }, isError = state.message !is UiText.Note)
    Box(modifier.fillMaxSize()) {
        val need = state.locationNeed
        if (need != null) {
            AllowLocation(need, onFix = { onFixLocation(need) }, onPickPlace = { onAction(Action.OpenWhere) }, contentPadding = fixedPadding, modifier = Modifier.glassSource())
        } else {
            // Around everything, so the error and empty screens pull too, like Try again (Shahin, 2026-11-23).
            AppPullToRefresh(isRefreshing = state.feed.isRefreshing, onRefresh = { onAction(Action.Refresh) }, contentPadding = fixedPadding) {
                // What the floating bars and filters blur: the feed, its skeleton and its error screen alike.
                LoadStateContent(
                    isLoading = !state.feed.hasLoaded,
                    errorMessage = state.feed.loadError?.asString(),
                    onRetry = { onAction(Action.Refresh) },
                    modifier = Modifier.glassSource(),
                    contentPadding = fixedPadding,
                    loading = {
                        ExploreSkeleton(listPadding, rememberLazyStaggeredGridState()) {
                            topAnchor()
                            peopleTip(tipBloom, onAction = {})
                        }
                    },
                ) {
                    ExploreList(state.feed, search.isSearching, search.isLoading, people, state.isOsmCreditShown, gridState, tipBloom, onAction, onOpenProfile, listPadding)
                }
            }
        }
        ExploreFilters(filters = state.filters, onAction = onAction, sides = sides, modifier = Modifier.padding(top = chipsTop))
    }
}

/**
 * The list's first row, always there and a hairline high: a lazy grid keeps its first shown row in place when rows come
 * above it, so with this one first the tip, the people a search found and a search's answer come in under it, in sight,
 * without any scroll call (Shahin 2026-12-07: the list handles its own place).
 */
private fun LazyStaggeredGridScope.topAnchor() = fullLine("top") { Spacer(Modifier.fillMaxWidth().height(Dp.Hairline)) }

/**
 * Until dismissed the people tip on top ([tipBloom]); while searching under All, the best [people] a search found; then
 * the trips and spots in rows ([arrange]), and the OpenStreetMap credit under a list with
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
) {
    LoadMoreAtEnd(gridState) { onAction(Action.LoadMore) }
    ExploreGrid(contentPadding, gridState) { lanes, sizes ->
        topAnchor()
        peopleTip(tipBloom, onAction)
        topPeople(people, lanes, onAction, onOpenProfile)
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

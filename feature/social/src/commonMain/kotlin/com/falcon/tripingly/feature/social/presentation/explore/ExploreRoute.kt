package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.AppBottomSheet
import com.falcon.tripingly.core.designsystem.component.AppPullToRefresh
import com.falcon.tripingly.core.designsystem.component.AppTextField
import com.falcon.tripingly.core.designsystem.component.AppTextFieldStyle
import com.falcon.tripingly.core.designsystem.component.EmptyState
import com.falcon.tripingly.core.designsystem.component.Illustration
import com.falcon.tripingly.core.designsystem.component.LoadStateContent
import com.falcon.tripingly.core.designsystem.component.OsmAttribution
import com.falcon.tripingly.core.designsystem.component.ReportSheet
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.rememberBloomState
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.ui.ObserveAsEvents
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_explore_empty
import com.falcon.tripingly.feature.social.generated.resources.social_explore_empty_hint
import com.falcon.tripingly.feature.social.generated.resources.social_people
import com.falcon.tripingly.feature.social.generated.resources.social_search_hint
import com.falcon.tripingly.feature.social.generated.resources.social_search_none
import com.falcon.tripingly.feature.social.presentation.component.ExplorePreviewStates
import com.falcon.tripingly.feature.social.presentation.component.LoadMoreAtEnd
import com.falcon.tripingly.feature.social.presentation.component.placeholderNearbyPlaces
import com.falcon.tripingly.feature.social.presentation.component.placeholderTrips
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Action
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Event
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.LocationNeed
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.PeopleState
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.State
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Where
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
    val location = rememberNearMeCheck(isNearMe = state.where == Where.NearMe) { need -> viewModel.onAction(Action.LocationChecked(need)) }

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
 * The filter chips, fixed under the top bar, over the list (or, while Near me has no location, the Allow location
 * screen, whose buttons fix it with [onFixLocation] or open the Where sheet). The list starts under the chips and scrolls
 * behind them and the bars.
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
    val contentPadding = screenContentPadding(PaddingValues(top = chipsTop + spacing.small + FilterChipHeight, bottom = barsPadding.calculateBottomPadding()))
    val direction = LocalLayoutDirection.current
    ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.DismissMessage) }, isError = state.message !is UiText.Note)
    Box(modifier.fillMaxSize()) {
        val need = state.locationNeed
        if (need != null) {
            AllowLocation(need, onFix = { onFixLocation(need) }, onPickPlace = { onAction(Action.OpenWhere) }, contentPadding = contentPadding)
        } else {
            // Around everything, so the error and empty screens pull too, like Try again (Shahin, 2026-11-23).
            AppPullToRefresh(isRefreshing = state.isRefreshing, onRefresh = { onAction(Action.Refresh) }, contentPadding = contentPadding) {
                LoadStateContent(
                    isLoading = !state.hasLoaded,
                    errorMessage = state.loadError?.asString(),
                    onRetry = { onAction(Action.Refresh) },
                    contentPadding = contentPadding,
                    loading = { ExploreSkeleton(contentPadding) },
                ) {
                    ExploreList(state, gridState, onAction, onOpenProfile, contentPadding)
                }
            }
        }
        ExploreFilters(
            state = state,
            onAction = onAction,
            sides = PaddingValues(start = contentPadding.calculateStartPadding(direction), end = contentPadding.calculateEndPadding(direction)),
            modifier = Modifier.padding(top = chipsTop),
        )
    }
}

/**
 * Until dismissed the people tip on top; while searching, the best people a search found; then the trips and spots in
 * rows ([arrange]), and the OpenStreetMap credit under a list with spots. Every item animates in, out and to its new place.
 */
@Composable
private fun ExploreList(state: State, gridState: LazyStaggeredGridState, onAction: (Action) -> Unit, onOpenProfile: (String) -> Unit, contentPadding: PaddingValues) {
    LoadMoreAtEnd(gridState) { onAction(Action.LoadMore) }
    val blocks = remember(state.items) { arrange(state.items) }
    val search = state.search
    val people = search.people.takeIf { search.isSearching && it.hasLoaded }
    val tipBloom = rememberBloomState(!search.isSearching && state.isPeopleTipShown)
    ExploreGrid(contentPadding, gridState, Modifier.glassSource()) { lanes, sizes ->
        peopleTip(tipBloom, onAction)
        topPeople(people, lanes, onAction, onOpenProfile)
        if (state.items.isEmpty() && !search.isLoading) {
            when {
                !search.isSearching -> fullLine("empty") {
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
        items(blocks, key = { it.key }) { block -> FeedBlockRow(block, sizes, onAction, Modifier.animateItem()) }
        if (state.isOsmCreditShown && state.items.any { it is ExploreItem.SpotItem }) {
            fullLine("osm") { OsmAttribution(Modifier.animateItem().padding(vertical = MaterialTheme.spacing.small)) }
        }
    }
}

/**
 * The list's grid: one lane on a phone, a lane more for each [LaneWidth] a wide screen (landscape) has room for, each row
 * going to the shorter lane (Shahin, 2026-12-03).
 */
@Composable
private fun ExploreGrid(
    contentPadding: PaddingValues,
    gridState: LazyStaggeredGridState,
    modifier: Modifier = Modifier,
    userScrollEnabled: Boolean = true,
    content: LazyStaggeredGridScope.(lanes: Int, sizes: BlockSizes) -> Unit,
) {
    val gap = MaterialTheme.spacing.small
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val direction = LocalLayoutDirection.current
        val width = maxWidth - contentPadding.calculateStartPadding(direction) - contentPadding.calculateEndPadding(direction)
        val lanes = (width / LaneWidth).toInt().coerceAtLeast(1)
        val sizes = blockSizes(laneWidth = (width - gap * (lanes - 1)) / lanes)
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(lanes),
            state = gridState,
            modifier = modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalItemSpacing = gap,
            horizontalArrangement = Arrangement.spacedBy(gap),
            userScrollEnabled = userScrollEnabled,
        ) {
            content(lanes, sizes)
        }
    }
}

/**
 * One lane's least width. Every phone is one lane upright (at most about 400 dp, less its padding) and two on its side,
 * also an iPhone, whose landscape safe areas leave about 720 dp.
 */
private val LaneWidth: Dp = 300.dp

/** An item across every lane. */
private fun LazyStaggeredGridScope.fullLine(key: String, content: @Composable LazyStaggeredGridItemScope.() -> Unit) =
    item(key = key, span = StaggeredGridItemSpan.FullLine, content = content)

/**
 * Everyone the search found, a page at a time, in the same rows as the top people. A tap opens their profile; the sheet
 * slides away under it and comes back on the way back ([listState] keeps where it was).
 */
@Composable
private fun PeopleSheet(people: PeopleState, listState: LazyListState, onAction: (Action) -> Unit, onOpenProfile: (String) -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        SheetHeader(title = stringResource(Res.string.social_people), onClose = onClose)
        LoadMoreAtEnd(listState) { onAction(Action.LoadMorePeople) }
        LazyColumn(state = listState, modifier = Modifier.verticalFadingEdge(listState), contentPadding = PaddingValues(bottom = MaterialTheme.spacing.large)) {
            items(people.people, key = { it.user.id }) { person ->
                FoundPersonRow(
                    person,
                    isFollowPending = person.user.id in people.pendingFollows,
                    onAction = onAction,
                    inset = MaterialTheme.spacing.large,
                    modifier = Modifier.animateItem().clickable { onOpenProfile(person.user.username) },
                )
            }
        }
    }
}

/** The list's own rows, drawn from placeholders as a [Skeleton], while the first page loads. */
@Composable
private fun ExploreSkeleton(contentPadding: PaddingValues) {
    val blocks = remember { arrange(SkeletonItems) }
    Skeleton(Modifier.fillMaxSize()) {
        ExploreGrid(contentPadding, rememberLazyStaggeredGridState(), userScrollEnabled = false) { _, sizes ->
            items(blocks) { block -> FeedBlockRow(block, sizes, onAction = {}) }
        }
    }
}

/** Two trips, a trip beside two spots, a row of spots and a trip and a spot: each kind of row once. */
private val SkeletonItems: List<ExploreItem> = run {
    val trips = placeholderTrips.map(ExploreItem::TripItem)
    val spots = placeholderNearbyPlaces.map(ExploreItem::SpotItem)
    listOf(trips[0], trips[1], trips[2], spots[0], spots[1], spots[2], spots[3], trips[0], spots[4], trips[1], trips[2], spots[5], spots[6])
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

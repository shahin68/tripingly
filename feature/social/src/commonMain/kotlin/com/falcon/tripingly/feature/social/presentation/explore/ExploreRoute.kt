package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.AppPullToRefresh
import com.falcon.tripingly.core.designsystem.component.EmptyState
import com.falcon.tripingly.core.designsystem.component.Illustration
import com.falcon.tripingly.core.designsystem.component.LoadStateContent
import com.falcon.tripingly.core.designsystem.component.ReportSheet
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.TabFabAction
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.ui.ObserveAsEvents
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_explore_empty
import com.falcon.tripingly.feature.social.generated.resources.social_explore_empty_hint
import com.falcon.tripingly.feature.social.presentation.component.ExplorePreviewStates
import com.falcon.tripingly.feature.social.presentation.component.LoadMoreAtEnd
import com.falcon.tripingly.feature.social.presentation.component.placeholderTrips
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Action
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Event
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.State
import com.falcon.tripingly.feature.social.presentation.nearme.rememberNearMeFab
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** The Explore tab. [bottomBarPadding] is the tab shell's floating bottom bar, which the grid scrolls behind. */
@Composable
fun ExploreRoute(
    onOpenTrip: (tripId: String) -> Unit,
    onOpenProfile: (username: String) -> Unit,
    /** The tab shell's pager has settled on this tab: only then does the list load (Shahin, 2026-12-02). */
    isShown: Boolean,
    /** The tab shell's floating top and bottom bars, which the grid scrolls behind. */
    barsPadding: PaddingValues = PaddingValues(),
    viewModel: ExploreViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(isShown) { viewModel.onAction(Action.Shown(isShown)) }
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is Event.OpenTrip -> onOpenTrip(event.tripId)
            is Event.OpenProfile -> onOpenProfile(event.username)
        }
    }

    ExploreScreen(state = state, onAction = viewModel::onAction, barsPadding = barsPadding, gridState = viewModel.grid)

    ReportSheet(
        target = state.report?.target,
        details = state.report?.details,
        onReport = { reason -> viewModel.onAction(Action.SendReport(reason)) },
        onDismiss = { viewModel.onAction(Action.DismissReport) },
        isSending = state.report?.isSending == true,
        name = state.report?.name,
    )
}

/** The Explore grid; the tab shell draws the shared bars (with [ExplorePeriodAction]) over it. */
@Composable
internal fun ExploreScreen(
    state: State,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    barsPadding: PaddingValues = PaddingValues(),
    gridState: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
) {
    val contentPadding = screenContentPadding(barsPadding)
    ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.DismissMessage) }, isError = state.message !is UiText.Note)
    // Around everything, so the error and empty screens pull too, like Try again (Shahin, 2026-11-23).
    AppPullToRefresh(isRefreshing = state.isRefreshing, onRefresh = { onAction(Action.Refresh) }, contentPadding = contentPadding, modifier = modifier) {
        LoadStateContent(
            isLoading = !state.hasLoaded,
            errorMessage = state.loadError?.asString(),
            onRetry = { onAction(Action.Refresh) },
            contentPadding = contentPadding,
            loading = { ExploreSkeleton(contentPadding) },
        ) {
            ExploreGrid(state, gridState, onAction, contentPadding)
        }
    }
}

/** The Explore tab's part of the shell's top bar: the period menu, on the tab's own view model; none until there are periods. */
@Composable
fun ExplorePeriodAction(viewModel: ExploreViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    state.pickedPeriod?.let { ExplorePeriodMenu(state.periods, it, viewModel::onAction) }
}

/** The tab shell's floating button on the Explore tab: Near me, folded to its icon once the grid is scrolled. */
@Composable
fun rememberExploreFab(viewModel: ExploreViewModel = koinViewModel()): TabFabAction {
    val expanded by remember(viewModel) { derivedStateOf { viewModel.grid.firstVisibleItemIndex == 0 } }
    return rememberNearMeFab(expanded)
}

@Composable
private fun ExploreGrid(state: State, gridState: LazyStaggeredGridState, onAction: (Action) -> Unit, contentPadding: PaddingValues) {
    LoadMoreAtEnd(gridState) { onAction(Action.LoadMore) }
    if (state.trips.isEmpty()) {
        EmptyExplore(contentPadding)
        return
    }
    // Staggered: each card is as tall as its name (up to three lines), so no card stretches (Shahin, 2026-12-02).
    val gridGap = MaterialTheme.spacing.small
    LazyVerticalStaggeredGrid(
        state = gridState,
        columns = StaggeredGridCells.Adaptive(GridCellMinWidth),
        modifier = Modifier.fillMaxSize().glassSource(),
        contentPadding = contentPadding,
        verticalItemSpacing = gridGap,
        horizontalArrangement = Arrangement.spacedBy(gridGap),
    ) {
        items(state.trips, key = { it.trip.id }) { trip ->
            ExploreTripCard(
                trip = trip,
                onOpen = { onAction(Action.TripClick(trip)) },
                onOpenOwner = { onAction(Action.OwnerClick(trip.trip.owner)) },
                onLike = { onAction(Action.LikeTrip(trip)) },
                onToggleSave = { onAction(Action.ToggleSaveTrip(trip)) },
                onAskToJoin = { onAction(Action.AskToJoin(trip)) },
                onReport = { onAction(Action.ReportTrip(trip)) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

/** No trips for these filters: the picture and a hint in the middle (Shahin, 2026-11-23); a list, so pull-to-refresh still works. */
@Composable
private fun EmptyExplore(contentPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            EmptyState(
                illustration = Illustration.ExploreEmpty,
                title = stringResource(Res.string.social_explore_empty),
                message = stringResource(Res.string.social_explore_empty_hint),
                modifier = Modifier.fillParentMaxSize(),
            )
        }
    }
}

/** The grid's own cards, drawn from placeholders as a [Skeleton], while the first page loads. */
@Composable
private fun ExploreSkeleton(contentPadding: PaddingValues) {
    val gridGap = MaterialTheme.spacing.small
    Skeleton {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(GridCellMinWidth),
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalItemSpacing = gridGap,
            horizontalArrangement = Arrangement.spacedBy(gridGap),
            userScrollEnabled = false,
        ) {
            items(placeholderTrips + placeholderTrips) { ExploreTripCard(it, {}, {}, {}, {}, {}, {}) }
        }
    }
}

private val GridCellMinWidth = 150.dp

@Preview
@Composable
private fun ExploreScreenPreview(@PreviewParameter(ExplorePreviewStates::class) state: State) {
    TripinglyTheme { ExploreScreen(state = state, onAction = {}) }
}

@Preview
@Composable
private fun ExploreScreenDarkPreview() {
    TripinglyTheme(darkTheme = true) { ExploreScreen(state = ExplorePreviewStates().values.first(), onAction = {}) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun ExploreScreenLandscapePreview() {
    TripinglyTheme { ExploreScreen(state = ExplorePreviewStates().values.first(), onAction = {}) }
}

package com.falcon.tripingly.feature.trips.presentation.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.AppPullToRefresh
import com.falcon.tripingly.core.designsystem.component.EmptyState
import com.falcon.tripingly.core.designsystem.component.Illustration
import com.falcon.tripingly.core.designsystem.component.LoadStateContent
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.trips.generated.resources.Res
import com.falcon.tripingly.feature.trips.generated.resources.home_list_empty
import com.falcon.tripingly.feature.trips.generated.resources.home_list_empty_hint
import com.falcon.tripingly.feature.trips.generated.resources.home_list_no_matches
import com.falcon.tripingly.feature.trips.generated.resources.home_list_no_matches_hint
import com.falcon.tripingly.feature.trips.presentation.screen.HomeViewModel.Action
import com.falcon.tripingly.feature.trips.presentation.screen.HomeViewModel.State
import org.jetbrains.compose.resources.stringResource

/**
 * The Trips tab: the trips as a timeline. The tab shell draws the shared top bar (with [TripsSearchField]), the
 * bottom bar and the New trip button ([rememberAddTripFab]) over it; [barsPadding] is their room, which the list scrolls behind.
 */
@Composable
fun HomeScreen(
    state: State,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    barsPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
) {
    val contentPadding = screenContentPadding(barsPadding, extraBottom = FabClearance)
    ShowMessage(
        message = state.message?.asString(),
        onShown = { onAction(Action.DismissMessage) },
        isError = state.message !is UiText.Note,
    )
    // Around everything, so the error and empty screens pull too, like Try again (Shahin, 2026-11-23).
    AppPullToRefresh(
        isRefreshing = state.isRefreshing && state.hasLoaded,
        onRefresh = { onAction(Action.Trips.Refresh) },
        contentPadding = contentPadding,
        modifier = modifier,
    ) {
        // What the floating bars blur: the trips, their skeleton, the empty and the error screen alike.
        LoadStateContent(
            isLoading = !state.hasLoaded,
            errorMessage = state.loadError?.asString(),
            onRetry = { onAction(Action.Trips.Refresh) },
            modifier = Modifier.glassSource(),
            contentPadding = contentPadding,
            loading = { TimelineSkeleton(contentPadding) },
        ) {
            if (state.timeline.isEmpty) {
                // No last trip to keep clear of the Add Trip button: the picture gets that room (Shahin, 2026-11-24).
                EmptyTrips(hasTrips = state.hasTrips, contentPadding = screenContentPadding(barsPadding))
            } else {
                TripTimelineList(state.timeline, onAction, contentPadding, listState)
            }
        }
    }
}

@Composable
private fun TripTimelineList(
    timeline: TripTimeline,
    onAction: (Action) -> Unit,
    contentPadding: PaddingValues,
    listState: LazyListState,
) {
    val today = timeline.today
    LazyColumn(modifier = Modifier.fillMaxSize(), state = listState, contentPadding = contentPadding) {
        // Without a trip on today, a "Today" row stands above what's coming; otherwise those trips carry today's ring.
        if (today != null && timeline.showsTodayRow) item(key = "today") { TodayHeader(today, Modifier.animateItem()) }
        items(timeline.upcoming, key = { it.trip.id }) { entry ->
            TimelineTripItem(
                entry.trip,
                today,
                past = false,
                onAction = onAction,
                modifier = Modifier.animateItem(),
                mark = entry.mark,
                railFromMark = entry.trip.id == timeline.railStartTripId,
            )
        }
        if (timeline.past.isNotEmpty()) {
            item(key = "past") { PastHeader(timeline.past.size, Modifier.animateItem()) }
            items(timeline.past, key = { it.id }) { trip ->
                TimelineTripItem(trip, today, past = true, onAction = onAction, modifier = Modifier.animateItem())
            }
        }
    }
}

/** No trips yet, or none matching the search; a list so pull-to-refresh still works. */
@Composable
private fun EmptyTrips(hasTrips: Boolean, contentPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            EmptyState(
                illustration = if (hasTrips) Illustration.SearchEmpty else Illustration.TripsEmpty,
                title = stringResource(if (hasTrips) Res.string.home_list_no_matches else Res.string.home_list_empty),
                message = stringResource(if (hasTrips) Res.string.home_list_no_matches_hint else Res.string.home_list_empty_hint),
                modifier = Modifier.fillParentMaxSize(),
            )
        }
    }
}

/** Room for the Add Trip button below the last trip. */
private val FabClearance = 72.dp

@Preview
@Composable
private fun HomeScreenPreview(@PreviewParameter(HomeScreenPreviewStates::class) state: State) {
    TripinglyTheme { HomeScreen(state = state, onAction = {}) }
}

@Preview
@Composable
private fun HomeScreenDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        HomeScreen(state = HomeScreenPreviewStates().values.first(), onAction = {})
    }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun HomeScreenLandscapePreview() {
    TripinglyTheme(darkTheme = true) {
        Box { HomeScreen(state = HomeScreenPreviewStates().values.first(), onAction = {}) }
    }
}

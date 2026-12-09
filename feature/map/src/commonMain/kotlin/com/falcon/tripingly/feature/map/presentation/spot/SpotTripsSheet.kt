package com.falcon.tripingly.feature.map.presentation.spot

import com.falcon.tripingly.core.designsystem.component.isMe
import com.falcon.tripingly.core.designsystem.component.nameOrYou
import com.falcon.tripingly.feature.map.generated.resources.map_spot_trip_row_you
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.common.util.DateUtils
import com.falcon.tripingly.core.designsystem.component.LikeButton
import com.falcon.tripingly.core.designsystem.component.LikeCount
import com.falcon.tripingly.core.designsystem.component.MessageBannerHost
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.skeleton
import com.falcon.tripingly.core.designsystem.component.skeletonText
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.trip.Trip
import com.falcon.tripingly.core.model.trip.TripRole
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_spot_trip_row
import com.falcon.tripingly.feature.map.generated.resources.map_spot_trips_empty
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant
import com.falcon.tripingly.feature.map.presentation.map.ui.inTripsText

/** "In N trips" ([count] as the details showed it): the spot's trips, never [tripId] (the trip on screen: "In N other trips"); a tap opens one. */
@Composable
internal fun SpotTripsRoute(
    placeId: String,
    count: Int,
    tripId: String?,
    onOpenTrip: (tripId: String) -> Unit,
    onClose: () -> Unit,
    viewModel: SpotTripsViewModel = koinViewModel(key = "spot-trips:$placeId:$tripId") { parametersOf(placeId, tripId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.onShown() }
    SpotTripsSheet(state, count, other = tripId != null, onOpenTrip, onLike = viewModel::toggleLike, onLoadMore = viewModel::loadMore, onMessageShown = viewModel::onMessageShown, onClose = onClose)
}

@Composable
internal fun SpotTripsSheet(
    state: SpotTripsViewModel.State,
    count: Int,
    other: Boolean,
    onOpenTrip: (tripId: String) -> Unit,
    onLike: (tripId: String) -> Unit,
    onLoadMore: () -> Unit,
    onMessageShown: () -> Unit,
    onClose: () -> Unit,
) {
    ShowMessage(message = state.message?.asString(), onShown = onMessageShown)
    Box {
        Column(Modifier.fillMaxWidth()) {
            SheetHeader(title = inTripsText(count, other), onClose = onClose)
            val trips = state.trips
            when {
                state.loadError != null -> SheetNote(state.loadError.asString())
                trips == null -> Skeleton { Column { PlaceholderTrips.forEach { SpotTripRow(it, onClick = {}, onLike = {}) } } }
                trips.isEmpty() -> SheetNote(stringResource(Res.string.map_spot_trips_empty))
                else -> {
                    // A long list scrolls, its edges fading where more trips wait.
                    val listState = rememberLazyListState()
                    LazyColumn(state = listState, modifier = Modifier.verticalFadingEdge(listState), contentPadding = PaddingValues(bottom = MaterialTheme.spacing.large)) {
                        items(trips, key = { it.trip.id }) { trip ->
                            SpotTripRow(trip, onClick = { onOpenTrip(trip.trip.id) }, onLike = { onLike(trip.trip.id) }, Modifier.animateItem())
                        }
                        // Keyed on the count: a page that still leaves the end on screen asks for the next one.
                        if (state.hasMore) item(key = "more") { LaunchedEffect(trips.size) { onLoadMore() } }
                    }
                }
            }
        }
        MessageBannerHost(Modifier.align(Alignment.TopCenter))
    }
}

/** A line of text instead of the list: no trips, or why they couldn't load. */
@Composable
private fun SheetNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(MaterialTheme.spacing.large))
}

/**
 * A trip: its cover, its name, "@owner · dates" and its heart ([onLike]); my own trip's likes are a grey count to read,
 * not to give, as on its card elsewhere (board 2 of the custom spots canvas).
 */
@Composable
private fun SpotTripRow(item: PublicTrip, onClick: () -> Unit, onLike: () -> Unit, modifier: Modifier = Modifier) {
    val trip = item.trip
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = RowHeight).clickable(onClick = onClick).padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TripCover(trip)
        Column(Modifier.weight(1f)) {
            Text(trip.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.skeletonText())
            val dates = DateUtils.formatShortRange(trip.startDate, trip.endDate)
            Text(
                text = when {
                    trip.owner.isMe() -> if (dates != null) stringResource(Res.string.map_spot_trip_row_you, dates) else trip.owner.nameOrYou()
                    dates != null -> stringResource(Res.string.map_spot_trip_row, trip.owner.username, dates)
                    else -> "@${trip.owner.username}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.skeletonText(),
            )
        }
        if (trip.role != TripRole.VIEWER) {
            LikeCount(item.likeCount, countFirst = true)
        } else {
            LikeButton(liked = item.likedByMe, count = item.likeCount, onToggle = onLike, countFirst = true)
        }
    }
}

/** The trip's cover photo, or its map icon on a soft square without one. */
@Composable
private fun TripCover(trip: Trip) {
    val cover = Modifier.size(CoverSize).skeleton(MaterialTheme.shapes.medium).clip(MaterialTheme.shapes.medium)
    val coverId = trip.coverPhotoId
    val coverUrl = trip.coverThumbUrl
    if (coverId != null && coverUrl != null) {
        PhotoImage(photoId = coverId, url = coverUrl, size = PhotoSize.Thumb, contentDescription = null, modifier = cover)
    } else {
        Box(cover.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Map, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val RowHeight = 56.dp
private val CoverSize = 52.dp

private fun previewTrip(id: String, name: String, owner: String, likes: Int, start: LocalDate?) = PublicTrip(
    trip = Trip(
        id = id,
        name = name,
        startDate = start,
        endDate = start?.plus(2, DateTimeUnit.DAY),
        visibility = TripVisibility.PUBLIC,
        role = TripRole.VIEWER,
        owner = UserSummary("u-$id", owner, owner),
        dayCount = 3,
        markerCount = 8,
        createdAt = Instant.fromEpochSeconds(1_790_000_000),
        updatedAt = Instant.fromEpochSeconds(1_790_000_000),
    ),
    likeCount = likes,
    likedByMe = false,
    saveCount = 0,
)

private val PlaceholderTrips = listOf(previewTrip("p1", "A week in Vienna", "traveller", 12, LocalDate(2026, 10, 12)), previewTrip("p2", "Autumn walks", "explorer", 3, LocalDate(2026, 11, 2)))

private val previewTrips = SpotTripsViewModel.State(
    trips = persistentListOf(
        previewTrip("1", "Vienna in 3 days", "leo", 1_200, LocalDate(2026, 10, 12)),
        previewTrip("2", "Autumn walks", "anna", 340, LocalDate(2026, 11, 2)),
        previewTrip("3", "Canal picnic day, with a name too long to fit on one line", "mia", 88, null),
    ),
)

@Composable
private fun SpotTripsPreviewContent(state: SpotTripsViewModel.State) {
    Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { SpotTripsSheet(state, count = 3, other = false, onOpenTrip = {}, onLike = {}, onLoadMore = {}, onMessageShown = {}, onClose = {}) }
}

@Preview
@Composable
private fun SpotTripsSheetPreview() {
    TripinglyTheme { SpotTripsPreviewContent(previewTrips) }
}

@Preview
@Composable
private fun SpotTripsSheetLoadingDarkPreview() {
    TripinglyTheme(darkTheme = true) { SpotTripsPreviewContent(SpotTripsViewModel.State()) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun SpotTripsSheetLandscapePreview() {
    TripinglyTheme { SpotTripsPreviewContent(previewTrips) }
}

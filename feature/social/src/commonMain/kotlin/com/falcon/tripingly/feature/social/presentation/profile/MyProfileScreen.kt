package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.AppPullToRefresh
import com.falcon.tripingly.core.designsystem.component.LoadStateContent
import com.falcon.tripingly.core.designsystem.component.NewIndicator
import com.falcon.tripingly.core.designsystem.component.SegmentedToggle
import com.falcon.tripingly.core.designsystem.component.SegmentedToggleOption
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.onTopEndCorner
import com.falcon.tripingly.core.designsystem.component.rememberBloomState
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.PeopleList
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_notifications
import com.falcon.tripingly.feature.social.generated.resources.social_profile_no_trips
import com.falcon.tripingly.feature.social.presentation.component.EmptyText
import com.falcon.tripingly.feature.social.presentation.component.LoadMoreAtEnd
import com.falcon.tripingly.feature.social.presentation.component.PublicTripCard
import com.falcon.tripingly.feature.social.presentation.component.placeholderProfile
import com.falcon.tripingly.feature.social.presentation.component.placeholderTrips
import com.falcon.tripingly.feature.social.presentation.component.previewTrip
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.Action
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.State
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MyProfileScreen(
    state: State,
    segment: ProfileSegment,
    spots: ProfileSpotsViewModel.State?,
    photo: MyProfilePhotoViewModel.State,
    photos: ProfilePhotosViewModel.State? = null,
    onPhotosAction: (ProfilePhotosViewModel.Action) -> Unit = {},
    onAction: (Action) -> Unit,
    onChoosePhoto: () -> Unit,
    onPhotoAction: (MyProfilePhotoViewModel.Action) -> Unit,
    onSegment: (ProfileSegment) -> Unit,
    onSpotsAction: (ProfileSpotsViewModel.Action) -> Unit,
    onOpenList: (PeopleList) -> Unit,
    onOpenSpot: (placeId: String) -> Unit,
    onOpenAppeal: (placeId: String, name: String, reason: String?) -> Unit = { _, _, _ -> },
    barsPadding: PaddingValues = PaddingValues(),
    onOpenNotifications: () -> Unit = {},
    hasUnseenNotifications: Boolean = false,
) {
    val contentPadding = screenContentPadding(barsPadding)
    val message = state.message ?: spots?.message ?: photos?.message ?: photo.message
    ShowMessage(
        message = message?.asString(),
        onShown = {
            when (message) {
                state.message -> onAction(Action.DismissMessage)
                photo.message -> onPhotoAction(MyProfilePhotoViewModel.Action.DismissMessage)
                photos?.message -> onPhotosAction(ProfilePhotosViewModel.Action.DismissMessage)
                else -> onSpotsAction(ProfileSpotsViewModel.Action.DismissMessage)
            }
        },
        isError = message !is UiText.Note,
    )
    // Around everything, so the error screen pulls too, like Try again (Shahin, 2026-11-23); its spinner shows for a
    // reload of a profile or an error already on screen, not the first load's skeleton.
    AppPullToRefresh(
        isRefreshing = state.isLoading && (state.profile != null || state.loadError != null),
        onRefresh = {
            onAction(Action.Retry)
            if (segment == ProfileSegment.Spots) onSpotsAction(ProfileSpotsViewModel.Action.Reload)
            if (segment == ProfileSegment.Photos) onPhotosAction(ProfilePhotosViewModel.Action.Reload)
        },
        contentPadding = contentPadding,
    ) {
        LoadStateContent(
            isLoading = state.profile == null && state.isLoading,
            errorMessage = state.loadError?.asString(),
            onRetry = { onAction(Action.Retry) },
            contentPadding = contentPadding,
            loading = { MyProfileSkeleton(segment, contentPadding) },
        ) {
            val listState = rememberLazyListState()
            val noteBloom = rememberBloomState(spots?.isNoteShown == true)
            LoadMoreAtEnd(listState) {
                when (segment) {
                    ProfileSegment.Trips -> onAction(Action.Trips.LoadMore)
                    ProfileSegment.Spots -> onSpotsAction(ProfileSpotsViewModel.Action.LoadMore)
                    ProfileSegment.Photos -> onPhotosAction(ProfilePhotosViewModel.Action.LoadMore)
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().glassSource(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
                state.profile?.let {
                    item(key = "header") {
                        MyProfileHeader(
                            profile = it,
                            photo = photo,
                            onChoosePhoto = onChoosePhoto,
                            onRemovePhoto = { onPhotoAction(MyProfilePhotoViewModel.Action.Remove) },
                            onOpenList = onOpenList,
                            modifier = Modifier.animateItem(),
                        ) {
                            NotificationsButton(hasBadge = hasUnseenNotifications, onClick = onOpenNotifications)
                        }
                    }
                    item(key = "segments") { ProfileSegments(segment, onSegment, Modifier.animateItem()) }
                }
                when (segment) {
                    ProfileSegment.Trips -> tripItems(state, onAction)
                    ProfileSegment.Spots -> spotItems(
                        state = spots,
                        isMine = true,
                        onOpen = { onOpenSpot(it.place.id) },
                        onAppeal = { onOpenAppeal(it.place.id, it.place.name, it.mySpot?.hiddenReason) },
                        onReload = { onSpotsAction(ProfileSpotsViewModel.Action.Reload) },
                        noteBloom = noteBloom,
                        onDismissNote = { onSpotsAction(ProfileSpotsViewModel.Action.DismissNote) },
                    )
                    ProfileSegment.Photos -> photoItems(photos, onPhotosAction)
                }
            }
        }
    }
}

/** Trips | Spots | Photos, without counts; the same on my profile, someone else's and while loading (Shahin, 2026-11-30). */
@Composable
internal fun ProfileSegments(segment: ProfileSegment, onSegment: (ProfileSegment) -> Unit, modifier: Modifier = Modifier) {
    SegmentedToggle(modifier.fillMaxWidth()) {
        ProfileSegment.entries.forEach { entry ->
            SegmentedToggleOption(label = stringResource(entry.label), selected = entry == segment, onClick = { onSegment(entry) })
        }
    }
}

/** Opens the notification center; a red dot while something new waits there. */
@Composable
private fun NotificationsButton(hasBadge: Boolean, onClick: () -> Unit) {
    Box {
        FilledTonalIconButton(onClick = onClick) {
            Icon(Icons.Outlined.Notifications, contentDescription = stringResource(Res.string.social_notifications))
        }
        // On the button's round edge, ringed in the profile card's colour.
        if (hasBadge) {
            NewIndicator(
                Modifier.align(Alignment.TopEnd).onTopEndCorner(cornerRadius = BellSize / 2, inset = (TouchSize - BellSize) / 2),
                strokeColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            )
        }
    }
}

/** The tab while my profile loads: my header, the segments and my trips or spots, drawn from placeholders as a [Skeleton]. */
@Composable
private fun MyProfileSkeleton(segment: ProfileSegment, contentPadding: PaddingValues) {
    Skeleton(Modifier.fillMaxSize()) {
        // Runs on under the bottom bar like the real list (edge to edge), instead of stopping at it.
        Column(Modifier.wrapContentHeight(Alignment.Top, unbounded = true).padding(contentPadding), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            MyProfileHeader(placeholderProfile, MyProfilePhotoViewModel.State(), onChoosePhoto = {}, onRemovePhoto = {}, onOpenList = {}) {
                NotificationsButton(hasBadge = false, onClick = {})
            }
            ProfileSegments(segment, onSegment = {})
            when (segment) {
                ProfileSegment.Trips ->
                    placeholderTrips.forEach { PublicTripCard(trip = it, onOpen = {}, onLike = {}, onToggleSave = {}, onAskToJoin = {}, onReport = {}) }
                ProfileSegment.Spots -> placeholderSpots.forEach { SpotRow(it, onClick = {}, onAppeal = {}) }
                ProfileSegment.Photos -> PhotoSkeletonRows()
            }
        }
    }
}

private fun LazyListScope.tripItems(state: State, onAction: (Action) -> Unit) {
    if (state.trips.isEmpty()) {
        item(key = "trips-empty") { EmptyText(stringResource(Res.string.social_profile_no_trips), Modifier.animateItem()) }
    }
    items(state.trips, key = { it.trip.id }) { trip ->
        PublicTripCard(
            trip = trip,
            onOpen = { onAction(Action.Trips.Click(trip)) },
            onLike = { onAction(Action.Trips.Like(trip)) },
            onToggleSave = { onAction(Action.Trips.ToggleSave(trip)) },
            onAskToJoin = { onAction(Action.Trips.AskToJoin(trip)) },
            onReport = { onAction(Action.Trips.Report(trip)) },
            modifier = Modifier.animateItem(),
            isOnMyProfile = true,
        )
    }
}

@Composable
private fun MyProfilePreview(segment: ProfileSegment, darkTheme: Boolean = false, hasUnseenNotifications: Boolean = false) {
    TripinglyTheme(darkTheme = darkTheme) {
        MyProfileScreen(
            state = State(isMe = true, profile = previewProfile, trips = persistentListOf(previewTrip), isLoading = false),
            segment = segment,
            spots = ProfileSpotsViewModel.State(spots = previewSpots.toImmutableList(), hasLoaded = true, isNoteShown = true),
            photo = MyProfilePhotoViewModel.State(),
            photos = ProfilePhotosViewModel.State(isMine = true, photos = previewProfilePhotos, hasLoaded = true),
            onAction = {}, onChoosePhoto = {}, onPhotoAction = {}, onSegment = {}, onSpotsAction = {}, onOpenList = {}, onOpenSpot = {},
            hasUnseenNotifications = hasUnseenNotifications,
        )
    }
}

@Preview
@Composable
private fun MyProfileTripsPreview() = MyProfilePreview(ProfileSegment.Trips, hasUnseenNotifications = true)

@Preview
@Composable
private fun MyProfileSpotsDarkPreview() = MyProfilePreview(ProfileSegment.Spots, darkTheme = true)

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun MyProfileSpotsLandscapePreview() = MyProfilePreview(ProfileSegment.Spots)

@Preview
@Composable
private fun MyProfilePhotosPreview() = MyProfilePreview(ProfileSegment.Photos)

@Preview
@Composable
private fun MyProfilePhotosDarkPreview() = MyProfilePreview(ProfileSegment.Photos, darkTheme = true)

/** The bell's circle (Material's icon button) and its touch box. */
private val BellSize = 40.dp
private val TouchSize = 48.dp

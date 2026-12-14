package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.falcon.tripingly.core.designsystem.component.AppDialog
import com.falcon.tripingly.core.designsystem.component.AppDropdownMenu
import com.falcon.tripingly.core.designsystem.component.AppPullToRefresh
import com.falcon.tripingly.core.designsystem.component.BackAction
import com.falcon.tripingly.core.designsystem.component.DropdownAction
import com.falcon.tripingly.core.designsystem.component.ErrorScreen
import com.falcon.tripingly.core.designsystem.component.FloatingTopBar
import com.falcon.tripingly.core.designsystem.component.Illustration
import com.falcon.tripingly.core.designsystem.component.LoadStateContent
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.Profile
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_block
import com.falcon.tripingly.feature.social.generated.resources.social_block_confirm
import com.falcon.tripingly.feature.social.generated.resources.social_block_message
import com.falcon.tripingly.feature.social.generated.resources.social_block_title
import com.falcon.tripingly.feature.social.generated.resources.social_more
import com.falcon.tripingly.feature.social.generated.resources.social_profile_no_trips
import com.falcon.tripingly.feature.social.generated.resources.social_profile_not_found
import com.falcon.tripingly.feature.social.generated.resources.social_profile_not_found_title
import com.falcon.tripingly.feature.social.generated.resources.social_report_user
import com.falcon.tripingly.feature.social.presentation.component.EmptyText
import com.falcon.tripingly.feature.social.presentation.component.LoadMoreAtEnd
import com.falcon.tripingly.feature.social.presentation.component.PublicTripCard
import com.falcon.tripingly.feature.social.presentation.component.placeholderProfile
import com.falcon.tripingly.feature.social.presentation.component.placeholderTrips
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.Action
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.State
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Someone else's profile: a floating header with back and ⋮ (report, block), then them, and their public trips, their
 * spots on the map or their photos in public albums (Trips | Spots | Photos); a spot opens its own map ([onOpenSpot]).
 */
@Composable
internal fun PersonProfileScreen(
    state: State,
    onAction: (Action) -> Unit,
    onBack: () -> Unit,
    segment: ProfileSegment = ProfileSegment.Trips,
    onSegment: (ProfileSegment) -> Unit = {},
    spots: ProfileSpotsViewModel.State? = null,
    onSpotsAction: (ProfileSpotsViewModel.Action) -> Unit = {},
    onOpenSpot: (placeId: String) -> Unit = {},
    photos: ProfilePhotosViewModel.State? = null,
    onPhotosAction: (ProfilePhotosViewModel.Action) -> Unit = {},
) {
    Scaffold(
        topBar = {
            FloatingTopBar(
                title = state.profile?.user?.let { "@${it.username}" }.orEmpty(),
                navigationIcon = { BackAction(onBack) },
                actions = { if (state.profile != null && !state.isMe) ProfileMenu(onAction) },
            )
        },
    ) { padding ->
        val contentPadding = screenContentPadding(padding)
        val message = state.message ?: spots?.message ?: photos?.message
        ShowMessage(
            message = message?.asString(),
            onShown = {
                when (message) {
                    state.message -> onAction(Action.DismissMessage)
                    photos?.message -> onPhotosAction(ProfilePhotosViewModel.Action.DismissMessage)
                    else -> onSpotsAction(ProfileSpotsViewModel.Action.DismissMessage)
                }
            },
            isError = message !is UiText.Note,
        )
        if (state.isNotFound) {
            ErrorScreen(
                onRetry = null,
                title = stringResource(Res.string.social_profile_not_found_title),
                message = stringResource(Res.string.social_profile_not_found),
                contentPadding = contentPadding,
                illustration = Illustration.ProfileMissing,
                modifier = Modifier.glassSource(),
            )
            return@Scaffold
        }
        // Pulls like my own profile (Shahin, 2026-12-01): around everything, so the error screen pulls too; its spinner
        // shows for a reload, not the first load's skeleton.
        AppPullToRefresh(
            isRefreshing = state.isLoading && (state.profile != null || state.loadError != null),
            onRefresh = {
                onAction(Action.Retry)
                if (segment == ProfileSegment.Spots) onSpotsAction(ProfileSpotsViewModel.Action.Reload)
                if (segment == ProfileSegment.Photos) onPhotosAction(ProfilePhotosViewModel.Action.Reload)
            },
            contentPadding = contentPadding,
        ) {
            // What the floating top bar blurs: the profile, its skeleton and its error screen alike.
            LoadStateContent(
                isLoading = state.profile == null && state.isLoading,
                errorMessage = state.loadError?.asString(),
                onRetry = { onAction(Action.Retry) },
                modifier = Modifier.glassSource(),
                contentPadding = contentPadding,
                // The profile's own layout, drawn from placeholders.
                loading = {
                    Skeleton { PersonProfileContent(placeholderProfile, State(isMe = true, trips = placeholderTrips.toImmutableList()), onAction = {}, contentPadding, segment) }
                },
            ) {
                state.profile?.let { PersonProfileContent(it, state, onAction, contentPadding, segment, onSegment, spots, onSpotsAction, onOpenSpot, photos, onPhotosAction) }
            }
        }
    }
}

@Composable
private fun PersonProfileContent(
    profile: Profile,
    state: State,
    onAction: (Action) -> Unit,
    contentPadding: PaddingValues,
    segment: ProfileSegment,
    onSegment: (ProfileSegment) -> Unit = {},
    spots: ProfileSpotsViewModel.State? = null,
    onSpotsAction: (ProfileSpotsViewModel.Action) -> Unit = {},
    onOpenSpot: (placeId: String) -> Unit = {},
    photos: ProfilePhotosViewModel.State? = null,
    onPhotosAction: (ProfilePhotosViewModel.Action) -> Unit = {},
) {
    val listState = rememberLazyListState()
    LoadMoreAtEnd(listState) {
        when (segment) {
            ProfileSegment.Trips -> onAction(Action.Trips.LoadMore)
            ProfileSegment.Spots -> onSpotsAction(ProfileSpotsViewModel.Action.LoadMore)
            ProfileSegment.Photos -> onPhotosAction(ProfilePhotosViewModel.Action.LoadMore)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        item(key = "header") {
            PersonProfileHeader(
                profile,
                onToggleFollow = { onAction(Action.Person.ToggleFollow) }.takeUnless { state.isMe },
                modifier = Modifier.animateItem(),
                isFollowPending = state.isFollowPending,
            )
        }
        item(key = "segments") { ProfileSegments(segment, onSegment, Modifier.animateItem()) }
        when (segment) {
            ProfileSegment.Trips -> {
                if (state.trips.isEmpty()) {
                    item(key = "empty") { EmptyText(stringResource(Res.string.social_profile_no_trips), Modifier.animateItem()) }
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
                    )
                }
            }
            // Their spots on the map: no actions, a tap opens the spot.
            ProfileSegment.Spots -> spotItems(
                state = spots,
                isMine = false,
                onOpen = { onOpenSpot(it.place.id) },
                onAppeal = {},
                onReload = { onSpotsAction(ProfileSpotsViewModel.Action.Reload) },
            )
            // Their photos in public albums: a tap opens the viewer.
            ProfileSegment.Photos -> photoItems(photos, onPhotosAction)
        }
    }
}

@Composable
private fun ProfileMenu(onAction: (Action) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.social_more))
        }
        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            actions = listOf(
                DropdownAction(stringResource(Res.string.social_report_user), isDestructive = true, icon = Icons.Outlined.Flag) { onAction(Action.Person.Report) },
                DropdownAction(stringResource(Res.string.social_block), isDestructive = true, icon = Icons.Outlined.Block) { onAction(Action.Person.Block) },
            ),
        )
    }
}

@Composable
internal fun BlockDialog(username: String, onAction: (Action) -> Unit) {
    AppDialog(
        title = stringResource(Res.string.social_block_title, username),
        message = stringResource(Res.string.social_block_message),
        confirmLabel = stringResource(Res.string.social_block_confirm),
        isDestructive = true,
        onConfirm = { onAction(Action.Person.ConfirmBlock) },
        onDismiss = { onAction(Action.Person.DismissBlock) },
    )
}

@Preview
@Composable
private fun PersonProfileScreenPreview(@PreviewParameter(ProfileScreenPreviewStates::class) state: State) {
    TripinglyTheme { PersonProfileScreen(state = state.copy(isMe = false), onAction = {}, onBack = {}) }
}

@Preview
@Composable
private fun PersonProfileScreenDarkPreview() {
    TripinglyTheme(darkTheme = true) { PersonProfileScreen(state = ProfileScreenPreviewStates().values.first(), onAction = {}, onBack = {}) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun PersonProfileScreenLandscapePreview() {
    TripinglyTheme { PersonProfileScreen(state = ProfileScreenPreviewStates().values.first(), onAction = {}, onBack = {}) }
}

@Preview
@Composable
private fun BlockDialogPreview() {
    TripinglyTheme { BlockDialog("anna", onAction = {}) }
}

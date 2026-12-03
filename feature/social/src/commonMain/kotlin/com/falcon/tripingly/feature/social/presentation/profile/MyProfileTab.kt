package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.AppBottomSheet
import com.falcon.tripingly.core.designsystem.component.AppPullToRefresh
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.DropdownAction
import com.falcon.tripingly.core.designsystem.component.LoadStateContent
import com.falcon.tripingly.core.designsystem.component.MessageBannerHost
import com.falcon.tripingly.core.designsystem.component.NewIndicator
import com.falcon.tripingly.core.designsystem.component.RetrySpotDialog
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.SegmentedToggle
import com.falcon.tripingly.core.designsystem.component.SegmentedToggleOption
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.onTopEndCorner
import com.falcon.tripingly.core.designsystem.component.rememberBloomState
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.PeopleList
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.photos.rememberPhotoPicker
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_followers
import com.falcon.tripingly.feature.social.generated.resources.social_followers_empty
import com.falcon.tripingly.feature.social.generated.resources.social_following
import com.falcon.tripingly.feature.social.generated.resources.social_following_empty
import com.falcon.tripingly.feature.social.generated.resources.social_friends
import com.falcon.tripingly.feature.social.generated.resources.social_friends_empty
import com.falcon.tripingly.feature.social.generated.resources.social_notifications
import com.falcon.tripingly.feature.social.generated.resources.social_profile_no_trips
import com.falcon.tripingly.feature.social.generated.resources.social_retry
import com.falcon.tripingly.feature.social.generated.resources.social_spots
import com.falcon.tripingly.feature.social.generated.resources.social_trips
import com.falcon.tripingly.feature.social.presentation.component.EmptyText
import com.falcon.tripingly.feature.social.presentation.component.LoadMoreAtEnd
import com.falcon.tripingly.feature.social.presentation.component.PersonRow
import com.falcon.tripingly.feature.social.presentation.component.PublicTripCard
import com.falcon.tripingly.feature.social.presentation.component.skeletonPeople
import com.falcon.tripingly.feature.social.presentation.component.placeholderProfile
import com.falcon.tripingly.feature.social.presentation.component.placeholderTrips
import com.falcon.tripingly.feature.social.presentation.component.previewPeople
import com.falcon.tripingly.feature.social.presentation.component.previewTrip
import com.falcon.tripingly.feature.social.presentation.component.unfollowAction
import com.falcon.tripingly.feature.social.presentation.people.PeopleViewModel
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.Action
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.State
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** What a profile lists under its header, picked in the segments: its trips or its spots on the map (Shahin, 2026-11-29). */
internal enum class ProfileSegment(val label: StringResource) {
    Trips(Res.string.social_trips),
    Spots(Res.string.social_spots),
}

/**
 * The Profile tab: my header with my Followers, Following and Friends (each tile opens its list in a sheet), then my
 * trips or my spots. The bell in my header opens the notification center ([onOpenNotifications]), with a red dot while
 * [hasUnseenNotifications]; [showFollowers] opens my Followers (a tap on several new followers). A spot opens its own
 * map ([onOpenSpot]). Finding people is Explore's search (Shahin, 2026-11-23; Search merged into Explore 2026-12-03).
 */
@Composable
internal fun MyProfileTab(
    state: State,
    onAction: (Action) -> Unit,
    onOpenProfile: (username: String) -> Unit,
    onOpenSpot: (placeId: String) -> Unit,
    onOpenAppeal: (placeId: String, name: String, reason: String?) -> Unit,
    barsPadding: PaddingValues,
    onOpenNotifications: () -> Unit,
    hasUnseenNotifications: Boolean,
    showFollowers: Boolean,
    onFollowersShown: () -> Unit,
    photoViewModel: MyProfilePhotoViewModel = koinViewModel(),
) {
    val photo by photoViewModel.uiState.collectAsStateWithLifecycle()
    val choosePhoto = rememberPhotoPicker(single = true) { images -> photoViewModel.onAction(MyProfilePhotoViewModel.Action.Choose(images.first())) }
    var segment by rememberSaveable { mutableStateOf(ProfileSegment.Trips) }
    // The list last opened stays in its sheet while the sheet slides away.
    var sheetList by rememberSaveable { mutableStateOf<PeopleList?>(null) }
    var isSheetOpen by rememberSaveable { mutableStateOf(false) }
    val openList = { list: PeopleList ->
        sheetList = list
        isSheetOpen = true
    }
    LaunchedEffect(showFollowers) {
        if (showFollowers) {
            openList(PeopleList.Followers)
            onFollowersShown()
        }
    }
    // My spots load the first time their segment is picked and stay while the tab lives.
    val spots = if (segment == ProfileSegment.Spots) {
        val viewModel = koinViewModel<ProfileSpotsViewModel>(key = "spots:me") { parametersOf(null) }
        viewModel.uiState.collectAsStateWithLifecycle().value to viewModel::onAction
    } else {
        null
    }
    MyProfileScreen(
        state = state,
        segment = segment,
        spots = spots?.first,
        photo = photo,
        onAction = onAction,
        onChoosePhoto = choosePhoto,
        onPhotoAction = photoViewModel::onAction,
        onSegment = { segment = it },
        onSpotsAction = { action -> spots?.second?.invoke(action) },
        onOpenList = openList,
        onOpenSpot = onOpenSpot,
        onOpenAppeal = onOpenAppeal,
        barsPadding = barsPadding,
        onOpenNotifications = onOpenNotifications,
        hasUnseenNotifications = hasUnseenNotifications,
    )
    sheetList?.let { list ->
        // One list per tile, each loaded the first time its sheet opens and kept while the tab lives.
        val people = key(list) { koinViewModel<PeopleViewModel>(key = "people:$list") { parametersOf(list) } }
        // Keyed too: a new list's state from its first frame, never the last list's for a frame.
        val peopleState by key(list) { people.uiState.collectAsStateWithLifecycle() }
        // The tapped tile's count: the sheet opens at the list's height, its skeleton as many rows as the tile says.
        val expected = state.profile?.let { profile ->
            when (list) {
                PeopleList.Followers -> profile.followerCount
                PeopleList.Following -> profile.followingCount
                PeopleList.Friends -> profile.friendCount
            }
        }
        AppBottomSheet(value = list.takeIf { isSheetOpen }, onDismiss = { isSheetOpen = false }, followsKeyboard = false) { shown, close ->
            PeopleSheet(shown, peopleState, expected, people::onAction, onOpenProfile, onClose = close)
        }
    }
}

/**
 * My Followers, Following or Friends in a sheet as tall as its list (Shahin, 2026-12-02: never a fixed height). While
 * loading it shows [expected] skeleton rows, the count on the tapped tile, so it opens at the list's height and doesn't
 * slide on when the people come in; a count of 0 shows "nobody yet" at once. A long list scrolls inside, up to the
 * window's height. Following and Friends have ⋮ (or a long
 * press) Unfollow, and the row leaves the list. Followers may be people I don't follow, so theirs have none; reporting
 * and blocking stay on their profile.
 */
@Composable
private fun PeopleSheet(list: PeopleList, people: PeopleViewModel.State, expected: Int?, onAction: (PeopleViewModel.Action) -> Unit, onOpenProfile: (String) -> Unit, onClose: () -> Unit) {
    ShowMessage(message = people.message?.asString(), onShown = { onAction(PeopleViewModel.Action.OnDismissMessage) })
    Box {
        Column(Modifier.fillMaxWidth()) {
            SheetHeader(title = stringResource(list.title), onClose = onClose)
            val listState = rememberLazyListState()
            LoadMoreAtEnd(listState) { onAction(PeopleViewModel.Action.OnLoadMore) }
            LazyColumn(
                state = listState,
                modifier = Modifier.verticalFadingEdge(listState),
                contentPadding = PaddingValues(start = MaterialTheme.spacing.large, end = MaterialTheme.spacing.large, bottom = MaterialTheme.spacing.large),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
                peopleItems(
                    people = people.people,
                    isLoading = !people.hasLoaded,
                    expected = expected,
                    loadError = people.loadError,
                    empty = list.empty,
                    onRetry = { onAction(PeopleViewModel.Action.OnRetry) },
                    onOpenProfile = onOpenProfile,
                    actions = { user -> if (list == PeopleList.Followers) emptyList() else listOf(unfollowAction { onAction(PeopleViewModel.Action.Unfollow(user)) }) },
                )
            }
        }
        MessageBannerHost(Modifier.align(Alignment.TopCenter))
    }
}

@Composable
internal fun MyProfileScreen(
    state: State,
    segment: ProfileSegment,
    spots: ProfileSpotsViewModel.State?,
    photo: MyProfilePhotoViewModel.State,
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
    val message = state.message ?: spots?.message ?: photo.message
    ShowMessage(
        message = message?.asString(),
        onShown = {
            when (message) {
                state.message -> onAction(Action.DismissMessage)
                photo.message -> onPhotoAction(MyProfilePhotoViewModel.Action.DismissMessage)
                else -> onSpotsAction(ProfileSpotsViewModel.Action.DismissMessage)
            }
        },
        isError = message !is UiText.Note,
    )
    spots?.retryAsk?.let { spot ->
        RetrySpotDialog(
            name = spot.place.name,
            onRetry = { onSpotsAction(ProfileSpotsViewModel.Action.ConfirmRetry) },
            onDismiss = { onSpotsAction(ProfileSpotsViewModel.Action.DismissRetry) },
        )
    }
    // Around everything, so the error screen pulls too, like Try again (Shahin, 2026-11-23); its spinner shows for a
    // reload of a profile or an error already on screen, not the first load's skeleton.
    AppPullToRefresh(
        isRefreshing = state.isLoading && (state.profile != null || state.loadError != null),
        onRefresh = {
            onAction(Action.Retry)
            if (segment == ProfileSegment.Spots) onSpotsAction(ProfileSpotsViewModel.Action.Reload)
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
            LoadMoreAtEnd(listState) { if (segment == ProfileSegment.Trips) onAction(Action.Trips.LoadMore) else onSpotsAction(ProfileSpotsViewModel.Action.LoadMore) }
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
                        onRetry = { onSpotsAction(ProfileSpotsViewModel.Action.RetrySpot(it)) },
                        onAppeal = { onOpenAppeal(it.place.id, it.place.name, it.mySpot?.hiddenReason) },
                        onReload = { onSpotsAction(ProfileSpotsViewModel.Action.Reload) },
                        noteBloom = noteBloom,
                        onDismissNote = { onSpotsAction(ProfileSpotsViewModel.Action.DismissNote) },
                    )
                }
            }
        }
    }
}

/** Trips | Spots, without counts; the same on my profile, someone else's and while loading (Shahin, 2026-11-30). */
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
                ProfileSegment.Spots -> placeholderSpots.forEach { SpotRow(it, isRetrying = false, onClick = {}, onRetry = {}, onAppeal = {}) }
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

/**
 * People as cards, each with its [actions] ⋮; while the first page loads, [expected] skeleton rows (at most a screenful,
 * three when unknown) or [empty] at once when it's 0; why it failed with a retry, and [empty] when there's nobody.
 */
private fun LazyListScope.peopleItems(
    people: List<UserSummary>,
    isLoading: Boolean,
    expected: Int?,
    loadError: UiText?,
    empty: StringResource,
    onRetry: () -> Unit,
    onOpenProfile: (String) -> Unit,
    actions: @Composable (UserSummary) -> List<DropdownAction> = { emptyList() },
) {
    when {
        people.isEmpty() && loadError != null -> item(key = "people-error") {
            Column(Modifier.fillMaxWidth().animateItem(), horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyText(loadError.asString())
                SecondaryButton(stringResource(Res.string.social_retry), onRetry, size = ButtonSize.Medium)
            }
        }
        people.isEmpty() && isLoading && expected != 0 -> items(skeletonPeople(expected?.coerceAtMost(SkeletonRowsMax) ?: SkeletonRowsUnknown), key = { "skeleton-${it.id}" }) {
            Skeleton { PersonRow(user = it, onClick = {}) }
        }
        people.isEmpty() -> item(key = "people-empty") { EmptyText(stringResource(empty), Modifier.animateItem()) }
        else -> items(people, key = { it.id }) { user ->
            PersonRow(user = user, onClick = { onOpenProfile(user.username) }, modifier = Modifier.animateItem(), actions = actions(user))
        }
    }
}

private val PeopleList.title: StringResource
    get() = when (this) {
        PeopleList.Friends -> Res.string.social_friends
        PeopleList.Following -> Res.string.social_following
        PeopleList.Followers -> Res.string.social_followers
    }

private val PeopleList.empty: StringResource
    get() = when (this) {
        PeopleList.Friends -> Res.string.social_friends_empty
        PeopleList.Following -> Res.string.social_following_empty
        PeopleList.Followers -> Res.string.social_followers_empty
    }

@Composable
private fun MyProfilePreview(segment: ProfileSegment, darkTheme: Boolean = false, hasUnseenNotifications: Boolean = false) {
    TripinglyTheme(darkTheme = darkTheme) {
        MyProfileScreen(
            state = State(isMe = true, profile = previewProfile, trips = persistentListOf(previewTrip), isLoading = false),
            segment = segment,
            spots = ProfileSpotsViewModel.State(spots = previewSpots.toImmutableList(), hasLoaded = true, isNoteShown = true),
            photo = MyProfilePhotoViewModel.State(),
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

@Composable
private fun PeopleSheetPreview(list: PeopleList, people: PeopleViewModel.State, darkTheme: Boolean) {
    TripinglyTheme(darkTheme = darkTheme) {
        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { PeopleSheet(list, people, expected = null, onAction = {}, onOpenProfile = {}, onClose = {}) }
    }
}

@Preview
@Composable
private fun FollowingSheetPreview() = PeopleSheetPreview(PeopleList.Following, PeopleViewModel.State(people = previewPeople.toImmutableList(), hasLoaded = true), darkTheme = false)

@Preview
@Composable
private fun FriendsEmptySheetDarkPreview() = PeopleSheetPreview(PeopleList.Friends, PeopleViewModel.State(hasLoaded = true), darkTheme = true)

/** The bell's circle (Material's icon button) and its touch box. */
private val BellSize = 40.dp
private val TouchSize = 48.dp

/** Skeleton rows in the people sheet: at most a phone screenful, and three when the tile's count isn't known. */
private const val SkeletonRowsMax = 8
private const val SkeletonRowsUnknown = 3

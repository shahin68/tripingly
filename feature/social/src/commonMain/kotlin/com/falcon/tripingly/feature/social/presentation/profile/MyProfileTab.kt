package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.AppBottomSheet
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.model.social.PeopleList
import com.falcon.tripingly.core.ui.photos.rememberPhotoPicker
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_photos
import com.falcon.tripingly.feature.social.generated.resources.social_spots
import com.falcon.tripingly.feature.social.generated.resources.social_trips
import com.falcon.tripingly.feature.social.presentation.people.PeopleViewModel
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.Action
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.State
import org.jetbrains.compose.resources.StringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * What a profile lists under its header, picked in the segments: its trips, its spots on the map (Shahin, 2026-11-29) or
 * its photos (Two worlds, 2026-12-13).
 */
internal enum class ProfileSegment(val label: StringResource) {
    Trips(Res.string.social_trips),
    Spots(Res.string.social_spots),
    Photos(Res.string.social_photos),
}

/**
 * The Profile tab: my header with my Followers, Following and Friends (each tile opens its list in a sheet), then my
 * trips, my spots or my photos. The bell in my header opens the notification center ([onOpenNotifications]), with a red
 * dot while [hasUnseenNotifications]; [showFollowers] opens my Followers (a tap on several new followers). A spot opens
 * its own map ([onOpenSpot]); a photo's place button opens its trip's stop ([onOpenStop]) or its place's map. Finding people is Explore's search (Shahin, 2026-11-23; Search merged into Explore 2026-12-03).
 */
@Composable
internal fun MyProfileTab(
    state: State,
    onAction: (Action) -> Unit,
    onOpenProfile: (username: String) -> Unit,
    onOpenSpot: (placeId: String) -> Unit,
    onOpenStop: (tripId: String, stopId: String) -> Unit,
    onOpenAppeal: (AppealItem) -> Unit,
    barsPadding: PaddingValues,
    onOpenNotifications: () -> Unit,
    hasUnseenNotifications: Boolean,
    onOpenStar: () -> Unit,
    showFollowers: Boolean,
    onFollowersShown: () -> Unit,
    showPhotoId: String?,
    onPhotoShown: () -> Unit,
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
    // A link about one of my photos: my Photos open on it.
    LaunchedEffect(showPhotoId) { if (showPhotoId != null) segment = ProfileSegment.Photos }
    // My spots load the first time their segment is picked and stay while the tab lives.
    val spots = if (segment == ProfileSegment.Spots) {
        val viewModel = koinViewModel<ProfileSpotsViewModel>(key = "spots:me") { parametersOf(null) }
        viewModel.uiState.collectAsStateWithLifecycle().value to viewModel::onAction
    } else {
        null
    }
    // My photos too; they open in the viewer.
    val photos = if (segment == ProfileSegment.Photos) {
        val viewModel = koinViewModel<ProfilePhotosViewModel>(key = "photos:me") { parametersOf(null) }
        LaunchedEffect(showPhotoId) {
            if (showPhotoId == null) return@LaunchedEffect
            viewModel.onAction(ProfilePhotosViewModel.Action.OpenWhenLoaded(showPhotoId))
            onPhotoShown()
        }
        ProfilePhotosViewer(viewModel, onOpenPlace = { it.open(onOpenStop, onOpenSpot) }, onReport = {}, onAppeal = onOpenAppeal)
        viewModel.uiState.collectAsStateWithLifecycle().value to viewModel::onAction
    } else {
        null
    }
    MyProfileScreen(
        state = state,
        segment = segment,
        spots = spots?.first,
        photos = photos?.first,
        onPhotosAction = { action -> photos?.second?.invoke(action) },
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
        onOpenStar = onOpenStar,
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
            ProfilePeopleSheet(shown, peopleState, expected, people::onAction, onOpenProfile, onClose = close)
        }
    }
}

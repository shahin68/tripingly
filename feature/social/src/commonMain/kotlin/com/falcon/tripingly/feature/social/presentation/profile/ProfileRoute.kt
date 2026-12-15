package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.ReportSheet
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.ui.ObserveAsEvents
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.Action
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.Event
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * A person's profile; [username] null is my own, shown as the Profile tab (with people search and my lists, see
 * [MyProfileTab]). [barsPadding] is the tab shell's floating top and bottom bars there.
 */
@Composable
fun ProfileRoute(
    username: String?,
    onBack: () -> Unit,
    onOpenTrip: (tripId: String) -> Unit,
    onOpenProfile: (username: String) -> Unit,
    onOpenSpot: (placeId: String) -> Unit,
    /** A photo's place button: the stop of a trip where it shows. */
    onOpenStop: (tripId: String, stopId: String) -> Unit = { tripId, _ -> onOpenTrip(tripId) },
    /** On my own profile: Appeal on a hidden spot or photo. */
    onOpenAppeal: (AppealItem) -> Unit = {},
    barsPadding: PaddingValues = PaddingValues(),
    /** On my own profile: the bell opens the notification center; a red dot while something new waits there. */
    onOpenNotifications: () -> Unit = {},
    hasUnseenNotifications: Boolean = false,
    /** On my own profile: a tap on my star opens the star screen. */
    onOpenStar: () -> Unit = {},
    /** On my own profile: switch to my Followers (a tap on several new followers), then [onFollowersShown]. */
    showFollowers: Boolean = false,
    onFollowersShown: () -> Unit = {},
    /** On my own profile: open my photo [showPhotoId] in the viewer (a link about it), then [onPhotoShown]. */
    showPhotoId: String? = null,
    onPhotoShown: () -> Unit = {},
    // Keyed by person, like the trip map: the class alone would hand everyone the first profile's view model.
    viewModel: ProfileViewModel = koinViewModel(key = "profile:${username.orEmpty()}") { parametersOf(username) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is Event.OpenTrip -> onOpenTrip(event.tripId)
            Event.Close -> onBack()
        }
    }

    if (username == null) {
        MyProfileTab(
            state = state,
            onAction = viewModel::onAction,
            onOpenProfile = onOpenProfile,
            onOpenSpot = onOpenSpot,
            onOpenStop = onOpenStop,
            onOpenAppeal = onOpenAppeal,
            barsPadding = barsPadding,
            onOpenNotifications = onOpenNotifications,
            hasUnseenNotifications = hasUnseenNotifications,
            onOpenStar = onOpenStar,
            showFollowers = showFollowers,
            onFollowersShown = onFollowersShown,
            showPhotoId = showPhotoId,
            onPhotoShown = onPhotoShown,
        )
    } else {
        var segment by rememberSaveable { mutableStateOf(ProfileSegment.Trips) }
        // Their spots load the first time the segment is picked.
        val spots = if (segment == ProfileSegment.Spots) {
            val spotsViewModel = koinViewModel<ProfileSpotsViewModel>(key = "spots:$username") { parametersOf(username) }
            // Each time their profile shows again (back from a spot, a trip), their spots refresh quietly.
            LifecycleResumeEffect(spotsViewModel) {
                spotsViewModel.onAction(ProfileSpotsViewModel.Action.Shown)
                onPauseOrDispose {}
            }
            spotsViewModel.uiState.collectAsStateWithLifecycle().value to spotsViewModel::onAction
        } else {
            null
        }
        // Their photos in public albums, the first time the segment is picked; one opens in the viewer.
        val photos = if (segment == ProfileSegment.Photos) {
            val photosViewModel = koinViewModel<ProfilePhotosViewModel>(key = "photos:$username") { parametersOf(username) }
            ProfilePhotosViewer(
                photosViewModel,
                onOpenPlace = { it.open(onOpenStop, onOpenSpot) },
                onReport = { viewModel.onAction(Action.Person.ReportPhoto(it.id)) },
            )
            photosViewModel.uiState.collectAsStateWithLifecycle().value to photosViewModel::onAction
        } else {
            null
        }
        PersonProfileScreen(
            state = state,
            onAction = viewModel::onAction,
            onBack = onBack,
            segment = segment,
            onSegment = { segment = it },
            spots = spots?.first,
            onSpotsAction = { action -> spots?.second?.invoke(action) },
            onOpenSpot = onOpenSpot,
            photos = photos?.first,
            onPhotosAction = { action -> photos?.second?.invoke(action) },
        )
    }

    ReportSheet(
        target = state.report?.target,
        details = state.report?.details,
        onReport = { reason -> viewModel.onAction(Action.Report.Send(reason)) },
        onDismiss = { viewModel.onAction(Action.Report.Dismiss) },
        isSending = state.report?.isSending == true,
        name = state.report?.name,
    )
    if (state.isConfirmingBlock) {
        BlockDialog(state.profile?.user?.username.orEmpty(), viewModel::onAction)
    }
}

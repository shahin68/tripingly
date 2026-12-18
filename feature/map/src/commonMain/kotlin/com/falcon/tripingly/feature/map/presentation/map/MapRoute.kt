package com.falcon.tripingly.feature.map.presentation.map

import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.component.AppBottomSheet
import com.falcon.tripingly.core.designsystem.component.LocalSheetArrived
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.location.permission.rememberLocationPermissionController
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.social.CommentTarget
import com.falcon.tripingly.core.ui.ObserveAsEvents
import com.falcon.tripingly.core.common.util.DateUtils
import com.falcon.tripingly.core.common.util.ShareManager
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_share_trip_text
import com.falcon.tripingly.feature.map.generated.resources.map_share_trip_text_no_dates
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import com.falcon.tripingly.feature.map.presentation.comments.Mentionable
import com.falcon.tripingly.feature.map.presentation.comments.StopCommentsRoute
import com.falcon.tripingly.feature.map.presentation.map.ui.AddToTripSheet
import com.falcon.tripingly.feature.map.presentation.map.ui.TransitHandOffSheet
import com.falcon.tripingly.feature.map.presentation.map.ui.TransitStepsSheet
import com.falcon.tripingly.feature.map.presentation.map.ui.SimilarSpotsSheet
import com.falcon.tripingly.feature.map.presentation.map.ui.EditSpotSheet
import com.falcon.tripingly.feature.map.presentation.map.ui.MapDialogs
import com.falcon.tripingly.feature.map.presentation.map.ui.PlaceDetailsContent
import com.falcon.tripingly.feature.map.presentation.map.ui.StopDetailsContent
import com.falcon.tripingly.feature.map.presentation.map.ui.PlanSheetValue
import com.falcon.tripingly.feature.map.presentation.map.ui.rememberPlanSheetState
import com.falcon.tripingly.feature.map.presentation.photos.PhotoStripRoute
import com.falcon.tripingly.feature.map.presentation.photos.PhotoStripSkeleton
import com.falcon.tripingly.feature.map.presentation.photos.PhotoViewerRoute
import com.falcon.tripingly.feature.map.presentation.photos.PhotosRoute
import com.falcon.tripingly.feature.map.presentation.spot.SpotTripsRoute
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.feature.map.presentation.map.state.KeptCamera
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun MapRoute(
    tripId: String,
    onNavigateBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    /** My hidden spot's appeal screen. */
    onOpenAppeal: (AppealItem) -> Unit,
    /** A trip from a spot's "In N trips". */
    onOpenTrip: (tripId: String) -> Unit,
    /** Tripinly Pro's paywall, when a free user taps a route. */
    onOpenPaywall: () -> Unit,
    /** The trip's members sheets (from the trips feature), where the owner answers requests to join; open while the trip id isn't null. */
    membersContent: @Composable (tripId: String?, onDismiss: () -> Unit) -> Unit,
    /** The stop a push opened the trip on, if any. */
    stopId: String? = null,
    /** A push about a request to join: the Members sheet opens. */
    showMembers: Boolean = false,
    /** A push about [stopId]'s comments: its comments open. */
    showComments: Boolean = false,
    /**
     * Where this map's camera last rested, saved with the screen: a map further down the back stack lets its ViewModel
     * go and keeps this, so its new ViewModel opens where the map was (see rememberAwakeMapsNavEntryDecorator).
     */
    keptCamera: MutableState<KeptCamera?> = rememberSaveable(stateSaver = KeptCameraSaver) { mutableStateOf(null) },
    // Keyed by trip: the view model store is shared across screens, and the class alone would
    // hand every trip the first trip's view model.
    viewModel: MapViewModel = koinViewModel(key = "map:$tripId") { parametersOf(tripId, stopId, showMembers, showComments, keptCamera.value) },
    shareManager: ShareManager = koinInject(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isDayRouteOn by viewModel.isDayRouteOn.collectAsStateWithLifecycle()
    val onAction: (MapAction) -> Unit = remember(viewModel) {
        { action ->
            if (action is MapAction.MapView.CameraRest) keptCamera.value = KeptCamera(action.coordinates, action.zoom)
            viewModel.onAction(action)
        }
    }

    val scope = rememberCoroutineScope()
    var locationSwitches by remember { mutableIntStateOf(0) }
    val locationPermission = rememberLocationPermissionController(
        onResult = { permission -> onAction(MapAction.Location.PermissionResult(permission)) },
        onLocationSwitched = { locationSwitches++ },
    )
    // The permission, then whether the device's location is on: on open, on every return to the app (e.g. from
    // Settings) and whenever the location is switched. Covered or in the background, the location stops.
    LifecycleResumeEffect(locationPermission, locationSwitches) {
        onAction(MapAction.Location.PermissionChecked(locationPermission.status()))
        val check = scope.launch { onAction(MapAction.Location.LocationSwitched(locationPermission.isLocationOn())) }
        onPauseOrDispose {
            check.cancel()
            onAction(MapAction.Location.Paused)
        }
    }

    val planSheet = rememberPlanSheetState()
    val haptics = rememberHaptics()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            MapEvent.RequestPermission -> locationPermission.request()
            MapEvent.OpenAppSettings -> locationPermission.openSettings()
            MapEvent.TurnOnLocation -> locationPermission.turnOnLocation()
            MapEvent.NavigateBack -> onNavigateBack()
            is MapEvent.ShareTrip -> {
                val dates = DateUtils.formatRange(event.startDate, event.endDate)
                shareManager.share(
                    if (dates != null) getString(Res.string.map_share_trip_text, event.name, dates) else getString(Res.string.map_share_trip_text_no_dates, event.name),
                )
            }
            is MapEvent.OpenProfile -> onOpenProfile(event.username)
            is MapEvent.OpenAppeal -> onOpenAppeal(event.item)
            // A locked feature (street routes without Pro) is felt as a no before the paywall.
            MapEvent.OpenPaywall -> {
                haptics.error()
                onOpenPaywall()
            }
            MapEvent.ShowWholePlan -> scope.launch { planSheet.animateTo(PlanSheetValue.Expanded) }
            MapEvent.AddedToMyTrip -> haptics.success()
            MapEvent.StopAdded -> {
                haptics.success()
                scope.launch { planSheet.animateTo(PlanSheetValue.Expanded) }
            }
        }
    }

    MapScreen(
        state = state,
        isDayRouteOn = isDayRouteOn,
        cameraCommands = viewModel.cameraCommands,
        planSheet = planSheet,
        onAction = onAction,
    )

    // "In N trips" lists this trip too: tapping it closes the sheets and shows it (it opened nothing before).
    val openTrip: (String) -> Unit = { id -> if (id == tripId) onAction(MapAction.Sheet.CloseAll) else onOpenTrip(id) }
    MapSheets(state.sheet, onAction, onOpenProfile, openTrip) { isOpen, onDismiss -> membersContent(tripId.takeIf { isOpen }, onDismiss) }

    MapDialogs(state.dialog, onAction)
}

/**
 * A map's sheets and its full screen image viewer, one at a time: the trip map's and the spot map's. [members]: the
 * trip's members sheets, open while its first value is true. [canRoute]: a place's details offer Route from (not on the
 * spot map, which has one pin).
 */
@Composable
internal fun MapSheets(
    sheet: MapSheet?,
    onAction: (MapAction) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenTrip: (tripId: String) -> Unit,
    canRoute: Boolean = true,
    members: @Composable (isOpen: Boolean, onDismiss: () -> Unit) -> Unit = { _, _ -> },
) {
    // Photos, comments and members slide up as sheets; the image viewer is full screen. ✕, a swipe or a tap outside
    // closes every sheet; one opened from another (the details, the trips) has a back arrow instead of ✕ that goes back
    // to it, as the system back does (Shahin, 2026-11-13).
    val closeAll = { onAction(MapAction.Sheet.CloseAll) }
    val back = { onAction(MapAction.Sheet.Back) }
    val onReportPhoto: (Photo) -> Unit = { photo -> onAction(MapAction.Sheet.ReportPhoto(photo)) }
    val onAppeal: (AppealItem) -> Unit = { onAction(MapAction.Sheet.Appeal(it)) }
    AppBottomSheet(value = sheet?.takeUnless { it is MapSheet.PlaceImage || it is MapSheet.Members || it.isDetails || it.isPickingDay || it is MapSheet.EditSpot }, onDismiss = closeAll, onBack = back.takeIf { sheet?.hasBack == true },
        // Comments keep one height: the keyboard comes up inside them (Shahin, 2026-12-07). A sheet sliding away doesn't
        // follow the keyboard going with it either.
        followsKeyboard = sheet != null && sheet !is MapSheet.StopComments && sheet !is MapSheet.SpotComments,
    ) { shown, close ->
        when (shown) {
            is MapSheet.StopPhotos -> PhotosRoute(
                owner = PhotoOwner.Stop(shown.stop.id),
                title = shown.stop.title.asString(),
                canAdd = shown.canEdit,
                onReport = onReportPhoto,
                onDismiss = close,
                isTripOwner = shown.isTripOwner,
                isTripPublic = shown.isTripPublic,
                onAppeal = onAppeal,
            )
            is MapSheet.PlacePhotos -> PlacePhotos(shown.place, shown.canAdd, onReportPhoto, onAppeal, onDismiss = close)
            is MapSheet.StopComments -> StopCommentsRoute(target = CommentTarget.Stop(shown.stop.id), subtitle = shown.stop.title.asString(), mentionable = shown.mentionable, onOpenProfile = onOpenProfile, onAppeal = onAppeal, onDismiss = close)
            // A spot's comments mention friends: it has no trip people (Two worlds, 2026-12-13).
            is MapSheet.SpotComments -> StopCommentsRoute(target = CommentTarget.Spot(shown.placeId), subtitle = shown.name, mentionable = Mentionable(emptyList(), withFriends = true), onOpenProfile = onOpenProfile, onAppeal = onAppeal, onDismiss = close)
            is MapSheet.AddToTrip -> AddToTripSheet(shown.picker, onAction, onClose = close)
            is MapSheet.TransitSteps -> TransitStepsSheet(shown, onClose = close)
            is MapSheet.TransitHandOff -> TransitHandOffSheet(shown, onClose = close)
            is MapSheet.SimilarSpots -> SimilarSpotsSheet(shown.matches, onAction, onClose = close, isRename = shown.isRename)
            is MapSheet.SpotTrips -> SpotTripsRoute(shown.placeId, shown.count, shown.tripId, onOpenTrip, onClose = close)
            MapSheet.Members, is MapSheet.PlaceImage, is MapSheet.StopDetails, is MapSheet.PlaceDetails, is MapSheet.EditSpot -> Unit
        }
    }
    // A pin's details open half high, in a sheet of their own. Its photos and comments open in their own sheets in its
    // place, one sheet at a time, and their back arrow brings the details back.
    AppBottomSheet(value = sheet?.takeIf { it.isDetails }, onDismiss = closeAll, halfHigh = true) { shown, close ->
        when (shown) {
            // The photo strip is built once the sheet is up, so the slide (and the photos sheet going away under it) has
            // less to do; its tiles show as skeletons until then (a stop without photos shows its line at once, no jump;
            // Shahin, 2026-11-19).
            is MapSheet.StopDetails -> StopDetailsContent(shown.card, onAction, onClose = close) {
                if (!LocalSheetArrived.current && shown.card.stop.photoCount > 0) PhotoStripSkeleton() else PhotoStripRoute(
                    PhotoOwner.Stop(shown.card.stop.id),
                    canAdd = shown.card.canEdit,
                    onShowAll = { onAction(MapAction.StopCard.OpenPhotos) },
                    onReport = onReportPhoto,
                    isTripOwner = shown.card.isTripOwner,
                    onAppeal = onAppeal,
                )
            }
            is MapSheet.PlaceDetails -> PlaceDetailsContent(shown.card, onAction, onClose = close, canRoute = canRoute) {
                // An address from search isn't one of our places: it has no photos.
                if (shown.card.address == null) {
                    if (!LocalSheetArrived.current) PhotoStripSkeleton() else PhotoStripRoute(PhotoOwner.Place(shown.card.place.id), canAdd = shown.card.details?.canAddPhotos ?: true, onShowAll = { onAction(MapAction.PlaceCard.OpenPhotos) }, onReport = onReportPhoto, onAppeal = onAppeal)
                }
            }
            else -> Unit
        }
    }
    // Edit spot in a sheet of its own: the similar spots and What goes public slide up in its place, and their back arrow
    // slides it up again (Shahin, 2026-11-30).
    AppBottomSheet(value = sheet as? MapSheet.EditSpot, onDismiss = closeAll, onBack = back.takeIf { sheet?.hasBack == true }) { shown, close ->
        EditSpotSheet(shown.form, onAction, onClose = close)
    }
    // The members and their Add people page, each a sheet of its own, one at a time; kept composed so they slide away.
    members(sheet is MapSheet.Members, closeAll)
    // The picked trip's days, in a sheet of their own in the trips' place; its back arrow goes back to the trips.
    AppBottomSheet(value = (sheet as? MapSheet.AddToTrip)?.takeIf { it.isPickingDay }, onDismiss = closeAll, onBack = back) { shown, close ->
        AddToTripSheet(shown.picker, onAction, onClose = close)
    }
    if (sheet is MapSheet.PlaceImage) {
        PhotoViewerRoute(
            owner = PhotoOwner.Place(sheet.placeId),
            photoId = sheet.photoId,
            onReport = onReportPhoto,
            onDismiss = { onAction(MapAction.Sheet.ClosePlaceImage) },
            onAppeal = onAppeal,
        )
    }
}

/** A place's public album; [canAdd] when its kind lets me add to it. */
@Composable
private fun PlacePhotos(place: MapPlace, canAdd: Boolean, onReport: (Photo) -> Unit, onAppeal: (AppealItem) -> Unit, onDismiss: () -> Unit) {
    PhotosRoute(
        owner = PhotoOwner.Place(place.id),
        title = place.name,
        canAdd = canAdd,
        onReport = onReport,
        onDismiss = onDismiss,
        onAppeal = onAppeal,
    )
}

private val MapSheet.isDetails get() = this is MapSheet.StopDetails || this is MapSheet.PlaceDetails

/** The add-to-trip sheet with a trip picked: its days show in their own sheet. */
private val MapSheet.isPickingDay get() = this is MapSheet.AddToTrip && picker.trip != null

/** [KeptCamera] as the screen's saved state (the trip map's and Spotlight's): latitude, longitude and zoom. */
internal val KeptCameraSaver = listSaver<KeptCamera?, Double>(
    save = { kept -> kept?.let { listOf(it.target.latitude, it.target.longitude, it.zoom.toDouble()) }.orEmpty() },
    restore = { values -> if (values.size < 3) null else KeptCamera(Coordinates(values[0], values[1]), values[2].toFloat()) },
)

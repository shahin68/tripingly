package com.falcon.tripingly.feature.map.presentation.spotlight

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.location.permission.rememberLocationPermissionController
import com.falcon.tripingly.core.ui.ObserveAsEvents
import com.falcon.tripingly.feature.map.presentation.map.KeptCameraSaver
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapEvent
import com.falcon.tripingly.feature.map.presentation.map.MapSheets
import com.falcon.tripingly.feature.map.presentation.map.state.KeptCamera
import com.falcon.tripingly.feature.map.presentation.map.ui.MapDialogs
import com.falcon.tripingly.feature.map.presentation.map.ui.rememberPlanSheetState
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Spotlight, the map of every public spot, from Explore's Spotlight button ([SpotlightViewModel]). */
@Composable
fun SpotlightRoute(
    onNavigateBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    /** My hidden spot's appeal screen. */
    onOpenAppeal: (placeId: String, name: String, reason: String?) -> Unit,
    /** A trip from a spot's "In N trips". */
    onOpenTrip: (tripId: String) -> Unit,
    /** Tripinly Pro's paywall, when a free user taps Go here or Around. */
    onOpenPaywall: () -> Unit,
    /** Where the camera last rested, saved with the screen, as the trip map keeps it (see MapRoute). */
    keptCamera: MutableState<KeptCamera?> = rememberSaveable(stateSaver = KeptCameraSaver) { mutableStateOf(null) },
    viewModel: SpotlightViewModel = koinViewModel(key = "spotlight") { parametersOf(keptCamera.value) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
    // As on the trip map: the permission, then whether the device's location is on, on open, on every return to the
    // app and whenever the location is switched.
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
            is MapEvent.OpenProfile -> onOpenProfile(event.username)
            is MapEvent.OpenAppeal -> onOpenAppeal(event.placeId, event.name, event.reason)
            // A locked feature is felt as a no before the paywall.
            MapEvent.OpenPaywall -> {
                haptics.error()
                onOpenPaywall()
            }
            MapEvent.AddedToMyTrip -> haptics.success()
            // No trip here: no plan to show, no stops, nothing to share.
            MapEvent.ShowWholePlan, MapEvent.StopAdded, is MapEvent.ShareTrip -> Unit
        }
    }

    SpotlightScreen(state = state, cameraCommands = viewModel.cameraCommands, onAction = onAction, planSheet = planSheet)

    // The trip map's sheets: a spot's photos and details, the trips to add it to, a route's steps, the image viewer.
    MapSheets(state.sheet, onAction, onOpenProfile, onOpenTrip, canRoute = false)
    MapDialogs(state.dialog, onAction)
}

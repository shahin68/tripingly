package com.falcon.tripingly.feature.map.presentation.spot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.location.permission.rememberLocationPermissionController
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.ui.ObserveAsEvents
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapEvent
import com.falcon.tripingly.feature.map.presentation.map.MapSheets
import com.falcon.tripingly.feature.map.presentation.map.ui.MapDialogs
import com.falcon.tripingly.feature.map.presentation.map.ui.PlanSheetValue
import com.falcon.tripingly.feature.map.presentation.map.ui.rememberPlanSheetState
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** One spot on its own map, from the Search tab or a push about its flames ([SpotMapViewModel]). */
@Composable
fun SpotMapRoute(
    placeId: String,
    /** Its comments open with it (a push about them). */
    showComments: Boolean = false,
    onNavigateBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    /** My hidden spot's appeal screen. */
    onOpenAppeal: (AppealItem) -> Unit,
    /** A trip from the spot's "In N trips". */
    onOpenTrip: (tripId: String) -> Unit,
    /** Tripinly Pro's paywall, when a free user taps Go here or Around. */
    onOpenPaywall: () -> Unit,
    // Keyed by spot: the view model store is shared across screens, and the class alone would hand every spot the first one's.
    viewModel: SpotMapViewModel = koinViewModel(key = "spot:$placeId") { parametersOf(placeId, showComments) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onMapAction = viewModel::onMapAction

    val scope = rememberCoroutineScope()
    var locationSwitches by remember { mutableIntStateOf(0) }
    val locationPermission = rememberLocationPermissionController(
        onResult = { permission -> onMapAction(MapAction.Location.PermissionResult(permission)) },
        onLocationSwitched = { locationSwitches++ },
    )
    // As on the trip map: the permission, then whether the device's location is on, on open, on every return to the
    // app and whenever the location is switched.
    LifecycleResumeEffect(locationPermission, locationSwitches) {
        onMapAction(MapAction.Location.PermissionChecked(locationPermission.status()))
        val check = scope.launch { onMapAction(MapAction.Location.LocationSwitched(locationPermission.isLocationOn())) }
        onPauseOrDispose {
            check.cancel()
            onMapAction(MapAction.Location.Paused)
        }
    }

    // A spot opens with its sheet halfway (Shahin, 2026-12-15).
    val planSheet = rememberPlanSheetState(PlanSheetValue.Half)
    val haptics = rememberHaptics()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            MapEvent.RequestPermission -> locationPermission.request()
            MapEvent.OpenAppSettings -> locationPermission.openSettings()
            MapEvent.TurnOnLocation -> locationPermission.turnOnLocation()
            MapEvent.NavigateBack -> onNavigateBack()
            is MapEvent.OpenProfile -> onOpenProfile(event.username)
            is MapEvent.OpenAppeal -> onOpenAppeal(event.item)
            // A locked feature is felt as a no before the paywall.
            MapEvent.OpenPaywall -> {
                haptics.error()
                onOpenPaywall()
            }
            MapEvent.AddedToMyTrip -> haptics.success()
            // The spot sheet never opens by itself (Shahin, 2026-12-07); the spot map has no stops or trip to share.
            MapEvent.ShowWholePlan, MapEvent.StopAdded, is MapEvent.ShareTrip -> Unit
        }
    }

    SpotMapScreen(
        state = state,
        cameraCommands = viewModel.cameraCommands,
        onAction = viewModel::onAction,
        onMapAction = onMapAction,
        planSheet = planSheet,
    )

    // The trip map's sheets: the spot's photos and details, the trips to add it to, a route's steps, the image viewer.
    MapSheets(state.map.sheet, onMapAction, onOpenProfile, onOpenTrip, canRoute = false)
    MapDialogs(state.map.dialog, onMapAction)
}

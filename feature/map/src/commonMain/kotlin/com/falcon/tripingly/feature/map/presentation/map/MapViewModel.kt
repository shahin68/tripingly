package com.falcon.tripingly.feature.map.presentation.map

import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.account.SessionRepository
import com.falcon.tripingly.core.data.billing.ProRepository
import com.falcon.tripingly.core.data.config.AppConfigRepository
import com.falcon.tripingly.core.data.photos.PhotoRepository
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.push.NewActivityRepository
import com.falcon.tripingly.core.data.routing.RouteRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.data.trips.MarkerRepository
import com.falcon.tripingly.core.data.trips.TripMapViewRepository
import com.falcon.tripingly.core.data.trips.TripRepository
import com.falcon.tripingly.core.location.GetCurrentLocationUseCase
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.account.SessionState
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.trip.TripDetails
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_error_hot
import com.falcon.tripingly.feature.map.presentation.component.CameraCommand
import com.falcon.tripingly.feature.map.presentation.component.MapLayersState
import com.falcon.tripingly.feature.map.presentation.map.state.Dialog
import com.falcon.tripingly.feature.map.presentation.map.state.MapAddToTrip
import com.falcon.tripingly.feature.map.presentation.map.state.MapAround
import com.falcon.tripingly.feature.map.presentation.map.state.MapCamera
import com.falcon.tripingly.feature.map.presentation.map.state.MapCardPhotos
import com.falcon.tripingly.feature.map.presentation.map.state.MapContext
import com.falcon.tripingly.feature.map.presentation.map.state.MapEdits
import com.falcon.tripingly.feature.map.presentation.map.state.MapJoinRequests
import com.falcon.tripingly.feature.map.presentation.map.state.MapLocation
import com.falcon.tripingly.feature.map.presentation.map.state.MapModel
import com.falcon.tripingly.feature.map.presentation.map.state.MapNewActivity
import com.falcon.tripingly.feature.map.presentation.map.state.KeptCamera
import com.falcon.tripingly.feature.map.presentation.map.state.MapOpening
import com.falcon.tripingly.feature.map.presentation.map.state.MapPins
import com.falcon.tripingly.feature.map.presentation.map.state.MapRouting
import com.falcon.tripingly.feature.map.presentation.map.state.MapSearch
import com.falcon.tripingly.feature.map.presentation.map.state.MapSelection
import com.falcon.tripingly.feature.map.presentation.map.state.MapSharing
import com.falcon.tripingly.feature.map.presentation.map.state.MapSpots
import com.falcon.tripingly.feature.map.presentation.map.state.MapStopSpot
import com.falcon.tripingly.feature.map.presentation.map.state.Sheet
import com.falcon.tripingly.feature.map.presentation.map.state.activeDayIndex
import com.falcon.tripingly.feature.map.presentation.map.state.isPicking
import com.falcon.tripingly.feature.map.presentation.map.state.pickedAlone
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime

/**
 * One trip on the map. Days and stops come from the cached trip, reloaded from the server on open. The work is
 * split by what it's about: the tapped stop or place ([MapSelection]), stop and day changes ([MapEdits]),
 * place pins ([MapPins]), search ([MapSearch]), routes and the best order ([MapRouting]), the user's location
 * ([MapLocation]), the camera ([MapCamera]), opening the trip as it was left ([MapOpening]), "new" marks on stops
 * ([MapNewActivity]), saving, joining or reporting someone else's trip ([MapSharing]), and my own spots' Retry and Edit
 * spot ([MapSpots]). Here: the day tabs, the sheets and likes.
 */
class MapViewModel(
    tripId: String,
    /** The stop a push opened the trip on; see [MapOpening]. */
    stopId: String?,
    /** A push about a request to join opened the trip: the Members sheet shows. */
    showMembers: Boolean,
    /** A push about the stop's comments opened the trip: they show. */
    showComments: Boolean,
    /** Where this map's camera was, when the map was on screen before this ViewModel; see [MapOpening]. */
    keptCamera: KeptCamera?,
    tripRepository: TripRepository,
    markerRepository: MarkerRepository,
    placeRepository: PlaceRepository,
    spotRepository: SpotRepository,
    routeRepository: RouteRepository,
    private val socialRepository: SocialRepository,
    private val appConfigRepository: AppConfigRepository,
    /** How this trip's map was left: restored when it opens, saved as it changes. */
    mapViews: TripMapViewRepository,
    sessionRepository: SessionRepository,
    /** Whether street routes are unlocked: Pro, as the whole app has it. */
    private val proRepository: ProRepository,
    getCurrentLocationUseCase: GetCurrentLocationUseCase,
    newActivityRepository: NewActivityRepository,
    photoRepository: PhotoRepository,
    /** Where heavier work runs off the main thread: the place pins, worked out while the camera moves. */
    computation: CoroutineDispatcher,
) : ViewModel() {

    private val session = sessionRepository.session
    private val myUserId = (session.value as? SessionState.SignedIn)?.account?.id

    /**
     * The trip as this device has it; null until the device has answered (then [CachedTrip.details] null: not kept here).
     * Watched (its live updates, its query) only while the screen shows the map ([uiState]); the last one read stays.
     */
    private val cachedTrip: StateFlow<CachedTrip?> =
        tripRepository.observeTrip(tripId).map(::CachedTrip).stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
    private val trip: StateFlow<TripDetails?> = cachedTrip.map { it?.details }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    private val context = MapContext(tripId, viewModelScope, trip)
    private val model get() = context.model.value

    private val _events = Channel<MapEvent>(capacity = Channel.BUFFERED)
    val events: Flow<MapEvent> = _events.receiveAsFlow()

    private val camera = MapCamera(context)
    /** Where the map's camera goes; the map view runs each command once. */
    val cameraCommands: Flow<CameraCommand> = camera.commands

    private val selection = MapSelection(context, camera, placeRepository, socialRepository)
    private val edits = MapEdits(
        context, selection, tripRepository, markerRepository, spotRepository,
        myUserId = myUserId,
    ) { sendEvent(MapEvent.StopAdded) }
    private val stopSpot = MapStopSpot(
        context, selection, spotRepository, tripRepository, photoRepository,
        account = { (session.value as? SessionState.SignedIn)?.account },
    )
    private val pins = MapPins(context, placeRepository, spotRepository, appConfigRepository, computation)
    private val location = MapLocation(context, camera, getCurrentLocationUseCase, ::sendEvent)
    private val routes = MapRouting(
        context, camera, selection, routeRepository, markerRepository, ::hasRoutes,
        askForLocation = location::askForRoute,
        showRoutesArePro = { sendEvent(MapEvent.OpenPaywall) },
        showWholePlan = { sendEvent(MapEvent.ShowWholePlan) },
        transitAreas = appConfigRepository.config.map { it.transitAreas }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), appConfigRepository.config.value.transitAreas),
    )
    private val around = MapAround(context, camera, placeRepository, ::hasRoutes, showAroundIsPro = { sendEvent(MapEvent.OpenPaywall) }, showWholePlan = { sendEvent(MapEvent.ShowWholePlan) })
    private val search = MapSearch(context, camera, selection, pins, placeRepository, routeTo = routes::routeToResult)
    private val sharing = MapSharing(context, tripRepository, socialRepository) { sendEvent(MapEvent.NavigateBack) }
    private val opening = MapOpening(context, camera, tripRepository, mapViews, ::hasRoutes, stopId, showMembers, showComments, keptCamera)
    private val joinRequests = MapJoinRequests(context, tripRepository, mapViews)
    private val addToTrip = MapAddToTrip(context, selection, tripRepository, markerRepository) { sendEvent(MapEvent.AddedToMyTrip) }
    private val cardPhotos = MapCardPhotos(context, photoRepository, socialRepository)
    private val spots = MapSpots(
        context, placeRepository, spotRepository, tripRepository,
        account = { (session.value as? SessionState.SignedIn)?.account },
        promotedDays = { appConfigRepository.config.value.spotPromotedDays },
        onPlaceDeleted = { id ->
            selection.closePlace(id)
            around.closeAt(id)
        },
    )
    private val newActivity = MapNewActivity(context, newActivityRepository, pushedStopId = stopId, pushedAboutComments = showComments)

    /** The map's layers and what they were built from, kept until one of those changes. */
    private var layers: Pair<List<Any?>, MapLayersState>? = null

    /**
     * Built off the main thread (pins, route, cards: a few hundred items on every change, up to every frame while Around's
     * ring is dragged), only the newest state when several changes come at once (Shahin 2026-11-17: the map lagged on
     * the main thread after a while).
     *
     * The screen collects it while it shows the map, and the map's work runs only then ([MapContext.whileShown]): the
     * trip watched, its news, join requests, route and card photos. Covered by another screen, the map lets all of it go
     * 5 s later and keeps only this state (Shahin, 2026-12-09: maps open maps).
     */
    val uiState: StateFlow<MapUiState> = context.withShownWork(
        combine(cachedTrip, context.model) { cached, model -> toUiState(cached?.details, model, isTripRead = cached != null) }
            .conflate()
            .flowOn(computation),
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), toUiState(null, model))

    /**
     * The Route button's on/off, straight from the model: a tap shows at once however big the trip is, while [uiState]
     * is still being built off the main thread (Shahin, 2026-11-21).
     */
    val isDayRouteOn: StateFlow<Boolean> = context.model
        .map { it.route.isDayRouteShown }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), model.route.isDayRouteShown)

    fun onAction(action: MapAction) {
        // A visitor's map is about the trip: what finds, filters or routes places doesn't start there, even from a button
        // still on screen for a frame (Shahin, 2026-11-22). Closing them still works.
        if (action.startsPlaceTools() && context.isVisitor()) return
        when (action) {
            is MapAction.MapView -> onMapView(action)
            is MapAction.Header -> onHeader(action)
            is MapAction.Search -> onSearch(action)
            is MapAction.Location -> onLocation(action)
            is MapAction.Days -> onDays(action)
            is MapAction.Plan -> onPlan(action)
            is MapAction.StopCard -> onStopCard(action)
            is MapAction.PlaceCard -> onPlaceCard(action)
            is MapAction.NewSpot.PickCategory -> edits.pickSpotCategory(action.category)
            is MapAction.NewSpot.SetPhoto -> edits.setSpotPhoto(action.photo)
            is MapAction.NewSpot.Create -> if (stopSpot.isOpen) stopSpot.create() else edits.createSpot()
            is MapAction.NewSpot.UseSimilar -> if (stopSpot.isOpen) stopSpot.useSimilar(action.match) else {
                // A spot that's already a stop of the open day opens that stop, not a second stop on it: a place is
                // once a day (2026-11-14), as with a search result.
                val stop = uiState.value.layers.stops.firstOrNull { it.placeId == action.match.place.id }
                if (stop != null) {
                    edits.dropNewSpot()
                    selection.selectMarker(stop)
                } else {
                    edits.useSimilarSpot(action.match)
                }
            }
            is MapAction.NewSpot.MineIsNew -> if (stopSpot.isOpen) stopSpot.mineIsNew() else edits.mineIsNew()
            is MapAction.Spot -> onSpot(action)
            is MapAction.Sheet -> onSheet(action)
            is MapAction.Dialog -> onDialog(action)
            is MapAction.Message -> onMessage(action)
            is MapAction.PlaceFilter -> onPlaceFilter(action)
            is MapAction.Around -> onAround(action)
            is MapAction.PinRoute.GoHere -> routes.goHere()
            is MapAction.PinRoute.Route -> routes.onRouteButton()
            is MapAction.PinRoute.Close -> routes.closeRouteBar()
            is MapAction.PinRoute.Swap -> routes.swapEnds()
            is MapAction.PinRoute.EditEnd -> routes.editEnd(action.isFrom)
            is MapAction.PinRoute.SubmitEnd -> routes.submitEnd()
        }
    }

    private fun onMapView(action: MapAction.MapView) {
        when (action) {
            is MapAction.MapView.Click -> edits.onMapClick(action.coordinates)
            is MapAction.MapView.LongClick -> edits.onMapLongClick(action.coordinates)
            is MapAction.MapView.PlacePinClick -> if (!search.openAddressPin(action.place)) selection.openPlace(action.place)
            is MapAction.MapView.ClusterClick -> camera.moveTo(
                Coordinates(action.cluster.location.lat, action.cluster.location.lng),
                camera.zoom + CLUSTER_ZOOM_STEP,
            )
            is MapAction.MapView.MarkerClick -> selection.selectMarker(action.marker)
            is MapAction.MapView.PinDrop -> routes.routeBetweenPins(action.from, action.to)
            is MapAction.MapView.CameraRest -> onCameraRest(action)
            is MapAction.MapView.CameraMoving -> pins.onCameraMoving(action.bounds, action.zoom)
            is MapAction.MapView.ScreenTouch -> selection.onScreenTouch()
            is MapAction.MapView.UserMove -> {
                camera.onUserMove()
                search.onUserMove()
            }
            is MapAction.MapView.NorthUp -> camera.northUp()
            is MapAction.MapView.LayoutChange -> camera.onLayoutChange()
            is MapAction.MapView.PinHigher -> camera.pinRaise = if (action.isOn) HIGHER_PIN_RAISE else 0.dp
        }
    }

    private fun onHeader(action: MapAction.Header) {
        when (action) {
            is MapAction.Header.Back -> sendEvent(MapEvent.NavigateBack)
            is MapAction.Header.AddDay -> edits.addDay()
            is MapAction.Header.DeleteDay -> openDialog(Dialog.DeleteDay)
            is MapAction.Header.ToggleSave -> sharing.toggleSave()
            is MapAction.Header.ToggleLike -> sharing.toggleLike()
            is MapAction.Header.RequestToJoin -> sharing.requestToJoin()
            is MapAction.Header.CancelJoinRequest -> sharing.cancelJoinRequest()
            is MapAction.Header.OpenMembers -> openSheet(Sheet.Members)
            is MapAction.Header.JoinRequestsSeen -> joinRequests.markSeen()
            is MapAction.Header.ShowJoinRequests -> joinRequests.showAgain()
            is MapAction.Header.OpenJoinRequests -> {
                joinRequests.dismiss()
                openSheet(Sheet.Members)
            }
            is MapAction.Header.OpenOwnerProfile -> trip.value?.trip?.owner?.let { sendEvent(MapEvent.OpenProfile(it.username)) }
            is MapAction.Header.ReportTrip -> sharing.report(ReportTarget.Trip, context.tripId)
            is MapAction.Header.ShareTrip -> trip.value?.trip?.let { sendEvent(MapEvent.ShareTrip(it.name, it.startDate, it.endDate)) }
            is MapAction.Header.LeaveTrip -> sharing.askToLeave()
            is MapAction.Header.AppealTrip -> trip.value?.trip?.let {
                sendEvent(MapEvent.OpenAppeal(AppealItem(AppealTarget.Trip(it.id), it.name, it.hidden?.reason, it.coverThumbUrl)))
            }
        }
    }

    private fun onSearch(action: MapAction.Search) {
        when (action) {
            is MapAction.Search.Open -> search.open()
            is MapAction.Search.QueryChanged -> search.onQueryChanged(action.query)
            is MapAction.Search.ResultClick -> {
                // A place that's already a stop of the open day opens that stop, not a second pin on top of it.
                val stop = action.result.place?.let { place -> uiState.value.layers.stops.firstOrNull { it.placeId == place.id } }
                if (stop != null && !context.model.value.route.isPicking) {
                    search.close()
                    selection.selectMarker(stop)
                } else {
                    search.onResultClick(action.result)
                }
            }
            is MapAction.Search.Submit -> search.submit()
            is MapAction.Search.Close -> search.close()
        }
    }

    private fun onLocation(action: MapAction.Location) {
        when (action) {
            is MapAction.Location.PermissionChecked -> location.onPermissionChecked(action.permission)
            MapAction.Location.Paused -> location.pause()
            is MapAction.Location.LocationSwitched -> location.onLocationSwitched(action.isOn)
            MapAction.Location.TurnOn -> location.turnOn()
            is MapAction.Location.PermissionResult -> location.onPermissionResult(action.permission)
            is MapAction.Location.ConfirmPrompt -> location.confirmPrompt()
            is MapAction.Location.DismissPrompt -> location.dismissPrompt()
            is MapAction.Location.CenterOnUser -> location.centerOnUser()
        }
    }

    private fun onDays(action: MapAction.Days) {
        when (action) {
            is MapAction.Days.Select -> selectDay(action.dayIndex)
            is MapAction.Days.FitDay -> if (!around.frameRing() && !search.frameNamed() && !routes.frameShownRoute()) camera.showOpenDay(also = routes.dayRouteLine())
            is MapAction.Days.TogglePlaces -> pins.setHidden(!model.arePlacesHidden)
        }
    }

    private fun onPlaceFilter(action: MapAction.PlaceFilter) {
        when (action) {
            is MapAction.PlaceFilter.Toggle -> context.update { it.copy(placeFilter = it.placeFilter.copy(isOpen = !it.placeFilter.isOpen)) }
            is MapAction.PlaceFilter.ToggleCategory -> pins.setFilter(
                action.category?.let { model.placeFilter.categories.pickedAlone(it) }.orEmpty(),
            )
            is MapAction.PlaceFilter.ToggleMySpots -> pins.setShowsMySpots(!model.placeFilter.showsMySpots)
            // Spotlight's chip: a trip map shows no new spots.
            is MapAction.PlaceFilter.ToggleNewSpots -> Unit
        }
    }

    private fun onAround(action: MapAction.Around) {
        when (action) {
            is MapAction.Around.Open -> around.open()
            is MapAction.Around.Close -> around.close()
            is MapAction.Around.ToggleCategory -> around.toggleCategory(action.category)
            is MapAction.Around.SetRadius -> around.setRadius(action.meters, action.isFinal)
            is MapAction.Around.PlaceClick -> selection.openPlace(action.place)
            // Adding works as from along the way: to the open day, the whole plan shows.
            is MapAction.Around.Add -> routes.addAlongTheWay(action.place)
        }
    }

    private fun onPlan(action: MapAction.Plan) {
        when (action) {
            is MapAction.Plan.RemoveStop -> edits.removeMarker(action.markerId)
            is MapAction.Plan.ClearAll -> openDialog(Dialog.ClearDay)
            is MapAction.Plan.ToggleRoute -> routes.toggleDayRoute()
            is MapAction.Plan.RetryRoute -> routes.retryRoute()
            is MapAction.Plan.SelectTravelMode -> routes.selectTravelMode(action.mode)
            is MapAction.Plan.FindBestOrder -> routes.findBestOrder()
            is MapAction.Plan.AlongTheWayClick -> selection.openPlace(action.place)
            is MapAction.Plan.AddAlongTheWay -> routes.addAlongTheWay(action.place)
            is MapAction.Plan.ToggleAlongCategory -> routes.toggleAlongCategory(action.category)
            is MapAction.Plan.ClosePointRoute -> routes.closePointRoute()
            is MapAction.Plan.OpenLeaveAt -> routes.openLeaveAt()
            is MapAction.Plan.OpenTransitSteps -> if (model.route.plan?.route?.legs.orEmpty().any { it.steps.isNotEmpty() }) openSheet(Sheet.TransitSteps)
            is MapAction.Plan.OpenTransitHandOff -> if (model.route.transitNote != null) openSheet(Sheet.TransitHandOff)
        }
    }

    private fun onStopCard(action: MapAction.StopCard) {
        when (action) {
            is MapAction.StopCard.ToggleHot -> toggleStopHot(action.markerId)
            is MapAction.StopCard.HotSeen -> newActivity.seenHot(action.markerId)
            is MapAction.StopCard.OpenPhotos -> selection.selectedMarkerId?.let { openSheet(Sheet.StopPhotos(it, fromDetails = isDetailsOpen())) }
            is MapAction.StopCard.OpenComments -> selection.selectedMarkerId?.let { openSheet(Sheet.StopComments(it, fromDetails = isDetailsOpen())) }
            is MapAction.StopCard.OpenDetails -> if (selection.selectedMarkerId != null) openSheet(Sheet.Details)
            is MapAction.StopCard.Report -> selection.selectedMarkerId?.let { sharing.report(ReportTarget.Marker, it) }
            is MapAction.StopCard.Add -> addToTrip.open(fromDetails = isDetailsOpen())
        }
    }

    private fun onPlaceCard(action: MapAction.PlaceCard) {
        when (action) {
            is MapAction.PlaceCard.Add -> if (context.canEdit()) edits.addPlace() else addToTrip.open(fromDetails = isDetailsOpen())
            // Not for an address from search: it isn't one of our places yet.
            is MapAction.PlaceCard.OpenTrips -> openSheet(Sheet.SpotTrips(action.placeId, action.count, context.shownTripId, fromDetails = isDetailsOpen()))
            is MapAction.PlaceCard.Report -> sharing.report(ReportTarget.Place, action.placeId)
            is MapAction.PlaceCard.OpenPhotos -> selection.selectedPlace?.takeIf { it.address == null }?.let { openSheet(Sheet.PlacePhotos(it.place, fromDetails = isDetailsOpen(), canAdd = it.details?.canAddPhotos ?: true)) }
            is MapAction.PlaceCard.OpenImage -> selection.openPlaceImage(action.index)
            is MapAction.PlaceCard.OpenDetails -> if (selection.selectedPlace != null) openSheet(Sheet.Details)
            is MapAction.PlaceCard.ToggleHot -> selection.togglePlaceHot()
        }
    }

    private fun onSpot(action: MapAction.Spot) {
        when (action) {
            is MapAction.Spot.Edit -> spots.openEdit(action.placeId, fromDetails = isDetailsOpen())
            is MapAction.Spot.PickCategory -> spots.pickCategory(action.category)
            is MapAction.Spot.Save -> spots.save()
            is MapAction.Spot.ConfirmSave -> spots.confirmSave()
            is MapAction.Spot.DismissSave -> spots.dismissSave()
            is MapAction.Spot.KeepName -> spots.keepName()
            is MapAction.Spot.PutOnSpotlight -> spots.putOnSpotlight(action.placeId, action.name)
            is MapAction.Spot.ConfirmPutOnSpotlight -> spots.confirmPutOnSpotlight()
            is MapAction.Spot.DismissPutOnSpotlight -> spots.dismissPutOnSpotlight()
            is MapAction.Spot.FromStop -> stopSpot.open(action.markerId)
            is MapAction.Spot.Leave -> spots.leave(action.placeId, action.name)
            is MapAction.Spot.ConfirmLeave -> spots.confirmLeave()
            is MapAction.Spot.DismissLeave -> spots.dismissLeave()
            is MapAction.Spot.Delete -> spots.delete(action.placeId, action.name)
            is MapAction.Spot.ConfirmDelete -> spots.confirmDelete()
            is MapAction.Spot.DismissDelete -> spots.dismissDelete()
            is MapAction.Spot.Vote -> spots.vote(action.placeId, action.real)
            is MapAction.Spot.OpenComments -> context.update { it.copy(sheet = Sheet.SpotComments(action.placeId, action.name, fromDetails = isDetailsOpen())) }
        }
    }

    private fun onSheet(action: MapAction.Sheet) {
        when (action) {
            is MapAction.Sheet.ClosePlaceImage -> selection.openPlaceImage(null)
            is MapAction.Sheet.ReportPhoto -> sharing.reportPhoto(action.photo)
            is MapAction.Sheet.Appeal -> sendEvent(MapEvent.OpenAppeal(action.item))
            is MapAction.Sheet.OpenProfile -> sendEvent(MapEvent.OpenProfile(action.username))
            is MapAction.Sheet.PickTrip -> addToTrip.pickTrip(action.tripId)
            is MapAction.Sheet.PickDay -> addToTrip.pickDay(action.dayId)
            is MapAction.Sheet.CloseAll -> context.update { it.copy(sheet = null) }
            // The days go back to the trips, Edit spot's own sheets to it; the rest to the details they were opened from.
            is MapAction.Sheet.Back -> when {
                (model.sheet as? Sheet.AddToTrip)?.trip != null -> addToTrip.backToTrips()
                !spots.back() -> backToDetails()
            }
        }
    }

    private fun onDialog(action: MapAction.Dialog) {
        when (action) {
            is MapAction.Dialog.Confirm -> if (model.dialog == Dialog.LeaveTrip) sharing.leave() else edits.confirm()
            is MapAction.Dialog.DeleteAnyway -> edits.deleteAnyway()
            is MapAction.Dialog.SendReport -> sharing.sendReport(action.reason)
            is MapAction.Dialog.ApplyBestOrder -> routes.applyBestOrder()
            is MapAction.Dialog.PickTransitTime -> routes.pickTransitTime(LocalTime(action.hour, action.minute), action.isArriveBy)
            is MapAction.Dialog.DismissConfirm,
            is MapAction.Dialog.DismissDeleteAnyway,
            is MapAction.Dialog.DismissReport,
            is MapAction.Dialog.DismissBestOrder,
            is MapAction.Dialog.DismissLeaveAt -> closeDialog()
        }
    }

    private fun onMessage(action: MapAction.Message) {
        when (action) {
            is MapAction.Message.Shown -> context.showMessage(null)
            is MapAction.Message.RetryFailedChanges -> edits.retryFailedChanges()
        }
    }

    private fun toUiState(details: TripDetails?, model: MapModel, isTripRead: Boolean = false): MapUiState {
        val config = appConfigRepository.config.value
        val mapper = MapStateMapper(details, model, config, myUserId, isTripRead, isTripMap = true)
        // Most changes (a search keystroke, a message, a sheet, a drag of Around's ring) don't touch the map: its ~150
        // pins aren't built again.
        val inputs = listOf(details, model.activeDayIndex, model.route, model.pins, model.selection, model.location.permission, model.news, model.arePlacesHidden, model.around?.copy(radiusMeters = 0), model.placeFilter.categories, model.placeFilter.name, model.search?.addresses.orEmpty(), config,
            // The stops read these too (spinning title, removing, spot on the map).
            model.namingStopIds, model.removingStopIds, model.stopPlaces)
        val layers = layers?.takeIf { it.first == inputs }?.second ?: mapper.layers().also { layers = inputs to it }
        return mapper.map(layers)
    }

    private fun onCameraRest(action: MapAction.MapView.CameraRest) {
        camera.onRest(action.coordinates, action.zoom, action.bounds)
        selection.onCameraRest()
        action.bounds?.let { pins.onCameraRest(it, action.zoom) }
    }

    private fun selectDay(index: Int) {
        selection.closeStop()
        // The camera stays where it is (Shahin, 2026-10-22); the fit-day button frames the day.
        context.update { it.copy(activeDayIndex = index, dialog = it.dialog.takeUnless { dialog -> dialog is Dialog.BestOrder }) }
    }

    private fun openSheet(sheet: Sheet) = context.update { it.copy(sheet = sheet) }

    /** One sheet at a time: one opened from the details goes back to them, while their stop or place is still open. */
    private fun backToDetails() = context.update { model ->
        model.copy(sheet = if (model.sheet?.fromDetails == true && model.selection != null) Sheet.Details else null)
    }

    private fun isDetailsOpen() = model.sheet == Sheet.Details

    private fun openDialog(dialog: Dialog) = context.update { it.copy(dialog = dialog) }

    private fun closeDialog() = context.update { it.copy(dialog = null) }

    /** A stop's flame marks its place hot; shows at once, see [SocialRepository.setHot]. */
    private fun toggleStopHot(markerId: String) {
        val stop = context.days().firstNotNullOfOrNull { day -> day.markers.firstOrNull { it.id == markerId } } ?: return
        if (!stop.canMarkHot) return
        viewModelScope.launch {
            val result = socialRepository.setHot(stop.placeId, hot = !stop.hotByMe)
            if (result is AppResult.Error) context.showMessage(result.error.toUiText(Res.string.map_error_hot))
        }
    }

    /** Routes along streets are Tripinly Pro; the server decides, [ProRepository.isPro] tells the app. */
    private fun hasRoutes(): Boolean = proRepository.isPro.value

    private fun sendEvent(event: MapEvent) {
        _events.trySend(event)
    }

    private companion object {
        /** A tapped cluster opens up into its places. */
        const val CLUSTER_ZOOM_STEP = 2f
        /** How much higher a tapped pin goes above a fully open plan sheet with a route (Shahin, 2026-12-07). */
        val HIGHER_PIN_RAISE = 40.dp
    }
}

/**
 * Finding, filtering or routing places: off on a visitor's map ([MapContext.isVisitor]). Go here stays (Shahin,
 * 2026-12-07), but its route's ends can't be picked again there, as on the spot map.
 */
private fun MapAction.startsPlaceTools(): Boolean = when (this) {
    MapAction.Search.Open, MapAction.Days.TogglePlaces, MapAction.Around.Open, MapAction.PinRoute.Route, is MapAction.PinRoute.EditEnd -> true
    is MapAction.PlaceFilter, is MapAction.Plan.AlongTheWayClick, is MapAction.Plan.AddAlongTheWay, is MapAction.Plan.ToggleAlongCategory -> true
    else -> false
}

/** What this device keeps of the trip, once it has looked: [details] null when it keeps nothing. */
private class CachedTrip(val details: TripDetails?)

package com.falcon.tripingly.feature.map.presentation.spotlight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.data.account.SessionRepository
import com.falcon.tripingly.core.data.billing.ProRepository
import com.falcon.tripingly.core.data.config.AppConfigRepository
import com.falcon.tripingly.core.data.photos.PhotoRepository
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.routing.RouteRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.data.trips.MarkerRepository
import com.falcon.tripingly.core.data.trips.TripRepository
import com.falcon.tripingly.core.location.GetCurrentLocationUseCase
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.location.permission.LocationPermission
import com.falcon.tripingly.core.model.account.SessionState
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.trip.TripDetails
import com.falcon.tripingly.feature.map.presentation.component.CameraCommand
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapEvent
import com.falcon.tripingly.feature.map.presentation.map.MapStateMapper
import com.falcon.tripingly.feature.map.presentation.map.MapUiState
import com.falcon.tripingly.feature.map.presentation.map.state.KeptCamera
import com.falcon.tripingly.feature.map.presentation.map.state.MapAddToTrip
import com.falcon.tripingly.feature.map.presentation.map.state.MapAround
import com.falcon.tripingly.feature.map.presentation.map.state.MapCamera
import com.falcon.tripingly.feature.map.presentation.map.state.MapCardPhotos
import com.falcon.tripingly.feature.map.presentation.map.state.MapContext
import com.falcon.tripingly.feature.map.presentation.map.state.MapLocation
import com.falcon.tripingly.feature.map.presentation.map.state.MapModel
import com.falcon.tripingly.feature.map.presentation.map.state.MapNewSpot
import com.falcon.tripingly.feature.map.presentation.map.state.MapPins
import com.falcon.tripingly.feature.map.presentation.map.state.MapRouting
import com.falcon.tripingly.feature.map.presentation.map.state.MapSearch
import com.falcon.tripingly.feature.map.presentation.map.state.MapSelection
import com.falcon.tripingly.feature.map.presentation.map.state.MapSharing
import com.falcon.tripingly.feature.map.presentation.map.state.MapSpots
import com.falcon.tripingly.feature.map.presentation.map.state.Sheet
import com.falcon.tripingly.feature.map.presentation.map.state.pickedAlone
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalTime

/**
 * Spotlight (two worlds, Shahin 2026-12-13): the map of every listed spot, new and approved ones too, opened from
 * Explore's Spotlight button. Grown from the spot map: the same parts on a map without a trip, with the trip map's place
 * pins, search and filter (with "New" next to "My spots") asking for Spotlight's places. A tapped pin opens its card
 * with its photos, Go here, Around, its details and the + onto one of my trips. A spot opened from Explore or a profile
 * still opens on its own map ([com.falcon.tripingly.feature.map.presentation.spot.SpotMapViewModel]).
 */
class SpotlightViewModel(
    /** Where the camera was when Spotlight showed before this ViewModel (see MapOpening's KeptCamera); null: where I am. */
    keptCamera: KeptCamera?,
    placeRepository: PlaceRepository,
    socialRepository: SocialRepository,
    spotRepository: SpotRepository,
    tripRepository: TripRepository,
    markerRepository: MarkerRepository,
    routeRepository: RouteRepository,
    private val appConfigRepository: AppConfigRepository,
    sessionRepository: SessionRepository,
    /** Whether Go here and Around are unlocked: Pro, as the whole app has it. */
    private val proRepository: ProRepository,
    getCurrentLocationUseCase: GetCurrentLocationUseCase,
    photoRepository: PhotoRepository,
    /** Where the screen's state and the pins are built, off the main thread. */
    computation: CoroutineDispatcher,
) : ViewModel() {

    private val myUserId = (sessionRepository.session.value as? SessionState.SignedIn)?.account?.id

    /** A map without a trip: no stops, no days, nothing to edit. */
    private val context = MapContext(tripId = "", scope = viewModelScope, trip = MutableStateFlow<TripDetails?>(null))
    private val model get() = context.model.value

    private val _events = Channel<MapEvent>(capacity = Channel.BUFFERED)
    val events: Flow<MapEvent> = _events.receiveAsFlow()

    private val camera = MapCamera(context)
    /** Where the map's camera goes; the map view runs each command once. */
    val cameraCommands: Flow<CameraCommand> = camera.commands

    private val selection = MapSelection(context, camera, placeRepository, socialRepository)
    private val pins = MapPins(context, placeRepository, spotRepository, appConfigRepository, computation, isSpotlight = true)
    private val location = MapLocation(context, camera, getCurrentLocationUseCase, ::sendEvent)
    private val routes = MapRouting(
        context, camera, selection, routeRepository, markerRepository, ::hasRoutes,
        askForLocation = location::askForRoute,
        showRoutesArePro = { sendEvent(MapEvent.OpenPaywall) },
        showWholePlan = {},
        transitAreas = appConfigRepository.config.map { it.transitAreas }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), appConfigRepository.config.value.transitAreas),
    )
    private val around = MapAround(context, camera, placeRepository, ::hasRoutes, showAroundIsPro = { sendEvent(MapEvent.OpenPaywall) }, showWholePlan = {})
    private val search = MapSearch(context, camera, selection, pins, placeRepository, routeTo = routes::routeToResult, isSpotlight = true)
    private val sharing = MapSharing(context, tripRepository, socialRepository) { sendEvent(MapEvent.NavigateBack) }
    private val addToTrip = MapAddToTrip(context, selection, tripRepository, markerRepository) { sendEvent(MapEvent.AddedToMyTrip) }
    private val cardPhotos = MapCardPhotos(context, photoRepository, socialRepository)
    private val newSpot = MapNewSpot(
        context, selection, placeRepository, spotRepository, photoRepository,
        account = { (sessionRepository.session.value as? SessionState.SignedIn)?.account },
    )
    private val spots = MapSpots(
        context, placeRepository, spotRepository, tripRepository,
        account = { (sessionRepository.session.value as? SessionState.SignedIn)?.account },
        promotedDays = { appConfigRepository.config.value.spotPromotedDays },
        onPlaceDeleted = { id ->
            selection.closePlace(id)
            around.closeAt(id)
        },
    )

    /** The map's work (the pins, the route to load, the card's photos) runs while the screen collects it; see MapViewModel.uiState. */
    val uiState: StateFlow<MapUiState> = context.withShownWork(context.model.map(::toUiState).conflate().flowOn(computation))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), toUiState(model))

    init {
        open(keptCamera)
    }

    fun onAction(action: MapAction) {
        when (action) {
            is MapAction.MapView -> onMapView(action)
            is MapAction.Header.Back -> sendEvent(MapEvent.NavigateBack)
            is MapAction.Search -> onSearch(action)
            is MapAction.Location -> onLocation(action)
            is MapAction.Days.FitDay -> fit()
            is MapAction.PlaceFilter -> onPlaceFilter(action)
            is MapAction.Around -> onAround(action)
            is MapAction.PinRoute.GoHere -> routes.goHere()
            is MapAction.PinRoute.Close -> routes.closeRouteBar()
            is MapAction.Plan -> onPlan(action)
            is MapAction.PlaceCard -> onPlaceCard(action)
            is MapAction.NewSpot -> onNewSpot(action)
            is MapAction.Spot -> onSpot(action)
            is MapAction.Sheet -> onSheet(action)
            is MapAction.Dialog -> onDialog(action)
            is MapAction.Message.Shown -> context.showMessage(null)
            // No trip: no stops, days or members.
            else -> Unit
        }
    }

    private fun onMapView(action: MapAction.MapView) {
        when (action) {
            is MapAction.MapView.PlacePinClick -> if (!search.openAddressPin(action.place)) selection.openPlace(action.place)
            is MapAction.MapView.ClusterClick -> camera.moveTo(
                Coordinates(action.cluster.location.lat, action.cluster.location.lng),
                camera.zoom + CLUSTER_ZOOM_STEP,
            )
            is MapAction.MapView.CameraRest -> {
                camera.onRest(action.coordinates, action.zoom, action.bounds)
                selection.onCameraRest()
                action.bounds?.let { pins.onCameraRest(it, action.zoom) }
            }
            is MapAction.MapView.CameraMoving -> pins.onCameraMoving(action.bounds, action.zoom)
            is MapAction.MapView.LongClick -> newSpot.open(action.coordinates)
            is MapAction.MapView.PinDrop -> routes.routeBetweenPins(action.from, action.to)
            is MapAction.MapView.ScreenTouch -> selection.onScreenTouch()
            is MapAction.MapView.UserMove -> {
                movedByHand = true
                camera.onUserMove()
                search.onUserMove()
            }
            is MapAction.MapView.NorthUp -> camera.northUp()
            is MapAction.MapView.LayoutChange -> camera.onLayoutChange()
            else -> Unit
        }
    }

    private fun onSearch(action: MapAction.Search) {
        when (action) {
            is MapAction.Search.Open -> search.open()
            is MapAction.Search.QueryChanged -> search.onQueryChanged(action.query)
            is MapAction.Search.ResultClick -> search.onResultClick(action.result)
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

    private fun onPlaceFilter(action: MapAction.PlaceFilter) {
        when (action) {
            is MapAction.PlaceFilter.Toggle -> context.update { it.copy(placeFilter = it.placeFilter.copy(isOpen = !it.placeFilter.isOpen)) }
            is MapAction.PlaceFilter.ToggleCategory -> pins.setFilter(action.category?.let { model.placeFilter.categories.pickedAlone(it) }.orEmpty())
            is MapAction.PlaceFilter.ToggleMySpots -> pins.setShowsMySpots(!model.placeFilter.showsMySpots)
            is MapAction.PlaceFilter.ToggleNewSpots -> pins.setShowsNewSpots(!model.placeFilter.showsNewSpots)
        }
    }

    private fun onAround(action: MapAction.Around) {
        when (action) {
            is MapAction.Around.Open -> around.open()
            is MapAction.Around.Close -> around.close()
            is MapAction.Around.ToggleCategory -> around.toggleCategory(action.category)
            is MapAction.Around.SetRadius -> around.setRadius(action.meters, action.isFinal)
            is MapAction.Around.PlaceClick -> selection.openPlace(action.place)
            // No day to add it to: its card's + puts it on one of my trips.
            is MapAction.Around.Add -> Unit
        }
    }

    private fun onPlan(action: MapAction.Plan) {
        when (action) {
            is MapAction.Plan.RetryRoute -> routes.retryRoute()
            is MapAction.Plan.SelectTravelMode -> routes.selectTravelMode(action.mode)
            is MapAction.Plan.AlongTheWayClick -> selection.openPlace(action.place)
            is MapAction.Plan.ToggleAlongCategory -> routes.toggleAlongCategory(action.category)
            is MapAction.Plan.ClosePointRoute -> routes.closePointRoute()
            is MapAction.Plan.OpenLeaveAt -> routes.openLeaveAt()
            is MapAction.Plan.OpenTransitSteps -> if (model.route.plan?.route?.legs.orEmpty().any { it.steps.isNotEmpty() }) context.update { it.copy(sheet = Sheet.TransitSteps) }
            else -> Unit
        }
    }

    private fun onPlaceCard(action: MapAction.PlaceCard) {
        when (action) {
            is MapAction.PlaceCard.Add -> addToTrip.open(fromDetails = isDetailsOpen())
            is MapAction.PlaceCard.OpenTrips -> context.update { it.copy(sheet = Sheet.SpotTrips(action.placeId, action.count, fromDetails = isDetailsOpen())) }
            is MapAction.PlaceCard.Report -> sharing.report(ReportTarget.Place, action.placeId)
            is MapAction.PlaceCard.OpenPhotos -> selection.selectedPlace?.takeIf { it.address == null }?.let { place ->
                context.update { it.copy(sheet = Sheet.PlacePhotos(place.place, fromDetails = isDetailsOpen(), canAdd = place.details?.canAddPhotos ?: true)) }
            }
            is MapAction.PlaceCard.OpenImage -> selection.openPlaceImage(action.index)
            is MapAction.PlaceCard.OpenDetails -> if (selection.selectedPlace != null) context.update { it.copy(sheet = Sheet.Details) }
            is MapAction.PlaceCard.ToggleHot -> selection.togglePlaceHot()
        }
    }

    /** The new spot card: a spot on Spotlight, outside any trip. */
    private fun onNewSpot(action: MapAction.NewSpot) {
        when (action) {
            is MapAction.NewSpot.PickCategory -> newSpot.pickCategory(action.category)
            is MapAction.NewSpot.SetPhoto -> newSpot.setPhoto(action.photo)
            is MapAction.NewSpot.Create -> newSpot.create()
            is MapAction.NewSpot.UseSimilar -> newSpot.useSimilar(action.match)
            is MapAction.NewSpot.MineIsNew -> newSpot.mineIsNew()
        }
    }

    /** A spot's details: my spot's Edit spot, Put on Spotlight, Leave and Delete; the real question; its comments. */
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
            // Spotlight has no stops.
            is MapAction.Spot.FromStop -> Unit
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
                !spots.back() -> context.update { it.copy(sheet = if (it.sheet?.fromDetails == true && it.selection != null) Sheet.Details else null) }
            }
        }
    }

    private fun onDialog(action: MapAction.Dialog) {
        when (action) {
            is MapAction.Dialog.SendReport -> sharing.sendReport(action.reason)
            is MapAction.Dialog.PickTransitTime -> routes.pickTransitTime(LocalTime(action.hour, action.minute), action.isArriveBy)
            is MapAction.Dialog.DismissReport, is MapAction.Dialog.DismissLeaveAt -> context.update { it.copy(dialog = null) }
            else -> Unit
        }
    }

    /** A finger moved the map: the location's late answer on open leaves the camera alone. */
    private var movedByHand = false

    /**
     * Where Spotlight opens: where its camera was ([keptCamera]), else where I am if the device says so within a moment,
     * else the map as it is. Never asked before, it asks for the location first (Shahin, 2026-12-13): the map shows as
     * it is behind the system's prompt and goes to me once I allow it, unless I moved it meanwhile. Once asked, only
     * the location button asks again.
     */
    private fun open(keptCamera: KeptCamera?) {
        if (keptCamera != null) return camera.moveTo(keptCamera.target, keptCamera.zoom)
        viewModelScope.launch {
            // The screen reads the permission as it shows.
            val permission = withTimeoutOrNull(PERMISSION_READ_WAIT) { context.model.first { it.location.permission != null } }?.location?.permission
            if (permission == LocationPermission.NotAsked) return@launch askOnOpen()
            val here = withTimeoutOrNull(FIRST_FIX_WAIT) {
                context.model.first { model ->
                    val location = model.location
                    val canTell = location.permission == null || location.permission == LocationPermission.Granted
                    location.current != null || !canTell || location.isSwitchedOff
                }.location.current
            }
            if (here != null) camera.moveTo(here, OPEN_ZOOM) else camera.showAsItIs()
        }
    }

    /** [open]'s system prompt: the map shows at once, then goes to my first location if I allow it in time. */
    private suspend fun askOnOpen() {
        camera.showAsItIs()
        location.askQuietly()
        val here = withTimeoutOrNull(ANSWER_WAIT) {
            context.model.first { model ->
                val location = model.location
                val refused = location.permission != null && location.permission != LocationPermission.NotAsked && location.permission != LocationPermission.Granted
                location.current != null || refused || location.isSwitchedOff
            }.location.current
        }
        if (here != null && !movedByHand) camera.moveTo(here, OPEN_ZOOM)
    }

    /** The fit button: the ring while Around shows, else the places searched by name, else Go here's route. */
    private fun fit() {
        if (!around.frameRing() && !search.frameNamed()) routes.frameShownRoute()
    }

    private fun isDetailsOpen() = model.sheet == Sheet.Details

    /** Go here and Around are Tripinly Pro; the server decides, [ProRepository.isPro] tells the app. */
    private fun hasRoutes(): Boolean = proRepository.isPro.value

    private fun sendEvent(event: MapEvent) {
        _events.trySend(event)
    }

    private fun toUiState(model: MapModel): MapUiState =
        MapStateMapper(details = null, model = model, config = appConfigRepository.config.value, myUserId = myUserId, isSpotlight = true).map()

    private companion object {
        /** A tapped cluster opens up into its places. */
        const val CLUSTER_ZOOM_STEP = 2f
        /** A few streets around where I am. */
        const val OPEN_ZOOM = 14f
        /** How long Spotlight waits for where I am before it opens as it is. */
        val FIRST_FIX_WAIT = 3.seconds
        /** How long it waits for the screen to read the permission. */
        val PERMISSION_READ_WAIT = 1.seconds
        /** How long the answer to the prompt on open and the first location after it may take to still move the camera. */
        val ANSWER_WAIT = 60.seconds
    }
}

package com.falcon.tripingly.feature.map.presentation.spot

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.common.result.onSuccess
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
import com.falcon.tripingly.core.model.account.SessionState
import com.falcon.tripingly.core.model.config.AppConfig
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.MySpot
import com.falcon.tripingly.core.model.place.RealQuestion
import com.falcon.tripingly.core.model.place.hasSpotComments
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.social.HotState
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.TripDetails
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_error_hot
import com.falcon.tripingly.feature.map.generated.resources.map_error_load_spot
import com.falcon.tripingly.feature.map.presentation.component.CameraCommand
import com.falcon.tripingly.feature.map.presentation.component.PlacePin
import com.falcon.tripingly.feature.map.presentation.component.placePinSize
import com.falcon.tripingly.feature.map.presentation.component.withPhotos
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapEvent
import com.falcon.tripingly.feature.map.presentation.map.MapSheet
import com.falcon.tripingly.feature.map.presentation.map.MapStateMapper
import com.falcon.tripingly.feature.map.presentation.map.MapUiState
import com.falcon.tripingly.feature.map.presentation.map.PinAdd
import com.falcon.tripingly.feature.map.presentation.map.PinRoutesState
import com.falcon.tripingly.feature.map.presentation.map.pinRoutes
import com.falcon.tripingly.feature.map.presentation.map.metersTo
import com.falcon.tripingly.feature.map.presentation.map.state.MapAddToTrip
import com.falcon.tripingly.feature.map.presentation.map.state.MapAround
import com.falcon.tripingly.feature.map.presentation.map.state.MapCamera
import com.falcon.tripingly.feature.map.presentation.map.state.MapCardPhotos
import com.falcon.tripingly.feature.map.presentation.map.state.MapContext
import com.falcon.tripingly.feature.map.presentation.map.state.MapLocation
import com.falcon.tripingly.feature.map.presentation.map.state.MapModel
import com.falcon.tripingly.feature.map.presentation.map.state.MapRouting
import com.falcon.tripingly.feature.map.presentation.map.state.MapSelection
import com.falcon.tripingly.feature.map.presentation.map.state.MapSharing
import com.falcon.tripingly.feature.map.presentation.map.state.MapSpots
import com.falcon.tripingly.feature.map.presentation.map.state.Selection
import com.falcon.tripingly.feature.map.presentation.map.state.Sheet
import com.falcon.tripingly.feature.map.presentation.map.state.isGoingTo
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime

/**
 * One spot on its own map (Shahin, 2026-11-23): "the map is the card". Its pin with its card (the photos and the credit),
 * its name, owner and numbers in the header, and its buttons in the bottom bar: its photos, Go here, Around (both
 * Tripinly Pro), its details and the green + onto one of my trips. No other pins. The trip map's parts do the work
 * (camera, selection, location, routes, Around, add to trip, the card's photos, reports), on a map without a trip; one
 * card shows at a time: a place found around the spot opens a view-only card in its place.
 */
class SpotMapViewModel(
    private val placeId: String,
    /** Opened from a push about its comments (`tripinly://places/{id}/comments`): they open once the spot is there. */
    private var showComments: Boolean = false,
    private val placeRepository: PlaceRepository,
    private val socialRepository: SocialRepository,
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
    /** Where the screen's state is built, off the main thread (Around's ring changes it every frame while dragged). */
    computation: CoroutineDispatcher,
) : ViewModel() {

    private val myUserId = (sessionRepository.session.value as? SessionState.SignedIn)?.account?.id

    /** A map without a trip: no stops, no days, nothing to edit. */
    private val context = MapContext(tripId = "", scope = viewModelScope, trip = MutableStateFlow<TripDetails?>(null))
    private val model get() = context.model.value

    private val spot = MutableStateFlow(SpotModel())

    private val _events = Channel<MapEvent>(capacity = Channel.BUFFERED)
    val events: Flow<MapEvent> = _events.receiveAsFlow()

    private val camera = MapCamera(context)
    /** Where the map's camera goes; the map view runs each command once. */
    val cameraCommands: Flow<CameraCommand> = camera.commands

    private val selection = MapSelection(context, camera, placeRepository, socialRepository, livePlaceElsewhere = placeId)
    private val location = MapLocation(context, camera, getCurrentLocationUseCase, ::sendEvent)
    private val routes = MapRouting(
        context, camera, selection, routeRepository, markerRepository, ::hasRoutes,
        askForLocation = location::askForRoute,
        showRoutesArePro = { sendEvent(MapEvent.OpenPaywall) },
        // The spot sheet opens and closes only by hand (Shahin, 2026-12-07): a route or Around only adds its row.
        showWholePlan = {},
        transitAreas = appConfigRepository.config.map { it.transitAreas }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), appConfigRepository.config.value.transitAreas),
    )
    private val around = MapAround(context, camera, placeRepository, ::hasRoutes, showAroundIsPro = { sendEvent(MapEvent.OpenPaywall) }, showWholePlan = {})
    private val sharing = MapSharing(context, tripRepository, socialRepository) { sendEvent(MapEvent.NavigateBack) }
    private val addToTrip = MapAddToTrip(context, selection, tripRepository, markerRepository) { addedPlaceId ->
        // Now in one of my trips, which "In N trips" counts too: ask again for the count and covers.
        if (addedPlaceId == placeId) viewModelScope.launch { placeRepository.place(placeId).onSuccess { details -> spot.update { it.copy(details = details) } } }
        sendEvent(MapEvent.AddedToMyTrip)
    }
    private val cardPhotos = MapCardPhotos(context, photoRepository, socialRepository)
    /** My own spot's Retry and Edit spot, also for the spot itself, whose details the spot map keeps in [spot]. */
    private val spots = MapSpots(
        context, placeRepository, spotRepository, tripRepository,
        account = { (sessionRepository.session.value as? SessionState.SignedIn)?.account },
        promotedDays = { appConfigRepository.config.value.spotPromotedDays },
        ownDetails = { id -> spot.value.details?.takeIf { it.id == id } },
        onPlaceChanged = { details ->
            // The pin stays the one the map has when an answer comes without it.
            if (details.id == placeId) spot.update { it.copy(details = details.copy(pin = details.pin ?: it.details?.pin)) }
        },
        onPlaceDeleted = { id -> if (id == placeId) sendEvent(MapEvent.NavigateBack) else around.closeAt(id) },
    )

    private var loadJob: Job? = null
    private var hotJob: Job? = null
    /** What the server last confirmed of the flame, before the taps on their way. */
    private var confirmedHot: HotState? = null

    /** The map's work (the route to load, the card's photos) runs while the screen collects it; see MapViewModel.uiState. */
    val uiState: StateFlow<SpotMapUiState> = context.withShownWork(combine(context.model, spot, ::toUiState).conflate().flowOn(computation))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), toUiState(model, spot.value))

    init {
        load()
        // A flame from another screen, or a count the server sends live, shows here too; a tap still on its way wins.
        viewModelScope.launch {
            socialRepository.hotChanges.collect { change ->
                if (change.placeId != placeId || hotJob?.isActive == true) return@collect
                val hot = HotState(change.hotByMe ?: spot.value.hot?.hot ?: false, change.hotCount)
                confirmedHot = hot
                spot.update { it.copy(hot = hot) }
            }
        }
        // The spot is live while its map shows (Shahin, 2026-12-13: "literally every social change on it should be live"):
        // what others change on it (flames, comments, its state, an edit) shows here, the camera staying where it is.
        // Its photos are its card's and Photos sheet's to follow.
        context.whileShown {
            socialRepository.placeChanges(placeId).conflate().collect { refreshSpot() }
        }
    }

    /** The spot's details again after someone else changed it; the pin the map has stays, and a flame tap on its way wins. */
    private suspend fun refreshSpot() {
        val details = (placeRepository.place(placeId) as? AppResult.Success)?.data ?: return
        val isTapping = hotJob?.isActive == true
        if (!isTapping) confirmedHot = HotState(details.hotByMe, details.hotCount)
        spot.update { it.copy(details = details.copy(pin = details.pin ?: it.details?.pin), hot = if (isTapping) it.hot else confirmedHot) }
    }

    /** The spot map's own buttons. */
    fun onAction(action: SpotMapAction) {
        when (action) {
            SpotMapAction.Back -> sendEvent(MapEvent.NavigateBack)
            SpotMapAction.Retry -> load()
            SpotMapAction.ToggleHot -> toggleHot()
            SpotMapAction.OpenOwner -> spot.value.details?.addedBy?.let { sendEvent(MapEvent.OpenProfile(it.username)) }
            SpotMapAction.OpenPhotos -> spotPin()?.let { pin -> context.update { it.copy(sheet = Sheet.PlacePhotos(pin, canAdd = spot.value.details?.canAddPhotos ?: true)) } }
            SpotMapAction.GoHere -> {
                // A second tap closes the route; the spot's card comes back, as when the route's card closes.
                val wasOn = spotPin()?.let { model.route.isGoingTo(it.location) } == true
                forSpot { routes.goHere() }
                if (wasOn) openSpot(afterLayout = true)
            }
            SpotMapAction.Around -> forSpot { around.open() }
            SpotMapAction.Add -> forSpot { addToTrip.open(fromDetails = false) }
            SpotMapAction.EditSpot -> spots.openEdit(placeId, fromDetails = false)
            SpotMapAction.PutOnSpotlight -> spot.value.details?.let { spots.putOnSpotlight(placeId, it.name) }
            SpotMapAction.Leave -> spot.value.details?.let { spots.leave(placeId, it.name) }
            is SpotMapAction.Vote -> spots.vote(placeId, action.real)
            SpotMapAction.OpenComments -> spot.value.details?.let { details -> context.update { it.copy(sheet = Sheet.SpotComments(placeId, details.name)) } }
            SpotMapAction.DeleteSpot -> spot.value.details?.let { spots.delete(placeId, it.name) }
            SpotMapAction.ReportSpot -> sharing.report(ReportTarget.Place, placeId)
            SpotMapAction.OpenTrips -> spot.value.details?.let { details -> context.update { it.copy(sheet = Sheet.SpotTrips(placeId, details.tripCount, fromDetails = false)) } }
            SpotMapAction.AppealSpot -> spot.value.details?.let { sendEvent(MapEvent.OpenAppeal(AppealItem(AppealTarget.Spot(placeId), it.name, it.mySpot?.hiddenReason))) }
            is SpotMapAction.SheetRested -> raisePins(action.pulledUp / 2)
        }
    }

    /**
     * What the spot map shares with the trip map: the map view, the location, Around, a route's card, the place cards'
     * photos and details, the sheets and the dialogs. The rest (stops, days, search, the place filter) isn't on this map.
     */
    fun onMapAction(action: MapAction) {
        when (action) {
            is MapAction.MapView -> onMapView(action)
            is MapAction.Location -> onLocation(action)
            is MapAction.Days.FitDay -> fit()
            is MapAction.Around -> onAround(action)
            is MapAction.PinRoute.GoHere -> routes.goHere()
            is MapAction.PinRoute.Close -> routes.closeRouteBar()
            is MapAction.Plan -> onPlan(action)
            is MapAction.PlaceCard.OpenImage -> selection.openPlaceImage(action.index)
            is MapAction.PlaceCard.OpenPhotos -> selection.selectedPlace?.let { place -> context.update { it.copy(sheet = Sheet.PlacePhotos(place.place, fromDetails = isDetailsOpen(), canAdd = place.details?.canAddPhotos ?: true)) } }
            is MapAction.PlaceCard.OpenTrips -> context.update { it.copy(sheet = Sheet.SpotTrips(action.placeId, action.count, fromDetails = isDetailsOpen())) }
            is MapAction.PlaceCard.Report -> sharing.report(ReportTarget.Place, action.placeId)
            is MapAction.PlaceCard.OpenDetails -> if (selection.selectedPlace != null) context.update { it.copy(sheet = Sheet.Details) }
            is MapAction.PlaceCard.Add -> addToTrip.open(fromDetails = isDetailsOpen())
            // The spot's own flame is the header's, so its details and the header show the same one.
            is MapAction.PlaceCard.ToggleHot -> if (selection.selectedPlace?.place?.id == placeId) toggleHot() else selection.togglePlaceHot()
            is MapAction.Sheet -> onSheet(action)
            is MapAction.Dialog -> onDialog(action)
            is MapAction.Message.Shown -> context.showMessage(null)
            is MapAction.Spot -> onSpot(action)
            else -> Unit
        }
    }

    private fun onMapView(action: MapAction.MapView) {
        when (action) {
            // The spot's own pin brings its card back; a place around it opens its view-only card.
            is MapAction.MapView.PlacePinClick -> if (action.place.id == placeId) openSpot() else selection.openPlace(action.place)
            is MapAction.MapView.CameraRest -> {
                camera.onRest(action.coordinates, action.zoom, action.bounds)
                selection.onCameraRest()
            }
            is MapAction.MapView.ScreenTouch -> selection.onScreenTouch()
            is MapAction.MapView.UserMove -> camera.onUserMove()
            is MapAction.MapView.NorthUp -> camera.northUp()
            is MapAction.MapView.LayoutChange -> camera.onLayoutChange()
            else -> Unit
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

    private fun onAround(action: MapAction.Around) {
        when (action) {
            is MapAction.Around.Open -> around.open()
            is MapAction.Around.Close -> {
                around.close()
                // Its card comes back once the ring has gone.
                openSpot(afterLayout = true)
            }
            is MapAction.Around.ToggleCategory -> around.toggleCategory(action.category)
            is MapAction.Around.SetRadius -> around.setRadius(action.meters, action.isFinal)
            is MapAction.Around.PlaceClick -> selection.openPlace(action.place)
            is MapAction.Around.Add -> Unit
        }
    }

    private fun onPlan(action: MapAction.Plan) {
        when (action) {
            is MapAction.Plan.RetryRoute -> routes.retryRoute()
            is MapAction.Plan.SelectTravelMode -> routes.selectTravelMode(action.mode)
            is MapAction.Plan.AlongTheWayClick -> selection.openPlace(action.place)
            is MapAction.Plan.ToggleAlongCategory -> routes.toggleAlongCategory(action.category)
            is MapAction.Plan.ClosePointRoute -> {
                routes.closePointRoute()
                openSpot(afterLayout = true)
            }
            is MapAction.Plan.OpenLeaveAt -> routes.openLeaveAt()
            is MapAction.Plan.OpenTransitSteps -> if (model.route.plan?.route?.legs.orEmpty().any { it.steps.isNotEmpty() }) context.update { it.copy(sheet = Sheet.TransitSteps) }
            else -> Unit
        }
    }

    /** My spot's Edit spot, for a spot of mine around this one too (its details sheet). */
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
            // A spot's own map has no stops.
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

    private fun load() {
        if (loadJob?.isActive == true) return
        spot.update { it.copy(isLoading = true, loadError = null) }
        loadJob = viewModelScope.launch {
            val result = placeRepository.place(placeId)
            val details = (result as? AppResult.Success)?.data
            if (details?.pin == null) {
                val error = (result as? AppResult.Error)?.error?.toUiText(Res.string.map_error_load_spot) ?: UiText.Resource(Res.string.map_error_load_spot)
                spot.update { it.copy(isLoading = false, loadError = error) }
                return@launch
            }
            confirmedHot = HotState(details.hotByMe, details.hotCount)
            spot.update { it.copy(details = details, isLoading = false, hot = confirmedHot) }
            openSpot(zoom = SPOT_ZOOM)
            if (showComments && details.hasSpotComments) context.update { it.copy(sheet = Sheet.SpotComments(placeId, details.name)) }
            showComments = false
        }
    }

    /**
     * The spot's pin and card: the camera brings it to the middle (at the zoom it has), its card opens there. After a
     * route's or Around's card closed ([afterLayout]), the camera waits for the map's new padding, so the pin lands
     * under where its card opens, not under the card (Shahin, 2026-11-24).
     */
    private fun openSpot(zoom: Float = camera.zoom, afterLayout: Boolean = false) {
        val pin = spotPin() ?: return
        val isThere = camera.centerPin(Coordinates(pin.location.lat, pin.location.lng), zoom, afterLayout)
        context.update { it.copy(selection = spotSelection(isCardShown = isThere)) }
    }

    /**
     * The sheet came to rest pulled up twice [raise] (portrait; 0 in landscape): the spot and every pin tapped show [raise]
     * higher, in the middle of the map above the sheet, their cards with them. The spot open, the camera goes there at
     * once, its card opening where it lands (Shahin, 2026-12-07: the spot and its card stay above the open sheet).
     */
    private fun raisePins(raise: Dp) {
        if (raise == camera.pinRaise) return
        camera.pinRaise = raise
        if ((model.selection as? Selection.Place)?.place?.id == placeId) openSpot()
    }

    /**
     * Runs a button of the bottom bar, which is always about the spot, also while its card is closed or a place around it
     * is open: the spot is selected for it (without moving the camera) and what was open before comes back when the
     * button left it so (Go here without my location yet, Around closing, the trips to add it to).
     */
    private fun forSpot(run: () -> Unit) {
        if (spotPin() == null) return
        val before = model.selection
        val quiet = (before as? Selection.Place)?.takeIf { it.place.id == placeId } ?: spotSelection(isCardShown = false).also { selected ->
            context.update { it.copy(selection = selected) }
        }
        run()
        if (quiet !== before) context.update { if (it.selection === quiet) it.copy(selection = before) else it }
    }

    /**
     * The fit button: the ring while Around shows, else Go here's route, else the spot with its card. An open card stays
     * open (Shahin, 2026-11-24): its pin is already in the middle, so the camera only zooms in on it.
     */
    private fun fit() {
        if (around.frameRing() || routes.frameShownRoute()) return
        val pin = spotPin() ?: return
        val isCardOpen = (model.selection as? Selection.Place)?.let { it.place.id == placeId && it.isCardShown } == true
        if (isCardOpen) camera.centerPin(Coordinates(pin.location.lat, pin.location.lng), SPOT_ZOOM) else openSpot(zoom = SPOT_ZOOM)
    }

    /** The flame: shows at once and stays; a newer tap cancels the one on its way, and only a refusal puts back the last confirmed one. */
    private fun toggleHot() {
        if (spot.value.details?.canMarkHot != true) return
        val shown = spot.value.hot ?: return
        val hot = !shown.hot
        spot.update { it.copy(hot = HotState(hot, (shown.hotCount + if (hot) 1 else -1).coerceAtLeast(0))) }
        hotJob?.cancel()
        hotJob = viewModelScope.launch {
            when (val result = socialRepository.setHot(placeId, hot)) {
                is AppResult.Success -> confirmedHot = result.data
                is AppResult.Error -> {
                    spot.update { it.copy(hot = confirmedHot) }
                    context.showMessage(result.error.toUiText(Res.string.map_error_hot))
                }
            }
        }
    }

    private fun spotPin(): MapPlace? = spot.value.details?.pin

    private fun spotSelection(isCardShown: Boolean): Selection.Place =
        Selection.Place(spotPin()!!, details = spot.value.details, isCardShown = isCardShown)

    private fun isDetailsOpen() = model.sheet == Sheet.Details

    /** Go here and Around are Tripinly Pro; the server decides, [ProRepository.isPro] tells the app. */
    private fun hasRoutes(): Boolean = proRepository.isPro.value

    private fun sendEvent(event: MapEvent) {
        _events.trySend(event)
    }

    private fun toUiState(model: MapModel, spot: SpotModel): SpotMapUiState {
        val config = appConfigRepository.config.value
        val map = MapStateMapper(details = null, model = model, config = config, myUserId = myUserId).map()
        val details = spot.details
        val pin = details?.pin
        val hot = spot.hot
        return SpotMapUiState(
            map = if (pin == null) map else map.forSpot(pin, details, hot, config),
            spot = if (details == null || pin == null) null else SpotState(
                id = pin.id,
                name = details.name,
                category = details.category,
                owner = details.addedBy,
                isOwnerMe = details.addedBy?.id == myUserId,
                isFromOsm = details.isFromOsm,
                address = details.address,
                distanceMeters = model.location.current?.let { GeoPoint(it.latitude, it.longitude).metersTo(pin.location) },
                isHot = hot?.hot ?: details.hotByMe,
                hotCount = hot?.hotCount ?: details.hotCount,
                showsHot = details.showsHot,
                canMarkHot = details.canMarkHot,
                isNew = pin.isNew,
                community = details.community,
                isHotSpot = details.hot,
                tripCount = details.tripCount,
                tripCovers = details.tripCovers,
                description = details.description,
                openingHours = details.openingHours,
                website = details.website,
                routes = model.route.pinRoutes(pin.location, hasLocation = model.location.current != null).copy(isAroundOn = model.around?.center == pin.location),
                mySpot = details.mySpot,
                realQuestion = details.realQuestion,
                commentCount = details.commentCount,
                hasComments = details.hasSpotComments,
                canAddPhotos = details.canAddPhotos,
            ),
            isLoading = spot.isLoading,
            loadError = spot.loadError,
        )
    }

    /**
     * The trip map's state as the spot map shows it: the spot's pin always on the map, its card and details with its
     * flame as shown and the + onto one of my trips; a place around it as a view-only card. Its pins look as on the trip
     * map: a photo pin where the trip map shows one ([withPhotos]), the tapped place's photo too, else its icon.
     */
    private fun MapUiState.forSpot(pin: MapPlace, details: PlaceDetails, hot: HotState?, config: AppConfig): MapUiState {
        val shownDetails = hot?.let { details.copy(hotCount = it.hotCount, hotByMe = it.hot) } ?: details
        val isSelected = layers.selectedPlace?.id == pin.id
        val spotPin = PlacePin(pin, placePinSize(pin, config), photo = isSelected && pin.coverImageId != null && pin.coverThumbUrl != null, isKept = true)
        val pins = if (layers.placePins.any { it.place.id == pin.id }) layers.placePins else layers.placePins + spotPin
        return copy(
            layers = layers.copy(placePins = pins.withPhotos(config).toImmutableList()),
            placeCard = placeCard?.let { card -> if (card.place.id == pin.id) card.copy(details = shownDetails, add = PinAdd.ToMyTrip) else card.copy(add = null) },
            sheet = (sheet as? MapSheet.PlaceDetails)?.takeIf { it.card.place.id == pin.id }?.let { MapSheet.PlaceDetails(it.card.copy(details = shownDetails, add = PinAdd.ToMyTrip)) } ?: sheet,
        )
    }

    private companion object {
        /** A street around the spot. */
        const val SPOT_ZOOM = 16f
    }
}

/** What the spot map keeps besides the map's [MapModel]. */
internal data class SpotModel(
    val details: PlaceDetails? = null,
    val isLoading: Boolean = true,
    /** Why the spot couldn't load: the error screen with a retry. */
    val loadError: UiText? = null,
    /** The flame as shown: a tap shows at once; null until the spot loads. */
    val hot: HotState? = null,
)

/** The spot map: the trip map's [map] parts, and the spot itself for the header, its card grown out of it and the bar. */
@Immutable
data class SpotMapUiState(
    val map: MapUiState = MapUiState(),
    /** Null while it loads. */
    val spot: SpotState? = null,
    val isLoading: Boolean = true,
    val loadError: UiText? = null,
)

/** The spot as the header's pill and the card grown out of it show it. */
@Immutable
data class SpotState(
    val id: String,
    val name: String,
    val category: PlaceCategory,
    /** Who made this custom spot; null for one from OpenStreetMap or when the server keeps it hidden. */
    val owner: UserSummary?,
    val isOwnerMe: Boolean,
    val isFromOsm: Boolean,
    val address: String?,
    /** From where I am, once that is known. */
    val distanceMeters: Int?,
    val isHot: Boolean,
    val hotCount: Int,
    /** Its flame shows: false only for a spot nobody can flame (hidden, or only on private trips). */
    val showsHot: Boolean = true,
    /** Its flame can be tapped: not on my own spot, there it shows greyed (Shahin, 2026-11-30). */
    val canMarkHot: Boolean = true,
    /** A custom spot new on the map: the card says flames keep it there. */
    val isNew: Boolean = false,
    /** A community spot: its maker left it, its card says so. */
    val community: Boolean = false,
    /** A custom spot on Spotlight that is hot now: its card says "Hot spot" (not [isHot], my own flame). */
    val isHotSpot: Boolean = false,
    /** Trips with a stop here (mine, private too, and others' public ones), and the covers of the first three. */
    val tripCount: Int,
    val tripCovers: List<String> = emptyList(),
    /** A custom spot's description by its maker. */
    val description: String? = null,
    /** Its details, shown under the bar's buttons, so the spot map needs no details sheet (Shahin, 2026-11-24). */
    val openingHours: String? = null,
    val website: String? = null,
    /** The bar's Go here and Around, on while they show for the spot. */
    val routes: PinRoutesState = PinRoutesState(),
    /** What only its maker sees: why it is off Spotlight, Edit spot, Put on Spotlight, Leave or Delete. */
    val mySpot: MySpot? = null,
    /** "Is this spot real?" for me; null when I can't answer it. */
    val realQuestion: RealQuestion? = null,
    /** A custom spot on Spotlight: its comments button shows first in the bar, with [commentCount]. */
    val hasComments: Boolean = false,
    val commentCount: Int = 0,
    /** Its photo strip offers "Add the first photo" (the server's flag, as in its Photos sheet). */
    val canAddPhotos: Boolean = true,
)

sealed interface SpotMapAction {
    data object Back : SpotMapAction
    data object Retry : SpotMapAction
    data object ToggleHot : SpotMapAction
    /** The owner's face in the header's pill or the card: their profile. */
    data object OpenOwner : SpotMapAction
    data object OpenPhotos : SpotMapAction
    data object GoHere : SpotMapAction
    data object Around : SpotMapAction
    data object Add : SpotMapAction
    data object EditSpot : SpotMapAction
    /** My trip spot: Put on Spotlight, asked first. */
    data object PutOnSpotlight : SpotMapAction
    /** My spot others added to: Leave this spot, asked first. */
    data object Leave : SpotMapAction
    /** My spot nobody else added to: Delete spot, asked first; once deleted the spot map goes back (Shahin, 2026-12-04). */
    data object DeleteSpot : SpotMapAction
    /** "Is this spot real?": Yes ([real]) or No. */
    data class Vote(val real: Boolean) : SpotMapAction
    /** The spot's comments. */
    data object OpenComments : SpotMapAction
    /** Someone else's custom spot: Report spot. */
    data object ReportSpot : SpotMapAction

    /** The sheet came to rest [pulledUp] above its peek (portrait; 0 in landscape). */
    data class SheetRested(val pulledUp: Dp) : SpotMapAction

    /** "In N trips": the spot's public trips, in their sheet. */
    data object OpenTrips : SpotMapAction
    /** My hidden spot: Appeal. */
    data object AppealSpot : SpotMapAction
}

package com.pindover.feature.map.presentation.map

import com.pindover.core.model.place.DayHours
import com.pindover.core.model.place.OpeningHours
import com.pindover.feature.map.presentation.map.ui.TransitDirections
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import app.cash.turbine.Event
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.pindover.core.common.error.DataError
import com.pindover.core.common.result.AppResult
import com.pindover.core.common.result.asError
import com.pindover.core.common.result.asSuccess
import com.pindover.core.common.result.map
import com.pindover.core.common.util.DateUtils
import com.pindover.core.data.account.FakeAccountBackend
import com.pindover.core.data.billing.FakeProRepository
import com.pindover.core.data.config.FakeAppConfigRepository
import com.pindover.core.data.photos.FakePhotoRepository
import com.pindover.core.data.places.FakePlaceRepository
import com.pindover.core.data.places.FakeSpotRepository
import com.pindover.core.data.places.PlaceRepository
import com.pindover.core.data.push.FakeNewActivityRepository
import com.pindover.core.data.push.NewsKind
import com.pindover.core.data.push.StopNews
import com.pindover.core.data.routing.FakeRouteRepository
import com.pindover.core.data.routing.RouteErrorCodes
import com.pindover.core.data.routing.RouteRepository
import com.pindover.core.data.social.FakeSocialRepository
import com.pindover.core.data.social.SocialRepository
import com.pindover.core.data.trips.FakeTripBackend
import com.pindover.core.data.trips.TripRepository
import com.pindover.feature.map.presentation.map.state.KeptCamera
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import com.pindover.core.location.GetCurrentLocationUseCase
import com.pindover.core.location.LocationRepository
import com.pindover.core.location.model.Coordinates
import com.pindover.core.location.permission.LocationPermission
import com.pindover.core.model.account.ProfileUpdate
import com.pindover.core.model.photo.Photo
import com.pindover.core.model.photo.PhotoOwner
import com.pindover.core.model.photo.PhotoStatus
import com.pindover.core.model.photo.PickedImage
import com.pindover.core.model.place.AppealItem
import com.pindover.core.model.place.AppealTarget
import com.pindover.core.model.place.CategoryCount
import com.pindover.core.model.place.HiddenInfo
import com.pindover.core.model.place.GeoBounds
import com.pindover.core.model.place.ImageCredit
import com.pindover.core.model.place.MapPlace
import com.pindover.core.model.account.TripVisibility
import com.pindover.core.model.place.SimilarSpot
import com.pindover.core.data.places.SpotErrorCodes
import com.pindover.core.model.place.SpotState
import com.pindover.core.model.place.SpotField
import com.pindover.core.model.place.SpotEdit
import com.pindover.core.model.place.MySpot
import com.pindover.core.model.place.OsmRef
import com.pindover.core.model.place.OsmType
import com.pindover.core.model.place.PlaceCategory
import com.pindover.core.model.place.PlaceKind
import com.pindover.core.model.place.PlaceKinds
import com.pindover.core.model.place.PlacesAround
import com.pindover.core.model.place.PlaceCluster
import com.pindover.core.model.place.PlaceDetails
import com.pindover.core.model.place.PlaceImage
import com.pindover.core.model.place.PlaceImageSource
import com.pindover.core.model.place.PlaceSearch
import com.pindover.core.model.place.PlaceSearchResult
import com.pindover.core.model.place.PlaceSquare
import com.pindover.core.model.place.PlacesInView
import com.pindover.core.model.place.SearchResultType
import com.pindover.core.model.route.AlongTheWayPlace
import com.pindover.core.model.route.BestOrder
import com.pindover.core.model.route.ROUTES_ENTITLEMENT
import com.pindover.core.model.route.RoutePlan
import com.pindover.core.model.route.TravelMode
import com.pindover.core.model.social.ReportTarget
import com.pindover.core.model.trip.Destination
import com.pindover.core.model.trip.GeoPoint
import com.pindover.core.model.trip.JoinRequest
import com.pindover.core.model.trip.JoinRequestStatus
import com.pindover.core.model.trip.NewMarker
import com.pindover.core.model.trip.NewTrip
import com.pindover.core.model.trip.TripDay
import com.pindover.core.model.trip.TripDetails
import com.pindover.core.model.trip.TripMapView
import com.pindover.core.model.trip.TripMember
import com.pindover.core.model.trip.TripRole
import com.pindover.core.model.trip.UserSummary
import com.pindover.core.ui.UiText
import com.pindover.feature.map.generated.resources.Res
import com.pindover.feature.map.generated.resources.error_location_denied_manual
import com.pindover.feature.map.generated.resources.error_location_permission_required
import com.pindover.feature.map.generated.resources.map_add_to_trip_added
import com.pindover.feature.map.generated.resources.map_add_to_trip_no_trips
import com.pindover.feature.map.generated.resources.map_best_order_already
import com.pindover.feature.map.generated.resources.map_change_not_saved
import com.pindover.feature.map.generated.resources.map_error_load_trip
import com.pindover.feature.map.generated.resources.map_error_stop_change
import com.pindover.feature.map.generated.resources.map_route_my_location
import com.pindover.feature.map.generated.resources.map_spot_taken_off_private
import com.pindover.feature.map.generated.resources.map_trip_card_more
import com.pindover.feature.map.presentation.FakeTripMapViewRepository
import com.pindover.feature.map.presentation.component.isClearWhileDimmed
import com.pindover.feature.map.presentation.component.dimAlpha
import com.pindover.feature.map.presentation.component.stopAlpha
import com.pindover.feature.map.presentation.component.SearchDimAlpha
import com.pindover.feature.map.presentation.component.LineMark
import com.pindover.feature.map.presentation.component.CameraCommand
import com.pindover.feature.map.presentation.component.PinEnd
import com.pindover.feature.map.presentation.component.PinSizes
import com.pindover.feature.map.presentation.component.SelectedPinSize
import com.pindover.feature.map.presentation.component.RouteDotAlpha
import com.pindover.feature.map.presentation.component.dotAlpha
import com.pindover.feature.map.presentation.component.isDotIn
import com.pindover.feature.map.presentation.component.RouteEndMark
import com.pindover.feature.map.presentation.component.lineColor
import com.pindover.feature.map.presentation.component.routeLine
import com.pindover.feature.map.presentation.component.stopPathShape
import com.pindover.feature.map.presentation.map.state.withPinMargin
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import com.pindover.core.model.social.LikeTarget
import com.pindover.core.model.social.LikeState
import com.pindover.core.model.social.HotState
import com.pindover.core.model.social.PlaceLiveChange
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pindover.core.model.config.AppConfig
import com.pindover.core.model.config.TransitArea
import com.pindover.core.model.route.TransitTime
import kotlin.math.abs
import kotlin.time.Clock
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import kotlinx.datetime.toLocalDateTime
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MapViewModelTest {

    private lateinit var testDispatcher: TestDispatcher
    private lateinit var fakeLocationRepository: FakeLocationRepository
    private lateinit var backend: FakeTripBackend
    private lateinit var trip: TripDetails
    private lateinit var places: CountingPlaceRepository
    private lateinit var spots: FakeSpotRepository
    private lateinit var social: RecordingSocialRepository
    private lateinit var routes: RecordingRouteRepository
    /** Signed in as the trips backend's `me`. */
    private lateinit var session: FakeAccountBackend
    private lateinit var mapViews: FakeTripMapViewRepository
    private lateinit var newActivity: FakeNewActivityRepository
    private lateinit var photos: FakePhotoRepository

    /** The fake's sights (Eiffel Tower, Louvre …), counting the squares asked for. */
    private class CountingPlaceRepository(
        private val fake: FakePlaceRepository = FakePlaceRepository(),
    ) : PlaceRepository by fake {
        val requests = mutableListOf<List<PlaceSquare>>()
        /** A cluster drawn besides the sights. */
        var cluster: PlaceCluster? = null
        /** Images of the sights, by place ID. */
        val images = mutableMapOf<String, List<PlaceImage>>()
        val detailRequests = mutableListOf<String>()
        /** The trip each details request left out of the place's trips row. */
        val detailTripIds = mutableListOf<String?>()
        val detailDates = mutableListOf<LocalDate?>()
        /** The rings Around asked for, by radius. */
        val aroundRequests = mutableListOf<Int>()
        /** Answers every ring with this error when set. */
        var aroundError: DataError.Network? = null
        /** How long the squares take to come, as from the server. */
        var squaresDelayMillis = 0L
        /** What the search answers when set; the fake's otherwise. */
        var searchResults: List<PlaceSearchResult>? = null
        /** The map's city the search answers with. */
        var searchCity: GeoBounds? = null
        /** Whether each search asked Spotlight's places. */
        val searchSpotlightFlags = mutableListOf<Boolean>()

        override fun search(query: String, near: GeoPoint?, isSpotlight: Boolean): Flow<AppResult<PlaceSearch, DataError.Network>> {
            searchSpotlightFlags += isSpotlight
            return searchResults?.let { flowOf(AppResult.Success(PlaceSearch(it, searchCity))) } ?: fake.search(query, near)
        }

        override suspend fun around(point: GeoPoint, radiusMeters: Int, categories: Set<PlaceCategory>, excludePlaceId: String?): AppResult<PlacesAround, DataError.Network> {
            aroundRequests += radiusMeters
            return aroundError?.asError() ?: fake.around(point, radiusMeters, categories, excludePlaceId)
        }

        /** The squares asked to load again, call by call. */
        val reloads = mutableListOf<List<PlaceSquare>>()

        override suspend fun reload(squares: Collection<PlaceSquare>) {
            reloads += squares.toList()
        }

        /** What only the maker sees, by place ID: these places are my spots. */
        val mySpots = mutableMapOf<String, MySpot>()

        /** The covers on a place's "In N trips" row, by place ID. */
        val tripCovers = mutableMapOf<String, List<String>>()
        /** Who made a custom spot ("Spot by"), by place ID. */
        val makers = mutableMapOf<String, UserSummary>()

        /** How long a place's details take to come, as from the server. */
        var detailsDelayMillis = 0L
        /** Set: the places' details answer with these flames, as after someone else's tap. */
        var hotOverride: HotState? = null

        override suspend fun place(id: String, tripId: String?, date: LocalDate?): AppResult<PlaceDetails, DataError.Network> {
            detailRequests += id
            delay(detailsDelayMillis)
            detailTripIds += tripId
            detailDates += date
            // As the server answers: my own spot's flame is a count only.
            return fake.place(id).map { it.copy(images = images[id].orEmpty(), mySpot = mySpots[id], tripCovers = tripCovers[id].orEmpty(), addedBy = makers[id] ?: it.addedBy, canMarkHot = it.canMarkHot && id !in mySpots) }
                .map { details -> hotOverride?.let { details.copy(hotByMe = it.hot, hotCount = it.hotCount) } ?: details }
        }

        override suspend fun placesIn(squares: Collection<PlaceSquare>): AppResult<Map<PlaceSquare, PlacesInView>, DataError.Network> {
            requests += squares.toList()
            delay(squaresDelayMillis)
            return fake.placesIn(squares)
        }

        /** Squares that loaded again with something new, as the repository says after a background reload. */
        val changes = MutableSharedFlow<PlaceSquare>(extraBufferCapacity = 64)
        override val changedSquares: Flow<PlaceSquare> = changes

        /** How long the next reads of the kept squares take, one per read; then at once. */
        val readDelays = ArrayDeque<Long>()
        var reads = 0

        override suspend fun loadedPlacesIn(squares: Collection<PlaceSquare>): Map<PlaceSquare, PlacesInView> {
            reads++
            readDelays.removeFirstOrNull()?.let { delay(it) }
            return fake.loadedPlacesIn(squares).mapValues { (square, places) ->
                val cluster = cluster?.takeIf { it.location in square.bounds } ?: return@mapValues places
                places.copy(clusters = listOf(cluster))
            }
        }
    }

    /** Straight lines between the stops, counting what was asked for. */
    private class RecordingRouteRepository(
        private val fake: FakeRouteRepository = FakeRouteRepository(),
    ) : RouteRepository by fake {
        val dayRoutes = mutableListOf<Pair<List<String>, TravelMode>>()
        val pointRoutes = mutableListOf<Pair<GeoPoint, GeoPoint>>()
        /** The places at the ends sent with each route between two points. */
        val pointRoutePlaces = mutableListOf<Pair<String?, String?>>()
        /** Answers every route with this error when set. */
        var error: DataError.Network? = null
        /** Routes come back as the server's estimate (a part without a route). */
        var isEstimated = false
        /** The best order to propose; the fake's (nearest stop next) when null. */
        var bestOrder: List<String>? = null
        /** The places along every day route. */
        var alongTheWay: List<AlongTheWayPlace> = emptyList()
        /** How many of each kind every day route passes. */
        var alongTheWayCounts: List<CategoryCount> = emptyList()
        /** The kinds of place along the way asked for with each route. */
        val categoryRequests = mutableListOf<Set<PlaceCategory>>()
        /** By public transport: the times asked for, a day route's as a leaving time. */
        val transitTimes = mutableListOf<TransitTime?>()
        val bestOrderModes = mutableListOf<TravelMode>()

        override suspend fun dayRoute(tripId: String, day: TripDay, mode: TravelMode, departAt: Instant?, categories: Set<PlaceCategory>): AppResult<RoutePlan, DataError.Network> {
            dayRoutes += day.markers.map { it.id } to mode
            categoryRequests += categories
            if (mode == TravelMode.Transit) transitTimes += departAt?.let { TransitTime(it) }
            return error?.asError() ?: fake.dayRoute(tripId, day, mode, departAt, categories).map { it.copy(alongTheWay = alongTheWay, alongTheWayCounts = alongTheWayCounts, isEstimated = isEstimated) }
        }

        override suspend fun route(
            from: GeoPoint,
            to: GeoPoint,
            mode: TravelMode,
            tripId: String?,
            fromPlaceId: String?,
            toPlaceId: String?,
            time: TransitTime?,
            categories: Set<PlaceCategory>,
        ): AppResult<RoutePlan, DataError.Network> {
            pointRoutes += from to to
            categoryRequests += categories
            pointRoutePlaces += fromPlaceId to toPlaceId
            if (mode == TravelMode.Transit) transitTimes += time
            return error?.asError() ?: fake.route(from, to, mode, tripId, fromPlaceId, toPlaceId, time, categories).map { it.copy(isEstimated = isEstimated) }
        }

        override suspend fun bestOrder(tripId: String, day: TripDay, mode: TravelMode): AppResult<BestOrder, DataError.Network> {
            bestOrderModes += mode
            return bestOrder?.let { BestOrder(it, byTravelTime = false, savedMinutes = null).asSuccess() } ?: fake.bestOrder(tripId, day, mode)
        }
    }

    /** Keeps what was reported. */
    private class RecordingSocialRepository(
        val fake: FakeSocialRepository = FakeSocialRepository(),
    ) : SocialRepository by fake {
        val reports = mutableListOf<Pair<ReportTarget, String>>()

        /** Set: likes are refused with it. */
        var likeError: DataError.Network? = null

        /** Set: like answers wait for it. */
        var likeGate: CompletableDeferred<Unit>? = null

        /** Set: flames are refused with it. */
        var hotError: DataError.Network? = null

        /** The places flamed, in order. */
        val hotCalls = mutableListOf<String>()

        /** Set: flame answers wait for it. */
        var hotGate: CompletableDeferred<Unit>? = null

        /** Answers flames as the server would for the Louvre's 8; refuses them while [hotError] is set. */
        override suspend fun setHot(placeId: String, hot: Boolean): AppResult<HotState, DataError.Network> {
            hotCalls += placeId
            hotGate?.await()
            return hotError?.let { AppResult.Error(it) } ?: AppResult.Success(HotState(hot, if (hot) 9 else 8))
        }

        override suspend fun setLiked(target: LikeTarget, targetId: String, liked: Boolean): AppResult<LikeState, DataError.Network> {
            likeGate?.await()
            return likeError?.let { AppResult.Error(it) } ?: fake.setLiked(target, targetId, liked)
        }

        override suspend fun report(target: ReportTarget, targetId: String, reason: String, details: String?): AppResult<Unit, DataError.Network> {
            reports += target to targetId
            return fake.report(target, targetId, reason, details)
        }
    }

    private class FakeLocationRepository : LocationRepository {
        var locationResult: AppResult<Coordinates, DataError.Location> =
            Coordinates(48.8566, 2.3522).asSuccess()

        /** Locations that come one by one as the test sends them, instead of [locationResult] once. */
        var live: Flow<AppResult<Coordinates, DataError.Location>>? = null

        override fun getLocationStream(): Flow<AppResult<Coordinates, DataError.Location>> {
            return live ?: flowOf(locationResult)
        }
    }

    @BeforeTest
    fun setUp() = runTest {
        testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        fakeLocationRepository = FakeLocationRepository()
        backend = FakeTripBackend()
        places = CountingPlaceRepository()
        spots = FakeSpotRepository()
        social = RecordingSocialRepository()
        routes = RecordingRouteRepository()
        mapViews = FakeTripMapViewRepository()
        newActivity = FakeNewActivityRepository()
        photos = FakePhotoRepository()
        // With Pindover Pro, for the routes.
        session = signedIn(setOf(ROUTES_ENTITLEMENT))
        trip = (backend.createTrip(NewTrip("Test Trip", LocalDate(2024, 1, 1), LocalDate(2024, 1, 3))) as AppResult.Success).data
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Onboarded, so the session is SignedIn with an account id. */
    private suspend fun signedIn(entitlements: Set<String>) =
        FakeAccountBackend(today = { LocalDate(2026, 10, 16) }, entitlements = entitlements).also {
            it.signInForDevelopment("me", "Me")
            it.updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
            it.accept((it.legalDocuments("en") as AppResult.Success).data)
        }

    /** The server's kinds for these tests: Spot is only for spots, the rest also filter chips. */
    private val TestKinds = PlaceKinds(
        listOf(
            PlaceKind(PlaceCategory.Other, "Spot", 1, forSpots = true, forFilters = false),
            PlaceKind(PlaceCategory("viewpoint"), "Viewpoint", 12, forSpots = true, forFilters = true),
            PlaceKind(PlaceCategory("museum"), "Museum", 13, forSpots = false, forFilters = true),
            PlaceKind(PlaceCategory("landmark"), "Landmark", 15, forSpots = true, forFilters = true),
        ),
    )

    private fun TestScope.viewModel(
        tripId: String = trip.trip.id,
        stopId: String? = null,
        showMembers: Boolean = false,
        showComments: Boolean = false,
        config: AppConfig = AppConfig(placeKinds = TestKinds),
        configRepository: FakeAppConfigRepository = FakeAppConfigRepository(config),
        keptCamera: KeptCamera? = null,
        tripRepository: TripRepository = backend,
        /** Whether the screen collects the map's state from the start, as a map on screen does. */
        isShown: Boolean = true,
    ) = MapViewModel(
        tripId = tripId,
        stopId = stopId,
        showMembers = showMembers,
        showComments = showComments,
        keptCamera = keptCamera,
        tripRepository = tripRepository,
        markerRepository = backend,
        placeRepository = places,
        spotRepository = spots,
        routeRepository = routes,
        socialRepository = social,
        appConfigRepository = configRepository,
        mapViews = mapViews,
        sessionRepository = session,
        proRepository = FakeProRepository(session, backgroundScope),
        getCurrentLocationUseCase = GetCurrentLocationUseCase(fakeLocationRepository),
        newActivityRepository = newActivity,
        photoRepository = photos,
        computation = testDispatcher,
    ).also { viewModel -> if (isShown) backgroundScope.launch { viewModel.uiState.collect {} } }

    /** The place of the pin named [name] on the map. */
    /** Where the route's ends stand in their halos. */
    private val MapUiState.endHalos get() = layers.routeEnds.map { it.position }

    private fun MapViewModel.pin(name: String): MapPlace = uiState.value.layers.placePins.single { it.place.name == name }.place

    private val MapUiState.locationPrompt get() = (dialog as? MapDialog.Location)?.prompt
    private val MapUiState.othersContentMessage get() = (dialog as? MapDialog.DeleteOthersContent)?.message
    private val MapUiState.bestOrder get() = (dialog as? MapDialog.BestOrder)?.preview
    private val MapUiState.stopPositions get() = layers.stops.map { it.position }
    private val MapUiState.stopsCard get() = plan as? StopsCardState
    private val MapUiState.pointRouteCard get() = plan as? PointRouteCardState

    /** The fake routes go straight from stop to stop. */
    private fun MapUiState.assertRoute(stops: List<Coordinates>, mode: TravelMode = TravelMode.Walking) =
        assertEquals(routeLine(stops, stops, mode), layers.line)

    /** The map comes to rest where the camera flew, so the open place's or stop's card opens. */
    private fun TestScope.restOnTarget(viewModel: MapViewModel) {
        testScheduler.advanceUntilIdle()
        val camera = viewModel.uiState.value.camera
        viewModel.onAction(MapAction.MapView.CameraRest(camera.target, camera.zoom, PARIS_CENTER))
        // The screen state catches up, so the card shows right after.
        testScheduler.advanceUntilIdle()
    }

    private fun MapUiState.assertStopPath() = assertEquals(stopPathShape(stopPositions), layers.line)

    @Test
    fun `a map not on screen yet watches no trip and asks for nothing`() = runTest(testDispatcher) {
        val trips = WatchedTrips(backend)
        viewModel(tripRepository = trips, isShown = false)
        testScheduler.advanceUntilIdle()

        assertEquals(0, trips.watching)
        assertEquals(0, trips.refreshes)
    }

    @Test
    fun `a map on screen watches its trip and asks for it once`() = runTest(testDispatcher) {
        val trips = WatchedTrips(backend)
        val viewModel = viewModel(tripRepository = trips)
        testScheduler.advanceUntilIdle()

        assertEquals(1, trips.watching)
        assertEquals(1, trips.refreshes)
        assertEquals(3, viewModel.uiState.value.dayTabs.days.size)
    }

    @Test
    fun `a covered map stops watching its trip 5 s later and keeps what it shows`() = runTest(testDispatcher) {
        val trips = WatchedTrips(backend)
        val viewModel = viewModel(tripRepository = trips, isShown = false)
        val screen = backgroundScope.launch { viewModel.uiState.collect {} }
        testScheduler.advanceUntilIdle()

        screen.cancel()
        testScheduler.advanceTimeBy(4_000)
        assertEquals(1, trips.watching)
        testScheduler.advanceTimeBy(2_000)
        testScheduler.runCurrent()
        assertEquals(0, trips.watching)
        assertEquals(3, viewModel.uiState.value.dayTabs.days.size)
    }

    @Test
    fun `a map shown again watches its trip again and asks for it again`() = runTest(testDispatcher) {
        val trips = WatchedTrips(backend)
        val viewModel = viewModel(tripRepository = trips, isShown = false)
        val screen = backgroundScope.launch { viewModel.uiState.collect {} }
        testScheduler.advanceUntilIdle()
        screen.cancel()
        testScheduler.advanceTimeBy(6_000)
        testScheduler.runCurrent()

        // runCurrent, not advanceUntilIdle: in the test scheduler, advanceUntilIdle after a stop doesn't let a new
        // collector start the shared state again (checked with a bare stateIn).
        backgroundScope.launch { viewModel.uiState.collect {} }
        testScheduler.runCurrent()
        assertEquals(1, trips.watching)
        assertEquals(2, trips.refreshes)
    }

    @Test
    fun `a map with a new view model opens where its camera was, the push it opened on done already`() = runTest(testDispatcher) {
        val kept = KeptCamera(Coordinates(48.2, 16.37), 11f)
        val viewModel = viewModel(stopId = "gone-stop", showComments = true, keptCamera = kept)
        testScheduler.advanceUntilIdle()

        assertEquals(kept.target, viewModel.uiState.value.camera.target)
        assertEquals(kept.zoom, viewModel.uiState.value.camera.zoom)
        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun `opening a trip shows its days from the server`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Test Trip", state.header.tripName)
        assertEquals(listOf(1, 2, 3), state.dayTabs.days.map { it.number })
        assertEquals(DateUtils.formatAbbreviated(LocalDate(2024, 1, 2)), state.dayTabs.days[1].date)
        assertNotNull(state.header.editorMenu)
        assertFalse(state.header.isBusy)
        assertTrue(state.layers.stops.isEmpty())
    }

    @Test
    fun `the header knows once the device has looked for the trip whether it keeps it or not`() = runTest(testDispatcher) {
        // Kept here: the menu comes with the trip, so the header is whole at once.
        val kept = viewModel()
        testScheduler.advanceUntilIdle()
        assertTrue(kept.uiState.value.header.isTripRead)
        assertNotNull(kept.uiState.value.header.members)

        // Not kept here: read all the same, so a menu coming later from the server grows in.
        val notKept = viewModel(tripId = "missing")
        testScheduler.advanceUntilIdle()
        assertTrue(notKept.uiState.value.header.isTripRead)
        assertNull(notKept.uiState.value.header.members)
    }

    @Test
    fun `a trip that is gone still opens its map and says it isn't available in the banner`() = runTest(testDispatcher) {
        val viewModel = viewModel(tripId = "missing")
        testScheduler.advanceUntilIdle()

        val error = assertIs<UiText.Joined>(viewModel.uiState.value.message?.text)
        assertTrue(viewModel.uiState.value.dayTabs.days.isEmpty())
        assertNull(viewModel.uiState.value.header.editorMenu)
        assertEquals(Res.string.map_error_load_trip, assertIs<UiText.Resource>(error.first).resource)
        assertTrue(assertIs<UiText.Resource>(error.second).resource.key.contains("not_available"))
    }

    @Test
    fun `allowing the location from the location button moves the camera to the user`() = runTest(testDispatcher) {
        val userCoords = Coordinates(52.5200, 13.4050) // Berlin
        fakeLocationRepository.locationResult = userCoords.asSuccess()
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        viewModel.onAction(MapAction.Location.CenterOnUser)

        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.layers.isMyLocationEnabled)
        assertEquals(userCoords, state.camera.target)
        assertFalse(state.location.isLoading)
    }

    @Test
    fun `an allowed location shows the user but never moves the camera by itself`() = runTest(testDispatcher) {
        val userCoords = Coordinates(52.5200, 13.4050) // Berlin
        fakeLocationRepository.locationResult = userCoords.asSuccess()
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val before = viewModel.uiState.value.camera.target

        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Granted))
            testScheduler.advanceUntilIdle()

            assertTrue(viewModel.uiState.value.layers.isMyLocationEnabled)
            assertEquals(before, viewModel.uiState.value.camera.target)
            expectNoEvents()
        }
    }

    @Test
    fun `the compass turns the map north up where it is`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.MapView.NorthUp)
            testScheduler.advanceUntilIdle()
            assertEquals(CameraCommand.NorthUp, expectMostRecentItem())
        }
    }

    @Test
    fun `the location button flies to the user once the location is known`() = runTest(testDispatcher) {
        val userCoords = Coordinates(52.5200, 13.4050) // Berlin
        fakeLocationRepository.locationResult = userCoords.asSuccess()
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()

        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Location.CenterOnUser)
            testScheduler.advanceUntilIdle()
            assertEquals(CameraCommand.MoveTo(userCoords, 15f), expectMostRecentItem())
        }
    }

    @Test
    fun `the location button follows me until the map is moved, and waits through a lost signal`() = runTest(testDispatcher) {
        val fixes = MutableSharedFlow<AppResult<Coordinates, DataError.Location>>(replay = 1)
        fakeLocationRepository.live = fixes
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Granted))
        fixes.emit(Coordinates(52.52, 13.40).asSuccess())
        testScheduler.advanceUntilIdle()

        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Location.CenterOnUser)
            testScheduler.runCurrent()
            // The latest: the trip opening sent its own before.
            assertEquals(CameraCommand.MoveTo(Coordinates(52.52, 13.40), 15f), expectMostRecentItem())
            assertTrue(viewModel.uiState.value.location.isFollowing)

            // Each new location moves the camera along.
            fixes.emit(Coordinates(52.53, 13.41).asSuccess())
            testScheduler.runCurrent()
            assertEquals(CameraCommand.MoveTo(Coordinates(52.53, 13.41), 15f), awaitItem())

            // No location for a while: a note says it's waiting, and the next one carries on.
            testScheduler.advanceTimeBy(13_000)
            assertTrue(viewModel.uiState.value.location.isSignalLost)
            fixes.emit(Coordinates(52.54, 13.42).asSuccess())
            testScheduler.runCurrent()
            assertEquals(CameraCommand.MoveTo(Coordinates(52.54, 13.42), 15f), awaitItem())
            assertFalse(viewModel.uiState.value.location.isSignalLost)

            // A finger moves the map: following stops, and locations no longer move it.
            viewModel.onAction(MapAction.MapView.UserMove)
            fixes.emit(Coordinates(52.55, 13.43).asSuccess())
            testScheduler.runCurrent()
            assertFalse(viewModel.uiState.value.location.isFollowing)
            expectNoEvents()

            // The button again: back to me and following; once more, it stops.
            viewModel.onAction(MapAction.Location.CenterOnUser)
            testScheduler.runCurrent()
            assertEquals(CameraCommand.MoveTo(Coordinates(52.55, 13.43), 15f), awaitItem())
            viewModel.onAction(MapAction.Location.CenterOnUser)
            testScheduler.runCurrent()
            assertFalse(viewModel.uiState.value.location.isFollowing)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the location stops while the map is hidden and carries on following when it's back`() = runTest(testDispatcher) {
        val fixes = MutableSharedFlow<AppResult<Coordinates, DataError.Location>>(replay = 1)
        fakeLocationRepository.live = fixes
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Granted))
        fixes.emit(Coordinates(52.52, 13.40).asSuccess())
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Location.CenterOnUser)
        testScheduler.runCurrent()
        assertEquals(1, fixes.subscriptionCount.value)

        // Covered or in the background: no GPS meanwhile, and no spinner left behind.
        viewModel.onAction(MapAction.Location.Paused)
        testScheduler.runCurrent()
        assertEquals(0, fixes.subscriptionCount.value)
        assertFalse(viewModel.uiState.value.location.isLoading)

        viewModel.cameraCommands.test {
            // Back in front: the same permission check starts it again, still following, with no spinner.
            viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Granted))
            testScheduler.runCurrent()
            assertEquals(1, fixes.subscriptionCount.value)
            assertFalse(viewModel.uiState.value.location.isLoading)
            assertTrue(viewModel.uiState.value.location.isFollowing)

            fixes.emit(Coordinates(52.53, 13.41).asSuccess())
            testScheduler.runCurrent()
            assertEquals(CameraCommand.MoveTo(Coordinates(52.53, 13.41), 15f), expectMostRecentItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `with location switched off the button says so, turns it on and follows once it's back`() = runTest(testDispatcher) {
        val fixes = MutableSharedFlow<AppResult<Coordinates, DataError.Location>>(replay = 1)
        fakeLocationRepository.live = fixes
        val viewModel = viewModel()
        // As iOS reports it: switched-off location reads as a denial.
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Blocked))
        viewModel.onAction(MapAction.Location.LocationSwitched(isOn = false))
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.location.isSwitchedOff)

        viewModel.events.test {
            viewModel.onAction(MapAction.Location.CenterOnUser)
            testScheduler.runCurrent()
            // The note instead of the Settings dialog.
            assertTrue(viewModel.uiState.value.location.isSwitchedOff)
            assertTrue(viewModel.uiState.value.location.isFollowing)
            assertNull(viewModel.uiState.value.dialog)
            testScheduler.advanceTimeBy(13_000)
            assertFalse(viewModel.uiState.value.location.isSignalLost)

            viewModel.onAction(MapAction.Location.TurnOn)
            testScheduler.runCurrent()
            assertEquals(MapEvent.TurnOnLocation, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.cameraCommands.test {
            // Back from Settings: allowed and on, and the first location starts following.
            viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Granted))
            viewModel.onAction(MapAction.Location.LocationSwitched(isOn = true))
            fixes.emit(Coordinates(52.52, 13.40).asSuccess())
            testScheduler.runCurrent()
            assertEquals(CameraCommand.MoveTo(Coordinates(52.52, 13.40), 15f), expectMostRecentItem())
            assertFalse(viewModel.uiState.value.location.isSwitchedOff)
            assertTrue(viewModel.uiState.value.location.isFollowing)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a tap on a cluster flies the camera in on it`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.MapView.ClusterClick(PlaceCluster(3, GeoPoint(35.6762, 139.6503))))
            testScheduler.advanceUntilIdle()

            val move = assertIs<CameraCommand.MoveTo>(expectMostRecentItem())
            assertEquals(Coordinates(35.6762, 139.6503), move.target)
            assertEquals(move.target, viewModel.uiState.value.camera.target)
            assertEquals(move.zoom, viewModel.uiState.value.camera.zoom)
        }
    }

    @Test
    fun `map click adds numbered stops to the active day on the server`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.Click(Coordinates.Paris))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.Click(Coordinates.London))
        testScheduler.advanceUntilIdle()

        // A tap sends no name: the server names the stop after what's there (the fake uses the coordinates).
        val markers = viewModel.uiState.value.layers.stops
        assertEquals(listOf("48.8566, 2.3522", "51.5074, -0.1278").map(UiText::Server), markers.map { it.title })
        assertEquals(listOf(1, 2), markers.map { it.orderNumber })
        assertEquals(Coordinates.London, markers[1].position)
        assertEquals(2, backend.refreshTrip(trip.trip.id).let { (it as AppResult.Success).data.days[0].markers.size })
    }

    @Test
    fun `a stop tapped on the map spins its title only until the server named it`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.Click(Coordinates.Paris))
        testScheduler.advanceUntilIdle()

        // The fake names it at once, like a quick server: no spinner left, and no wait still running.
        val stop = viewModel.uiState.value.stopsCard?.stops?.single()
        assertEquals(UiText.Server("48.8566, 2.3522"), stop?.title)
        assertEquals(false, stop?.isNaming)
    }

    @Test
    fun `typing a search keeps the map's layers as they were`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val layers = viewModel.uiState.value.layers

        viewModel.onAction(MapAction.Search.Open)
        viewModel.onAction(MapAction.Search.QueryChanged("Lou"))
        testScheduler.advanceUntilIdle()

        assertSame(layers, viewModel.uiState.value.layers)
        // A trip map searches the trip map's places: OSM places and hot spots.
        assertEquals(listOf(false), places.searchSpotlightFlags)
    }

    @Test
    fun `stops belong to their day`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Days.Select(1))
        viewModel.onAction(MapAction.MapView.Click(Coordinates.Rome))
        testScheduler.advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.layers.stops.size)
        viewModel.onAction(MapAction.Days.Select(0))
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.layers.stops.isEmpty())
    }

    @Test
    fun `removing a marker renumbers the remaining stops`() = runTest(testDispatcher) {
        val day = trip.days[0].id
        listOf(Coordinates.Paris, Coordinates.London, Coordinates.Rome).forEachIndexed { i, c ->
            backend.addMarker(trip.trip.id, day, NewMarker("Stop #${i + 1}", GeoPoint(c.latitude, c.longitude)))
        }
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Plan.RemoveStop(viewModel.uiState.value.layers.stops[0].id))
        testScheduler.advanceUntilIdle()

        val remaining = viewModel.uiState.value.layers.stops
        assertEquals(listOf("Stop #2", "Stop #3").map(UiText::Server), remaining.map { it.title })
        assertEquals(listOf(1, 2), remaining.map { it.orderNumber })
    }

    @Test
    fun `a stop that leaves the trip loads the places in view again, so its spot's pin is back at once`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Louvre", LOUVRE, placeId = "fake-louvre"))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        // The trip loading doesn't.
        assertTrue(places.reloads.isEmpty())

        viewModel.onAction(MapAction.Plan.RemoveStop(viewModel.uiState.value.layers.stops.first { it.placeId == "fake-louvre" }.id))
        testScheduler.advanceUntilIdle()
        assertEquals(1, places.reloads.size)
        assertTrue(places.reloads.single().isNotEmpty())
    }

    @Test
    fun `selecting a stop highlights it and centers the map on it`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #2", GeoPoint(41.9, 12.49)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        val second = viewModel.uiState.value.layers.stops[1]
        viewModel.onAction(MapAction.MapView.MarkerClick(second))
        testScheduler.advanceUntilIdle()

        assertEquals(second.id, viewModel.uiState.value.stopsCard?.selectedStopId)
        assertEquals(second.position, viewModel.uiState.value.camera.target)
    }

    @Test
    fun `a stop's card opens once the camera has centered it, and a touch elsewhere closes it`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stephansdom", GeoPoint(48.2085, 16.3721)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()

        val stop = viewModel.uiState.value.layers.stops.single()
        viewModel.onAction(MapAction.MapView.MarkerClick(stop))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.stopCard)

        viewModel.onAction(MapAction.MapView.CameraRest(stop.position, 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.stopCard)

        viewModel.onAction(MapAction.MapView.ScreenTouch)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.stopsCard?.selectedStopId)
        assertNull(viewModel.uiState.value.stopCard)
    }

    @Test
    fun `a private trip's photos sheet has no public-trip note`() = runTest(testDispatcher) {
        backend.seed(trip.copy(trip = trip.trip.copy(visibility = TripVisibility.PRIVATE)))
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Louvre", LOUVRE, placeId = "fake-louvre"))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops.single()))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.StopCard.OpenPhotos)
        testScheduler.advanceUntilIdle()
        assertFalse(assertIs<MapSheet.StopPhotos>(viewModel.uiState.value.sheet).isTripPublic)
    }

    @Test
    fun `Details opens a stop's details over its card, its photos and comments take their place and come back to them`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Louvre", LOUVRE, placeId = "fake-louvre"))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val stop = viewModel.uiState.value.layers.stops.single()
        viewModel.onAction(MapAction.MapView.MarkerClick(stop))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        // Its place loads with it, for the credit and the details' hours.
        assertEquals(OpeningHours(listOf(DayHours("Every day", listOf("09:00 – 18:00")))), viewModel.uiState.value.stopCard?.place?.openingHours)

        viewModel.onAction(MapAction.StopCard.OpenDetails)
        testScheduler.advanceUntilIdle()
        assertEquals(stop.id, assertIs<MapSheet.StopDetails>(viewModel.uiState.value.sheet).card.stop.id)
        assertEquals(stop.id, viewModel.uiState.value.stopCard?.stop?.id)

        // One sheet at a time: comments take the details' place, with a back arrow that brings the details back.
        viewModel.onAction(MapAction.StopCard.OpenComments)
        testScheduler.advanceUntilIdle()
        assertIs<MapSheet.StopComments>(viewModel.uiState.value.sheet)
        viewModel.onAction(MapAction.Sheet.Back)
        testScheduler.advanceUntilIdle()
        assertIs<MapSheet.StopDetails>(viewModel.uiState.value.sheet)

        viewModel.onAction(MapAction.StopCard.OpenPhotos)
        testScheduler.advanceUntilIdle()
        // The trip is public: the photos sheet asks whoever adds photos to share where they are after leaving.
        assertTrue(assertIs<MapSheet.StopPhotos>(viewModel.uiState.value.sheet).isTripPublic)
        viewModel.onAction(MapAction.Sheet.Back)
        testScheduler.advanceUntilIdle()
        assertIs<MapSheet.StopDetails>(viewModel.uiState.value.sheet)

        viewModel.onAction(MapAction.Sheet.CloseAll)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.sheet)
        assertEquals(stop.id, viewModel.uiState.value.stopCard?.stop?.id)

        // Opened from the card, comments close to the map.
        viewModel.onAction(MapAction.StopCard.OpenComments)
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.sheet?.hasBack)
        viewModel.onAction(MapAction.Sheet.CloseAll)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.sheet)

        // ✕ or a swipe on photos opened from the details closes the details too.
        viewModel.onAction(MapAction.StopCard.OpenDetails)
        viewModel.onAction(MapAction.StopCard.OpenPhotos)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.sheet?.hasBack)
        viewModel.onAction(MapAction.Sheet.CloseAll)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.sheet)
        assertEquals(stop.id, viewModel.uiState.value.stopCard?.stop?.id)
    }

    @Test
    fun `deleting a stop from its details closes them, and a later stop opens its card, not the details`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stephansdom", GeoPoint(48.2085, 16.3721)))
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Louvre", LOUVRE))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val (first, second) = viewModel.uiState.value.layers.stops
        viewModel.onAction(MapAction.MapView.MarkerClick(first))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.StopCard.OpenDetails)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Plan.RemoveStop(first.id))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.sheet)
        assertEquals(listOf(second.id), viewModel.uiState.value.layers.stops.map { it.id })

        viewModel.onAction(MapAction.MapView.MarkerClick(second))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.sheet)
        assertEquals(second.id, viewModel.uiState.value.stopCard?.stop?.id)
    }

    @Test
    fun `a viewer reports a stop from its details`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stephansdom", GeoPoint(48.2085, 16.3721)))
        val withStop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        backend.seed(withStop.copy(trip = withStop.trip.copy(role = TripRole.VIEWER)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops.single()))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.StopCard.OpenDetails)
        testScheduler.advanceUntilIdle()
        assertEquals(true, assertIs<MapSheet.StopDetails>(viewModel.uiState.value.sheet).card.canReport)

        viewModel.onAction(MapAction.StopCard.Report)
        testScheduler.advanceUntilIdle()
        assertIs<MapDialog.Report>(viewModel.uiState.value.dialog)
    }

    @Test
    fun `Details opens a place's details, which close with the place`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PlaceCard.OpenDetails)
        testScheduler.advanceUntilIdle()
        assertEquals("Louvre", assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet).card.place.name)
        assertEquals("Louvre", viewModel.uiState.value.placeCard?.place?.name)

        viewModel.onAction(MapAction.PlaceCard.OpenPhotos)
        testScheduler.advanceUntilIdle()
        assertIs<MapSheet.PlacePhotos>(viewModel.uiState.value.sheet)
        viewModel.onAction(MapAction.Sheet.Back)
        testScheduler.advanceUntilIdle()
        assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet)

        viewModel.onAction(MapAction.Sheet.CloseAll)
        testScheduler.advanceUntilIdle()
        assertEquals("Louvre", viewModel.uiState.value.placeCard?.place?.name)
    }

    @Test
    fun `the map rests where it opened, so a rotation keeps it there`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.85, 2.35), 15f))
        testScheduler.advanceUntilIdle()

        val camera = viewModel.uiState.value.camera
        assertNull(camera.openingBounds)
        assertEquals(15f, camera.zoom)
    }

    @Test
    fun `opening a trip frames the open day's stops`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #2", GeoPoint(48.86, 2.29)))
        backend.addMarker(trip.trip.id, trip.days[1].id, NewMarker("Stop #1", GeoPoint(41.9, 12.49)))
        val viewModel = viewModel()
        viewModel.cameraCommands.test {
            testScheduler.advanceUntilIdle()

            // The new map opens already fitted to them, the same area the fit-day button fits; nothing moves it after.
            val camera = viewModel.uiState.value.camera
            assertTrue(camera.isReady)
            assertEquals(CameraCommand.fit(listOf(Coordinates(48.85, 2.35), Coordinates(48.86, 2.29))).bounds, camera.openingBounds)
            expectNoEvents()

            // A day tab leaves the camera where it is; the fit-day button frames the open day.
            viewModel.onAction(MapAction.Days.Select(1))
            testScheduler.advanceUntilIdle()
            expectNoEvents()
            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            assertEquals(CameraCommand.fit(listOf(Coordinates(41.9, 12.49))), awaitItem())
        }
    }

    @Test
    fun `reopening a trip opens its day and route as left, framed like the fit-day button`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        backend.addMarker(trip.trip.id, trip.days[1].id, NewMarker("Stop #1", GeoPoint(41.9, 12.49)))
        backend.addMarker(trip.trip.id, trip.days[1].id, NewMarker("Stop #2", GeoPoint(41.89, 12.48)))
        val left = viewModel()
        testScheduler.advanceUntilIdle()
        lateinit var dayTabFit: CameraCommand.Fit
        left.cameraCommands.test {
            left.onAction(MapAction.Days.Select(1))
            left.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            dayTabFit = assertIs<CameraCommand.Fit>(expectMostRecentItem())
        }
        // The user moved away from the stops before leaving.
        left.onAction(MapAction.MapView.CameraRest(Coordinates(10.0, 10.0), 5f))
        left.onAction(MapAction.Plan.ToggleRoute)
        left.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Cycling))
        testScheduler.advanceUntilIdle()

        val reopened = viewModel()
        testScheduler.advanceUntilIdle()
        val state = reopened.uiState.value
        // Opens fitted to the same area as the fit-day button.
        assertEquals(dayTabFit.bounds, state.camera.openingBounds)
        assertEquals(1, state.dayTabs.activeIndex)
        assertTrue(state.camera.isReady)
        assertEquals(true, state.stopsCard?.isRouteOn)
        assertEquals(TravelMode.Cycling, state.stopsCard?.route?.mode)
        // The route left on shows at once while the map loads; it animates again once switched here.
        assertEquals(true, left.uiState.value.stopsCard?.isRouteAnimated)
        assertEquals(false, state.stopsCard?.isRouteAnimated)
        reopened.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertEquals(true, reopened.uiState.value.stopsCard?.isRouteAnimated)
    }

    @Test
    fun `a layout change fits a fit still showing again, but not a camera a finger moved since`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            val fit = assertIs<CameraCommand.Fit>(expectMostRecentItem())
            viewModel.onAction(MapAction.MapView.LayoutChange)
            testScheduler.advanceUntilIdle()
            assertEquals(fit, awaitItem())
            // A map built anew (Android rebuilds it on a rotation) opens on it already fitted.
            assertEquals(fit.bounds, viewModel.uiState.value.camera.openingBounds)
            viewModel.onAction(MapAction.MapView.UserMove)
            viewModel.onAction(MapAction.MapView.LayoutChange)
            testScheduler.advanceUntilIdle()
            expectNoEvents()
        }
    }

    @Test
    fun `a layout change puts a tapped pin back under its card, once, but not after a finger moved the map`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val oper = MapPlace("a", "Oper", PlaceCategory("attraction"), GeoPoint(48.2031, 16.3691), isPindover = false, hotCount = 0, prominence = 80)
        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.MapView.PlacePinClick(oper))
            testScheduler.advanceUntilIdle()
            val zoom = assertIs<CameraCommand.MoveTo>(expectMostRecentItem()).zoom
            viewModel.onAction(MapAction.MapView.LayoutChange)
            testScheduler.advanceUntilIdle()
            // One move, after the new layout is measured: no fit with it.
            assertEquals(CameraCommand.MoveAfterLayout(Coordinates(48.2031, 16.3691), zoom), awaitItem())
            expectNoEvents()
            viewModel.onAction(MapAction.MapView.UserMove)
            viewModel.onAction(MapAction.MapView.LayoutChange)
            testScheduler.advanceUntilIdle()
            expectNoEvents()
        }
    }

    @Test
    fun `a push opens the trip on its stop's day, the camera on the stop and its new mark showing`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val pushed = backend.addMarker(trip.trip.id, trip.days[1].id, NewMarker("Colosseum", GeoPoint(41.89, 12.49)))
        val viewModel = viewModel(stopId = pushed.id)
        viewModel.cameraCommands.test {
            testScheduler.advanceUntilIdle()
            assertEquals(CameraCommand.MoveTo(Coordinates(41.89, 12.49), 16f), expectMostRecentItem())
        }
        val state = viewModel.uiState.value
        assertEquals(1, state.dayTabs.activeIndex)
        // The card stays closed, so the mark shows until the stop is opened.
        assertNull(state.stopCard)
        assertTrue(state.layers.stops.single().isNew)
        assertEquals(listOf(false, true, false), state.dayTabs.days.map { it.hasNew })
    }

    @Test
    fun `a push about a stop that is gone opens the trip as usual`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val viewModel = viewModel(stopId = "gone")
        testScheduler.advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(0, state.dayTabs.activeIndex)
        assertEquals(CameraCommand.fit(listOf(Coordinates(48.85, 2.35))).bounds, state.camera.openingBounds)
    }

    @Test
    fun `a push about a request to join opens the trip with its members`() = runTest(testDispatcher) {
        val viewModel = viewModel(showMembers = true)
        testScheduler.advanceUntilIdle()
        assertEquals(MapSheet.Members, viewModel.uiState.value.sheet)
    }

    @Test
    fun `a push about a stop's comments opens them`() = runTest(testDispatcher) {
        val stop = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val viewModel = viewModel(stopId = stop.id, showComments = true)
        testScheduler.advanceUntilIdle()
        assertEquals(stop.id, (viewModel.uiState.value.sheet as MapSheet.StopComments).stop.id)
    }

    @Test
    fun `stops with new activity carry a mark until they are opened, and new ones come live`() = runTest(testDispatcher) {
        val first = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val second = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #2", GeoPoint(48.86, 2.29)))
        newActivity.news[trip.trip.id] = setOf(StopNews(first.id, NewsKind.Other))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(true, false), viewModel.uiState.value.layers.stops.map { it.isNew })

        // Opening the stop clears its mark, on the server too.
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops[0]))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(false, false), viewModel.uiState.value.layers.stops.map { it.isNew })
        assertEquals(listOf(StopNews(first.id, NewsKind.Other)), newActivity.seen)

        // A like on the open stop is seen at once; one on another stop marks it.
        newActivity.arrive(trip.trip.id, first.id)
        newActivity.arrive(trip.trip.id, second.id)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(false, true), viewModel.uiState.value.layers.stops.map { it.isNew })
        assertEquals(listOf(StopNews(first.id, NewsKind.Other), StopNews(first.id, NewsKind.Other)), newActivity.seen)
        assertTrue(viewModel.uiState.value.dayTabs.days[0].hasNew)
    }

    @Test
    fun `a stop with new comments keeps its mark until its comments are seen`() = runTest(testDispatcher) {
        val first = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        newActivity.news[trip.trip.id] = setOf(StopNews(first.id, NewsKind.Comments))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        // Opening the stop card doesn't read its comments: their button carries the dot.
        assertEquals(StopCardNews(comments = true), openStopCard(viewModel, 0).news)
        assertTrue(viewModel.uiState.value.layers.stops[0].isNew)
        assertTrue(newActivity.seen.isEmpty())

        viewModel.onAction(MapAction.StopCard.OpenComments)
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.layers.stops[0].isNew)
        assertEquals(listOf(StopNews(first.id, NewsKind.Comments)), newActivity.seen)

        // A new comment while they're open is seen at once.
        newActivity.arrive(trip.trip.id, first.id, NewsKind.Comments)
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.layers.stops[0].isNew)
        assertEquals(listOf(StopNews(first.id, NewsKind.Comments), StopNews(first.id, NewsKind.Comments)), newActivity.seen)
    }

    @Test
    fun `photos keep their dot until they open, and flames mark the pin until the flame shows`() = runTest(testDispatcher) {
        val first = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val second = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #2", GeoPoint(48.86, 2.29)))
        newActivity.news[trip.trip.id] = setOf(StopNews(first.id, NewsKind.Photos), StopNews(second.id, NewsKind.Hot))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        // Flames mark the pin like any news.
        assertEquals(listOf(true, true), viewModel.uiState.value.layers.stops.map { it.isNew })

        assertEquals(StopCardNews(photos = true), openStopCard(viewModel, 0).news)
        viewModel.onAction(MapAction.StopCard.OpenPhotos)
        testScheduler.advanceUntilIdle()
        assertEquals(StopCardNews(), viewModel.uiState.value.stopCard?.news)
        assertFalse(viewModel.uiState.value.layers.stops[0].isNew)
        assertEquals(listOf(StopNews(first.id, NewsKind.Photos)), newActivity.seen)

        // The flame shows on the expanded card: the flames count as seen.
        viewModel.onAction(MapAction.Sheet.CloseAll)
        assertEquals(StopCardNews(hot = true), openStopCard(viewModel, 1).news)
        // The slim card doesn't show the flame: the pin keeps its mark until the flame shows.
        assertTrue(viewModel.uiState.value.layers.stops[1].isNew)
        viewModel.onAction(MapAction.StopCard.HotSeen(second.id))
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.layers.stops[1].isNew)
        assertEquals(StopCardNews(), viewModel.uiState.value.stopCard?.news)
        assertEquals(StopNews(second.id, NewsKind.Hot), newActivity.seen.last())
    }

    @Test
    fun `news read elsewhere takes its mark off`() = runTest(testDispatcher) {
        val first = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        newActivity.news[trip.trip.id] = setOf(StopNews(first.id, NewsKind.Comments))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.layers.stops[0].isNew)

        // Its comments opened from the notification center, or on another device.
        newActivity.readElsewhere(trip.trip.id, first.id)
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.layers.stops[0].isNew)
        assertFalse(viewModel.uiState.value.dayTabs.days[0].hasNew)
    }

    @Test
    fun `a push about comments opens them without a mark`() = runTest(testDispatcher) {
        val first = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val viewModel = viewModel(stopId = first.id, showComments = true)
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.layers.stops[0].isNew)
        assertFalse(viewModel.uiState.value.dayTabs.days[0].hasNew)
    }

    @Test
    fun `people asking to join show as a pill that opens the members sheet`() = runTest(testDispatcher) {
        fun ask(id: String, username: String) = backend.seedJoinRequest(
            JoinRequest("r-$id", trip.trip.id, UserSummary(id, username, username), Instant.parse("2026-11-07T10:00:00Z")),
        )
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.joinRequests)
        assertFalse(viewModel.uiState.value.header.card.hasNewJoinRequests)

        ask("u2", "anna")
        testScheduler.advanceUntilIdle()
        // The trip card's members strip gets a red dot too.
        assertTrue(viewModel.uiState.value.header.card.hasNewJoinRequests)
        assertEquals(listOf("anna") to 0, viewModel.uiState.value.joinRequests?.let { pill -> pill.people.map { it.username } to pill.othersCount })

        ask("u3", "jonas")
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("jonas", "anna") to 1, viewModel.uiState.value.joinRequests?.let { pill -> pill.people.map { it.username } to pill.othersCount })

        viewModel.onAction(MapAction.Header.OpenJoinRequests)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.joinRequests)
        assertFalse(viewModel.uiState.value.header.card.hasNewJoinRequests)
        assertEquals(MapSheet.Members, viewModel.uiState.value.sheet)

        // Someone new brings it back.
        ask("u4", "mia")
        testScheduler.advanceUntilIdle()
        assertEquals("mia", viewModel.uiState.value.joinRequests?.people?.first()?.username)
        assertEquals(2, viewModel.uiState.value.joinRequests?.othersCount)
        assertTrue(viewModel.uiState.value.header.card.hasNewJoinRequests)
    }

    @Test
    fun `the join pill shows people in full once, then only their faces, also on the next visit`() = runTest(testDispatcher) {
        fun ask(id: String, username: String) = backend.seedJoinRequest(
            JoinRequest("r-$id", trip.trip.id, UserSummary(id, username, username), Instant.parse("2026-11-07T10:00:00Z")),
        )
        ask("u2", "anna")
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.joinRequests?.isCompact)

        viewModel.onAction(MapAction.Header.JoinRequestsSeen)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.joinRequests?.isCompact)
        assertEquals(setOf("u2"), mapViews.seenJoinRequesters[trip.trip.id])

        // A long press shows them in full again, until it has shown them a while.
        viewModel.onAction(MapAction.Header.ShowJoinRequests)
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.joinRequests?.isCompact)
        viewModel.onAction(MapAction.Header.JoinRequestsSeen)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.joinRequests?.isCompact)

        // Opened again: small at once; someone new shows it in full again.
        val again = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(true, again.uiState.value.joinRequests?.isCompact)
        ask("u3", "jonas")
        testScheduler.advanceUntilIdle()
        assertEquals(false, again.uiState.value.joinRequests?.isCompact)
    }


    @Test
    fun `a day without stops shows the whole trip, as when a trip opens on it`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Days.Select(2))
            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            assertEquals(CameraCommand.fit(listOf(Coordinates(48.85, 2.35))), expectMostRecentItem())
        }
    }

    @Test
    fun `a reopened trip whose day is gone opens on its first day`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        mapViews.views[trip.trip.id] = TripMapView("gone", isRouteShown = false, TravelMode.Walking)

        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.dayTabs.activeIndex)
        assertTrue(viewModel.uiState.value.camera.isReady)
    }

    @Test
    fun `a tap on Route shows the whole plan when it comes on, not when it goes off, and without Pro opens the paywall`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #2", GeoPoint(41.9, 12.49)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.events.test {
            viewModel.onAction(MapAction.Plan.ToggleRoute)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.ShowWholePlan, awaitItem())
            viewModel.onAction(MapAction.Plan.ToggleRoute)
            testScheduler.advanceUntilIdle()
            expectNoEvents()
        }

        session = signedIn(entitlements = emptySet())
        val free = viewModel()
        testScheduler.advanceUntilIdle()
        free.events.test {
            free.onAction(MapAction.Plan.ToggleRoute)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.OpenPaywall, awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun `a route left on stays off without Pro`() = runTest(testDispatcher) {
        session = signedIn(entitlements = emptySet())
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        mapViews.views[trip.trip.id] = TripMapView(trip.days[0].id, isRouteShown = true, TravelMode.Driving)

        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.uiState.value.stopsCard?.isRouteOn == true)
    }

    @Test
    fun `a trip whose first day is empty frames the whole trip`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[2].id, NewMarker("Stop #1", GeoPoint(41.9, 12.49)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertEquals(CameraCommand.fit(listOf(Coordinates(41.9, 12.49))).bounds, viewModel.uiState.value.camera.openingBounds)
    }

    @Test
    fun `a trip without stops opens at its destination, not at the device location`() = runTest(testDispatcher) {
        val rome = (
            backend.createTrip(
                NewTrip("Rome", null, null, destination = Destination("Rome", GeoPoint(41.9028, 12.4964))),
            ) as AppResult.Success
        ).data
        val viewModel = viewModel(rome.trip.id)
        viewModel.cameraCommands.test {
            testScheduler.advanceUntilIdle()
            viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
            testScheduler.advanceUntilIdle()

            assertEquals(CameraCommand.MoveTo(Coordinates(41.9028, 12.4964), 12f), awaitItem())
            expectNoEvents()
            val state = viewModel.uiState.value
            assertEquals(Coordinates(41.9028, 12.4964), state.camera.target)
            assertEquals(12f, state.camera.zoom)
            assertTrue(state.camera.isReady)
        }
    }

    @Test
    fun `a trip without stops opens on its destination's view`() = runTest(testDispatcher) {
        val view = GeoBounds(south = 41.8, west = 12.35, north = 42.0, east = 12.64)
        val rome = (
            backend.createTrip(
                NewTrip("Rome", null, null, destination = Destination("Rome", GeoPoint(41.9028, 12.4964), view)),
            ) as AppResult.Success
        ).data
        val viewModel = viewModel(rome.trip.id)
        testScheduler.advanceUntilIdle()

        assertEquals(view, viewModel.uiState.value.camera.openingBounds)
    }

    @Test
    fun `the fit-day button frames the day again each time`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            val first = assertIs<CameraCommand.Fit>(awaitItem())

            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()

            assertEquals(first, awaitItem())
        }
    }

    @Test
    fun `clear all asks first, then empties the day`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #2", GeoPoint(41.9, 12.49)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Plan.ClearAll)
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.ClearDay(dayNumber = 1, stopCount = 2), viewModel.uiState.value.dialog)
        assertEquals(2, viewModel.uiState.value.layers.stops.size)

        viewModel.onAction(MapAction.Dialog.Confirm)
        testScheduler.advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.layers.stops.size)
        assertNull(viewModel.uiState.value.dialog)
        assertNull(viewModel.uiState.value.stopsCard?.selectedStopId)
    }

    @Test
    fun `a stop's card says who added it once the trip has editors and me as me`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Mine", GeoPoint(48.2085, 16.3721)))
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Anna's", GeoPoint(48.21, 16.37)))
        val alone = viewModel()
        testScheduler.advanceUntilIdle()
        // Only its owner on the trip: the header already names them.
        assertNull(openStopCard(alone, 0).addedBy)

        val anna = UserSummary("anna-id", "anna", "Anna")
        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(
            shared.copy(
                members = shared.members + TripMember(anna, TripRole.EDITOR),
                days = shared.days.map { day -> day.copy(markers = day.markers.mapIndexed { i, it -> if (i == 1) it.copy(createdById = anna.id, createdBy = anna) else it }) },
            ),
        )
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(true, openStopCard(viewModel, 0).addedBy?.isMe)
        viewModel.onAction(MapAction.MapView.ScreenTouch)
        assertEquals(AddedBy(anna, isMe = false), openStopCard(viewModel, 1).addedBy)
    }

    @Test
    fun `a stop names both who made its spot and who added it, the same person too`() = runTest(testDispatcher) {
        val anna = UserSummary("u-anna", "anna", "Anna")
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Louvre", LOUVRE, placeId = "fake-louvre"))
        val shared = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        backend.seed(
            shared.copy(
                members = shared.members + TripMember(anna, TripRole.EDITOR),
                days = shared.days.map { day -> day.copy(markers = day.markers.map { it.copy(createdById = anna.id, createdBy = anna) }) },
            ),
        )
        places.makers["fake-louvre"] = anna
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        openStopCard(viewModel, 0)
        testScheduler.advanceUntilIdle()
        val card = assertNotNull(viewModel.uiState.value.stopCard)
        assertEquals(AddedBy(anna, isMe = false), card.spotBy)
        assertEquals(AddedBy(anna, isMe = false), card.addedBy)
    }

    @Test
    fun `no one is named when the server names no one, after a block or a deleted account`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Hidden", GeoPoint(48.2085, 16.3721)))
        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(shared.copy(days = shared.days.map { day -> day.copy(markers = day.markers.map { it.copy(createdById = "blocked-id", createdBy = null) }) }))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertNull(openStopCard(viewModel, 0).addedBy)
    }

    private fun TestScope.openStopCard(viewModel: MapViewModel, index: Int): StopCardState {
        val stop = viewModel.uiState.value.layers.stops[index]
        viewModel.onAction(MapAction.MapView.MarkerClick(stop))
        viewModel.onAction(MapAction.MapView.CameraRest(stop.position, 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        return assertNotNull(viewModel.uiState.value.stopCard)
    }

    @Test
    fun `an editor deletes only their own stops`() = runTest(testDispatcher) {
        val mine = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Mine", GeoPoint(48.85, 2.35)))
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Theirs", GeoPoint(41.9, 12.49)))
        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(
            shared.copy(
                trip = shared.trip.copy(role = TripRole.EDITOR),
                days = shared.days.map { day ->
                    day.copy(markers = day.markers.map { if (it.id == mine.id) it else it.copy(createdById = "someone-else") })
                },
            ),
        )
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(true, false), viewModel.uiState.value.layers.stops.map { it.canDelete })
        assertEquals(false, viewModel.uiState.value.header.editorMenu?.canDeleteDay)
        assertEquals(false, viewModel.uiState.value.stopsCard?.canClear)
    }

    @Test
    fun `an ended trip locks its days, so no day is added or deleted`() = runTest(testDispatcher) {
        val mine = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(mine.copy(trip = mine.trip.copy(daysLocked = true)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(EditorMenu(canAddDay = false, canDeleteDay = false), state.header.editorMenu)
        assertTrue(state.dayTabs.days.none { it.canDelete })
    }

    @Test
    fun `my trip hidden after reports says so and its menu opens the appeal for it`() = runTest(testDispatcher) {
        val mine = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(mine.copy(trip = mine.trip.copy(hidden = HiddenInfo(reason = "spam", appeal = null))))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(HiddenInfo("spam", null), viewModel.uiState.value.header.hidden)
        assertEquals(true, viewModel.uiState.value.header.card.isHidden)

        viewModel.events.test {
            viewModel.onAction(MapAction.Header.AppealTrip)
            assertEquals(MapEvent.OpenAppeal(AppealItem(AppealTarget.Trip(trip.trip.id), trip.trip.name, trip.trip.coverThumbUrl)), awaitItem())
        }
    }

    @Test
    fun `an editor leaves the trip from the menu only once they agree, then the map closes`() = runTest(testDispatcher) {
        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(shared.copy(trip = shared.trip.copy(role = TripRole.EDITOR)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.header.canLeave)
        assertEquals(true, viewModel.uiState.value.header.canShare)

        viewModel.events.test {
            viewModel.onAction(MapAction.Header.ShareTrip)
            assertEquals(MapEvent.ShareTrip(trip.trip.name, trip.trip.startDate, trip.trip.endDate), awaitItem())

            viewModel.onAction(MapAction.Header.LeaveTrip)
            testScheduler.advanceUntilIdle()
            // A public trip still shows after leaving, and the dialog says so.
            assertEquals(MapDialog.LeaveTrip(trip.trip.name, isPublic = trip.trip.visibility == TripVisibility.PUBLIC), viewModel.uiState.value.dialog)
            // Nothing changes before I agree.
            viewModel.onAction(MapAction.Dialog.DismissConfirm)
            testScheduler.advanceUntilIdle()
            assertNotNull(backend.observeTrip(trip.trip.id).first())

            viewModel.onAction(MapAction.Header.LeaveTrip)
            viewModel.onAction(MapAction.Dialog.Confirm)
            testScheduler.advanceUntilIdle()
            assertNull(backend.observeTrip(trip.trip.id).first())
            assertEquals(MapEvent.NavigateBack, awaitItem())
        }
    }

    @Test
    fun `the owner can share the trip but not leave it`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.header.canShare)
        assertEquals(false, viewModel.uiState.value.header.canLeave)
    }

    @Test
    fun `the header shows the owner, and the trip card the short dates, members and whether it's public`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Owner's", GeoPoint(48.85, 2.35)))
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Another editor's", GeoPoint(41.9, 12.49)))
        val own = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(trip.trip.owner, own.uiState.value.header.owner)
        assertEquals(DateUtils.formatShortRange(trip.trip.startDate, trip.trip.endDate), own.uiState.value.header.card.dates)

        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(
            shared.copy(
                trip = shared.trip.copy(role = TripRole.EDITOR),
                days = shared.days.map { day ->
                    day.copy(markers = day.markers.mapIndexed { i, it -> it.copy(createdById = if (i == 0) shared.trip.owner.id else "someone-else") })
                },
            ),
        )
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        val header = viewModel.uiState.value.header
        assertEquals(shared.members.size, header.members?.count)
        assertEquals(0, header.members?.requestCount)
        assertEquals(shared.trip.owner, header.owner)
        assertEquals(shared.members.size, header.card.memberCount)
        // The owner's face first, at most three.
        assertEquals(shared.trip.owner, header.card.faces.firstOrNull())
        assertTrue(header.card.faces.size <= 3)
        val more = shared.members.size - header.card.faces.size
        if (more > 0) assertEquals(UiText.Resource(Res.string.map_trip_card_more, more), header.card.membersNote)
        assertTrue(header.card.isPublic)
    }

    @Test
    fun `the owner deletes someone else's stop only after agreeing in the dialog`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Theirs", GeoPoint(48.85, 2.35)))
        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(shared.copy(days = shared.days.map { day -> day.copy(markers = day.markers.map { it.copy(createdById = "someone-else") }) }))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val stop = viewModel.uiState.value.layers.stops.single()

        viewModel.onAction(MapAction.Plan.RemoveStop(stop.id))
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.DeleteOthersStop(UiText.Server("Theirs")), viewModel.uiState.value.dialog)
        assertEquals(1, viewModel.uiState.value.layers.stops.size)

        viewModel.onAction(MapAction.Dialog.DismissConfirm)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)
        assertEquals(1, viewModel.uiState.value.layers.stops.size)

        viewModel.onAction(MapAction.Plan.RemoveStop(stop.id))
        viewModel.onAction(MapAction.Dialog.Confirm)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)
        assertTrue(viewModel.uiState.value.layers.stops.isEmpty())
    }

    @Test
    fun `my last stop at a trip spot I made says the spot and my photos of it go`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Hello", GeoPoint(48.85, 2.35)))
        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(shared.copy(days = shared.days.map { day -> day.copy(markers = day.markers.map { it.copy(spotMadeById = it.createdById, spotPrivate = true, photoCount = 3) }) }))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val stop = viewModel.uiState.value.layers.stops.single()

        viewModel.onAction(MapAction.Plan.RemoveStop(stop.id))
        testScheduler.advanceUntilIdle()
        assertEquals(
            MapDialog.DeleteMyStop("Hello", isPublic = false, spotGoes = true),
            viewModel.uiState.value.dialog,
        )
        assertEquals(1, viewModel.uiState.value.layers.stops.size)

        viewModel.onAction(MapAction.Dialog.Confirm)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)
        assertTrue(viewModel.uiState.value.layers.stops.isEmpty())
    }

    @Test
    fun `a stop at a trip spot I made with another stop here goes at once`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Hello", GeoPoint(48.85, 2.35)))
        val first = backend.observeTrip(trip.trip.id).first()!!
        val placeId = first.days[0].markers.single().placeId
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Hello", GeoPoint(48.85, 2.35), placeId = placeId))
        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(shared.copy(days = shared.days.map { day -> day.copy(markers = day.markers.map { it.copy(placeId = placeId, spotMadeById = it.createdById, spotPrivate = true) }) }))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.layers.stops.size)

        viewModel.onAction(MapAction.Plan.RemoveStop(viewModel.uiState.value.layers.stops.first().id))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)
        assertEquals(1, viewModel.uiState.value.layers.stops.size)
    }

    @Test
    fun `my stop's delete dialog keeps its words when the trip reloads while it shows`() = runTest(testDispatcher) {
        // Shahin, 2026-12-08: a stop just added said "stays Private", then the reload made it "stays on the public map".
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Hello", GeoPoint(48.85, 2.35)))
        val shared = backend.observeTrip(trip.trip.id).first()!!
        fun seed(onMap: Boolean) = backend.seed(
            shared.copy(days = shared.days.map { day -> day.copy(markers = day.markers.map { it.copy(spotMadeById = it.createdById, spotOnMap = onMap) }) }),
        )
        seed(onMap = false)
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Plan.RemoveStop(viewModel.uiState.value.layers.stops.single().id))
        testScheduler.advanceUntilIdle()
        val asked = viewModel.uiState.value.dialog
        assertEquals(MapDialog.DeleteMyStop("Hello", isPublic = false, spotGoes = false), asked)

        seed(onMap = true)
        testScheduler.advanceUntilIdle()
        assertEquals(asked, viewModel.uiState.value.dialog)
    }

    @Test
    fun `my stop at my public spot says the spot and its photos stay on the map`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Hello", GeoPoint(48.85, 2.35)))
        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(
            shared.copy(days = shared.days.map { day -> day.copy(markers = day.markers.map { it.copy(spotMadeById = it.createdById, spotOnMap = true, spotPhotoCount = 2) }) }),
        )
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Plan.RemoveStop(viewModel.uiState.value.layers.stops.single().id))
        testScheduler.advanceUntilIdle()
        assertEquals(
            MapDialog.DeleteMyStop("Hello", isPublic = true, spotGoes = false),
            viewModel.uiState.value.dialog,
        )

        viewModel.onAction(MapAction.Dialog.DismissConfirm)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)
        assertEquals(1, viewModel.uiState.value.layers.stops.size)
    }

    @Test
    fun `clearing a day with a stop at my spot says my spots stay`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Hello", GeoPoint(48.85, 2.35)))
        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(shared.copy(days = shared.days.map { day -> day.copy(markers = day.markers.map { it.copy(spotMadeById = it.createdById) }) }))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Plan.ClearAll)
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.ClearDay(dayNumber = 1, stopCount = 1, hasMySpots = true), viewModel.uiState.value.dialog)
    }

    @Test
    fun `deleting a stop with other people's things warns first, then deletes it for everyone`() = runTest(testDispatcher) {
        val stop = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        backend.nextError = DataError.Network.Api(409, "STOP_HAS_OTHERS_CONTENT", "Their photos go too.")

        viewModel.onAction(MapAction.Plan.RemoveStop(stop.id))
        testScheduler.advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.layers.stops.size)
        assertEquals(UiText.Server("Their photos go too."), viewModel.uiState.value.othersContentMessage)
        assertNull(viewModel.uiState.value.message)

        viewModel.onAction(MapAction.Dialog.DeleteAnyway)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.layers.stops.isEmpty())
        assertNull(viewModel.uiState.value.othersContentMessage)
    }

    @Test
    fun `a delete on its way spins the stop's close button until the stop goes, and a refused one stops spinning`() = runTest(testDispatcher) {
        val first = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #1", GeoPoint(48.85, 2.35)))
        val second = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #2", GeoPoint(48.86, 2.36)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val answer = CompletableDeferred<Unit>()
        backend.holdMarkerChanges = answer

        viewModel.onAction(MapAction.Plan.RemoveStop(first.id))
        testScheduler.advanceUntilIdle()
        // The plan's chips (the map's pins don't change while it waits).
        val chips = assertNotNull(viewModel.uiState.value.stopsCard).stops
        assertTrue(chips.first { it.id == first.id }.isRemoving)
        assertFalse(chips.first { it.id == second.id }.isRemoving)

        backend.holdMarkerChanges = null
        answer.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(second.id), viewModel.uiState.value.layers.stops.map { it.id })

        backend.nextError = DataError.Network.Api(409, "STOP_HAS_OTHERS_CONTENT", "Their photos go too.")
        viewModel.onAction(MapAction.Plan.RemoveStop(second.id))
        testScheduler.advanceUntilIdle()
        assertFalse(assertNotNull(viewModel.uiState.value.stopsCard).stops.single().isRemoving)
    }

    @Test
    fun `deleting a day with other people's things warns first`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        backend.nextError = DataError.Network.Api(409, "STOP_HAS_OTHERS_CONTENT", "Their photos go too.")

        viewModel.onAction(MapAction.Header.DeleteDay)
        viewModel.onAction(MapAction.Dialog.Confirm)
        testScheduler.advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.dayTabs.days.size)
        assertEquals(UiText.Server("Their photos go too."), viewModel.uiState.value.othersContentMessage)
        assertNull(viewModel.uiState.value.message)

        viewModel.onAction(MapAction.Dialog.DeleteAnyway)
        testScheduler.advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.dayTabs.days.size)
    }

    @Test
    fun `adding a day selects it, deleting it goes back`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Header.AddDay)
        testScheduler.advanceUntilIdle()
        assertEquals(4, viewModel.uiState.value.dayTabs.days.size)
        assertEquals(3, viewModel.uiState.value.dayTabs.activeIndex)

        viewModel.onAction(MapAction.Header.DeleteDay)
        viewModel.onAction(MapAction.Dialog.Confirm)
        testScheduler.advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.dayTabs.days.size)
        assertEquals(2, viewModel.uiState.value.dayTabs.activeIndex)
    }

    @Test
    fun `a refused change shows the server's message`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        backend.nextError = DataError.Network.Api(403, "FORBIDDEN", "You can't change this trip.")

        viewModel.onAction(MapAction.MapView.Click(Coordinates.Paris))
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.layers.stops.isEmpty())
        val message = assertIs<UiText.Joined>(viewModel.uiState.value.message?.text)
        assertEquals(Res.string.map_error_stop_change, assertIs<UiText.Resource>(message.first).resource)
        assertNotEquals(true, viewModel.uiState.value.message?.canRetry)
    }

    @Test
    fun `a stop shows at once, and one that couldn't be sent comes back with Retry`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.Click(Coordinates.Paris))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("48.8566, 2.3522").map(UiText::Server), viewModel.uiState.value.layers.stops.map { it.title })
        assertFalse(viewModel.uiState.value.header.isBusy)

        backend.nextError = DataError.Network.NoInternet
        viewModel.onAction(MapAction.MapView.Click(Coordinates.London))
        testScheduler.advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.layers.stops.size)
        val message = assertIs<UiText.Resource>(viewModel.uiState.value.message?.text)
        assertEquals(Res.string.map_change_not_saved, message.resource)
        assertEquals(true, viewModel.uiState.value.message?.canRetry)

        viewModel.onAction(MapAction.Message.RetryFailedChanges)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("48.8566, 2.3522", "51.5074, -0.1278").map(UiText::Server), viewModel.uiState.value.layers.stops.map { it.title })
        assertNull(viewModel.uiState.value.message)
        assertNotEquals(true, viewModel.uiState.value.message?.canRetry)
    }

    @Test
    fun `viewers can't add stops`() = runTest(testDispatcher) {
        backend.seed(trip.copy(trip = trip.trip.copy(role = TripRole.VIEWER)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.Click(Coordinates.Paris))
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.header.editorMenu)
        assertTrue(viewModel.uiState.value.layers.stops.isEmpty())
    }

    @Test
    fun `a viewer's heart in the title pill shows a tap at once, keeps it while the server answers, follows likes from elsewhere and only a refusal undoes it`() = runTest(testDispatcher) {
        backend.seed(trip.copy(trip = trip.trip.copy(role = TripRole.VIEWER), likeCount = 4))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.header.like?.liked)

        // Tapped: on at once, with the card's count, and it stays on while the server takes its time.
        social.likeGate = CompletableDeferred()
        viewModel.onAction(MapAction.Header.ToggleLike)
        testScheduler.runCurrent()
        assertEquals(true, viewModel.uiState.value.header.like?.liked)
        assertEquals(5, viewModel.uiState.value.header.like?.likeCount)
        // The card's Likes tile counts the same and shows it liked; it isn't a button.
        assertEquals(5, viewModel.uiState.value.header.card.likeCount)
        assertTrue(viewModel.uiState.value.header.card.likedByMe)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.header.like?.liked)
        social.likeGate?.complete(Unit)
        social.likeGate = null
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.header.like?.liked)

        // Unliked in Explore: the map follows.
        social.setLiked(LikeTarget.Trip, trip.trip.id, false)
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.header.like?.liked)

        // Refused: back to what the server last said, with a message.
        social.likeError = DataError.Network.ServerError
        social.likeGate = CompletableDeferred()
        viewModel.onAction(MapAction.Header.ToggleLike)
        testScheduler.runCurrent()
        assertEquals(true, viewModel.uiState.value.header.like?.liked)
        social.likeGate?.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.header.like?.liked)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun `my own trip has no heart in the title pill, an editor's has one and keeps it`() = runTest(testDispatcher) {
        val own = viewModel()
        testScheduler.advanceUntilIdle()
        assertNull(own.uiState.value.header.viewerMenu)
        assertNull(own.uiState.value.header.like)

        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(shared.copy(trip = shared.trip.copy(role = TripRole.EDITOR), likeCount = 2))
        val editor = viewModel()
        testScheduler.advanceUntilIdle()
        assertNull(editor.uiState.value.header.viewerMenu)
        assertEquals(LikeState(liked = false, likeCount = 2), editor.uiState.value.header.like)

        social.likeGate = CompletableDeferred()
        editor.onAction(MapAction.Header.ToggleLike)
        testScheduler.runCurrent()
        assertEquals(LikeState(liked = true, likeCount = 3), editor.uiState.value.header.like)
        social.likeGate?.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(true, editor.uiState.value.header.like?.liked)
    }

    @Test
    fun `a viewer saves the trip and asks to join, once each`() = runTest(testDispatcher) {
        backend.seed(trip.copy(trip = trip.trip.copy(role = TripRole.VIEWER)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Header.ToggleSave)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Header.RequestToJoin)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        // Asked: the pill shows the request sent until the owner decides, with no banner (Shahin, 2026-12-01).
        assertEquals(JoinButton.Sent, state.header.viewerMenu?.joinButton)
        assertTrue(state.header.viewerMenu?.isSavedByMe == true)
        assertEquals(JoinRequestStatus.PENDING, state.header.viewerMenu?.myJoinRequest)
        assertEquals(listOf(trip.trip.id), backend.observeMyTrips().first().map { it.id })
        assertFalse(state.header.viewerMenu?.isSending == true)
        // Declined, the pill goes.
        assertNull(ViewerMenu(isSavedByMe = false, myJoinRequest = JoinRequestStatus.DECLINED).joinButton)
        assertEquals(JoinButton.Ask, ViewerMenu(isSavedByMe = false, myJoinRequest = null).joinButton)
    }

    @Test
    fun `Ask to join and withdraw spin on the pill only, keep their state until the server answers, and show no banner`() = runTest(testDispatcher) {
        backend.seed(trip.copy(trip = trip.trip.copy(role = TripRole.VIEWER)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        fun header() = viewModel.uiState.value.header

        viewModel.onAction(MapAction.Header.RequestToJoin)
        viewModel.onAction(MapAction.Header.RequestToJoin)
        testScheduler.advanceUntilIdle()
        assertEquals(JoinButton.Sent, header().viewerMenu?.joinButton)
        assertFalse(header().isBusy)
        assertNull(viewModel.uiState.value.message)

        // A tap on Request sent withdraws it; a second tap meanwhile does nothing.
        viewModel.onAction(MapAction.Header.CancelJoinRequest)
        viewModel.onAction(MapAction.Header.RequestToJoin)
        testScheduler.advanceUntilIdle()

        assertEquals(JoinButton.Ask, header().viewerMenu?.joinButton)
        assertFalse(header().viewerMenu?.isSending == true)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `location failure sets appropriate error message without crashing`() = runTest(testDispatcher) {
        fakeLocationRepository.locationResult = DataError.Location.PermissionDenied.asError()
        val viewModel = viewModel()

        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()

        val message = assertIs<UiText.Resource>(viewModel.uiState.value.message?.text)
        assertEquals(Res.string.error_location_permission_required, message.resource)
    }
    @Test
    fun `opening the map doesn't ask for the location`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.events.test {
            viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
            testScheduler.advanceUntilIdle()
            expectNoEvents()
        }
    }

    @Test
    fun `a denied answer says how to turn the location on`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.ShouldExplain))
        testScheduler.advanceUntilIdle()

        val message = assertIs<UiText.Resource>(viewModel.uiState.value.message?.text)
        assertEquals(Res.string.error_location_denied_manual, message.resource)
        assertFalse(viewModel.uiState.value.layers.isMyLocationEnabled)
    }

    @Test
    fun `the location button asks again after a denial`() = runTest(testDispatcher) {
        fakeLocationRepository.locationResult = Coordinates(52.5200, 13.4050).asSuccess()
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        testScheduler.advanceUntilIdle()
        viewModel.events.test {
            viewModel.onAction(MapAction.Location.CenterOnUser)
            testScheduler.advanceUntilIdle()

            assertEquals(MapEvent.RequestPermission, awaitItem())
        }
        // Allowed: the camera goes to the user, as the button asked.
        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()
        assertEquals(Coordinates(52.5200, 13.4050), viewModel.uiState.value.camera.target)
    }

    @Test
    fun `the location button explains first when the system says so`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.ShouldExplain))
        testScheduler.advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(MapAction.Location.CenterOnUser)
            testScheduler.advanceUntilIdle()
            assertEquals(LocationPrompt.Explain, viewModel.uiState.value.locationPrompt)
            expectNoEvents()

            viewModel.onAction(MapAction.Location.ConfirmPrompt)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.RequestPermission, awaitItem())
            assertNull(viewModel.uiState.value.locationPrompt)
        }
    }

    @Test
    fun `the location button sends the user to Settings when it can't ask anymore`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Blocked))
        testScheduler.advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(MapAction.Location.CenterOnUser)
            testScheduler.advanceUntilIdle()
            assertEquals(LocationPrompt.OpenSettings, viewModel.uiState.value.locationPrompt)

            viewModel.onAction(MapAction.Location.ConfirmPrompt)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.OpenAppSettings, awaitItem())
        }
    }

    @Test
    fun `allowing it in Settings moves to the user on return`() = runTest(testDispatcher) {
        val userCoords = Coordinates(52.5200, 13.4050)
        fakeLocationRepository.locationResult = userCoords.asSuccess()
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Blocked))
        viewModel.onAction(MapAction.Location.CenterOnUser)
        viewModel.onAction(MapAction.Location.ConfirmPrompt)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.layers.isMyLocationEnabled)
        assertEquals(userCoords, viewModel.uiState.value.camera.target)
    }

    @Test
    fun `dismissing the prompt stops waiting for the location`() = runTest(testDispatcher) {
        fakeLocationRepository.locationResult = Coordinates(52.5200, 13.4050).asSuccess()
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Blocked))
        viewModel.onAction(MapAction.Location.CenterOnUser)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Location.DismissPrompt)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.locationPrompt)
        // Allowed later in Settings: the map stays where it is.
        val before = viewModel.uiState.value.camera.target
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()
        assertEquals(before, viewModel.uiState.value.camera.target)
    }
    @Test
    fun `the location button offers Settings when the system prompt can't show`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        viewModel.onAction(MapAction.Location.CenterOnUser)
        testScheduler.advanceUntilIdle()

        // Android came straight back: the user said no for good.
        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Blocked))
        testScheduler.advanceUntilIdle()

        assertEquals(LocationPrompt.OpenSettings, viewModel.uiState.value.locationPrompt)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `a blocked answer when the map opens only shows the message`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Blocked))
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.locationPrompt)
        val message = assertIs<UiText.Resource>(viewModel.uiState.value.message?.text)
        assertEquals(Res.string.error_location_denied_manual, message.resource)
    }

    @Test
    fun `the squares in view load when the camera rests, the ones around them once it stays`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val elsewhere = GeoBounds(47.9, 1.9, 48.1, 2.1)

        // The camera rests twice in a row: each view's squares load at once, only the last one's ring.
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.0, 2.0), 15f, elsewhere))
        testScheduler.advanceTimeBy(100)
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15.6f, PARIS_CENTER))
        testScheduler.advanceTimeBy(299)
        assertEquals(listOf(PlaceSquare.covering(elsewhere.withPinMargin(), 15), PlaceSquare.covering(PARIS_CENTER.withPinMargin(), 15)), places.requests)

        testScheduler.advanceUntilIdle()
        assertEquals(PlaceSquare.covering(PARIS_CENTER.withPinMargin(), 15, ring = 1), places.requests.last())
        assertEquals(3, places.requests.size)
    }

    @Test
    fun `squares that reload together show their pins in one pass, and a pass for a view left behind is dropped`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        val paris = viewModel.uiState.value.layers.placePins
        assertTrue(paris.isNotEmpty())
        val inView = PlaceSquare.covering(PARIS_CENTER.withPinMargin(), 15)

        // A reload brings news for every square in view: one pass while it runs, one more for all the rest.
        places.reads = 0
        places.readDelays += 1_000L
        places.changes.emit(inView.first())
        testScheduler.runCurrent()
        inView.forEach { places.changes.emit(it) }
        testScheduler.advanceUntilIdle()
        assertEquals(2, places.reads)

        // A pass still on its way when the camera rests far away: its old pins don't come back over the new view's.
        places.readDelays += 1_000L
        places.changes.emit(inView.first())
        testScheduler.runCurrent()
        val elsewhere = GeoBounds(10.0, 10.0, 10.1, 10.1)
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(10.05, 10.05), 15f, elsewhere))
        testScheduler.advanceTimeBy(500)
        assertTrue(viewModel.uiState.value.layers.placePins.isEmpty())
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.layers.placePins.isEmpty())
    }

    @Test
    fun `while the camera moves its squares load and pins show, without waiting for it to rest`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.CameraMoving(PARIS_CENTER, 15f))
        testScheduler.advanceUntilIdle()

        // Only the view's squares: the ring around them waits for the camera to rest.
        assertEquals(listOf(PlaceSquare.covering(PARIS_CENTER.withPinMargin(), 15)), places.requests)
        assertTrue(viewModel.uiState.value.layers.placePins.isNotEmpty())
    }

    @Test
    fun `a place's images open full screen, and a Commons image is reported as the place's image`() = runTest(testDispatcher) {
        places.images["fake-louvre"] = listOf(TRIP_PHOTO, COMMONS_IMAGE)
        // The gallery, as the Photos sheet shows it, also has a photo too few people liked to stand for the place.
        photos.seed(PhotoOwner.Place("fake-louvre"), listOf(TRIP_PHOTO.asPhoto(), COMMONS_IMAGE.asPhoto(), TRIP_PHOTO.asPhoto().copy(id = "unliked")))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(TRIP_PHOTO, COMMONS_IMAGE), viewModel.uiState.value.placeCard?.details?.images)
        // The card swipes through the same photos as the sheet (Shahin, 2026-11-14).
        assertEquals(listOf("ph1", "pi1", "unliked"), viewModel.uiState.value.placeCard?.images?.map { it.id })

        viewModel.onAction(MapAction.PlaceCard.OpenImage(1))
        testScheduler.advanceUntilIdle()
        assertEquals(MapSheet.PlaceImage("fake-louvre", "pi1"), viewModel.uiState.value.sheet)
        viewModel.onAction(MapAction.Sheet.ReportPhoto(COMMONS_IMAGE.asPhoto()))
        viewModel.onAction(MapAction.Dialog.SendReport("copyright"))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Sheet.ReportPhoto(TRIP_PHOTO.asPhoto()))
        viewModel.onAction(MapAction.Dialog.SendReport("spam"))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(ReportTarget.PlaceImage to "pi1", ReportTarget.Photo to "ph1"), social.reports)

        // Closing the place closes its images too.
        viewModel.onAction(MapAction.MapView.ScreenTouch)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.sheet)
    }

    private fun gridPhoto(id: String, owner: PhotoOwner) = COMMONS_IMAGE.asPhoto().copy(id = id, owner = owner, credit = null)

    /** The image as the place's photo viewer has it. */
    private fun PlaceImage.asPhoto() = Photo(
        id = id,
        owner = PhotoOwner.Place("fake-louvre"),
        status = PhotoStatus.Ready,
        thumbUrl = thumbUrl,
        displayUrl = displayUrl,
        width = width,
        height = height,
        likeCount = 0,
        likedByMe = false,
        uploader = null,
        credit = credit,
    )

    @Test
    fun `a stop whose pin shows a Commons image credits it, its place asked for again on each open`() = runTest(testDispatcher) {
        places.images["fake-louvre"] = listOf(COMMONS_IMAGE)
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Louvre", LOUVRE, placeId = "fake-louvre"))
        // The server sends the place's image as the cover of a stop without a picked one.
        val withStop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        backend.seed(
            withStop.copy(
                days = withStop.days.map { day ->
                    day.copy(markers = day.markers.map { it.copy(coverPhotoId = COMMONS_IMAGE.id, coverThumbUrl = COMMONS_IMAGE.thumbUrl) })
                },
            ),
        )
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        val stop = viewModel.uiState.value.layers.stops.single()
        viewModel.onAction(MapAction.MapView.MarkerClick(stop))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(COMMONS_IMAGE), viewModel.uiState.value.stopCard?.images)

        // A trip with a cover since: opened again, the card shows it (the last answer meanwhile).
        places.tripCovers["fake-louvre"] = listOf("https://cdn.test/trip-cover.jpg")
        viewModel.onAction(MapAction.MapView.MarkerClick(stop))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("fake-louvre", "fake-louvre"), places.detailRequests)
        assertEquals(listOf("https://cdn.test/trip-cover.jpg"), viewModel.uiState.value.stopCard?.place?.tripCovers)
    }

    @Test
    fun `a stop opened before the server named its place gets its place once it's known`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Louvre", LOUVRE, placeId = "fake-louvre"))
        val withPlace = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        // As a new spot is: on the map before the server's answer brings its place.
        backend.seed(withPlace.copy(days = withPlace.days.map { day -> day.copy(markers = day.markers.map { it.copy(placeId = "") }) }))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops.single()))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        assertEquals(emptyList(), places.detailRequests)

        backend.seed(withPlace)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("fake-louvre"), places.detailRequests)
        // The trip on screen is left out of its "In N other trips".
        assertEquals(listOf<String?>(trip.trip.id), places.detailTripIds)
        assertEquals("fake-louvre", viewModel.uiState.value.stopCard?.place?.id)
    }

    @Test
    fun `a place's opening hours are asked for the open day`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Days.Select(1))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf<LocalDate?>(LocalDate(2024, 1, 1), LocalDate(2024, 1, 2)), places.detailDates)
    }

    @Test
    fun `a stop's photo swipes from its cover through its photo grid`() = runTest(testDispatcher) {
        places.images["fake-louvre"] = listOf(COMMONS_IMAGE)
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Louvre", LOUVRE, placeId = "fake-louvre"))
        val withStop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        backend.seed(
            withStop.copy(
                days = withStop.days.map { day ->
                    day.copy(markers = day.markers.map { it.copy(coverPhotoId = "my-photo", coverThumbUrl = "https://r2/my-photo/thumb") })
                },
            ),
        )
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val stop = viewModel.uiState.value.layers.stops.single()
        // The grid has someone's trip photo the place's images don't (too few likes), a Commons image and an upload still processing.
        val owner = PhotoOwner.Stop(stop.id)
        photos.seed(owner, listOf(COMMONS_IMAGE.asPhoto().copy(owner = owner), gridPhoto("their-photo", owner), gridPhoto("processing", owner).copy(status = PhotoStatus.Processing)))

        viewModel.onAction(MapAction.MapView.MarkerClick(stop))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        val images = viewModel.uiState.value.stopCard?.images.orEmpty()
        assertEquals(listOf("my-photo", "pi1", "their-photo"), images.map { it.id })
        assertEquals(COMMONS_IMAGE.credit, images[1].credit)
        // Only the own cover's thumbnail is known, and it has no credit.
        assertEquals(PlaceImage("my-photo", PlaceImageSource.Trip, "https://r2/my-photo/thumb", null, null, null, null), images.first())
    }

    @Test
    fun `a place's flame shows at once, a refusal puts back the last confirmed one`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        val before = assertNotNull(viewModel.uiState.value.placeCard?.details)
        assertTrue(before.showsHot && before.canMarkHot)
        assertFalse(before.hotByMe)

        viewModel.onAction(MapAction.PlaceCard.ToggleHot)
        testScheduler.advanceUntilIdle()
        val hot = assertNotNull(viewModel.uiState.value.placeCard?.details)
        assertTrue(hot.hotByMe)
        assertEquals(9, hot.hotCount)

        social.hotError = DataError.Network.NoInternet
        viewModel.onAction(MapAction.PlaceCard.ToggleHot)
        testScheduler.advanceUntilIdle()
        val refused = assertNotNull(viewModel.uiState.value.placeCard?.details)
        assertTrue(refused.hotByMe)
        assertEquals(9, refused.hotCount)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun `only the place whose card is open is live, and what others change there shows on its card`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        // A map full of pins listens to none of them.
        assertTrue(social.fake.watchedPlaces.isEmpty())

        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        assertEquals(setOf("fake-louvre"), social.fake.watchedPlaces)
        val asked = places.detailRequests.size

        // Someone else flames it: the card asks again and shows the server's count.
        places.hotOverride = HotState(hot = false, hotCount = 12)
        social.fake.changePlace("fake-louvre", PlaceLiveChange.Flames)
        testScheduler.advanceUntilIdle()
        assertEquals(asked + 1, places.detailRequests.size)
        assertEquals(12, viewModel.uiState.value.placeCard?.details?.hotCount)

        // Closing the card leaves the place.
        viewModel.onAction(MapAction.MapView.ScreenTouch)
        testScheduler.advanceUntilIdle()
        assertTrue(social.fake.watchedPlaces.isEmpty())
        social.fake.changePlace("fake-louvre", PlaceLiveChange.Comments)
        testScheduler.advanceUntilIdle()
        assertEquals(asked + 1, places.detailRequests.size)
    }

    @Test
    fun `opening another place leaves the first one`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        val louvre = viewModel.pin("Louvre")
        val other = viewModel.uiState.value.layers.placePins.first { it.place.id != louvre.id }.place

        viewModel.onAction(MapAction.MapView.PlacePinClick(louvre))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.MapView.PlacePinClick(other))
        restOnTarget(viewModel)

        assertEquals(setOf(other.id), social.fake.watchedPlaces)
    }

    @Test
    fun `the open place's public album asks again only when its photos change`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        val album = PhotoOwner.Place("fake-louvre")
        assertEquals(1, photos.loads.count { it == album })

        // Flames and comments leave the photos alone; a photo coming in asks for them again.
        social.fake.changePlace("fake-louvre", PlaceLiveChange.Flames)
        social.fake.changePlace("fake-louvre", PlaceLiveChange.Comments)
        testScheduler.advanceUntilIdle()
        assertEquals(1, photos.loads.count { it == album })
        social.fake.changePlace("fake-louvre", PlaceLiveChange.Photos)
        testScheduler.advanceUntilIdle()
        assertEquals(2, photos.loads.count { it == album })
    }

    @Test
    fun `a burst of changes on the open place reloads it a few times, never once per change`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        val asked = places.detailRequests.size

        // 100 comments in 3 seconds while each answer takes 300 ms.
        places.detailsDelayMillis = 300
        repeat(100) {
            social.fake.changePlace("fake-louvre", PlaceLiveChange.Comments)
            delay(30)
        }
        places.hotOverride = HotState(hot = false, hotCount = 40)
        social.fake.changePlace("fake-louvre", PlaceLiveChange.Flames)
        testScheduler.advanceUntilIdle()

        val reloads = places.detailRequests.size - asked
        // One running at a time, the ones in between folded into one more: about 3000 / 300 + 1, far from 101.
        assertTrue(reloads in 2..15, "reloaded $reloads times")
        // The last change is never lost.
        assertEquals(40, viewModel.uiState.value.placeCard?.details?.hotCount)
    }

    @Test
    fun `a flame tap still on its way wins over a reload from someone else's change`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)

        val gate = CompletableDeferred<Unit>()
        social.hotGate = gate
        viewModel.onAction(MapAction.PlaceCard.ToggleHot)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.placeCard?.details?.hotByMe == true)

        // Someone else's flame comes before my tap's answer: the server doesn't count mine yet.
        places.hotOverride = HotState(hot = false, hotCount = 9)
        social.fake.changePlace("fake-louvre", PlaceLiveChange.Flames)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.placeCard?.details?.hotByMe == true)

        gate.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.placeCard?.details?.hotByMe == true)
    }

    @Test
    fun `the open place is live only while the map is on screen`() = runTest(testDispatcher) {
        val viewModel = viewModel(isShown = false)
        val shown = backgroundScope.launch { viewModel.uiState.collect {} }
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        assertEquals(setOf("fake-louvre"), social.fake.watchedPlaces)

        // The app goes to the background (nobody collects the screen's state): it leaves the place.
        shown.cancel()
        testScheduler.advanceTimeBy(10_000)
        testScheduler.runCurrent()
        assertTrue(social.fake.watchedPlaces.isEmpty())

        // Back on screen with the card still open: it listens again. runCurrent, as in "a map shown again watches its trip
        // again": after a stop, advanceUntilIdle doesn't let a new collector start the shared state again.
        backgroundScope.launch { viewModel.uiState.collect {} }
        testScheduler.runCurrent()
        assertEquals(setOf("fake-louvre"), social.fake.watchedPlaces)
    }

    @Test
    fun `my own spot's flame is a count only, a tap sends nothing`() = runTest(testDispatcher) {
        places.mySpots["fake-louvre"] = mySpot(SpotState.NEW, isPublic = true)
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        val details = assertNotNull(viewModel.uiState.value.placeCard?.details)
        assertTrue(details.showsHot)
        assertFalse(details.canMarkHot)

        viewModel.onAction(MapAction.PlaceCard.ToggleHot)
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.placeCard?.details?.hotByMe == true)
        assertTrue(social.hotCalls.isEmpty())
    }

    @Test
    fun `a tap on a pin opens its place, and adding it makes a stop named after it`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        testScheduler.advanceUntilIdle()
        val louvre = assertNotNull(viewModel.uiState.value.layers.selectedPlace)
        assertEquals("Louvre", louvre.name)
        // The camera centers the place, at the same zoom.
        assertEquals(Coordinates(LOUVRE.lat, LOUVRE.lng), viewModel.uiState.value.camera.target)
        assertEquals(15f, viewModel.uiState.value.camera.zoom)
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        assertEquals(OpeningHours(listOf(DayHours("Every day", listOf("09:00 – 18:00")))), viewModel.uiState.value.placeCard?.details?.openingHours)
        assertTrue((backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.isEmpty())

        viewModel.onAction(MapAction.PlaceCard.Add)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.layers.selectedPlace)
        val stop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.single()
        assertEquals("Louvre", stop.name)
        assertEquals(louvre.id, stop.placeId)
        // It shows as the stop only: its pin leaves the map, and a tap there is a tap on the map.
        assertTrue(state.layers.placePins.none { it.place.id == louvre.id })
        viewModel.onAction(MapAction.MapView.Click(Coordinates(LOUVRE.lat, LOUVRE.lng)))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.layers.selectedPlace)
        assertEquals(2, (backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.size)
    }

    @Test
    fun `a place's card opens once the camera stops, and touching the map closes the place`() =
        runTest(testDispatcher) {
            val viewModel = viewModel()
            testScheduler.advanceUntilIdle()
            viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
            testScheduler.advanceUntilIdle()

            viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
            testScheduler.advanceUntilIdle()
            assertNotNull(viewModel.uiState.value.layers.selectedPlace)
            assertNull(viewModel.uiState.value.placeCard)

            // The camera rests on the place: the card opens.
            viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(LOUVRE.lat, LOUVRE.lng), 15f, PARIS_CENTER))
            testScheduler.advanceUntilIdle()
            assertNotNull(viewModel.uiState.value.placeCard)

            // Tapped again while centered: the touch closes the card, and the camera doesn't move, so the
            // card shows again at once.
            viewModel.onAction(MapAction.MapView.ScreenTouch)
            viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
            testScheduler.advanceUntilIdle()
            assertNotNull(viewModel.uiState.value.placeCard)

            // A tap on the bare map while the card is open only closes it: no stop is added.
            viewModel.onAction(MapAction.MapView.ScreenTouch)
            viewModel.onAction(MapAction.MapView.Click(Coordinates(LOUVRE.lat, LOUVRE.lng + 0.0021)))
            testScheduler.advanceUntilIdle()
            assertNull(viewModel.uiState.value.layers.selectedPlace)
            assertTrue((backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.isEmpty())

            // The camera stops a little off the place (the layout moved during the flight): the card still opens.
            viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
            viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
            testScheduler.advanceUntilIdle()
            viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(LOUVRE.lat + 0.0002, LOUVRE.lng), 15f, PARIS_CENTER))
            testScheduler.advanceUntilIdle()
            assertNotNull(viewModel.uiState.value.placeCard)

            // The user drags the map while the camera flies to another tap: the finger closes the place, and the
            // camera stopping where the drag left it opens nothing.
            viewModel.onAction(MapAction.MapView.ScreenTouch)
            viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
            viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
            testScheduler.advanceUntilIdle()
            assertNotNull(viewModel.uiState.value.layers.selectedPlace)
            viewModel.onAction(MapAction.MapView.ScreenTouch)
            viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.85, 2.30), 15f, PARIS_CENTER))
            testScheduler.advanceUntilIdle()
            assertNull(viewModel.uiState.value.layers.selectedPlace)
            assertNull(viewModel.uiState.value.placeCard)
        }

    @Test
    fun `a tap on the bare map adds a stop`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.Click(Coordinates(LOUVRE.lat, LOUVRE.lng + 0.0021)))
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.layers.selectedPlace)
        assertEquals(1, (backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.size)
    }

    @Test
    fun `a tap on a cluster zooms in on it`() = runTest(testDispatcher) {
        places.cluster = PlaceCluster(12, GeoPoint(48.80, 2.20))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.8, 2.2), 11f, GeoBounds(48.6, 2.0, 49.0, 2.4)))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.ClusterClick(viewModel.uiState.value.layers.placeClusters.single()))
        testScheduler.advanceUntilIdle()

        assertEquals(Coordinates(48.80, 2.20), viewModel.uiState.value.camera.target)
        assertEquals(13f, viewModel.uiState.value.camera.zoom)
        assertTrue((backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.isEmpty())
    }

    @Test
    fun `pins are drawn for the places in view, bigger the better known`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()

        val pins = viewModel.uiState.value.layers.placePins
        assertTrue(pins.isNotEmpty())
        assertTrue(pins.all { it.place.location in PARIS_CENTER.withPinMargin() })
        assertEquals(PinSizes[2], pins.single { it.place.name == "Louvre" }.size)
    }

    @Test
    fun `hidden places leave only the stops, load nothing while hidden and load the view once shown again`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.layers.placePins.isNotEmpty())

        viewModel.onAction(MapAction.Days.TogglePlaces)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.arePlacesHidden)
        assertTrue(viewModel.uiState.value.layers.placePins.isEmpty())
        assertTrue(viewModel.uiState.value.layers.placeClusters.isEmpty())

        // Moving the map while they're hidden asks the server for nothing.
        val requests = places.requests.size
        val elsewhere = GeoBounds(47.9, 1.9, 48.1, 2.1)
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.0, 2.0), 15f, elsewhere))
        testScheduler.advanceUntilIdle()
        assertEquals(requests, places.requests.size)

        // Shown again: the view the camera rests on loads.
        viewModel.onAction(MapAction.Days.TogglePlaces)
        testScheduler.advanceUntilIdle()
        assertEquals(PlaceSquare.covering(elsewhere.withPinMargin(), 15), places.requests[requests])
        assertTrue(viewModel.uiState.value.layers.placePins.all { it.place.location in elsewhere.withPinMargin() })
    }

    @Test
    fun `hidden places keep the route's places along the way, and the route still makes nothing else a dot`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val cafe = MapPlace("cafe", "Café Central", PlaceCategory("cafe"), GeoPoint(48.2101, 16.3654), isPindover = false, hotCount = 0, prominence = 70)
        routes.alongTheWay = listOf(AlongTheWayPlace(cafe, distanceFromRouteMeters = 40, etaFromStartSeconds = 300))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Days.TogglePlaces)
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("cafe"), viewModel.uiState.value.layers.placePins.map { it.place.id })
        assertTrue(viewModel.uiState.value.layers.placePins.single().isAlongTheWay)

        // The route off again: the stops alone.
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.layers.placePins.isEmpty())
        assertEquals(2, viewModel.uiState.value.layers.stops.size)
    }

    @Test
    fun `a visitor's map shows only the trip's stops, without search, filter, places button, Route from or Around but with Go here, and all of it is back once the owner accepts`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stephansdom", GeoPoint(48.2085, 16.3721)))
        val withStop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        backend.seed(withStop.copy(trip = withStop.trip.copy(role = TripRole.VIEWER)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()

        // Nothing of the map's places loads or shows; only the stop.
        var state = viewModel.uiState.value
        assertTrue(places.requests.isEmpty())
        assertTrue(state.layers.placePins.isEmpty())
        assertEquals(1, state.layers.stops.size)
        assertFalse(state.header.canSearch)
        assertNull(state.placeFilter)
        assertFalse(state.canHidePlaces)
        assertTrue(state.arePlacesHidden)
        viewModel.onAction(MapAction.MapView.MarkerClick(state.layers.stops.single()))
        restOnTarget(viewModel)
        assertEquals(false, viewModel.uiState.value.stopCard?.canRoute)

        // Even an action that slipped through starts nothing.
        viewModel.onAction(MapAction.Search.Open)
        viewModel.onAction(MapAction.Days.TogglePlaces)
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        state = viewModel.uiState.value
        assertNull(state.search)
        assertTrue(state.arePlacesHidden)
        assertTrue(places.aroundRequests.isEmpty())

        // Go here stays (Shahin, 2026-12-07): it routes from where I am, but its ends can't be picked again and Route from
        // starts nothing.
        fakeLocationRepository.locationResult = Coordinates(48.2000, 16.3700).asSuccess()
        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.PinRoute.GoHere)
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(UiText.Resource(Res.string.map_route_my_location), UiText.Server("Stephansdom")), viewModel.uiState.value.routeBar)
        viewModel.onAction(MapAction.PinRoute.EditEnd(isFrom = true))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.search)
        assertFalse(viewModel.uiState.value.routeBar!!.isEditing)
        viewModel.onAction(MapAction.PinRoute.Close)
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.routeBar)
        // The route closed the card: open it again for the join below.
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops.single()))
        restOnTarget(viewModel)

        // Accepted: an editor now, everything is back at once and the places of the view load.
        backend.seed(withStop.copy(trip = withStop.trip.copy(role = TripRole.EDITOR)))
        testScheduler.advanceUntilIdle()
        state = viewModel.uiState.value
        assertTrue(state.header.canSearch)
        assertNotNull(state.placeFilter)
        assertTrue(state.canHidePlaces)
        assertFalse(state.arePlacesHidden)
        assertEquals(true, state.stopCard?.canRoute)
        assertTrue(places.requests.isNotEmpty())
        assertTrue(state.layers.placePins.isNotEmpty())
    }

    @Test
    fun `a viewer's + copies a stop from its details to one of my trips`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stephansdom", GeoPoint(48.2085, 16.3721)))
        val withStop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        backend.seed(withStop.copy(trip = withStop.trip.copy(role = TripRole.VIEWER)))
        val mine = (backend.createTrip(NewTrip("Mine", LocalDate(2024, 2, 1), LocalDate(2024, 2, 2))) as AppResult.Success).data
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops.single()))
        restOnTarget(viewModel)
        assertEquals(PinAdd.ToMyTrip, viewModel.uiState.value.stopCard?.add)
        viewModel.onAction(MapAction.StopCard.OpenDetails)
        viewModel.onAction(MapAction.StopCard.Add)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Sheet.PickTrip(mine.trip.id))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Sheet.PickDay(mine.days[0].id))
        testScheduler.advanceUntilIdle()

        // Done: the details it came from close too.
        assertNull(viewModel.uiState.value.sheet)
        assertEquals("Stephansdom", (backend.refreshTrip(mine.trip.id) as AppResult.Success).data.days[0].markers.single().name)
    }

    @Test
    fun `the trip picker opened from the details goes back to them`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stephansdom", GeoPoint(48.2085, 16.3721)))
        val withStop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        backend.seed(withStop.copy(trip = withStop.trip.copy(role = TripRole.VIEWER)))
        backend.createTrip(NewTrip("Mine", LocalDate(2024, 2, 1), LocalDate(2024, 2, 2)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops.single()))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.StopCard.OpenDetails)
        viewModel.onAction(MapAction.StopCard.Add)
        testScheduler.advanceUntilIdle()
        assertIs<MapSheet.AddToTrip>(viewModel.uiState.value.sheet)

        viewModel.onAction(MapAction.Sheet.Back)
        testScheduler.advanceUntilIdle()

        assertIs<MapSheet.StopDetails>(viewModel.uiState.value.sheet)
    }

    @Test
    fun `closing the days sheet closes the trips and the details too`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stephansdom", GeoPoint(48.2085, 16.3721)))
        val withStop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        backend.seed(withStop.copy(trip = withStop.trip.copy(role = TripRole.VIEWER)))
        val mine = (backend.createTrip(NewTrip("Mine", LocalDate(2024, 2, 1), LocalDate(2024, 2, 2))) as AppResult.Success).data
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops.single()))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.StopCard.OpenDetails)
        viewModel.onAction(MapAction.StopCard.Add)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Sheet.PickTrip(mine.trip.id))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Sheet.CloseAll)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.sheet)
        // The card stays, as under any sheet.
        assertNotNull(viewModel.uiState.value.stopCard)
    }

    @Test
    fun `the days sheet goes back to the trips`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stephansdom", GeoPoint(48.2085, 16.3721)))
        val withStop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        backend.seed(withStop.copy(trip = withStop.trip.copy(role = TripRole.VIEWER)))
        val mine = (backend.createTrip(NewTrip("Mine", LocalDate(2024, 2, 1), LocalDate(2024, 2, 2))) as AppResult.Success).data
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops.single()))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.StopCard.Add)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Sheet.PickTrip(mine.trip.id))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Sheet.Back)
        testScheduler.advanceUntilIdle()

        val picker = assertIs<MapSheet.AddToTrip>(viewModel.uiState.value.sheet).picker
        assertNull(picker.trip)
        assertEquals(listOf(mine.trip.id), picker.trips.map { it.id })
    }

    @Test
    fun `a viewer without trips of their own is told to create one`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stephansdom", GeoPoint(48.2085, 16.3721)))
        val withStop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data
        backend.seed(withStop.copy(trip = withStop.trip.copy(role = TripRole.VIEWER)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops.single()))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.StopCard.Add)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.sheet)
        assertEquals(UiText.Resource(Res.string.map_add_to_trip_no_trips), viewModel.uiState.value.message?.text)
        assertEquals(1, (backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.size)
    }

    @Test
    fun `an editor's stop card has no + and a place's + adds to the open day`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stephansdom", GeoPoint(48.2085, 16.3721)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops.single()))
        restOnTarget(viewModel)
        assertNull(viewModel.uiState.value.stopCard?.add)

        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        assertEquals(PinAdd.ToDay(1), viewModel.uiState.value.placeCard?.add)
    }

    @Test
    fun `a search result without an address shows how far it is from the map's centre`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        // Vienna's centre; the KFC is 0.0082° (about 912 m) south of it.
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.2082, 16.3738), 15f, PARIS_CENTER))
        viewModel.onAction(MapAction.Search.Open)
        testScheduler.runCurrent()

        viewModel.onAction(MapAction.Search.QueryChanged("KFC"))
        testScheduler.advanceUntilIdle()
        val meters = viewModel.uiState.value.search?.results.orEmpty().single().distanceMeters
        assertTrue(meters != null && meters in 900..925, "about 912 m, got $meters")

        viewModel.onAction(MapAction.Search.QueryChanged("Vienna"))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.search?.results.orEmpty().single().distanceMeters, "an address says where it is")
    }

    @Test
    fun `search asks once typing pauses and moves the camera to the pick`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Search.Open)

        viewModel.onAction(MapAction.Search.QueryChanged("V"))
        testScheduler.advanceTimeBy(100)
        viewModel.onAction(MapAction.Search.QueryChanged("Vi"))
        testScheduler.advanceUntilIdle()

        val vienna = viewModel.uiState.value.search?.results.orEmpty().single().result
        assertEquals("Vienna", vienna.name)
        viewModel.onAction(MapAction.Search.ResultClick(vienna))
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.search)
        assertEquals(Coordinates(48.2082, 16.3738), state.camera.target)
        // A city fills the screen.
        assertEquals(12f, state.camera.zoom)
    }

    @Test
    fun `a place picked in search is drawn as its pin, photo included`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        val pin = viewModel.pin("Louvre")
        // Search sends neither the cover image nor the prominence.
        val searched = pin.copy(coverImageId = null, coverThumbUrl = null, prominence = 0)

        viewModel.onAction(MapAction.Search.ResultClick(PlaceSearchResult("Louvre", null, pin.location, place = searched)))
        testScheduler.advanceUntilIdle()

        assertEquals(pin, viewModel.uiState.value.layers.selectedPlace)
    }

    @Test
    fun `a place picked in search that is already a stop opens the stop, with no second pin on it`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Louvre", LOUVRE, placeId = "fake-louvre"))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val stop = viewModel.uiState.value.layers.stops.single()
        viewModel.onAction(MapAction.Search.Open)

        val place = MapPlace("fake-louvre", "Louvre", PlaceCategory("museum"), LOUVRE, isPindover = false, hotCount = 0, prominence = 0)
        viewModel.onAction(MapAction.Search.ResultClick(PlaceSearchResult("Louvre", null, LOUVRE, place = place)))
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.search)
        assertEquals(stop.id, state.stopsCard?.selectedStopId)
        assertNull(state.layers.selectedPlace)
    }

    @Test
    fun `an address picked in search opens its card, and adding it makes a stop named after it`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val address = PlaceSearchResult(
            name = "Kärntner Straße 38",
            address = "Wien, Österreich",
            location = GeoPoint(48.2052, 16.3696),
            type = SearchResultType.House,
            osm = OsmRef(OsmType.Node, "42"),
        )

        viewModel.onAction(MapAction.Search.ResultClick(address))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Kärntner Straße 38", state.layers.selectedPlace?.name)
        assertEquals("Wien, Österreich", state.placeCard?.address)
        assertEquals(Coordinates(48.2052, 16.3696), state.camera.target)
        assertEquals(17f, state.camera.zoom)

        viewModel.onAction(MapAction.PlaceCard.Add)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.layers.selectedPlace)
        val stop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.single()
        assertEquals("Kärntner Straße 38", stop.name)
        assertEquals(GeoPoint(48.2052, 16.3696), stop.location)
    }

    @Test
    fun `Put on Spotlight on my tap stop opens the spot card with its name and makes my spot from it`() = runTest(testDispatcher) {
        // Shahin, 2026-12-17: a quick tap or an address stop turns into my spot on Spotlight.
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Herminengasse 11", GeoPoint(48.85, 2.35)))
        val shared = backend.observeTrip(trip.trip.id).first()!!
        backend.seed(shared.copy(days = shared.days.map { day -> day.copy(markers = day.markers.map { it.copy(canBecomeSpot = true) }) }))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val stop = viewModel.uiState.value.layers.stops.single()
        assertTrue(stop.canBecomeSpot)

        viewModel.onAction(MapAction.Spot.FromStop(stop.id))
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.85, 2.35), 15f))
        testScheduler.runCurrent()
        val card = assertNotNull(viewModel.uiState.value.newSpotCard)
        assertEquals("Herminengasse 11", card.name.text.toString())
        // It goes on Spotlight, so the card says everyone can see it.
        assertTrue(card.isOnSpotlight)

        card.name.setTextAndPlaceCursorAtEnd("Hola")
        viewModel.onAction(MapAction.NewSpot.Create)
        testScheduler.advanceUntilIdle()
        assertEquals("fromStop:${stop.id}:Hola:false", spots.calls.last())
        assertNull(viewModel.uiState.value.newSpotCard)
    }

    @Test
    fun `a stop that can't become a spot opens no spot card`() = runTest(testDispatcher) {
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Hello", GeoPoint(48.85, 2.35)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Spot.FromStop(viewModel.uiState.value.layers.stops.single().id))
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.85, 2.35), 15f))
        testScheduler.runCurrent()
        assertNull(viewModel.uiState.value.newSpotCard)
    }

    @Test
    fun `a long press opens a new spot card, Spot until another kind is picked, and Create adds it`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.LongClick(Coordinates(48.85, 2.35)))
        testScheduler.runCurrent()
        // The pin shows at once; the card once the camera has centered it.
        assertEquals(PlaceCategory.Other, viewModel.uiState.value.layers.selectedPlace?.category)
        assertNull(viewModel.uiState.value.newSpotCard)
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.85, 2.35), 15f))
        testScheduler.runCurrent()
        val card = assertNotNull(viewModel.uiState.value.newSpotCard)
        assertEquals(PlaceCategory.Other, card.category)

        viewModel.onAction(MapAction.NewSpot.PickCategory(PlaceCategory("viewpoint")))
        testScheduler.runCurrent()
        assertEquals(PlaceCategory("viewpoint"), viewModel.uiState.value.newSpotCard?.category)
        assertEquals(PlaceCategory("viewpoint"), viewModel.uiState.value.layers.selectedPlace?.category)

        // Without a name there is nothing to create.
        viewModel.onAction(MapAction.NewSpot.Create)
        testScheduler.runCurrent()
        assertNotNull(viewModel.uiState.value.newSpotCard)

        card.name.setTextAndPlaceCursorAtEnd("Rooftop view")
        viewModel.events.test {
            viewModel.onAction(MapAction.NewSpot.Create)
            testScheduler.advanceUntilIdle()
            // Felt as done, and the plan opens all the way.
            assertEquals(MapEvent.StopAdded, awaitItem())
        }

        assertNull(viewModel.uiState.value.newSpotCard)
        assertNull(viewModel.uiState.value.layers.selectedPlace)
        val stop = (backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.single()
        assertEquals("Rooftop view", stop.name)
        assertEquals(GeoPoint(48.85, 2.35), stop.location)
    }

    @Test
    fun `a touch on the map closes a new spot card without adding a stop`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.LongClick(Coordinates(48.85, 2.35)))
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.85, 2.35), 15f))
        testScheduler.runCurrent()
        assertNotNull(viewModel.uiState.value.newSpotCard)

        viewModel.onAction(MapAction.MapView.ScreenTouch)
        viewModel.onAction(MapAction.MapView.Click(Coordinates(48.86, 2.36)))
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.newSpotCard)
        assertTrue((backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.isEmpty())
    }

    /** The Louvre as my own spot in [state], its card and details open. */
    private fun TestScope.openMySpot(
        state: SpotState,
        isPublic: Boolean = false,
        canPublish: Boolean = true,
        editable: Set<SpotField> = SpotField.entries.toSet(),
        sharedBefore: Boolean = false,
        tripTitle: String? = null,
        myTripCount: Int = 0,
        canLeave: Boolean = false,
    ): MapViewModel {
        places.mySpots["fake-louvre"] = mySpot(state, isPublic, canPublish, editable)
            .copy(sharedBefore = sharedBefore, tripTitle = tripTitle, myTripCount = myTripCount, canLeave = canLeave, canDelete = !canLeave)
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PlaceCard.OpenDetails)
        testScheduler.advanceUntilIdle()
        return viewModel
    }

    private fun mySpot(state: SpotState, isPublic: Boolean = false, canPublish: Boolean = true, editable: Set<SpotField> = SpotField.entries.toSet()) =
        MySpot(state, isPublic, canPublish, editable, hiddenReason = null, appeal = null, daysLeft = null, madeAt = null, tripTitle = null)

    /** The Louvre's details as the server answers a spot change, my spot now in [state]. */
    private fun louvreAnswer(state: SpotState, name: String = "Louvre", isPublic: Boolean = false) = AppResult.Success(
        PlaceDetails("fake-louvre", name, PlaceCategory("museum"), 8, null, null, emptyList(), mySpot = mySpot(state, isPublic)),
    )

    private fun TestScope.editSheet(viewModel: MapViewModel): MapSheet.EditSpot {
        testScheduler.advanceUntilIdle()
        return assertIs<MapSheet.EditSpot>(viewModel.uiState.value.sheet)
    }

    @Test
    fun `Edit spot sends only what changed and goes back to the details`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.PRIVATE)
        viewModel.onAction(MapAction.Spot.Edit("fake-louvre"))
        val sheet = editSheet(viewModel)
        assertTrue(sheet.hasBack)
        assertEquals("Louvre", sheet.form.name.text.toString())
        spots.details = louvreAnswer(SpotState.PRIVATE)

        sheet.form.description.setTextAndPlaceCursorAtEnd("  The glass pyramid  ")
        viewModel.onAction(MapAction.Spot.PickCategory(PlaceCategory("viewpoint")))
        viewModel.onAction(MapAction.Spot.Save)
        testScheduler.advanceUntilIdle()

        assertEquals(SpotEdit(category = PlaceCategory("viewpoint"), description = "The glass pyramid"), spots.lastEdits.single())
        assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet)
        assertIs<UiText.Note>(viewModel.uiState.value.message?.text)
    }

    @Test
    fun `Save with nothing changed sends nothing`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.NEW, isPublic = true)
        viewModel.onAction(MapAction.Spot.Edit("fake-louvre"))
        editSheet(viewModel)

        viewModel.onAction(MapAction.Spot.Save)
        testScheduler.advanceUntilIdle()

        assertTrue(spots.lastEdits.isEmpty())
        assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet)
    }

    @Test
    fun `a rename like a spot nearby shows it without Use this spot and Keep mine saves the name`() = runTest(testDispatcher) {
        val bench = MapPlace("p-bench", "Louvre museum", PlaceCategory("museum"), GeoPoint(48.8607, 2.3377), isPindover = true, hotCount = 2, prominence = 0)
        spots.similar = AppResult.Success(listOf(SimilarSpot(bench, description = null, photoThumbUrls = emptyList(), tripCount = 0)))
        spots.details = AppResult.Error(DataError.Network.Api(409, SpotErrorCodes.SIMILAR_SPOTS_FOUND, "Similar spots nearby."))
        val viewModel = openMySpot(SpotState.PRIVATE)
        viewModel.onAction(MapAction.Spot.Edit("fake-louvre"))
        editSheet(viewModel).form.name.setTextAndPlaceCursorAtEnd("Louvre museum")

        viewModel.onAction(MapAction.Spot.Save)
        testScheduler.advanceUntilIdle()
        val sheet = assertIs<MapSheet.SimilarSpots>(viewModel.uiState.value.sheet)
        assertTrue(sheet.isRename)
        assertTrue(sheet.hasBack)
        assertNotNull(sheet.matches.single().distance)

        // Back keeps what was typed.
        viewModel.onAction(MapAction.Sheet.Back)
        assertEquals("Louvre museum", editSheet(viewModel).form.name.text.toString())
        viewModel.onAction(MapAction.Spot.Save)
        testScheduler.advanceUntilIdle()

        spots.details = louvreAnswer(SpotState.PRIVATE, name = "Louvre museum")
        viewModel.onAction(MapAction.Spot.KeepName)
        testScheduler.advanceUntilIdle()

        assertEquals(SpotEdit(name = "Louvre museum", confirmed = true), spots.lastEdits.last())
        assertEquals("Louvre museum", assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet).card.place.name)
    }

    @Test
    fun `a hot spot keeps its name and kind and only its description changes`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.HOT, isPublic = true, canPublish = false, editable = setOf(SpotField.DESCRIPTION))
        viewModel.onAction(MapAction.Spot.Edit("fake-louvre"))
        val form = editSheet(viewModel).form
        assertFalse(form.canEditName)
        assertTrue(form.isSettled)
        assertEquals(listOf(PlaceCategory("museum")), form.categories)

        viewModel.onAction(MapAction.Spot.PickCategory(PlaceCategory("viewpoint")))
        assertEquals(PlaceCategory("museum"), editSheet(viewModel).form.category)
    }

    @Test
    fun `Delete from Spotlight in my spot's details asks first, saying my trips keep it, then deletes it and closes the card`() = runTest(testDispatcher) {
        // Shahin, 2026-12-17: my stops stay, on a trip spot of mine.
        val viewModel = openMySpot(SpotState.HOT, tripTitle = "Rome", myTripCount = 3)

        viewModel.onAction(MapAction.Spot.Delete("fake-louvre", "Louvre"))
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.DeleteSpot("Louvre", keepsStops = true, isLocked = false), viewModel.uiState.value.dialog)
        viewModel.onAction(MapAction.Spot.DismissDelete)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)
        assertTrue(spots.calls.none { it.startsWith("delete") })

        viewModel.onAction(MapAction.Spot.Delete("fake-louvre", "Louvre"))
        viewModel.onAction(MapAction.Spot.ConfirmDelete)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("delete:fake-louvre"), spots.calls.filter { it.startsWith("delete") })
        assertNull(viewModel.uiState.value.dialog)
        assertFalse(viewModel.uiState.value.sheet is MapSheet.PlaceDetails)
        assertIs<UiText.Note>(viewModel.uiState.value.message?.text)
    }

    @Test
    fun `Delete spot spins until the server answers, then its pin leaves the map at once`() = runTest(testDispatcher) {
        // Shahin, 2026-12-08: the dialog closed at once and the pin stayed after "deleted".
        val viewModel = openMySpot(SpotState.PRIVATE)
        val answer = CompletableDeferred<Unit>().also { spots.deleteGate = it }

        viewModel.onAction(MapAction.Spot.Delete("fake-louvre", "Louvre"))
        viewModel.onAction(MapAction.Spot.ConfirmDelete)
        testScheduler.advanceUntilIdle()
        assertEquals(true, (viewModel.uiState.value.dialog as? MapDialog.DeleteSpot)?.isBusy)
        // Cancel or a tap beside it waits too, and a second Delete sends nothing.
        viewModel.onAction(MapAction.Spot.DismissDelete)
        viewModel.onAction(MapAction.Spot.ConfirmDelete)
        testScheduler.advanceUntilIdle()
        assertIs<MapDialog.DeleteSpot>(viewModel.uiState.value.dialog)
        assertTrue(viewModel.uiState.value.layers.placePins.any { it.place.id == "fake-louvre" })

        answer.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(1, spots.calls.count { it.startsWith("delete") })
        assertNull(viewModel.uiState.value.dialog)
        assertTrue(viewModel.uiState.value.layers.placePins.none { it.place.id == "fake-louvre" })
    }

    @Test
    fun `deleting my spot Around is around closes Around`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.PRIVATE)
        val louvre = viewModel.pin("Louvre")
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.aroundRing)
        // Its card again (Around stays), and Delete spot from its details.
        viewModel.onAction(MapAction.MapView.PlacePinClick(louvre))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PlaceCard.OpenDetails)
        testScheduler.advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.aroundRing)

        viewModel.onAction(MapAction.Spot.Delete("fake-louvre", "Louvre"))
        viewModel.onAction(MapAction.Spot.ConfirmDelete)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("delete:fake-louvre"), spots.calls.filter { it.startsWith("delete") })
        assertNull(viewModel.uiState.value.aroundRing)
    }

    @Test
    fun `Delete from Spotlight in my stop's details keeps the stop and its sheet open`() = runTest(testDispatcher) {
        // Shahin, 2026-12-17: my stop stays, on my trip spot, so nothing closes.
        places.mySpots["fake-louvre"] = mySpot(SpotState.HOT, isPublic = true, canPublish = false).copy(myTripCount = 1)
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Louvre", LOUVRE, placeId = "fake-louvre"))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val stop = viewModel.uiState.value.layers.stops.single()
        viewModel.onAction(MapAction.MapView.MarkerClick(stop))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.StopCard.OpenDetails)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Spot.Delete("fake-louvre", "Louvre"))
        viewModel.onAction(MapAction.Spot.ConfirmDelete)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("delete:fake-louvre"), spots.calls.filter { it.startsWith("delete") })
        assertEquals(stop.id, assertIs<MapSheet.StopDetails>(viewModel.uiState.value.sheet).card.stop.id)
        assertEquals(stop.id, viewModel.uiState.value.stopCard?.stop?.id)
    }

    @Test
    fun `Delete from Spotlight says a spot out of Spotlight can't go back on it`() = runTest(testDispatcher) {
        // Shahin, 2026-12-17: the trip spot left from an out or hidden spot is locked.
        val viewModel = openMySpot(SpotState.OUT, tripTitle = "Rome", myTripCount = 1)
        viewModel.onAction(MapAction.Spot.Delete("fake-louvre", "Louvre"))
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.DeleteSpot("Louvre", keepsStops = true, isLocked = true), viewModel.uiState.value.dialog)
    }

    @Test
    fun `Delete from Spotlight says nothing about my trips when none has a stop on it`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.HIDDEN)
        viewModel.onAction(MapAction.Spot.Delete("fake-louvre", "Louvre"))
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.DeleteSpot("Louvre", keepsStops = false, isLocked = true), viewModel.uiState.value.dialog)
    }

    @Test
    fun `a new name for my spot on Spotlight asks first and Save sends it`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.NEW, isPublic = true, canPublish = false)
        viewModel.onAction(MapAction.Spot.Edit("fake-louvre"))
        editSheet(viewModel).form.name.setTextAndPlaceCursorAtEnd("Louvre Pyramid")

        viewModel.onAction(MapAction.Spot.Save)
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.SaveSpotChanges, viewModel.uiState.value.dialog)
        assertTrue(spots.lastEdits.isEmpty())
        viewModel.onAction(MapAction.Spot.DismissSave)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)
        assertIs<MapSheet.EditSpot>(viewModel.uiState.value.sheet)

        spots.details = louvreAnswer(SpotState.NEW, name = "Louvre Pyramid", isPublic = true)
        viewModel.onAction(MapAction.Spot.Save)
        viewModel.onAction(MapAction.Spot.ConfirmSave)
        testScheduler.advanceUntilIdle()

        assertEquals(SpotEdit(name = "Louvre Pyramid"), spots.lastEdits.single())
        assertNull(viewModel.uiState.value.dialog)
        assertEquals("Louvre Pyramid", assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet).card.place.name)
    }

    @Test
    fun `a new description for my spot on Spotlight saves without asking`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.NEW, isPublic = true, canPublish = false)
        viewModel.onAction(MapAction.Spot.Edit("fake-louvre"))
        editSheet(viewModel).form.description.setTextAndPlaceCursorAtEnd("The glass pyramid")
        spots.details = louvreAnswer(SpotState.NEW, isPublic = true)

        viewModel.onAction(MapAction.Spot.Save)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.dialog)
        assertEquals(SpotEdit(description = "The glass pyramid"), spots.lastEdits.single())
    }

    @Test
    fun `Put on Spotlight in a private trip says the trip stays private`() = runTest(testDispatcher) {
        // Shahin, 2026-12-17.
        backend.seed(trip.copy(trip = trip.trip.copy(visibility = TripVisibility.PRIVATE)))
        val viewModel = openMySpot(SpotState.PRIVATE)

        viewModel.onAction(MapAction.Spot.PutOnSpotlight("fake-louvre", "Louvre"))
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.PutOnSpotlight("Louvre", days = 14, isPrivateTrip = true), viewModel.uiState.value.dialog)
    }

    @Test
    fun `Put on Spotlight on my trip spot asks first and then puts it on`() = runTest(testDispatcher) {
        backend.seed(trip.copy(trip = trip.trip.copy(visibility = TripVisibility.PUBLIC)))
        val viewModel = openMySpot(SpotState.PRIVATE)

        viewModel.onAction(MapAction.Spot.PutOnSpotlight("fake-louvre", "Louvre"))
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.PutOnSpotlight("Louvre", days = 14), viewModel.uiState.value.dialog)
        viewModel.onAction(MapAction.Spot.DismissPutOnSpotlight)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)
        assertTrue(spots.calls.none { it.startsWith("publish") })

        spots.details = louvreAnswer(SpotState.NEW, isPublic = true)
        viewModel.onAction(MapAction.Spot.PutOnSpotlight("fake-louvre", "Louvre"))
        viewModel.onAction(MapAction.Spot.ConfirmPutOnSpotlight)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("publish:fake-louvre:false"), spots.calls.filter { it.startsWith("publish") })
        assertNull(viewModel.uiState.value.dialog)
        assertEquals(SpotState.NEW, assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet).card.details?.mySpot?.state)
        assertIs<UiText.Note>(viewModel.uiState.value.message?.text)
    }

    @Test
    fun `Put on Spotlight during the share cooldown leaves my spot in the trip and says to wait`() = runTest(testDispatcher) {
        spots.details = AppResult.Error(DataError.Network.Api(429, SpotErrorCodes.SPOT_MAP_COOLDOWN, "Try again later."))
        val viewModel = openMySpot(SpotState.PRIVATE)

        viewModel.onAction(MapAction.Spot.PutOnSpotlight("fake-louvre", "Louvre"))
        viewModel.onAction(MapAction.Spot.ConfirmPutOnSpotlight)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.dialog)
        assertEquals(SpotState.PRIVATE, assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet).card.details?.mySpot?.state)
        assertIs<UiText.Note>(viewModel.uiState.value.message?.text)
    }

    @Test
    fun `Put on Spotlight with a similar spot nearby lists it and Keep mine puts it on past the check`() = runTest(testDispatcher) {
        val bench = MapPlace("p-bench", "Louvre museum", PlaceCategory("museum"), GeoPoint(48.8607, 2.3377), isPindover = true, hotCount = 2, prominence = 0)
        spots.similar = AppResult.Success(listOf(SimilarSpot(bench, description = null, photoThumbUrls = emptyList(), tripCount = 0)))
        spots.details = AppResult.Error(DataError.Network.Api(409, SpotErrorCodes.SIMILAR_SPOTS_FOUND, "Similar spots nearby."))
        val viewModel = openMySpot(SpotState.PRIVATE)

        viewModel.onAction(MapAction.Spot.PutOnSpotlight("fake-louvre", "Louvre"))
        viewModel.onAction(MapAction.Spot.ConfirmPutOnSpotlight)
        testScheduler.advanceUntilIdle()
        val sheet = assertIs<MapSheet.SimilarSpots>(viewModel.uiState.value.sheet)
        assertTrue(sheet.isRename)
        assertNotNull(sheet.matches.single().distance)

        spots.details = louvreAnswer(SpotState.NEW, isPublic = true)
        viewModel.onAction(MapAction.Spot.KeepName)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("publish:fake-louvre:false", "publish:fake-louvre:true"), spots.calls.filter { it.startsWith("publish") })
        assertEquals(SpotState.NEW, assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet).card.details?.mySpot?.state)
    }

    @Test
    fun `a spot out of Spotlight can't be put on it again`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.OUT, canPublish = false)

        viewModel.onAction(MapAction.Spot.PutOnSpotlight("fake-louvre", "Louvre"))
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.dialog)
        assertTrue(spots.calls.none { it.startsWith("publish") })
    }

    @Test
    fun `my spot others added to has Leave instead of Delete and leaving asks first`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.HOT, isPublic = true, canPublish = false, canLeave = true)

        viewModel.onAction(MapAction.Spot.Delete("fake-louvre", "Louvre"))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)

        viewModel.onAction(MapAction.Spot.Leave("fake-louvre", "Louvre"))
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.LeaveSpot("Louvre"), viewModel.uiState.value.dialog)
        assertTrue(spots.calls.none { it.startsWith("leave") })

        viewModel.onAction(MapAction.Spot.ConfirmLeave)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("leave:fake-louvre"), spots.calls.filter { it.startsWith("leave") })
        assertNull(viewModel.uiState.value.dialog)
        assertIs<UiText.Note>(viewModel.uiState.value.message?.text)
    }

    @Test
    fun `a spot's Comments row opens its own comments over the details`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.NEW, isPublic = true, canPublish = false)

        viewModel.onAction(MapAction.Spot.OpenComments("fake-louvre", "Louvre"))
        testScheduler.advanceUntilIdle()

        assertEquals(MapSheet.SpotComments("fake-louvre", "Louvre", hasBack = true), viewModel.uiState.value.sheet)
    }

    @Test
    fun `a hidden spot has no Edit spot`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.HIDDEN, canPublish = false, editable = emptySet())
        viewModel.onAction(MapAction.Spot.Edit("fake-louvre"))
        testScheduler.advanceUntilIdle()
        assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet)
    }

    @Test
    fun `my spot changing on another device reloads its open details`() = runTest(testDispatcher) {
        val viewModel = openMySpot(SpotState.NEW, isPublic = true)
        places.mySpots["fake-louvre"] = mySpot(SpotState.HOT, isPublic = true)

        spots.changesFlow.emit("fake-louvre")
        testScheduler.advanceUntilIdle()

        assertEquals(SpotState.HOT, assertIs<MapSheet.PlaceDetails>(viewModel.uiState.value.sheet).card.details?.mySpot?.state)
    }

    /** A long press with the camera at rest: the new spot card, named [name]. */
    private fun TestScope.newSpotCard(viewModel: MapViewModel, name: String): NewSpotCardState {
        viewModel.onAction(MapAction.MapView.LongClick(Coordinates(48.85, 2.35)))
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.85, 2.35), 15f))
        testScheduler.runCurrent()
        return assertNotNull(viewModel.uiState.value.newSpotCard).also { it.name.setTextAndPlaceCursorAtEnd(name) }
    }

    @Test
    fun `spots nearby open the check sheet, and Use this spot adds a stop on that one instead with the picked photo`() = runTest(testDispatcher) {
        val bench = MapPlace("p-bench", "Sunset bench", PlaceCategory("viewpoint"), GeoPoint(48.8501, 2.3501), isPindover = true, hotCount = 7, prominence = 0)
        spots.similar = AppResult.Success(listOf(SimilarSpot(bench, description = null, photoThumbUrls = emptyList(), tripCount = 2)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        newSpotCard(viewModel, "Bench")
        val photo = PickedImage { byteArrayOf(1) }
        viewModel.onAction(MapAction.NewSpot.SetPhoto(photo))

        viewModel.onAction(MapAction.NewSpot.Create)
        testScheduler.advanceUntilIdle()

        val sheet = assertIs<MapSheet.SimilarSpots>(viewModel.uiState.value.sheet)
        assertEquals("p-bench", sheet.matches.single().spot.place.id)
        // About 13 m from the long press.
        assertNotNull(sheet.matches.single().distance)
        assertEquals(listOf("similar:Bench"), spots.calls)
        assertTrue((backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.isEmpty())

        viewModel.onAction(MapAction.NewSpot.UseSimilar(sheet.matches.single().spot))
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.sheet)
        assertNull(viewModel.uiState.value.newSpotCard)
        val added = assertNotNull(backend.lastNewMarker)
        assertEquals("p-bench", added.placeId)
        assertEquals(photo, added.photo)
    }

    @Test
    fun `Use this spot on a place that's already a stop of the open day opens that stop instead of adding it again`() = runTest(testDispatcher) {
        val bench = MapPlace("p-bench", "Sunset bench", PlaceCategory("viewpoint"), GeoPoint(48.8501, 2.3501), isPindover = true, hotCount = 7, prominence = 0)
        val stop = backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker(bench.name, bench.location, placeId = bench.id))
        spots.similar = AppResult.Success(listOf(SimilarSpot(bench, description = null, photoThumbUrls = emptyList(), tripCount = 1)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        newSpotCard(viewModel, "Bench")
        viewModel.onAction(MapAction.NewSpot.Create)
        testScheduler.advanceUntilIdle()
        val sheet = assertIs<MapSheet.SimilarSpots>(viewModel.uiState.value.sheet)

        viewModel.onAction(MapAction.NewSpot.UseSimilar(sheet.matches.single().spot))
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.sheet)
        assertNull(viewModel.uiState.value.newSpotCard)
        assertEquals(listOf(stop.id), (backend.refreshTrip(trip.trip.id) as AppResult.Success).data.days[0].markers.map { it.id })
        assertEquals(stop.id, viewModel.uiState.value.stopsCard?.selectedStopId)
    }

    @Test
    fun `Mine is new adds the new spot past the check as a trip spot`() = runTest(testDispatcher) {
        // A stop's new place stays in the trip (Two worlds, 2026-12-13): it goes on Spotlight only with Put on Spotlight.
        val bench = MapPlace("p-bench", "Sunset bench", PlaceCategory("viewpoint"), GeoPoint(48.8501, 2.3501), isPindover = true, hotCount = 7, prominence = 0)
        spots.similar = AppResult.Success(listOf(SimilarSpot(bench, description = null, photoThumbUrls = emptyList(), tripCount = 0, isMine = true)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val card = newSpotCard(viewModel, "Bench")
        card.description.setTextAndPlaceCursorAtEnd("  Under the chestnut  ")
        viewModel.onAction(MapAction.NewSpot.Create)
        testScheduler.advanceUntilIdle()
        assertIs<MapSheet.SimilarSpots>(viewModel.uiState.value.sheet)

        viewModel.onAction(MapAction.NewSpot.MineIsNew)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.sheet)
        val added = assertNotNull(backend.lastNewMarker)
        assertNull(added.placeId)
        assertEquals("Under the chestnut", added.description)
        assertFalse(spots.calls.any { it.startsWith("create") || it.startsWith("publish") })
    }

    @Test
    fun `a failed check keeps the card with everything typed`() = runTest(testDispatcher) {
        spots.similar = AppResult.Error(DataError.Network.NoInternet)
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        newSpotCard(viewModel, "Bench")

        viewModel.onAction(MapAction.NewSpot.Create)
        testScheduler.advanceUntilIdle()

        val card = assertNotNull(viewModel.uiState.value.newSpotCard)
        assertEquals("Bench", card.name.text.toString())
        assertFalse(card.isChecking)
        assertNotNull(viewModel.uiState.value.message)
        assertNull(backend.lastNewMarker)
    }

    @Test
    fun `In N other trips opens the spot's trips without this one, and Report spot reports the place`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.PlaceCard.OpenTrips("p-bench", count = 4))
        testScheduler.runCurrent()
        // The sheet leaves the trip on screen out: "In 4 other trips".
        assertEquals(MapSheet.SpotTrips("p-bench", 4, tripId = trip.trip.id), viewModel.uiState.value.sheet)

        viewModel.onAction(MapAction.Sheet.CloseAll)
        viewModel.onAction(MapAction.PlaceCard.Report("p-bench"))
        testScheduler.runCurrent()
        assertEquals(ReportTarget.Place, assertIs<MapDialog.Report>(viewModel.uiState.value.dialog).target)
    }

    private companion object {
        val PARIS_CENTER = GeoBounds(48.84, 2.28, 48.87, 2.35)
        /** A private spot of mine in Paris, only on my map with "My spots" on. */
        val MY_BENCH = MapPlace("my-bench", "Benchie", PlaceCategory("viewpoint"), GeoPoint(48.86, 2.30), isPindover = true, hotCount = 0, prominence = 0)
        /** Where the fake's Louvre is. */
        val LOUVRE = GeoPoint(48.8606, 2.3376)
        val VIENNA = TransitArea("vienna", "Vienna", south = 48.11, west = 16.18, north = 48.33, east = 16.58)
        val TRIP_PHOTO = PlaceImage("ph1", PlaceImageSource.Trip, "https://r2/ph1/thumb", "https://r2/ph1/display", 1600, 1200, credit = null)
        val COMMONS_IMAGE = PlaceImage(
            id = "pi1",
            source = PlaceImageSource.Commons,
            thumbUrl = "https://r2/pi1/thumb",
            displayUrl = "https://r2/pi1/display",
            width = 1280,
            height = 960,
            credit = ImageCredit("Jane Doe", null, "CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0", "https://commons.wikimedia.org/wiki/File:Louvre.jpg"),
        )
    }

    private suspend fun addStops(vararg points: GeoPoint) = points.forEachIndexed { index, point ->
        backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop ${index + 1}", point))
    }

    @Test
    fun `public transport outside a covered city is picked anyway, with a note and the hand-off to Google Maps`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        // No covered city: the server has public transport switched off.
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.stopsCard?.route?.transitHandOff)

        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()
        val state = viewModel.uiState.value
        val route = assertNotNull(state.stopsCard?.route)
        assertEquals(TravelMode.Transit, route.mode)
        assertEquals(TransitNote.NotHere, route.transitNote)
        // Two stops: Google Maps opens at once with the day's one leg.
        assertEquals(
            TransitHandOff.Open(TransitDirections(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))),
            route.transitHandOff,
        )
        assertNull(route.durationSeconds)
        // No walking route passed off as public transport: the day keeps its own lines.
        state.assertStopPath()
        assertNull(route.leaveAt)
        assertNull(viewModel.uiState.value.message)
        assertTrue(routes.transitTimes.isEmpty())

        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Cycling))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.stopsCard?.route?.transitNote)
    }

    @Test
    fun `a longer day without public transport hands each leg over to Google Maps in a sheet`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655), GeoPoint(48.1915, 16.3809))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()
        assertEquals(TransitHandOff.Legs, viewModel.uiState.value.stopsCard?.route?.transitHandOff)

        viewModel.onAction(MapAction.Plan.OpenTransitHandOff)
        testScheduler.advanceUntilIdle()
        val sheet = assertIs<MapSheet.TransitHandOff>(viewModel.uiState.value.sheet)
        assertEquals(2, sheet.legs.size)
        assertEquals(
            TransitDirections(GeoPoint(48.2104, 16.3655), GeoPoint(48.1915, 16.3809)),
            sheet.legs[1].directions,
        )
        assertEquals(listOf(1, 2), sheet.legs.map { it.from.icon?.stopNumber })

        // Another way of travelling: the hand-off goes with public transport.
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Walking))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.sheet)
        assertNull(viewModel.uiState.value.stopsCard?.route?.transitHandOff)
    }

    @Test
    fun `a day by public transport with some legs missing keeps the legs found and shows the note and the hand-off`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655), GeoPoint(48.1915, 16.3809))
        val viewModel = viewModel(config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        routes.isEstimated = true
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        val route = assertNotNull(state.stopsCard?.route)
        assertEquals(TransitNote.SomeMissing, route.transitNote)
        assertEquals(TransitHandOff.Legs, route.transitHandOff)
        assertEquals(false, route.isEstimated)
        // The legs found are drawn as the route, not the day's own lines between the stops.
        assertNotEquals(stopPathShape(state.stopPositions), state.layers.line)
        assertNull(state.message)
    }

    @Test
    fun `a day by public transport with one stop outside a covered city still asks for the covered legs`() = runTest(testDispatcher) {
        // The last stop is near Mödling, south of Vienna: the first two legs still ride, the last one walks.
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655), GeoPoint(48.1915, 16.3809), GeoPoint(48.0741, 16.29))
        val viewModel = viewModel(config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        routes.isEstimated = true
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()

        val route = assertNotNull(viewModel.uiState.value.stopsCard?.route)
        assertTrue(routes.transitTimes.isNotEmpty())
        assertEquals(TransitNote.SomeMissing, route.transitNote)
        assertEquals(TransitHandOff.Legs, route.transitHandOff)
    }

    @Test
    fun `public transport not working right now is a note with the hand-off, not a failed route`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel(config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        routes.error = DataError.Network.Api(503, RouteErrorCodes.ROUTING_UNAVAILABLE, "Routes aren't available")
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        val card = assertNotNull(state.stopsCard)
        assertEquals(TransitNote.Unavailable, card.route?.transitNote)
        assertIs<TransitHandOff.Open>(card.route?.transitHandOff)
        assertFalse(card.isRouteFailed)
        assertEquals(false, card.route?.isEstimated)
        assertNull(state.message)
    }

    @Test
    fun `the OpenStreetMap credit shows unless the server leaves OpenStreetMap places out`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isOsmCreditShown)

        val withoutOsm = viewModel(config = AppConfig(osmPinsEnabled = false))
        testScheduler.advanceUntilIdle()
        assertFalse(withoutOsm.uiState.value.isOsmCreditShown)
    }

    @Test
    fun `picking kinds along a public transport route keeps the time it was asked for`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        routes.alongTheWayCounts = listOf(CategoryCount(PlaceCategory("cafe"), 2))
        val viewModel = viewModel(config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()
        val asked = assertNotNull(routes.transitTimes.single())

        viewModel.onAction(MapAction.Plan.ToggleAlongCategory(PlaceCategory("cafe")))
        testScheduler.advanceUntilIdle()

        assertEquals(setOf(PlaceCategory("cafe")), routes.categoryRequests.last())
        assertEquals(listOf<TransitTime?>(asked, asked), routes.transitTimes)
    }

    @Test
    fun `public transport leaves now on a day not ahead, then at the time picked, its rides drawn in their lines' colours`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655), GeoPoint(48.2166, 16.3958))
        val viewModel = viewModel(config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        val before = Clock.System.now()
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()

        // The trip's days are in 2024: it leaves now.
        val now = assertNotNull(routes.transitTimes.single())
        assertTrue(now.at in before..Clock.System.now())
        val state = viewModel.uiState.value
        val route = assertNotNull(state.stopsCard?.route)
        assertEquals(TravelMode.Transit, route.mode)
        assertEquals(clockTime(now.at), route.leaveAt?.time)
        assertEquals(false, route.leaveAt?.isArriveBy)
        // The fake rides one red line from stop to stop.
        assertEquals(2, route.transitLegs.count { it is TransitChip.Ride })
        val parts = assertNotNull(state.layers.line).parts
        assertEquals(2, parts.size)
        assertTrue(parts.all { it.color == Color(0xFFE3000F) && !it.isDotted })

        viewModel.onAction(MapAction.Plan.OpenTransitSteps)
        testScheduler.advanceUntilIdle()
        val steps = assertIs<MapSheet.TransitSteps>(viewModel.uiState.value.sheet)
        // A timeline: the first stop gets on the red line, the second (a day's stop on the way) gets on again, the third ends it.
        assertEquals(listOf(TransitMark.Line(0xFFE3000F), TransitMark.Stop, TransitMark.End), steps.rows.map { it.mark })
        assertEquals(listOf(TransitPath.Ride(0xFFE3000F), TransitPath.Ride(0xFFE3000F), null), steps.rows.map { it.path })
        assertEquals(listOf("Stop 1", "Stop 2", "Stop 3"), steps.rows.map { (it.place as UiText.Server).text })
        // Each stop's circle has its number badge, as on its pin.
        assertEquals(listOf(1, 2, 3), steps.rows.map { it.icon?.stopNumber })
        assertEquals(2, steps.rows.count { it.ride?.line?.name == "U1" })
        assertTrue(steps.hasBack)
        viewModel.onAction(MapAction.Sheet.Back)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.sheet)

        viewModel.onAction(MapAction.Plan.OpenLeaveAt)
        testScheduler.advanceUntilIdle()
        // A day's route only leaves at a time.
        assertEquals(false, assertIs<MapDialog.LeaveAt>(viewModel.uiState.value.dialog).canArriveBy)
        viewModel.onAction(MapAction.Dialog.PickTransitTime(9, 30, isArriveBy = true))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.dialog)
        val picked = assertNotNull(routes.transitTimes.last())
        val local = picked.at.toLocalDateTime(TimeZoneContext.System.currentTimeZone())
        assertEquals(LocalTime(9, 30), local.time)
        assertEquals(Clock.System.todayIn(TimeZoneContext.System.currentTimeZone()), local.date)
        assertFalse(picked.isArriveBy)
        assertEquals("09:30", viewModel.uiState.value.stopsCard?.route?.leaveAt?.time)

        // Public transport has no times between every two stops: the best order walks.
        viewModel.onAction(MapAction.Plan.FindBestOrder)
        testScheduler.advanceUntilIdle()
        assertEquals(TravelMode.Walking, routes.bestOrderModes.single())
    }

    @Test
    fun `public transport leaves on the open day when it's ahead, at the clock's time now`() = runTest(testDispatcher) {
        val later = (backend.createTrip(NewTrip("Later", LocalDate(2099, 6, 1), LocalDate(2099, 6, 2))) as AppResult.Success).data
        backend.addMarker(later.trip.id, later.days[0].id, NewMarker("Opera", GeoPoint(48.2030, 16.3690)))
        backend.addMarker(later.trip.id, later.days[0].id, NewMarker("Prater", GeoPoint(48.2166, 16.3958)))
        val viewModel = viewModel(tripId = later.trip.id, config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()

        val zone = TimeZoneContext.System.currentTimeZone()
        val at = assertNotNull(routes.transitTimes.single()).at.toLocalDateTime(zone)
        assertEquals(LocalDate(2099, 6, 1), at.date)
        val now = Clock.System.now().toLocalDateTime(zone).time
        assertTrue(abs(now.toSecondOfDay() - at.time.toSecondOfDay()) < 60)
    }

    @Test
    fun `the server saying public transport doesn't go there is the same note in the card, without a time`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel(config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        routes.error = DataError.Network.Api(422, RouteErrorCodes.TRANSIT_NO_COVERAGE, "Not here")
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        val card = assertNotNull(state.stopsCard)
        assertEquals(TransitNote.NotHere, card.route?.transitNote)
        assertNull(card.route?.leaveAt)
        assertFalse(card.isRouteFailed)
        assertNull(state.message)
    }

    @Test
    fun `covered cities arriving after the map opened ask for the public transport route again`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        mapViews.views[trip.trip.id] = TripMapView(trip.days[0].id, isRouteShown = true, TravelMode.Transit)
        val config = FakeAppConfigRepository()
        val viewModel = viewModel(configRepository = config)
        testScheduler.advanceUntilIdle()
        assertEquals(TransitNote.NotHere, viewModel.uiState.value.stopsCard?.route?.transitNote)
        assertTrue(routes.transitTimes.isEmpty())

        config.config.value = AppConfig(transitAreas = listOf(VIENNA))
        testScheduler.advanceUntilIdle()
        assertEquals(1, routes.transitTimes.size)
        val route = assertNotNull(viewModel.uiState.value.stopsCard?.route)
        assertNull(route.transitNote)
        assertTrue(route.transitLegs.isNotEmpty())
    }

    /** Go here from [from] to [to] by public transport, with only Vienna covered. */
    private fun TestScope.goByTransit(from: Coordinates, to: GeoPoint): MapViewModel {
        val viewModel = viewModel(config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        val place = MapPlace("g", "Uhrturm", PlaceCategory("attraction"), to, isPindover = false, hotCount = 0, prominence = 80)
        fakeLocationRepository.locationResult = from.asSuccess()
        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(place))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PinRoute.GoHere)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.pointRouteCard?.route?.transitHandOff)

        routes.isEstimated = true
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()
        return viewModel
    }

    @Test
    fun `public transport from A to B with both ends outside a covered city hands over to Google Maps`() = runTest(testDispatcher) {
        // Linz to Graz.
        val viewModel = goByTransit(Coordinates(48.3064, 14.2858), GeoPoint(47.0737, 15.4373))
        val route = assertNotNull(viewModel.uiState.value.pointRouteCard?.route)

        assertEquals(TransitNote.NotHere, route.transitNote)
        assertEquals(TravelMode.Transit, route.mode)
        assertEquals(
            TransitHandOff.Open(TransitDirections(GeoPoint(48.3064, 14.2858), GeoPoint(47.0737, 15.4373))),
            route.transitHandOff,
        )
        assertTrue(routes.transitTimes.isEmpty())
    }

    @Test
    fun `public transport from A to B with one end outside a covered city rides as far as it can, with the hand-off`() = runTest(testDispatcher) {
        // Vienna to Graz.
        val viewModel = goByTransit(Coordinates(48.2, 16.37), GeoPoint(47.0737, 15.4373))
        val route = assertNotNull(viewModel.uiState.value.pointRouteCard?.route)

        assertEquals(1, routes.transitTimes.size)
        assertEquals(TransitNote.SomeMissing, route.transitNote)
        assertTrue(route.transitLegs.isNotEmpty())
        assertEquals(
            TransitHandOff.Open(TransitDirections(GeoPoint(48.2, 16.37), GeoPoint(47.0737, 15.4373))),
            route.transitHandOff,
        )

        // Walking and back shows the route already found, its note included.
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Walking))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()
        assertEquals(1, routes.transitTimes.size)
        assertEquals(TransitNote.SomeMissing, viewModel.uiState.value.pointRouteCard?.route?.transitNote)
    }

    @Test
    fun `public transport from A to B can arrive by the time picked`() = runTest(testDispatcher) {
        val viewModel = viewModel(config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        val oper = MapPlace("a", "Oper", PlaceCategory("attraction"), GeoPoint(48.2031, 16.3691), isPindover = false, hotCount = 0, prominence = 80)
        fakeLocationRepository.locationResult = Coordinates(48.2000, 16.3700).asSuccess()
        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(oper))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PinRoute.GoHere)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()
        assertEquals(false, routes.transitTimes.single()?.isArriveBy)
        // The Oper keeps its own pin, in the route's halo as where the route ends.
        val layers = viewModel.uiState.value.layers
        assertEquals(listOf(oper.location), layers.routeEnds.map { it.position })
        assertTrue(layers.placePins.single { it.place.id == oper.id }.isKept)
        assertNull(layers.selectedPlace)
        // The fake's ride has its badge and rings on the line.
        assertEquals(listOf("U1"), assertNotNull(layers.line).marks.filterIsInstance<LineMark.Badge>().map { it.name })

        viewModel.onAction(MapAction.Plan.OpenLeaveAt)
        testScheduler.advanceUntilIdle()
        assertEquals(true, assertIs<MapDialog.LeaveAt>(viewModel.uiState.value.dialog).canArriveBy)
        viewModel.onAction(MapAction.Dialog.PickTransitTime(18, 0, isArriveBy = true))
        testScheduler.advanceUntilIdle()

        val picked = assertNotNull(routes.transitTimes.last())
        assertTrue(picked.isArriveBy)
        assertEquals(LocalTime(18, 0), picked.at.toLocalDateTime(TimeZoneContext.System.currentTimeZone()).time)
        assertEquals(LeaveAtState("18:00", isArriveBy = true), viewModel.uiState.value.pointRouteCard?.route?.leaveAt)
    }

    @Test
    fun `the fit button frames a route from A to B while it shows, else the open day`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val from = MapPlace("a", "Oper", PlaceCategory("attraction"), GeoPoint(48.2031, 16.3691), isPindover = false, hotCount = 0, prominence = 80)
        val to = MapPlace("b", "Prater", PlaceCategory("park"), GeoPoint(48.2166, 16.3958), isPindover = false, hotCount = 0, prominence = 80)
        viewModel.onAction(MapAction.MapView.PlacePinClick(from))
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(to))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        val route = CameraCommand.fit(listOf(Coordinates(48.2031, 16.3691), Coordinates(48.2166, 16.3958)))

        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.MapView.UserMove)
            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            assertEquals(route, expectMostRecentItem())

            viewModel.onAction(MapAction.Plan.ClosePointRoute)
            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            assertEquals(CameraCommand.fit(listOf(Coordinates(48.2085, 16.3731), Coordinates(48.2104, 16.3655))), expectMostRecentItem())
        }
    }

    @Test
    fun `public transport routes are kept, so swapping back or switching modes back asks nothing new`() = runTest(testDispatcher) {
        val viewModel = viewModel(config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        val from = MapPlace("a", "Oper", PlaceCategory("attraction"), GeoPoint(48.2031, 16.3691), isPindover = false, hotCount = 0, prominence = 80)
        val to = MapPlace("b", "Prater", PlaceCategory("park"), GeoPoint(48.2166, 16.3958), isPindover = false, hotCount = 0, prominence = 80)
        viewModel.onAction(MapAction.MapView.PlacePinClick(from))
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(to))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()
        assertEquals(1, routes.transitTimes.size)

        // The other way round is a new ask; back again, and to walking and back, is the route already found.
        viewModel.onAction(MapAction.PinRoute.Swap)
        testScheduler.advanceUntilIdle()
        assertEquals(2, routes.transitTimes.size)
        viewModel.onAction(MapAction.PinRoute.Swap)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Walking))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()
        assertEquals(2, routes.transitTimes.size)
        assertEquals(TravelMode.Transit, viewModel.uiState.value.pointRouteCard?.route?.mode)
        assertEquals(RouteBarState(UiText.Server("Oper"), UiText.Server("Prater"), TravelMode.Transit), viewModel.uiState.value.routeBar)

        // A time picked is the person's new ask.
        viewModel.onAction(MapAction.Plan.OpenLeaveAt)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Dialog.PickTransitTime(18, 0, isArriveBy = false))
        testScheduler.advanceUntilIdle()
        assertEquals(3, routes.transitTimes.size)
    }

    @Test
    fun `no public transport connection at the time asked is a note in the card, not a banner`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel(config = AppConfig(transitAreas = listOf(VIENNA)))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        routes.error = DataError.Network.Api(422, RouteErrorCodes.TRANSIT_NO_CONNECTION, "No connection")
        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Transit))
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        val card = assertNotNull(state.stopsCard)
        assertEquals(TransitNote.NoConnection, card.route?.transitNote)
        // The last fallback: Google Maps (Shahin, 2026-12-15).
        assertIs<TransitHandOff.Open>(card.route?.transitHandOff)
        // Another time may have one: the time stays to pick.
        assertNotNull(card.route?.leaveAt)
        assertFalse(card.isRouteFailed)
        assertNull(state.message)
    }

    @Test
    fun `the route button draws the day's route, asked for again when the stops or the mode change`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        // Without the route, direction lines join the stops, with no routing call.
        viewModel.uiState.value.assertStopPath()
        assertTrue(routes.dayRoutes.isEmpty())

        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        val state = viewModel.uiState.value
        state.assertRoute(state.stopPositions)
        val card = assertNotNull(state.stopsCard)
        assertNotNull(card.route?.durationSeconds)
        assertEquals(state.layers.stops[1].id, card.legLabels.keys.single())
        assertEquals(1, routes.dayRoutes.size)

        // Unrelated changes don't ask again.
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.2, 16.37), 14f))
        testScheduler.advanceUntilIdle()
        assertEquals(1, routes.dayRoutes.size)

        viewModel.onAction(MapAction.MapView.Click(Coordinates(48.215, 16.36)))
        testScheduler.advanceUntilIdle()
        assertEquals(3, routes.dayRoutes.last().first.size)

        viewModel.onAction(MapAction.Plan.SelectTravelMode(TravelMode.Cycling))
        testScheduler.advanceUntilIdle()
        assertEquals(TravelMode.Cycling, routes.dayRoutes.last().second)
        assertEquals(3, routes.dayRoutes.size)
        viewModel.uiState.value.assertRoute(viewModel.uiState.value.stopPositions, TravelMode.Cycling)

        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        viewModel.uiState.value.assertStopPath()
        assertEquals(3, viewModel.uiState.value.layers.stops.size)
        assertEquals(3, routes.dayRoutes.size)
    }

    @Test
    fun `a failed route turns the Route button into Retry, which asks again and keeps the route on`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        routes.error = DataError.Network.Api(503, RouteErrorCodes.ROUTING_UNAVAILABLE, "Routes aren't available")
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.stopsCard?.isRouteFailed)
        val asked = routes.dayRoutes.size

        routes.error = null
        viewModel.onAction(MapAction.Plan.RetryRoute)
        testScheduler.advanceUntilIdle()

        val card = assertNotNull(viewModel.uiState.value.stopsCard)
        assertEquals(asked + 1, routes.dayRoutes.size)
        assertEquals(true, card.isRouteOn)
        assertEquals(false, card.isRouteFailed)
        assertEquals(false, card.route?.isEstimated)
    }

    @Test
    fun `without routing the day keeps its own lines between the stops, never straight lines`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        routes.error = DataError.Network.Api(503, RouteErrorCodes.ROUTING_UNAVAILABLE, "Routes aren't available")
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        state.assertStopPath()
        val route = assertNotNull(state.stopsCard?.route)
        assertTrue(route.isEstimated)
        assertNull(route.durationSeconds)
        // The route's own note says so.
        assertNull(state.message)
    }

    @Test
    fun `places along the way get pins of their own color`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val cafe = MapPlace("cafe", "Café Central", PlaceCategory("cafe"), GeoPoint(48.2101, 16.3654), isPindover = false, hotCount = 0, prominence = 70)
        routes.alongTheWay = listOf(AlongTheWayPlace(cafe, distanceFromRouteMeters = 40, etaFromStartSeconds = 300))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.layers.placePins.none { it.isAlongTheWay })

        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.layers.placePins.single { it.place.id == "cafe" }.isAlongTheWay)
        assertEquals(1, viewModel.uiState.value.layers.placePins.count { it.isAlongTheWay })
        assertEquals(listOf(cafe), viewModel.uiState.value.stopsCard?.route?.alongTheWay?.map { it.place })
        assertNull(viewModel.uiState.value.stopsCard?.route?.selectedPlaceId)

        // Its pin tapped on the map, the list keeps it in view.
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.uiState.value.layers.placePins.single { it.place.id == "cafe" }.place))
        testScheduler.advanceUntilIdle()
        assertEquals("cafe", viewModel.uiState.value.stopsCard?.route?.selectedPlaceId)
    }

    @Test
    fun `chips over the places along the way count each kind and ask for the route again with the kinds picked`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        routes.alongTheWayCounts = listOf(CategoryCount(PlaceCategory("cafe"), 3), CategoryCount(PlaceCategory("museum"), 1))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()

        val chips = viewModel.uiState.value.stopsCard?.route?.alongChips.orEmpty()
        assertEquals(listOf(CategoryChip(PlaceCategory("cafe"), 3, isSelected = false), CategoryChip(PlaceCategory("museum"), 1, isSelected = false)), chips)
        assertEquals(emptySet(), routes.categoryRequests.last())

        viewModel.onAction(MapAction.Plan.ToggleAlongCategory(PlaceCategory("cafe")))
        testScheduler.advanceUntilIdle()
        assertEquals(setOf(PlaceCategory("cafe")), routes.categoryRequests.last())
        assertTrue(viewModel.uiState.value.stopsCard?.route?.alongChips.orEmpty().single { it.category == PlaceCategory("cafe") }.isSelected)

        // One kind at a time: another kind replaces it, and tapped again it goes off.
        viewModel.onAction(MapAction.Plan.ToggleAlongCategory(PlaceCategory("museum")))
        testScheduler.advanceUntilIdle()
        assertEquals(setOf(PlaceCategory("museum")), routes.categoryRequests.last())
        viewModel.onAction(MapAction.Plan.ToggleAlongCategory(PlaceCategory("museum")))
        testScheduler.advanceUntilIdle()
        assertEquals(emptySet(), routes.categoryRequests.last())

        // The clear button takes the pick off; the route going off forgets it.
        viewModel.onAction(MapAction.Plan.ToggleAlongCategory(PlaceCategory("cafe")))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleAlongCategory(null))
        testScheduler.advanceUntilIdle()
        assertEquals(emptySet(), routes.categoryRequests.last())
        viewModel.onAction(MapAction.Plan.ToggleAlongCategory(PlaceCategory("museum")))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertEquals(emptySet(), routes.categoryRequests.last())
    }

    @Test
    fun `the spot card and the filter offer the server's kinds in its order`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        restOnTarget(viewModel)
        assertEquals(listOf(PlaceCategory("viewpoint"), PlaceCategory("museum"), PlaceCategory("landmark")), viewModel.uiState.value.placeFilter?.chips?.map { it.category })

        viewModel.onAction(MapAction.MapView.LongClick(Coordinates(48.86, 2.33)))
        testScheduler.runCurrent()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.33), 15f))
        testScheduler.runCurrent()
        assertEquals(listOf(PlaceCategory.Other, PlaceCategory("viewpoint"), PlaceCategory("landmark")), viewModel.uiState.value.newSpotCard?.categories?.toList())
    }

    @Test
    fun `the map filter loads only the kinds picked in their own colours, never hiding the stops`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.85, 2.30))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        assertEquals(setOf("Eiffel Tower", "Louvre"), viewModel.uiState.value.layers.placePins.map { it.place.name }.toSet())
        assertTrue(viewModel.uiState.value.placeFilter?.isActive == false)

        viewModel.onAction(MapAction.PlaceFilter.Toggle)
        viewModel.onAction(MapAction.PlaceFilter.ToggleCategory(PlaceCategory("museum")))
        testScheduler.advanceUntilIdle()

        val filter = viewModel.uiState.value.placeFilter
        assertTrue(filter?.isOpen == true && filter.isActive)
        assertEquals(setOf(PlaceCategory("museum")), places.requests.last().map { it.categories }.toSet().single())
        assertEquals(listOf("Louvre"), viewModel.uiState.value.layers.placePins.map { it.place.name })
        assertTrue(viewModel.uiState.value.layers.placePins.none { it.isAlongTheWay })
        assertEquals(false, viewModel.uiState.value.placeFilter?.isLoading)
        assertEquals(1, viewModel.uiState.value.layers.stops.size)

        // One kind at a time: another kind replaces it, and tapped again every kind shows.
        viewModel.onAction(MapAction.PlaceFilter.ToggleCategory(PlaceCategory("landmark")))
        testScheduler.advanceUntilIdle()
        assertEquals(setOf(PlaceCategory("landmark")), viewModel.uiState.value.placeFilter?.chips?.filter { it.isSelected }?.map { it.category }?.toSet())
        assertEquals(listOf("Eiffel Tower"), viewModel.uiState.value.layers.placePins.map { it.place.name })
        viewModel.onAction(MapAction.PlaceFilter.ToggleCategory(PlaceCategory("landmark")))
        testScheduler.advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.layers.placePins.size)

        // The clear button shows every kind again.
        viewModel.onAction(MapAction.PlaceFilter.ToggleCategory(PlaceCategory("museum")))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.PlaceFilter.ToggleCategory(null))
        testScheduler.advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.layers.placePins.size)

        // A kind picked hides the other places at once, before its own squares come; the circle turns meanwhile.
        places.squaresDelayMillis = 1_000
        viewModel.onAction(MapAction.PlaceFilter.ToggleCategory(PlaceCategory("landmark")))
        testScheduler.runCurrent()
        assertEquals(listOf("Eiffel Tower"), viewModel.uiState.value.layers.placePins.map { it.place.name })
        assertEquals(true, viewModel.uiState.value.placeFilter?.isLoading)
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.placeFilter?.isLoading)
    }

    @Test
    fun `My spots is picked like a kind, so only my spots show, and a kind picked instead shows its places`() = runTest(testDispatcher) {
        spots.myPins = AppResult.Success(listOf(MY_BENCH))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        fun names() = viewModel.uiState.value.layers.placePins.map { it.place.name }.toSet()
        fun picked() = viewModel.uiState.value.placeFilter?.chips?.filter { it.isSelected }?.map { it.category }?.toSet()
        assertEquals(setOf("Eiffel Tower", "Louvre"), names())
        assertTrue("myPinsIn" !in spots.calls)

        viewModel.onAction(MapAction.PlaceFilter.Toggle)
        viewModel.onAction(MapAction.PlaceFilter.ToggleMySpots)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.placeFilter?.showsMySpots)
        assertEquals(setOf("Benchie"), names())
        // A filter: the circle is lit for it too, and no cluster counts other places.
        assertEquals(true, viewModel.uiState.value.placeFilter?.isActive)
        assertTrue(viewModel.uiState.value.layers.placeClusters.isEmpty())

        // A kind picked instead: My spots goes, the kind's places show.
        viewModel.onAction(MapAction.PlaceFilter.ToggleCategory(PlaceCategory("museum")))
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.placeFilter?.showsMySpots)
        assertEquals(setOf("Louvre"), names())

        // My spots again: the kind goes.
        viewModel.onAction(MapAction.PlaceFilter.ToggleMySpots)
        testScheduler.advanceUntilIdle()
        assertEquals(emptySet(), picked())
        assertEquals(setOf("Benchie"), names())

        // Off: every place again, and my spot is gone at once (it's in no square).
        viewModel.onAction(MapAction.PlaceFilter.ToggleMySpots)
        testScheduler.advanceUntilIdle()
        assertEquals(setOf("Eiffel Tower", "Louvre"), names())
        assertEquals(false, viewModel.uiState.value.placeFilter?.isActive)
    }

    @Test
    fun `a trip map never shows the new spot's flame badge, also on my own new spot`() = runTest(testDispatcher) {
        // New spots are Spotlight's (two worlds, Shahin 2026-12-13): only there their pin has the badge.
        spots.myPins = AppResult.Success(listOf(MY_BENCH.copy(isNew = true)))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        viewModel.onAction(MapAction.PlaceFilter.ToggleMySpots)
        testScheduler.advanceUntilIdle()

        val bench = viewModel.uiState.value.layers.placePins.single { it.place.id == MY_BENCH.id }
        assertFalse(bench.place.isNew)
        // No "New" chip on a trip map's filter.
        assertEquals(false, viewModel.uiState.value.placeFilter?.hasNewChip)
    }

    @Test
    fun `a name search with My spots on shows every place named so, next to my spots`() = runTest(testDispatcher) {
        spots.myPins = AppResult.Success(listOf(MY_BENCH))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PlaceFilter.ToggleMySpots)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Search.Open)
        testScheduler.runCurrent()
        viewModel.uiState.value.search!!.query.setTextAndPlaceCursorAtEnd("louv")
        viewModel.onAction(MapAction.Search.QueryChanged("louv"))
        viewModel.onAction(MapAction.Search.Submit)
        testScheduler.advanceUntilIdle()

        // Only the named squares load: My spots still shows no other places (Shahin, 2026-12-08: no results at all).
        assertEquals(setOf("louv"), places.requests.last().map { it.name }.toSet())
        val pins = viewModel.uiState.value.layers.placePins
        assertEquals(listOf("Louvre"), pins.filter { it.isSearchResult }.map { it.place.name })
        assertEquals(setOf("Benchie", "Louvre"), pins.map { it.place.name }.toSet())
    }

    @Test
    fun `My spots shows the kept spots without a connection, asks once per view, and a map opens without it`() = runTest(testDispatcher) {
        spots.cachedMyPins = listOf(MY_BENCH)
        spots.myPins = AppResult.Error(DataError.Network.NoInternet)
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val paris = MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER)
        viewModel.onAction(paris)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.PlaceFilter.ToggleMySpots)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("Benchie"), viewModel.uiState.value.layers.placePins.map { it.place.name })
        assertEquals(1, spots.calls.count { it == "myPinsIn" })

        // Answered: the same view rests again within the places' refresh time and isn't asked again.
        spots.myPins = AppResult.Success(listOf(MY_BENCH))
        viewModel.onAction(paris)
        testScheduler.advanceUntilIdle()
        assertEquals(2, spots.calls.count { it == "myPinsIn" })
        viewModel.onAction(paris)
        testScheduler.advanceUntilIdle()
        assertEquals(2, spots.calls.count { it == "myPinsIn" })

        // A spot of mine changed: the view asks again.
        spots.changesFlow.emit(MY_BENCH.id)
        testScheduler.advanceUntilIdle()
        assertEquals(3, spots.calls.count { it == "myPinsIn" })

        // Like a kind, it lasts while the map is open: another map opens with every place.
        val again = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(false, again.uiState.value.placeFilter?.showsMySpots)
    }

    @Test
    fun `the keyboard's search shows the places named so as red full pins over the other pins, dimmed, until the search closes`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.85, 2.30), GeoPoint(48.86, 2.31))
        val viewModel = viewModel()
        restOnTarget(viewModel)

        viewModel.onAction(MapAction.Search.Open)
        testScheduler.runCurrent()
        viewModel.uiState.value.search!!.query.setTextAndPlaceCursorAtEnd("louv")
        viewModel.onAction(MapAction.Search.QueryChanged("louv"))
        places.squaresDelayMillis = 1_000
        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Search.Submit)
            testScheduler.runCurrent()
            assertEquals(true, viewModel.uiState.value.search?.isSearching, "the field's spinner turns while they load")
            assertEquals(true, viewModel.uiState.value.search?.results?.isEmpty(), "no results list")
            testScheduler.advanceUntilIdle()
            // Once they've loaded, the camera fits them all.
            val louvre = viewModel.pin("Louvre").location
            val fit = assertIs<CameraCommand.Fit>(expectMostRecentItem())
            assertTrue(louvre.lat in fit.bounds.south..fit.bounds.north && louvre.lng in fit.bounds.west..fit.bounds.east)
        }

        // The map's own places load too: no pin goes (Shahin, 2026-11-21).
        assertEquals(setOf(null, "louv"), places.requests.last().map { it.name }.toSet())
        val pins = viewModel.uiState.value.layers.placePins
        assertEquals(setOf("Eiffel Tower", "Louvre"), pins.map { it.place.name }.toSet(), "the other pins stay")
        val results = pins.filter { it.isSearchResult }
        assertEquals(listOf("Louvre"), results.map { it.place.name })
        assertTrue(results.none { it.isDot } && results.all { it.isKept }, "full pins, also zoomed out, during a route or Around")
        assertEquals(false, viewModel.uiState.value.search?.isSearching)
        assertTrue(viewModel.uiState.value.layers.isSearchShown, "red results, the rest see-through")

        // A result tapped stays red when the day's route comes on: it is kept as a pin now, still a result.
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.layers.placePins.single { it.place.name == "Louvre" }.let { it.isSearchResult && it.isKept && !it.isDot })
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()

        // Back puts the map as it was: every place, as plain pins.
        viewModel.onAction(MapAction.Search.Close)
        testScheduler.advanceUntilIdle()
        assertNull(places.requests.last().map { it.name }.toSet().single())
        assertEquals(setOf("Eiffel Tower", "Louvre"), viewModel.uiState.value.layers.placePins.map { it.place.name }.toSet())
        assertTrue(viewModel.uiState.value.layers.placePins.none { it.isKept || it.isSearchResult })
        assertEquals(false, viewModel.uiState.value.layers.isSearchShown, "everything clear again")
    }

    @Test
    fun `the keyboard's search pins the addresses it lists too, and a tap on one opens its address card`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.85, 2.30))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        val orsay = MapPlace("orsay", "Musée d'Orsay", PlaceCategory("museum"), GeoPoint(48.8600, 2.3266), isPindover = false, hotCount = 0, prominence = 95)
        val office = PlaceSearchResult("Musée Office", "Rue de Lille 1, Paris", GeoPoint(48.8590, 2.3290), SearchResultType.Place)
        val street = PlaceSearchResult("Rue du Musée", "Lyon", GeoPoint(45.7640, 4.8357), SearchResultType.Street)
        val city = PlaceSearchResult("Musée-ville", null, GeoPoint(48.86, 2.33), SearchResultType.City)
        places.searchResults = listOf(PlaceSearchResult(orsay.name, null, orsay.location, SearchResultType.Place, place = orsay), office, street, city)
        places.searchCity = GeoBounds(48.81, 2.22, 48.91, 2.47)

        viewModel.onAction(MapAction.Search.Open)
        testScheduler.runCurrent()
        viewModel.uiState.value.search!!.query.setTextAndPlaceCursorAtEnd("musee")
        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Search.Submit)
            testScheduler.advanceUntilIdle()
            val fit = assertIs<CameraCommand.Fit>(expectMostRecentItem())
            assertTrue(office.location in fit.bounds, "the address is framed with the places")
        }

        // Only the address where the camera went gets a pin, red and full like the places named so: no city, no far street.
        val pin = viewModel.uiState.value.layers.placePins.single { it.place.name == "Musée Office" }
        assertTrue(pin.isSearchResult && pin.isKept && !pin.isDot)
        assertTrue(viewModel.uiState.value.layers.placePins.none { it.place.name == "Rue du Musée" || it.place.name == "Musée-ville" })

        // A tap opens its address card where the map is, the search staying; no place of ours is asked for.
        val zoom = viewModel.uiState.value.camera.zoom
        viewModel.onAction(MapAction.MapView.PlacePinClick(pin.place))
        restOnTarget(viewModel)
        testScheduler.advanceUntilIdle()
        assertEquals("Rue de Lille 1, Paris", viewModel.uiState.value.placeCard?.address)
        assertEquals(zoom, viewModel.uiState.value.camera.zoom)
        assertNotNull(viewModel.uiState.value.search)

        // A cleared field takes the pins away, as back does.
        viewModel.uiState.value.search!!.query.clearText()
        viewModel.onAction(MapAction.Search.QueryChanged(""))
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.layers.placePins.none { it.place.name == "Musée Office" && it.isSearchResult })
    }

    @Test
    fun `Go here and Route from on an address from search ask for the route with no place at that end`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val me = Coordinates(48.2000, 16.3700)
        fakeLocationRepository.locationResult = me.asSuccess()
        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()
        val ams = PlaceSearchResult("AMS", "Währinger Gürtel 104, Vienna, Austria", GeoPoint(48.2240, 16.3440), SearchResultType.Place)
        val oper = MapPlace("a", "Oper", PlaceCategory("attraction"), GeoPoint(48.2031, 16.3691), isPindover = false, hotCount = 0, prominence = 80)

        // Route from on its card, then Route to here on another pin.
        viewModel.onAction(MapAction.Search.ResultClick(ams))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PinRoute.Route)
        viewModel.onAction(MapAction.MapView.PlacePinClick(oper))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(ams.location to oper.location), routes.pointRoutes)

        // Go here on its card.
        viewModel.onAction(MapAction.Search.ResultClick(ams))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PinRoute.GoHere)
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(UiText.Resource(Res.string.map_route_my_location), UiText.Server("AMS")), viewModel.uiState.value.routeBar)
        assertEquals(GeoPoint(me.latitude, me.longitude) to ams.location, routes.pointRoutes.last())
        // An address is no place the server knows: neither route sends it as an end place.
        assertEquals(listOf<Pair<String?, String?>>(null to "a", null to null), routes.pointRoutePlaces)
    }

    @Test
    fun `the keyboard's search goes to another city only when the map's city has nothing`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.85, 2.30))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        val stephansdom = MapPlace("fake-stephansdom", "Stephansdom", PlaceCategory("attraction"), GeoPoint(48.2085, 16.3731), isPindover = true, hotCount = 5, prominence = 90)
        val budapest = MapPlace("budapest", "Stephanie", PlaceCategory("cafe"), GeoPoint(47.4979, 19.0402), isPindover = false, hotCount = 0, prominence = 10)
        places.searchResults = listOf(stephansdom, budapest).map { PlaceSearchResult(it.name, null, it.location, SearchResultType.Place, place = it) }

        // Nothing named so in Paris, with the server's city box and without one: the nearest result's city, Vienna, not the farther Budapest
        // (Shahin, 2026-11-20).
        for (city in listOf(GeoBounds(48.81, 2.22, 48.91, 2.47), null)) {
            places.searchCity = city
            viewModel.onAction(MapAction.Search.Open)
            testScheduler.runCurrent()
            viewModel.uiState.value.search!!.query.setTextAndPlaceCursorAtEnd("steph")
            viewModel.cameraCommands.test {
                viewModel.onAction(MapAction.Search.Submit)
                testScheduler.advanceUntilIdle()
                val fit = assertIs<CameraCommand.Fit>(expectMostRecentItem())
                assertTrue(stephansdom.location in fit.bounds)
                assertTrue(budapest.location !in fit.bounds, "Budapest left out")
            }
            viewModel.onAction(MapAction.Search.Close)
            testScheduler.advanceUntilIdle()
        }
    }

    @Test
    fun `the keyboard's search leaves the camera alone without results`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.85, 2.30))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        places.searchResults = emptyList()
        places.searchCity = GeoBounds(48.81, 2.22, 48.91, 2.47)

        viewModel.onAction(MapAction.Search.Open)
        testScheduler.runCurrent()
        viewModel.uiState.value.search!!.query.setTextAndPlaceCursorAtEnd("nowhere")
        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Search.Submit)
            testScheduler.advanceUntilIdle()
            expectNoEvents()
        }
    }

    @Test
    fun `the keyboard's search fits the listed places in the city too, not yet loaded as pins`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.85, 2.30))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        val orsay = MapPlace("orsay", "Musée d'Orsay", PlaceCategory("museum"), GeoPoint(48.8600, 2.3266), isPindover = false, hotCount = 0, prominence = 95)
        val far = MapPlace("far", "Musée Lyon", PlaceCategory("museum"), GeoPoint(45.7640, 4.8357), isPindover = false, hotCount = 0, prominence = 95)
        places.searchResults = listOf(
            PlaceSearchResult(orsay.name, null, orsay.location, SearchResultType.Place, place = orsay),
            PlaceSearchResult(far.name, null, far.location, SearchResultType.Place, place = far),
        )
        places.searchCity = GeoBounds(48.81, 2.22, 48.91, 2.47)

        viewModel.onAction(MapAction.Search.Open)
        testScheduler.runCurrent()
        viewModel.uiState.value.search!!.query.setTextAndPlaceCursorAtEnd("musee")
        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Search.Submit)
            testScheduler.advanceUntilIdle()
            val fit = assertIs<CameraCommand.Fit>(expectMostRecentItem())
            assertTrue(orsay.location.lat in fit.bounds.south..fit.bounds.north && orsay.location.lng in fit.bounds.west..fit.bounds.east)
            assertTrue(fit.bounds.south > 48, "Lyon left out")
        }
    }

    @Test
    fun `the fit button frames the map searched by name while it shows, else the open day`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.85, 2.30))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        val orsay = MapPlace("orsay", "Musée d'Orsay", PlaceCategory("museum"), GeoPoint(48.8600, 2.3266), isPindover = false, hotCount = 0, prominence = 95)
        places.searchResults = listOf(PlaceSearchResult(orsay.name, null, orsay.location, SearchResultType.Place, place = orsay))
        places.searchCity = GeoBounds(48.81, 2.22, 48.91, 2.47)
        viewModel.onAction(MapAction.Search.Open)
        testScheduler.runCurrent()
        viewModel.uiState.value.search!!.query.setTextAndPlaceCursorAtEnd("musee")
        viewModel.onAction(MapAction.Search.Submit)
        testScheduler.advanceUntilIdle()

        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.MapView.UserMove)
            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            val named = assertIs<CameraCommand.Fit>(expectMostRecentItem()).bounds
            assertTrue(orsay.location.lat in named.south..named.north && orsay.location.lng in named.west..named.east, "the named place")

            viewModel.onAction(MapAction.Search.Close)
            testScheduler.runCurrent()
            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            assertEquals(CameraCommand.fit(listOf(Coordinates(48.85, 2.30))), expectMostRecentItem())
        }
    }

    /** Stops next to the Eiffel Tower and a walk from the Louvre; the first one's card open. */
    private suspend fun TestScope.openFirstStopCard(): MapViewModel {
        addStops(GeoPoint(48.8580, 2.2950), GeoPoint(48.8600, 2.3300))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops[0]))
        restOnTarget(viewModel)
        return viewModel
    }

    @Test
    fun `Around lists the places in a ring around a stop and shows the whole plan`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.events.test {
            viewModel.onAction(MapAction.Around.Open)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.ShowWholePlan, expectMostRecentItem())
        }
        val state = viewModel.uiState.value
        assertEquals(listOf("Eiffel Tower"), state.stopsCard?.around?.places?.map { it.place.name }, "places around")
        assertEquals(500, state.aroundRing?.radiusMeters, "ring")
        assertNull(state.placeFilter, "filter")
        assertNull(state.stopCard, "the card closes, so the ring can be reached")
    }

    @Test
    fun `Around's ring first opens to fit a zoomed-in view`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        // About 1000 m tall and 1460 m wide around the stop: the ring takes 0.3 of the height.
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.8580, 2.2950), 17f, GeoBounds(48.8535, 2.2850, 48.8625, 2.3050)))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()

        assertEquals(300, viewModel.uiState.value.aroundRing?.radiusMeters)
    }

    @Test
    fun `removing the stop Around is around closes Around, at once`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.aroundRing)

        viewModel.onAction(MapAction.Plan.RemoveStop(viewModel.uiState.value.layers.stops[0].id))
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.aroundRing)
        assertNull(viewModel.uiState.value.stopsCard?.around)
    }

    @Test
    fun `the stop Around is around deleted by another member closes Around, another stop deleted leaves it`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        val (aroundStop, otherStop) = viewModel.uiState.value.layers.stops

        backend.deleteMarker(otherStop.id, confirm = false)
        testScheduler.advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.aroundRing, "another stop: Around stays")

        backend.deleteMarker(aroundStop.id, confirm = false)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.aroundRing, "its stop: Around closes")
    }

    @Test
    fun `a pin tapped above a fully open route sheet goes a little higher, its card with it`() = runTest(testDispatcher) {
        // A flag, no heights: the sheet rests fully open with a route (Shahin, 2026-12-07).
        addStops(GeoPoint(48.8580, 2.2950), GeoPoint(48.8600, 2.3300))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        val stop = viewModel.uiState.value.layers.stops[0]

        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.MapView.PinHigher(true))
            expectNoEvents()
            viewModel.onAction(MapAction.MapView.MarkerClick(stop))
            testScheduler.advanceUntilIdle()
            val higher = assertIs<CameraCommand.MoveTo>(expectMostRecentItem())
            assertTrue(higher.target.latitude < stop.position.latitude, "the camera looks south of the pin, so it shows higher")
            assertEquals(stop.position.longitude, higher.target.longitude, 1e-9)
            assertEquals(40.dp, viewModel.uiState.value.camera.pinRaise, "its card is lifted as much")
            restOnTarget(viewModel)
            assertNotNull(viewModel.uiState.value.stopCard, "the card opens where the pin landed")

            // The sheet down again: an open pin stays, the next tap goes to the usual place.
            viewModel.onAction(MapAction.MapView.PinHigher(false))
            expectNoEvents()
            viewModel.onAction(MapAction.MapView.MarkerClick(stop))
            testScheduler.advanceUntilIdle()
            assertEquals(stop.position, assertIs<CameraCommand.MoveTo>(expectMostRecentItem()).target)
            assertEquals(0.dp, viewModel.uiState.value.camera.pinRaise)
        }
    }

    @Test
    fun `Around opening frames its whole ring`() = runTest(testDispatcher) {
        // So the ring shows well at once (Shahin, 2026-12-07).
        val viewModel = openFirstStopCard()
        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.Around.Open)
            testScheduler.advanceUntilIdle()
            val ring = assertIs<CameraCommand.Fit>(expectMostRecentItem()).bounds
            assertEquals(500.0 / 111_320 * 2, ring.north - ring.south, 1e-9, "the ring's height")
            assertEquals(48.8580, (ring.north + ring.south) / 2, 1e-9, "around the stop")
        }
    }

    @Test
    fun `the fit button frames Around's whole ring while it shows, else the open day`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()

        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.MapView.UserMove)
            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            val ring = assertIs<CameraCommand.Fit>(expectMostRecentItem()).bounds
            assertEquals(500.0 / 111_320 * 2, ring.north - ring.south, 1e-9, "the ring's height")
            assertEquals(48.8580, (ring.north + ring.south) / 2, 1e-9, "around the stop")
            assertTrue(ring.east - ring.west > ring.north - ring.south, "wider in degrees away from the equator")

            viewModel.onAction(MapAction.Around.Close)
            viewModel.onAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            assertEquals(CameraCommand.fit(listOf(Coordinates(48.8580, 2.2950), Coordinates(48.8600, 2.3300))), expectMostRecentItem())
        }
    }

    @Test
    fun `Around tapped again on its pin closes it, the card staying`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops[0]))
        restOnTarget(viewModel)
        assertEquals(true, viewModel.uiState.value.stopCard?.routes?.isAroundOn, "Around button on")

        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.aroundRing, "ring gone")
        assertEquals(false, viewModel.uiState.value.stopCard?.routes?.isAroundOn, "card stays, button off")
    }

    @Test
    fun `dragging Around's ring asks for its places once, when the finger lets go`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        val first = places.aroundRequests.size

        // Every metre of a drag only moves the ring, whatever the pauses: the map's pins and lines aren't built again.
        val layers = viewModel.uiState.value.layers
        listOf(600, 900, 1500, 2500).forEach {
            viewModel.onAction(MapAction.Around.SetRadius(it, isFinal = false))
            testScheduler.advanceTimeBy(1_000)
        }
        assertEquals(first, places.aroundRequests.size)
        assertEquals(2500, viewModel.uiState.value.aroundRing?.radiusMeters)
        assertSame(layers, viewModel.uiState.value.layers)

        viewModel.onAction(MapAction.Around.SetRadius(2600, isFinal = true))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(2600), places.aroundRequests.drop(first))

        // Let go again at the same size: nothing new to ask.
        viewModel.onAction(MapAction.Around.SetRadius(2600, isFinal = true))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(2600), places.aroundRequests.drop(first))
    }

    @Test
    fun `Around's places are purple and clear, the rest of the map dims as it is`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        val layers = viewModel.uiState.value.layers
        val pins = layers.placePins
        assertEquals(listOf(true), pins.filter { it.place.name == "Eiffel Tower" }.map { it.isAlongTheWay }, "Eiffel purple")
        assertTrue(pins.filter { it.place.name != "Eiffel Tower" }.none { it.isDot || it.isAlongTheWay }, "others stay as they were")
        // Around's places and its stop stay clear; everything else dims (Shahin, 2026-11-21).
        assertEquals(SearchDimAlpha, layers.dimAlpha)
        assertTrue(pins.single { it.place.name == "Eiffel Tower" }.isClearWhileDimmed(layers.aroundIds))
        assertTrue(pins.filter { it.place.name != "Eiffel Tower" }.none { it.isClearWhileDimmed(layers.aroundIds) })
        assertEquals(1f, layers.stopAlpha(layers.stops.first()), "the stop it is around")

        viewModel.onAction(MapAction.Around.Close)
        testScheduler.advanceUntilIdle()
        assertEquals(1f, viewModel.uiState.value.layers.dimAlpha, "clear again")
    }

    @Test
    fun `Around's ring follows the handle and its chips pick kinds`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()

        // A bigger ring reaches the Louvre once the handle rests; a kind picked lists only that kind.
        viewModel.onAction(MapAction.Around.SetRadius(4000))
        // The ring follows before the places load.
        testScheduler.runCurrent()
        assertEquals(4000, viewModel.uiState.value.aroundRing?.radiusMeters)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("Eiffel Tower", "Louvre"), viewModel.uiState.value.stopsCard?.around?.places?.map { it.place.name })
        viewModel.onAction(MapAction.Around.ToggleCategory(PlaceCategory("museum")))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("Louvre"), viewModel.uiState.value.stopsCard?.around?.places?.map { it.place.name })
        assertEquals(setOf(PlaceCategory("landmark"), PlaceCategory("museum")), viewModel.uiState.value.stopsCard?.around?.chips?.map { it.category }?.toSet())

        // One kind at a time: another kind replaces it, tapped again it goes off, and the clear button lists every kind.
        viewModel.onAction(MapAction.Around.ToggleCategory(PlaceCategory("landmark")))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(PlaceCategory("landmark")), viewModel.uiState.value.stopsCard?.around?.chips?.filter { it.isSelected }?.map { it.category })
        assertEquals(listOf("Eiffel Tower"), viewModel.uiState.value.stopsCard?.around?.places?.map { it.place.name })
        viewModel.onAction(MapAction.Around.ToggleCategory(PlaceCategory("landmark")))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("Eiffel Tower", "Louvre"), viewModel.uiState.value.stopsCard?.around?.places?.map { it.place.name })
        viewModel.onAction(MapAction.Around.ToggleCategory(PlaceCategory("museum")))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Around.ToggleCategory(null))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("Eiffel Tower", "Louvre"), viewModel.uiState.value.stopsCard?.around?.places?.map { it.place.name })

        // The ring is the server's limit at most.
        viewModel.onAction(MapAction.Around.SetRadius(99_000))
        // The ring follows before the places load.
        testScheduler.runCurrent()
        assertEquals(5000, viewModel.uiState.value.aroundRing?.radiusMeters)
    }

    @Test
    fun `Around leaves the route on, and a route coming on closes Around`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.stopsCard?.isRouteOn, "route on")

        // The route stays on, only its card gives way to Around's box (Shahin, 2026-11-21).
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.stopsCard?.isRouteOn, "route still on")
        assertNotNull(viewModel.uiState.value.layers.line, "its line stays")
        assertNull(viewModel.uiState.value.stopsCard?.route, "Around's box in the route card's place")
        assertNotNull(viewModel.uiState.value.stopsCard?.around, "Around open")

        // The route going off leaves Around open; a route coming on closes it.
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.stopsCard?.isRouteOn, "route off")
        assertNotNull(viewModel.uiState.value.stopsCard?.around, "Around still open")
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.stopsCard?.around, "Around closed")
        assertNull(viewModel.uiState.value.aroundRing, "ring gone")
    }

    @Test
    fun `an Around place tapped over the day's route stays purple, once`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Eiffel Tower")))
        restOnTarget(viewModel)
        val eiffel = viewModel.uiState.value.layers.placePins.filter { it.place.name == "Eiffel Tower" }
        assertEquals(1, eiffel.size, "one pin")
        assertTrue(eiffel.single().isAlongTheWay, "still Around's purple, not a plain pin (Shahin, 2026-11-21)")
    }

    @Test
    fun `another route started while Around shows over the day's route closes Around`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.aroundRing)

        // Route from a place on the map: the day's route was already on, Around still goes.
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.aroundRing, "Around closed")
    }

    @Test
    fun `closing Around shows the map as before, the route and its card too`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        val routeCard = viewModel.uiState.value.stopsCard?.route
        assertNotNull(routeCard)
        val requests = routes.categoryRequests.size
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Around.Close)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.stopsCard?.around, "Around closed")
        assertEquals(true, viewModel.uiState.value.stopsCard?.isRouteOn, "route on")
        assertEquals(routeCard, viewModel.uiState.value.stopsCard?.route, "its card as it was")
        assertEquals(requests, routes.categoryRequests.size, "the route never asked for again")

        // Opened on a map without a route, ✕ leaves it without one.
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Around.Close)
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.stopsCard?.isRouteOn, "still no route")
    }

    @Test
    fun `Around works around any place, leaving the place itself out and as it is`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.8580, 2.2950))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        assertEquals(Coordinates(48.8606, 2.3376), viewModel.uiState.value.aroundRing?.center)
        assertNull(viewModel.uiState.value.placeCard, "the card closes")
        assertEquals(emptyList(), viewModel.uiState.value.stopsCard?.around?.places?.map { it.place.name })
        val louvre = viewModel.uiState.value.layers.placePins.single { it.place.name == "Louvre" }
        assertFalse(louvre.isDot || louvre.isAlongTheWay)
        assertTrue(louvre.isKept, "on top of the places Around found")
        assertFalse(viewModel.uiState.value.layers.placePins.single { it.place.name == "Eiffel Tower" }.isDot, "the map stays as it was, dimmed")
        assertTrue(louvre.isClearWhileDimmed(viewModel.uiState.value.layers.aroundIds), "the place it is around stays clear")

        // Places hidden, the pin Around is around stays with the places it found.
        viewModel.onAction(MapAction.Days.TogglePlaces)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("Louvre"), viewModel.uiState.value.layers.placePins.map { it.place.name })
        viewModel.onAction(MapAction.Days.TogglePlaces)
        testScheduler.advanceUntilIdle()

        // A bigger ring finds the Eiffel Tower, never the Louvre itself.
        viewModel.onAction(MapAction.Around.SetRadius(4000))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("Eiffel Tower"), viewModel.uiState.value.stopsCard?.around?.places?.map { it.place.name })
    }

    @Test
    fun `on a day without stops Around opens the sheet with just Around, and closing it takes the sheet away`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.stopsCard, "no plan on a day without stops")
        viewModel.onAction(MapAction.MapView.PlacePinClick(viewModel.pin("Louvre")))
        restOnTarget(viewModel)

        viewModel.onAction(MapAction.Around.Open)
        testScheduler.advanceUntilIdle()
        val card = viewModel.uiState.value.stopsCard
        assertEquals(true, card?.stops?.isEmpty(), "no stops")
        assertNull(card?.isRouteOn, "no route button")
        assertEquals("Louvre", card?.around?.pinName, "named after its pin")

        viewModel.onAction(MapAction.Around.Close)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.stopsCard, "the sheet goes with Around")
    }

    @Test
    fun `Around is Pindover Pro, so without it the paywall opens`() = runTest(testDispatcher) {
        session = signedIn(entitlements = emptySet())
        addStops(GeoPoint(48.8580, 2.2950))
        val viewModel = viewModel()
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.MapView.MarkerClick(viewModel.uiState.value.layers.stops[0]))
        restOnTarget(viewModel)
        viewModel.events.test {
            viewModel.onAction(MapAction.Around.Open)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.OpenPaywall, awaitItem())
        }
        assertNull(viewModel.uiState.value.aroundRing)
    }

    /** Pro ended on the server before the app knew: what the server says to Pro features. */
    private val notPro = DataError.Network.Api(403, RouteErrorCodes.PREMIUM_REQUIRED, "Routes are part of Pindover Pro")

    private suspend fun ReceiveTurbine<MapEvent>.openedPaywall() =
        MapEvent.OpenPaywall in cancelAndConsumeRemainingEvents().mapNotNull { (it as? Event.Item)?.value }

    @Test
    fun `a route tapped that the server refuses for lack of Pro closes and opens the paywall, without a banner`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        routes.error = notPro

        viewModel.events.test {
            viewModel.onAction(MapAction.Plan.ToggleRoute)
            testScheduler.advanceUntilIdle()
            assertTrue(openedPaywall())
        }
        assertEquals(false, viewModel.uiState.value.stopsCard?.isRouteOn)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `a route asked again without a tap that the server refuses for lack of Pro closes with a banner, no paywall`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.stopsCard?.isRouteOn)
        routes.error = notPro

        viewModel.events.test {
            // Someone adds a stop: the route is asked for again.
            backend.addMarker(trip.trip.id, trip.days[0].id, NewMarker("Stop #3", GeoPoint(48.2000, 16.3700)))
            testScheduler.advanceUntilIdle()
            assertFalse(openedPaywall())
        }
        assertEquals(false, viewModel.uiState.value.stopsCard?.isRouteOn)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun `Around that the server refuses for lack of Pro closes the ring and opens the paywall`() = runTest(testDispatcher) {
        val viewModel = openFirstStopCard()
        places.aroundError = notPro

        viewModel.events.test {
            viewModel.onAction(MapAction.Around.Open)
            testScheduler.advanceUntilIdle()
            assertTrue(openedPaywall())
        }
        assertNull(viewModel.uiState.value.aroundRing)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `Pro ending while the map is open makes the next route tap open the paywall, asking nothing`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        session.updatePro(emptySet(), proExpiresAt = null)
        // The Pro flag follows in the background.
        testScheduler.runCurrent()
        viewModel.events.test {
            viewModel.onAction(MapAction.Plan.ToggleRoute)
            testScheduler.advanceUntilIdle()
            assertTrue(openedPaywall())
        }
        assertTrue(routes.dayRoutes.isEmpty())
    }

    @Test
    fun `routes are Pindover Pro, so a free user's tap opens the paywall`() = runTest(testDispatcher) {
        session = signedIn(entitlements = emptySet())
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(MapAction.Plan.ToggleRoute)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.OpenPaywall, awaitItem())
            assertEquals(false, viewModel.uiState.value.stopsCard?.isRouteOn)
            viewModel.uiState.value.assertStopPath()

            val place = MapPlace("a", "Oper", PlaceCategory("attraction"), GeoPoint(48.2031, 16.3691), isPindover = false, hotCount = 0, prominence = 80)
            viewModel.onAction(MapAction.MapView.PlacePinClick(place))
            viewModel.onAction(MapAction.PinRoute.Route)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.OpenPaywall, awaitItem())
            assertNull(viewModel.uiState.value.routeBar)

            viewModel.onAction(MapAction.PinRoute.GoHere)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.OpenPaywall, awaitItem())
            assertTrue(routes.dayRoutes.isEmpty() && routes.pointRoutes.isEmpty())
        }
    }

    @Test
    fun `a stop pulled onto a place routes from the stop to the place, titled by the stop`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val stop = viewModel.uiState.value.layers.stops.first()
        val to = MapPlace("b", "Prater", PlaceCategory("park"), GeoPoint(48.2166, 16.3958), isPindover = false, hotCount = 0, prominence = 80)

        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.MapView.PinDrop(PinEnd.Stop(stop), PinEnd.Place(to)))
            testScheduler.advanceUntilIdle()
            assertEquals(CameraCommand.fit(listOf(Coordinates(48.2085, 16.3731), Coordinates(48.2166, 16.3958))), expectMostRecentItem())
        }
        val card = assertNotNull(viewModel.uiState.value.pointRouteCard)
        assertEquals(stop.title, card.fromLabel)
        assertNull(card.toLabel)
        assertEquals(to, card.to)
        assertEquals(listOf(GeoPoint(48.2085, 16.3731) to to.location), routes.pointRoutes)
    }

    @Test
    fun `a stop pulled onto another stop routes between them`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655), GeoPoint(48.2166, 16.3958))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val (first, _, third) = viewModel.uiState.value.layers.stops

        viewModel.onAction(MapAction.MapView.PinDrop(PinEnd.Stop(third), PinEnd.Stop(first)))
        testScheduler.advanceUntilIdle()

        val card = assertNotNull(viewModel.uiState.value.pointRouteCard)
        assertEquals(third.title to first.title, card.fromLabel to card.toLabel)
        assertEquals(listOf(GeoPoint(48.2166, 16.3958) to GeoPoint(48.2085, 16.3731)), routes.pointRoutes)
    }

    @Test
    fun `a free user's pin drop opens the paywall`() = runTest(testDispatcher) {
        session = signedIn(entitlements = emptySet())
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val (first, second) = viewModel.uiState.value.layers.stops

        viewModel.events.test {
            viewModel.onAction(MapAction.MapView.PinDrop(PinEnd.Stop(first), PinEnd.Stop(second)))
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.OpenPaywall, awaitItem())
        }
        assertNull(viewModel.uiState.value.pointRouteCard)
        assertTrue(routes.pointRoutes.isEmpty())
    }

    @Test
    fun `a route from one place to another shows instead of the day's until it is closed`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        val from = MapPlace("a", "Oper", PlaceCategory("attraction"), GeoPoint(48.2031, 16.3691), isPindover = false, hotCount = 0, prominence = 80)
        val to = MapPlace("b", "Prater", PlaceCategory("park"), GeoPoint(48.2166, 16.3958), isPindover = false, hotCount = 0, prominence = 80)

        viewModel.onAction(MapAction.MapView.PlacePinClick(from))
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        // Its card closes and the header asks where to, searching; only the start has its halo until there is an end.
        assertEquals(RouteBarState(UiText.Server("Oper"), to = null), viewModel.uiState.value.routeBar)
        assertNotNull(viewModel.uiState.value.search)
        assertEquals(listOf(from.location), viewModel.uiState.value.endHalos)
        assertNull(viewModel.uiState.value.layers.selectedPlace)

        viewModel.onAction(MapAction.MapView.PlacePinClick(to))
        restOnTarget(viewModel)
        assertEquals(true, viewModel.uiState.value.placeCard?.routes?.isRouteTo)
        viewModel.cameraCommands.test {
            viewModel.onAction(MapAction.PinRoute.Route)
            testScheduler.advanceUntilIdle()
            // Both places show.
            assertEquals(CameraCommand.fit(listOf(Coordinates(48.2031, 16.3691), Coordinates(48.2166, 16.3958))), expectMostRecentItem())
        }
        val state = viewModel.uiState.value
        val card = assertNotNull(state.pointRouteCard)
        assertEquals(from to to, card.from to card.to)
        assertNull(state.stopsCard)
        assertEquals(RouteBarState(UiText.Server("Oper"), UiText.Server("Prater")), state.routeBar)
        assertNull(state.search)
        assertEquals(listOf(from.location, to.location), state.endHalos)
        assertEquals(listOf(from.location to to.location), routes.pointRoutes)
        // The two places are left out of the places along the way by their ids.
        assertEquals(listOf<Pair<String?, String?>>("a" to "b"), routes.pointRoutePlaces)
        state.assertRoute(listOf(Coordinates(48.2031, 16.3691), Coordinates(48.2166, 16.3958)))

        // ⇅ asks for the same route the other way round.
        viewModel.onAction(MapAction.PinRoute.Swap)
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(UiText.Server("Prater"), UiText.Server("Oper")), viewModel.uiState.value.routeBar)
        assertEquals(listOf(to.location, from.location), viewModel.uiState.value.endHalos)
        assertEquals(to.location to from.location, routes.pointRoutes.last())
        // Both ends are pins at any zoom, grown, though the map loaded neither, each in the route's halo.
        viewModel.uiState.value.layers.placePins.filter { it.place.id in setOf("a", "b") }.let { ends ->
            assertEquals(2, ends.size)
            assertTrue(ends.all { it.isKept && it.size == SelectedPinSize && !it.isDotIn(grown = emptySet()) })
        }
        assertEquals(
            listOf(RouteEndMark(to.location, SelectedPinSize, TravelMode.Walking.lineColor), RouteEndMark(from.location, SelectedPinSize, TravelMode.Walking.lineColor)),
            viewModel.uiState.value.layers.routeEnds,
        )

        // A place tapped while the route shows stays a pin until the route closes.
        val rathaus = MapPlace("c", "Rathaus", PlaceCategory("attraction"), GeoPoint(48.2108, 16.3572), isPindover = false, hotCount = 0, prominence = 80)
        viewModel.onAction(MapAction.MapView.PlacePinClick(rathaus))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.MapView.ScreenTouch)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.layers.selectedPlace)
        assertTrue(viewModel.uiState.value.layers.placePins.single { it.place.id == "c" }.isKept)

        // A tap on "from" picks where it starts again: its field holds its name and the route stays as it is.
        viewModel.onAction(MapAction.PinRoute.EditEnd(isFrom = true))
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(from = null, UiText.Server("Oper"), isEditing = true), viewModel.uiState.value.routeBar)
        assertEquals("Prater", viewModel.uiState.value.search?.query?.text?.toString())
        assertNotNull(viewModel.uiState.value.pointRouteCard)
        assertEquals(2, viewModel.uiState.value.layers.routeEnds.size)
        // The keyboard's search on the name untouched, or ✕, keeps the end as it was and closes only the field.
        viewModel.onAction(MapAction.PinRoute.SubmitEnd)
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(UiText.Server("Prater"), UiText.Server("Oper")), viewModel.uiState.value.routeBar)
        assertNull(viewModel.uiState.value.search)
        viewModel.onAction(MapAction.PinRoute.EditEnd(isFrom = true))
        viewModel.onAction(MapAction.PinRoute.Close)
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(UiText.Server("Prater"), UiText.Server("Oper")), viewModel.uiState.value.routeBar)
        assertEquals(to.location to from.location, routes.pointRoutes.last())

        // Picked again, a pin's Route from here replaces it; the other end stays.
        viewModel.onAction(MapAction.PinRoute.EditEnd(isFrom = true))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.PlacePinClick(rathaus))
        restOnTarget(viewModel)
        assertEquals(false, viewModel.uiState.value.placeCard?.routes?.isRouteTo)
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(UiText.Server("Rathaus"), UiText.Server("Oper")), viewModel.uiState.value.routeBar)
        assertEquals(rathaus.location to from.location, routes.pointRoutes.last())

        viewModel.onAction(MapAction.Plan.ClosePointRoute)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.pointRouteCard)
        assertNull(viewModel.uiState.value.routeBar)
        assertEquals(emptyList(), viewModel.uiState.value.endHalos)
        viewModel.uiState.value.assertRoute(viewModel.uiState.value.stopPositions)
        // The day's route still shows, so the places tapped keep their pins; with no route at all they go back.
        assertTrue(viewModel.uiState.value.layers.placePins.single { it.place.id == "c" }.isKept)
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.layers.placePins.none { it.isKept })
    }

    @Test
    fun `the day's route puts its stops in a halo of its colour, and the places off it in see-through dots`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.layers.stopHalo)

        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertEquals(TravelMode.Walking.lineColor, viewModel.uiState.value.layers.stopHalo)
        assertTrue(viewModel.uiState.value.layers.placePins.filter { it.isDot }.all { it.dotAlpha == RouteDotAlpha })

        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.layers.stopHalo)
    }

    @Test
    fun `Route from a stop, then a search result, routes there, and the start's Route button closes it`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val stop = viewModel.uiState.value.layers.stops.first()
        viewModel.onAction(MapAction.MapView.MarkerClick(stop))
        restOnTarget(viewModel)
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        assertEquals(stop.title, viewModel.uiState.value.routeBar?.from)
        assertNull(viewModel.uiState.value.stopCard)

        val prater = PlaceSearchResult("Prater", address = "Leopoldstadt, Wien", location = GeoPoint(48.2166, 16.3958), type = SearchResultType.Place)
        viewModel.onAction(MapAction.Search.ResultClick(prater))
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(stop.title, UiText.Server("Prater")), viewModel.uiState.value.routeBar)
        assertEquals(listOf(GeoPoint(48.2085, 16.3731) to prater.location), routes.pointRoutes)
        // The search result opened no card: the route is what was asked for.
        assertNull(viewModel.uiState.value.placeCard)

        // "To" picked again: an emptied field changes nothing; the keyboard's search on a name typed picks its first result.
        viewModel.onAction(MapAction.PinRoute.EditEnd(isFrom = false))
        testScheduler.advanceUntilIdle()
        val field = assertNotNull(viewModel.uiState.value.search).query
        field.clearText()
        viewModel.onAction(MapAction.Search.QueryChanged(""))
        viewModel.onAction(MapAction.PinRoute.SubmitEnd)
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(stop.title, to = null, isEditing = true), viewModel.uiState.value.routeBar)
        assertEquals(1, routes.pointRoutes.size)
        field.setTextAndPlaceCursorAtEnd("Vi")
        viewModel.onAction(MapAction.Search.QueryChanged("Vi"))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.PinRoute.SubmitEnd)
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(stop.title, UiText.Server("Vienna")), viewModel.uiState.value.routeBar)
        assertEquals(GeoPoint(48.2085, 16.3731) to GeoPoint(48.2082, 16.3738), routes.pointRoutes.last())

        // The start's card shows its Route button on; a tap closes the route and the bar.
        viewModel.onAction(MapAction.MapView.MarkerClick(stop))
        restOnTarget(viewModel)
        assertEquals(true, viewModel.uiState.value.stopCard?.routes?.isRouteOn)
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.routeBar)
        assertNull(viewModel.uiState.value.pointRouteCard)
    }

    @Test
    fun `the bar's close cancels a start picked, and the day's route replaces it`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.2085, 16.3731), GeoPoint(48.2104, 16.3655))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val oper = MapPlace("a", "Oper", PlaceCategory("attraction"), GeoPoint(48.2031, 16.3691), isPindover = false, hotCount = 0, prominence = 80)
        viewModel.onAction(MapAction.MapView.PlacePinClick(oper))
        viewModel.onAction(MapAction.PinRoute.Route)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.PinRoute.Close)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.routeBar)
        assertNull(viewModel.uiState.value.search)
        assertEquals(emptyList(), viewModel.uiState.value.endHalos)

        viewModel.onAction(MapAction.MapView.PlacePinClick(oper))
        viewModel.onAction(MapAction.PinRoute.Route)
        viewModel.onAction(MapAction.Plan.ToggleRoute)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.routeBar)
        assertEquals(true, viewModel.uiState.value.stopsCard?.isRouteOn)
    }

    @Test
    fun `Go here routes from where I am, and asks for the location while it is unknown`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val oper = MapPlace("a", "Oper", PlaceCategory("attraction"), GeoPoint(48.2031, 16.3691), isPindover = false, hotCount = 0, prominence = 80)
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        viewModel.onAction(MapAction.MapView.PlacePinClick(oper))
        restOnTarget(viewModel)
        assertEquals(false, viewModel.uiState.value.placeCard?.routes?.hasLocation)

        viewModel.events.test {
            viewModel.onAction(MapAction.PinRoute.GoHere)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.RequestPermission, awaitItem())
        }
        assertNotNull(viewModel.uiState.value.message)
        assertNull(viewModel.uiState.value.routeBar)

        val me = Coordinates(48.2000, 16.3700)
        fakeLocationRepository.locationResult = me.asSuccess()
        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.PinRoute.GoHere)
        testScheduler.advanceUntilIdle()
        assertEquals(RouteBarState(UiText.Resource(Res.string.map_route_my_location), UiText.Server("Oper")), viewModel.uiState.value.routeBar)
        assertEquals(listOf(GeoPoint(me.latitude, me.longitude) to oper.location), routes.pointRoutes)
        // Where I am is no place.
        assertEquals(listOf<Pair<String?, String?>>(null to "a"), routes.pointRoutePlaces)
        // Only the destination has a halo: where I am has my own dot.
        assertEquals(listOf(oper.location), viewModel.uiState.value.endHalos)

        // On again on the pin's card: Go here is on, and a tap closes it.
        viewModel.onAction(MapAction.MapView.PlacePinClick(oper))
        restOnTarget(viewModel)
        assertEquals(true, viewModel.uiState.value.placeCard?.routes?.isGoHereOn)
        viewModel.onAction(MapAction.PinRoute.GoHere)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.routeBar)
        assertNull(viewModel.uiState.value.pointRouteCard)
    }

    @Test
    fun `the best order shows first and is saved on apply`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.20, 16.37), GeoPoint(48.30, 16.37), GeoPoint(48.21, 16.37))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val (first, far, near) = viewModel.uiState.value.layers.stops.map { it.id }
        assertEquals(true, viewModel.uiState.value.stopsCard?.canFindBestOrder)

        viewModel.onAction(MapAction.Plan.FindBestOrder)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(first, near, far), viewModel.uiState.value.bestOrder?.stops?.map { it.id })
        assertEquals(listOf(first, far, near), viewModel.uiState.value.layers.stops.map { it.id })

        viewModel.onAction(MapAction.Dialog.ApplyBestOrder)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.bestOrder)
        assertEquals(listOf(first, near, far), viewModel.uiState.value.layers.stops.map { it.id })
    }

    @Test
    fun `stops already in the best order say so`() = runTest(testDispatcher) {
        addStops(GeoPoint(48.20, 16.37), GeoPoint(48.21, 16.37), GeoPoint(48.30, 16.37))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Plan.FindBestOrder)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.bestOrder)
        val note = assertIs<UiText.Note>(viewModel.uiState.value.message?.text)
        assertEquals(Res.string.map_best_order_already, assertIs<UiText.Resource>(note.text).resource)
    }

    @Test
    fun `a fit keeps a few streets around a single stop`() {
        val fit = CameraCommand.fit(listOf(Coordinates(48.2, 16.37)))
        assertEquals(0.005, fit.bounds.north - fit.bounds.south, 1e-9)
        assertEquals(0.005, fit.bounds.east - fit.bounds.west, 1e-9)
        assertEquals(48.2, (fit.bounds.north + fit.bounds.south) / 2, 1e-9)

        val wide = CameraCommand.fit(listOf(Coordinates(48.0, 16.0), Coordinates(48.5, 16.6)))
        assertEquals(GeoBounds(48.0, 16.0, 48.5, 16.6), wide.bounds)
    }
}

/** The trips of [backend], counting how many watch a trip now and how often a trip was asked for. */
private class WatchedTrips(private val backend: FakeTripBackend) : TripRepository by backend {
    var watching = 0
    var refreshes = 0

    override fun observeTrip(tripId: String): Flow<TripDetails?> =
        backend.observeTrip(tripId).onStart { watching++ }.onCompletion { watching-- }

    override suspend fun refreshTrip(tripId: String): AppResult<TripDetails, DataError.Network> {
        refreshes++
        return backend.refreshTrip(tripId)
    }
}

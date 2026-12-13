package com.falcon.tripingly.feature.map.presentation.spotlight

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import app.cash.turbine.test
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.common.result.asSuccess
import com.falcon.tripingly.core.data.account.FakeAccountBackend
import com.falcon.tripingly.core.data.billing.FakeProRepository
import com.falcon.tripingly.core.data.config.FakeAppConfigRepository
import com.falcon.tripingly.core.data.photos.FakePhotoRepository
import com.falcon.tripingly.core.data.places.FakePlaceRepository
import com.falcon.tripingly.core.data.places.FakeSpotRepository
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.core.data.routing.FakeRouteRepository
import com.falcon.tripingly.core.data.routing.RouteRepository
import com.falcon.tripingly.core.data.social.FakeSocialRepository
import com.falcon.tripingly.core.data.trips.FakeTripBackend
import com.falcon.tripingly.core.location.GetCurrentLocationUseCase
import com.falcon.tripingly.core.location.LocationRepository
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.location.permission.LocationPermission
import com.falcon.tripingly.core.model.account.ProfileUpdate
import com.falcon.tripingly.core.model.config.AppConfig
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.PlaceSearch
import com.falcon.tripingly.core.model.place.PlaceSquare
import com.falcon.tripingly.core.model.place.PlacesInView
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.route.ROUTES_ENTITLEMENT
import com.falcon.tripingly.core.model.route.RoutePlan
import com.falcon.tripingly.core.model.route.TransitTime
import com.falcon.tripingly.core.model.route.TravelMode
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.feature.map.presentation.component.PinEnd
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapEvent
import com.falcon.tripingly.feature.map.presentation.map.MapSheet
import com.falcon.tripingly.feature.map.presentation.map.PinAdd
import com.falcon.tripingly.feature.map.presentation.map.PointRouteCardState
import com.falcon.tripingly.feature.map.presentation.map.state.KeptCamera
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SpotlightViewModelTest {

    private lateinit var testDispatcher: TestDispatcher
    private lateinit var places: SpotlightPlaces
    private lateinit var session: FakeAccountBackend
    private val spots = FakeSpotRepository()
    private val social = FakeSocialRepository()
    private val routes = RecordingRoutes()

    /** The fake's sights plus a new spot by the Louvre in every square around it, keeping the squares asked for. */
    private class SpotlightPlaces(private val fake: FakePlaceRepository = FakePlaceRepository()) : PlaceRepository by fake {
        val askedSquares = mutableListOf<PlaceSquare>()
        /** Whether each search asked Spotlight's places. */
        val searchSpotlightFlags = mutableListOf<Boolean>()

        override suspend fun search(query: String, near: GeoPoint?, isSpotlight: Boolean): AppResult<PlaceSearch, DataError.Network> {
            searchSpotlightFlags += isSpotlight
            return fake.search(query, near)
        }

        override suspend fun placesIn(squares: Collection<PlaceSquare>): AppResult<Map<PlaceSquare, PlacesInView>, DataError.Network> {
            askedSquares += squares
            return AppResult.Success(loadedPlacesIn(squares))
        }

        override suspend fun loadedPlacesIn(squares: Collection<PlaceSquare>): Map<PlaceSquare, PlacesInView> =
            fake.loadedPlacesIn(squares).mapValues { (square, inView) ->
                val bounds = square.bounds
                val isIn = FRESH.location.lat >= bounds.south && FRESH.location.lat < bounds.north &&
                    FRESH.location.lng >= bounds.west && FRESH.location.lng < bounds.east
                if (isIn && square.name == null && (square.categories.isEmpty() || FRESH.category in square.categories)) inView.copy(places = inView.places + FRESH) else inView
            }
    }

    /** Straight lines, keeping the ends of every route between two points asked for. */
    private class RecordingRoutes(private val fake: FakeRouteRepository = FakeRouteRepository()) : RouteRepository by fake {
        val pointRoutes = mutableListOf<Pair<GeoPoint, GeoPoint>>()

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
            return fake.route(from, to, mode, tripId, fromPlaceId, toPlaceId, time, categories)
        }
    }

    private class FixedLocationRepository : LocationRepository {
        override fun getLocationStream(): Flow<AppResult<Coordinates, DataError.Location>> = flowOf(HERE.asSuccess())
    }

    @BeforeTest
    fun setUp() = runTest {
        testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        places = SpotlightPlaces()
        session = FakeAccountBackend(today = { LocalDate(2026, 12, 13) }).also {
            it.signInForDevelopment("me", "Me")
            it.updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
            it.accept((it.legalDocuments("en") as AppResult.Success).data)
        }
    }

    private suspend fun proSession() = FakeAccountBackend(today = { LocalDate(2026, 12, 13) }, entitlements = setOf(ROUTES_ENTITLEMENT)).also {
        it.signInForDevelopment("me", "Me")
        it.updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
        it.accept((it.legalDocuments("en") as AppResult.Success).data)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(keptCamera: KeptCamera? = null) = SpotlightViewModel(
        keptCamera = keptCamera,
        placeRepository = places,
        socialRepository = social,
        spotRepository = spots,
        tripRepository = FakeTripBackend(),
        markerRepository = FakeTripBackend(),
        routeRepository = routes,
        appConfigRepository = FakeAppConfigRepository(AppConfig()),
        sessionRepository = session,
        proRepository = FakeProRepository(session, backgroundScope),
        getCurrentLocationUseCase = GetCurrentLocationUseCase(FixedLocationRepository()),
        photoRepository = FakePhotoRepository(),
        computation = testDispatcher,
    ).also { viewModel -> backgroundScope.launch { viewModel.uiState.collect {} } }

    @Test
    fun `Spotlight has no fit button while nothing shows to fit`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertEquals(false, viewModel.uiState.value.canFit)
    }

    @Test
    fun `a pin pulled onto another on Spotlight shows the route between them`() = runTest(testDispatcher) {
        session = proSession()
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val from = MapPlace("a", "Belvedere", PlaceCategory("museum"), GeoPoint(48.1915, 16.3809), isTripinly = false, hotCount = 0, prominence = 80)
        val to = MapPlace("b", "Prater", PlaceCategory("park"), GeoPoint(48.2166, 16.3958), isTripinly = false, hotCount = 0, prominence = 80)

        viewModel.onAction(MapAction.MapView.PinDrop(PinEnd.Place(from), PinEnd.Place(to)))
        testScheduler.advanceUntilIdle()

        val card = assertNotNull(viewModel.uiState.value.plan as? PointRouteCardState)
        assertEquals(from to to, card.from to card.to)
        assertEquals(listOf(from.location to to.location), routes.pointRoutes)
        assertTrue(viewModel.uiState.value.canFit)
    }

    @Test
    fun `a free user's pin drop on Spotlight opens the paywall`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val from = MapPlace("a", "Belvedere", PlaceCategory("museum"), GeoPoint(48.1915, 16.3809), isTripinly = false, hotCount = 0, prominence = 80)
        val to = MapPlace("b", "Prater", PlaceCategory("park"), GeoPoint(48.2166, 16.3958), isTripinly = false, hotCount = 0, prominence = 80)

        viewModel.events.test {
            viewModel.onAction(MapAction.MapView.PinDrop(PinEnd.Place(from), PinEnd.Place(to)))
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.OpenPaywall, awaitItem())
        }
        assertNull(viewModel.uiState.value.plan as? PointRouteCardState)
        assertTrue(routes.pointRoutes.isEmpty())
    }

    @Test
    fun `Spotlight opens where I am once the device tells`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()

        val camera = viewModel.uiState.value.camera
        assertTrue(camera.isReady)
        assertEquals(HERE, camera.target)
        assertEquals(14f, camera.zoom)
    }

    @Test
    fun `never asked Spotlight shows at once and asks for the location then goes to me once allowed`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        val events = mutableListOf<MapEvent>()
        backgroundScope.launch { viewModel.events.collect { events += it } }
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        testScheduler.runCurrent()

        assertTrue(viewModel.uiState.value.camera.isReady)
        assertEquals(listOf<MapEvent>(MapEvent.RequestPermission), events)

        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()
        assertEquals(HERE, viewModel.uiState.value.camera.target)
        assertEquals(14f, viewModel.uiState.value.camera.zoom)
    }

    @Test
    fun `a map moved by hand before the answer stays where it is`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        backgroundScope.launch { viewModel.events.collect {} }
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        testScheduler.runCurrent()
        val before = viewModel.uiState.value.camera.target

        viewModel.onAction(MapAction.MapView.UserMove)
        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Granted))
        testScheduler.advanceUntilIdle()
        assertEquals(before, viewModel.uiState.value.camera.target)
    }

    @Test
    fun `a refusal of the ask on open says nothing`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        backgroundScope.launch { viewModel.events.collect {} }
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        testScheduler.runCurrent()

        viewModel.onAction(MapAction.Location.PermissionResult(LocationPermission.Blocked))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.message)
        assertNull(viewModel.uiState.value.dialog)
    }

    @Test
    fun `asked before and refused Spotlight opens as it is without asking again`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        viewModel.events.let { events -> backgroundScope.launch { events.collect { error("asked: $it") } } }
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.ShouldExplain))
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.camera.isReady)
    }

    @Test
    fun `back on the stack Spotlight opens where its camera was`() = runTest(testDispatcher) {
        val kept = KeptCamera(Coordinates(48.2082, 16.3738), 12f)
        val viewModel = viewModel(keptCamera = kept)
        testScheduler.advanceUntilIdle()

        val camera = viewModel.uiState.value.camera
        assertEquals(kept.target, camera.target)
        assertEquals(kept.zoom, camera.zoom)
    }

    @Test
    fun `Spotlight asks for its own squares and New shows only the new spots in view`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.86, 2.32), 15f, PARIS_CENTER))
        testScheduler.advanceUntilIdle()
        fun pins() = viewModel.uiState.value.layers.placePins.associate { it.place.name to it.place.isNew }

        assertTrue(places.askedSquares.isNotEmpty())
        assertTrue(places.askedSquares.all { it.isSpotlight })
        // A new spot keeps its flame badge on Spotlight.
        assertEquals(mapOf("Eiffel Tower" to false, "Louvre" to false, "Fresh spot" to true), pins())
        assertEquals(true, viewModel.uiState.value.placeFilter?.hasNewChip)

        viewModel.onAction(MapAction.PlaceFilter.Toggle)
        viewModel.onAction(MapAction.PlaceFilter.ToggleNewSpots)
        testScheduler.advanceUntilIdle()
        val filter = assertNotNull(viewModel.uiState.value.placeFilter)
        assertTrue(filter.showsNewSpots)
        // A filter: the circle is lit for it too, and no cluster counts other places.
        assertTrue(filter.isActive)
        assertEquals(setOf("Fresh spot"), pins().keys)
        assertTrue(viewModel.uiState.value.layers.placeClusters.isEmpty())

        // A kind picked instead: New goes, the kind's places show.
        viewModel.onAction(MapAction.PlaceFilter.ToggleCategory(PlaceCategory("museum")))
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.placeFilter!!.showsNewSpots)
        assertEquals(setOf("Louvre"), pins().keys)

        // New again, then My spots instead: one filter at a time.
        viewModel.onAction(MapAction.PlaceFilter.ToggleNewSpots)
        viewModel.onAction(MapAction.PlaceFilter.ToggleMySpots)
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.placeFilter!!.showsNewSpots)
        assertTrue(viewModel.uiState.value.placeFilter!!.showsMySpots)

        // Off: every place again.
        viewModel.onAction(MapAction.PlaceFilter.ToggleMySpots)
        testScheduler.advanceUntilIdle()
        assertEquals(setOf("Eiffel Tower", "Louvre", "Fresh spot"), pins().keys)
        assertFalse(viewModel.uiState.value.placeFilter!!.isActive)
    }

    @Test
    fun `Spotlight searches Spotlight's places while typing and on the search key`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.Search.Open)
        testScheduler.runCurrent()
        // The search key before the typed search answers searches itself.
        viewModel.uiState.value.search!!.query.setTextAndPlaceCursorAtEnd("Eiff")
        viewModel.onAction(MapAction.Search.QueryChanged("Eiff"))
        viewModel.onAction(MapAction.Search.Submit)
        testScheduler.advanceUntilIdle()
        // Typing again searches as the letters come.
        viewModel.uiState.value.search!!.query.setTextAndPlaceCursorAtEnd("Lou")
        viewModel.onAction(MapAction.Search.QueryChanged("Lou"))
        testScheduler.advanceUntilIdle()

        assertEquals(2, places.searchSpotlightFlags.size)
        assertTrue(places.searchSpotlightFlags.all { it })
    }

    @Test
    fun `a tapped pin opens its card with the plus onto one of my trips`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.PlacePinClick(FRESH))
        testScheduler.advanceUntilIdle()
        val camera = viewModel.uiState.value.camera
        viewModel.onAction(MapAction.MapView.CameraRest(camera.target, camera.zoom, null))
        testScheduler.advanceUntilIdle()

        val card = assertNotNull(viewModel.uiState.value.placeCard)
        assertEquals(FRESH.id, card.place.id)
        assertEquals(PinAdd.ToMyTrip, card.add)
        // Its trips row counts every trip with it: none is on screen here.
        assertFalse(card.inOtherTrips)
    }

    @Test
    fun `only the place whose card is open is live`() = runTest(testDispatcher) {
        // Spotlight's pins aren't live, only the one I open (Shahin, 2026-12-13).
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        testScheduler.advanceUntilIdle()
        assertTrue(social.watchedPlaces.isEmpty())

        viewModel.onAction(MapAction.MapView.PlacePinClick(FRESH))
        testScheduler.advanceUntilIdle()
        assertEquals(setOf(FRESH.id), social.watchedPlaces)

        viewModel.onAction(MapAction.MapView.ScreenTouch)
        testScheduler.advanceUntilIdle()
        assertTrue(social.watchedPlaces.isEmpty())
    }

    @Test
    fun `a long press makes a new spot on Spotlight and opens its card`() = runTest(testDispatcher) {
        spots.created = PlaceDetails("new-spot", "Rooftop view", PlaceCategory("viewpoint"), 0, null, null, emptyList(), pin = NEW_PIN).asSuccess()
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.LongClick(Coordinates(48.85, 2.35)))
        testScheduler.runCurrent()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.85, 2.35), 15f, null))
        testScheduler.runCurrent()
        val card = assertNotNull(viewModel.uiState.value.newSpotCard)
        viewModel.onAction(MapAction.NewSpot.PickCategory(PlaceCategory("viewpoint")))
        card.name.setTextAndPlaceCursorAtEnd("Rooftop view")
        viewModel.onAction(MapAction.NewSpot.Create)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("create:Rooftop view:false"), spots.calls.filter { it.startsWith("create") })
        assertEquals(GeoPoint(48.85, 2.35), spots.lastNewSpots.single().location)
        assertEquals(PlaceCategory("viewpoint"), spots.lastNewSpots.single().category)
        assertNull(viewModel.uiState.value.newSpotCard)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun `a new spot near a similar one asks first and Mine is new makes it anyway`() = runTest(testDispatcher) {
        spots.created = AppResult.Error(DataError.Network.Api(409, SpotErrorCodes.SIMILAR_SPOTS_FOUND, "Similar spots nearby."))
        spots.similar = AppResult.Success(listOf(SimilarSpot(FRESH, description = null, photoThumbUrls = emptyList(), tripCount = 0)))
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.LongClick(Coordinates(48.85, 2.35)))
        testScheduler.runCurrent()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.85, 2.35), 15f, null))
        testScheduler.runCurrent()
        assertNotNull(viewModel.uiState.value.newSpotCard).name.setTextAndPlaceCursorAtEnd("Fresh spot")
        viewModel.onAction(MapAction.NewSpot.Create)
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.sheet is MapSheet.SimilarSpots)
        // Nothing made yet: the card keeps what was typed.
        assertNotNull(viewModel.uiState.value.newSpotCard)

        spots.created = null
        viewModel.onAction(MapAction.NewSpot.MineIsNew)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("create:Fresh spot:false", "similar:Fresh spot", "create:Fresh spot:true"), spots.calls)
        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun `a new spot over the share limit is not made and the card keeps what was typed`() = runTest(testDispatcher) {
        spots.created = AppResult.Error(DataError.Network.Api(403, SpotErrorCodes.SPOT_MAP_LIMIT, "Wait a little."))
        val viewModel = viewModel()
        viewModel.onAction(MapAction.Location.PermissionChecked(LocationPermission.NotAsked))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(MapAction.MapView.LongClick(Coordinates(48.85, 2.35)))
        testScheduler.runCurrent()
        viewModel.onAction(MapAction.MapView.CameraRest(Coordinates(48.85, 2.35), 15f, null))
        testScheduler.runCurrent()
        assertNotNull(viewModel.uiState.value.newSpotCard).name.setTextAndPlaceCursorAtEnd("Rooftop view")
        viewModel.onAction(MapAction.NewSpot.Create)
        testScheduler.advanceUntilIdle()

        val card = assertNotNull(viewModel.uiState.value.newSpotCard)
        assertEquals("Rooftop view", card.name.text.toString())
        assertFalse(card.isChecking)
        assertNotNull(viewModel.uiState.value.message)
        assertEquals(listOf("create:Rooftop view:false"), spots.calls)
    }

    private companion object {
        val HERE = Coordinates(48.8566, 2.3522)
        val PARIS_CENTER = GeoBounds(48.84, 2.28, 48.87, 2.35)
        /** Someone's spot new on Spotlight, by the Louvre. */
        val FRESH = MapPlace("fresh", "Fresh spot", PlaceCategory("viewpoint"), GeoPoint(48.861, 2.335), isTripinly = true, hotCount = 0, prominence = 0, isNew = true)
        /** The pin of the spot a long press makes. */
        val NEW_PIN = MapPlace("new-spot", "Rooftop view", PlaceCategory("viewpoint"), GeoPoint(48.85, 2.35), isTripinly = true, hotCount = 0, prominence = 0, isNew = true)
    }
}

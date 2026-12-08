package com.falcon.tripingly.feature.map.presentation.spot

import androidx.compose.ui.unit.dp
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
import kotlin.test.assertIs
import com.falcon.tripingly.core.common.result.map
import com.falcon.tripingly.feature.map.presentation.map.MapSheet
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.core.model.place.SpotEdit
import com.falcon.tripingly.core.model.place.SpotField
import com.falcon.tripingly.core.model.place.MySpot
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.routing.FakeRouteRepository
import com.falcon.tripingly.core.data.routing.RouteRepository
import com.falcon.tripingly.core.data.social.FakeSocialRepository
import com.falcon.tripingly.core.data.social.SocialRepository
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
import com.falcon.tripingly.core.model.route.ROUTES_ENTITLEMENT
import com.falcon.tripingly.core.model.route.RoutePlan
import com.falcon.tripingly.core.model.route.TransitTime
import com.falcon.tripingly.core.model.route.TravelMode
import com.falcon.tripingly.core.model.social.HotState
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.NewTrip
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_add_to_trip_no_trips
import com.falcon.tripingly.feature.map.presentation.component.CameraCommand
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapDialog
import com.falcon.tripingly.feature.map.presentation.map.MapEvent
import com.falcon.tripingly.feature.map.presentation.map.PinAdd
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
class SpotMapViewModelTest {

    private lateinit var testDispatcher: TestDispatcher
    private lateinit var places: CountingPlaceRepository
    private lateinit var social: RefusingSocialRepository
    private lateinit var backend: FakeTripBackend
    private lateinit var session: FakeAccountBackend
    private lateinit var routes: RecordingRouteRepository
    private val spots = FakeSpotRepository()

    /** The fake's sights, counting the details asked for; [failing] answers with an error. */
    private class CountingPlaceRepository(private val fake: FakePlaceRepository = FakePlaceRepository()) : PlaceRepository by fake {
        val detailRequests = mutableListOf<String>()
        var failing = false
        /** Set: the place is my own spot, with this. */
        var mySpot: MySpot? = null

        override suspend fun place(id: String, tripId: String?): AppResult<PlaceDetails, DataError.Network> {
            detailRequests += id
            // As the server answers: my own spot's flame is a count only.
            return if (failing) AppResult.Error(DataError.Network.NoInternet) else fake.place(id).map { it.copy(mySpot = mySpot, canMarkHot = mySpot == null) }
        }
    }

    /** Answers flames as the server would for the Eiffel Tower's 12; refuses them while [hotError] is set. */
    private class RefusingSocialRepository(fake: FakeSocialRepository = FakeSocialRepository()) : SocialRepository by fake {
        var hotError: DataError.Network? = null

        override suspend fun setHot(placeId: String, hot: Boolean): AppResult<HotState, DataError.Network> =
            hotError?.let { AppResult.Error(it) } ?: AppResult.Success(HotState(hot, if (hot) 13 else 12))
    }

    /** The fake's straight lines, keeping the trip each route between two points was asked for. */
    private class RecordingRouteRepository(private val fake: FakeRouteRepository = FakeRouteRepository()) : RouteRepository by fake {
        val pointRouteTrips = mutableListOf<String?>()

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
            pointRouteTrips += tripId
            return fake.route(from, to, mode, tripId, fromPlaceId, toPlaceId, time, categories)
        }
    }

    private class FixedLocationRepository : LocationRepository {
        override fun getLocationStream(): Flow<AppResult<Coordinates, DataError.Location>> = flowOf(Coordinates(48.8566, 2.3522).asSuccess())
    }

    @BeforeTest
    fun setUp() = runTest {
        testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        places = CountingPlaceRepository()
        social = RefusingSocialRepository()
        backend = FakeTripBackend()
        routes = RecordingRouteRepository()
        session = signedIn(setOf(ROUTES_ENTITLEMENT))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun signedIn(entitlements: Set<String>) =
        FakeAccountBackend(today = { LocalDate(2026, 10, 16) }, entitlements = entitlements).also {
            it.signInForDevelopment("me", "Me")
            it.updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
            it.accept((it.legalDocuments("en") as AppResult.Success).data)
        }

    private fun TestScope.viewModel(placeId: String = EIFFEL) = SpotMapViewModel(
        placeId = placeId,
        placeRepository = places,
        socialRepository = social,
        spotRepository = spots,
        tripRepository = backend,
        markerRepository = backend,
        routeRepository = routes,
        appConfigRepository = FakeAppConfigRepository(AppConfig()),
        sessionRepository = session,
        proRepository = FakeProRepository(session, backgroundScope),
        getCurrentLocationUseCase = GetCurrentLocationUseCase(FixedLocationRepository()),
        photoRepository = FakePhotoRepository(),
        computation = testDispatcher,
    ).also { viewModel -> backgroundScope.launch { viewModel.uiState.collect {} } }

    /** The map comes to rest where the camera flew, so the open card opens. */
    private fun TestScope.restOnTarget(viewModel: SpotMapViewModel) {
        testScheduler.advanceUntilIdle()
        val camera = viewModel.uiState.value.map.camera
        viewModel.onMapAction(MapAction.MapView.CameraRest(camera.target, camera.zoom, null))
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun `the resting sheet raises the spot above it, its card opening again where the camera lands`() = runTest(testDispatcher) {
        // Portrait: the spot and its card go to the middle of the map above the open sheet (Shahin, 2026-12-07).
        val viewModel = viewModel()
        restOnTarget(viewModel)
        val spot = assertNotNull(viewModel.uiState.value.map.placeCard).place.location

        viewModel.cameraCommands.test {
            viewModel.onAction(SpotMapAction.SheetRested(200.dp))
            testScheduler.advanceUntilIdle()
            val move = assertIs<CameraCommand.MoveTo>(expectMostRecentItem())
            assertTrue(move.target.latitude < spot.lat, "the camera looks south of the spot, so the spot shows higher")
            assertEquals(spot.lng, move.target.longitude, 1e-9)
            assertNull(viewModel.uiState.value.map.placeCard, "closed while the camera moves")
            restOnTarget(viewModel)
            assertEquals(EIFFEL, viewModel.uiState.value.map.placeCard?.place?.id, "open again where it landed")

            viewModel.onAction(SpotMapAction.SheetRested(200.dp))
            testScheduler.advanceUntilIdle()
            expectNoEvents()

            // The fit button keeps it there.
            viewModel.onMapAction(MapAction.Days.FitDay)
            testScheduler.advanceUntilIdle()
            assertEquals(move.target.latitude, assertIs<CameraCommand.MoveTo>(expectMostRecentItem()).target.latitude, 1e-9)
        }
    }

    @Test
    fun `my own spot public after its days has Edit spot and Take off in the bar`() = runTest(testDispatcher) {
        // Public after its days, still on the map (Shahin, 2026-12-04): its maker can take it off.
        places.mySpot = MySpot(
            SpotState.PUBLIC, isPublic = true, canPublish = false,
            editable = SpotField.entries.toSet(), hiddenReason = null, appeal = null, daysLeft = 0, madeAt = null, tripTitle = null,
            sharedBefore = true,
        )
        val viewModel = viewModel()
        restOnTarget(viewModel)
        assertEquals(SpotState.PUBLIC, viewModel.uiState.value.spot?.mySpot?.state)

        viewModel.onAction(SpotMapAction.EditSpot)
        testScheduler.advanceUntilIdle()
        val sheet = assertIs<MapSheet.EditSpot>(viewModel.uiState.value.map.sheet)
        assertFalse(sheet.hasBack)
        assertEquals("Eiffel Tower", sheet.form.name.text.toString())
        viewModel.onMapAction(MapAction.Sheet.CloseAll)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(SpotMapAction.TakeOff)
        testScheduler.advanceUntilIdle()
        // No trip of mine has a stop on it: the dialog says where it stays.
        assertEquals(MapDialog.TakeSpotOff("Eiffel Tower", myTripCount = 0), viewModel.uiState.value.map.dialog)
        assertTrue(spots.calls.isEmpty())
    }

    @Test
    fun `Delete spot asks first, sends nothing until agreed, then deletes it and goes back`() = runTest(testDispatcher) {
        // A private spot with no stop left still has Delete: only Delete removes a spot (Shahin, 2026-12-04).
        places.mySpot = MySpot(
            SpotState.PRIVATE, isPublic = false, canPublish = true,
            editable = SpotField.entries.toSet(), hiddenReason = null, appeal = null, daysLeft = 0, madeAt = null, tripTitle = null,
            sharedBefore = true,
        )
        val viewModel = viewModel()
        restOnTarget(viewModel)

        viewModel.onAction(SpotMapAction.DeleteSpot)
        testScheduler.advanceUntilIdle()
        // No trip of mine has a stop on it: the dialog names none.
        assertEquals(MapDialog.DeleteSpot("Eiffel Tower", null, 0), viewModel.uiState.value.map.dialog)
        viewModel.onMapAction(MapAction.Spot.DismissDelete)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.map.dialog)
        assertTrue(spots.calls.isEmpty())

        viewModel.events.test {
            viewModel.onAction(SpotMapAction.DeleteSpot)
            viewModel.onMapAction(MapAction.Spot.ConfirmDelete)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.NavigateBack, awaitItem())
        }
        assertEquals(listOf("delete:$EIFFEL"), spots.calls)
    }

    @Test
    fun `a refused Delete spot keeps the spot map and says why`() = runTest(testDispatcher) {
        places.mySpot = MySpot(
            SpotState.HOT, isPublic = true, canPublish = false,
            editable = setOf(SpotField.DESCRIPTION), hiddenReason = null, appeal = null, daysLeft = null, madeAt = null, tripTitle = null,
        )
        val viewModel = viewModel()
        restOnTarget(viewModel)
        spots.unit = AppResult.Error(DataError.Network.NoInternet)

        viewModel.onAction(SpotMapAction.DeleteSpot)
        viewModel.onMapAction(MapAction.Spot.ConfirmDelete)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("delete:$EIFFEL"), spots.calls)
        assertNotNull(viewModel.uiState.value.spot)
        assertNotNull(viewModel.uiState.value.map.message)
    }

    @Test
    fun `my spot taken off the map goes back on from its card in one tap, without Edit spot or what goes public`() = runTest(testDispatcher) {
        places.mySpot = MySpot(
            SpotState.PRIVATE, isPublic = false, canPublish = true,
            editable = SpotField.entries.toSet(), hiddenReason = null, appeal = null, daysLeft = 0, madeAt = null, tripTitle = null,
            sharedBefore = true,
        )
        val viewModel = viewModel()
        restOnTarget(viewModel)

        spots.details = AppResult.Success(
            PlaceDetails(EIFFEL, "Eiffel Tower", PlaceCategory("landmark"), 12, null, null, emptyList(), showsHot = true, mySpot = places.mySpot?.copy(state = SpotState.HOT, isPublic = true)),
        )
        viewModel.onAction(SpotMapAction.PutBack)
        testScheduler.advanceUntilIdle()

        assertEquals(SpotEdit(isPublic = true), spots.lastEdits.single())
        assertNull(viewModel.uiState.value.map.sheet)
        assertEquals(SpotState.HOT, viewModel.uiState.value.spot?.mySpot?.state)
    }

    @Test
    fun `the spot opens on its pin with its card, its name and flames in the header`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        restOnTarget(viewModel)

        val state = viewModel.uiState.value
        assertEquals("Eiffel Tower", state.spot?.name)
        assertEquals(12, state.spot?.hotCount)
        assertEquals(Coordinates(48.8584, 2.2945), state.map.camera.target)
        assertEquals(EIFFEL, state.map.placeCard?.place?.id)
        // Its + puts it on one of my trips.
        assertEquals(PinAdd.ToMyTrip, state.map.placeCard?.add)
        assertEquals(EIFFEL, state.map.layers.selectedPlace?.id)
        // Asked for once: its card doesn't ask again.
        assertEquals(listOf(EIFFEL), places.detailRequests)
    }

    @Test
    fun `a spot that doesn't load shows the error, and retry loads it`() = runTest(testDispatcher) {
        places.failing = true
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.spot)
        assertNotNull(viewModel.uiState.value.loadError)

        places.failing = false
        viewModel.onAction(SpotMapAction.Retry)
        restOnTarget(viewModel)
        assertNull(viewModel.uiState.value.loadError)
        assertEquals("Eiffel Tower", viewModel.uiState.value.spot?.name)
    }

    @Test
    fun `my own spot's flame shows its count greyed, and a tap changes nothing`() = runTest(testDispatcher) {
        places.mySpot = MySpot(SpotState.NEW, isPublic = true, canPublish = true, editable = emptySet(), hiddenReason = null, appeal = null, daysLeft = null, madeAt = null, tripTitle = null)
        val viewModel = viewModel()
        restOnTarget(viewModel)
        val spot = assertNotNull(viewModel.uiState.value.spot)
        assertTrue(spot.showsHot)
        assertFalse(spot.canMarkHot)

        viewModel.onAction(SpotMapAction.ToggleHot)
        testScheduler.advanceUntilIdle()
        assertEquals(spot.isHot, viewModel.uiState.value.spot?.isHot)
        assertEquals(spot.hotCount, viewModel.uiState.value.spot?.hotCount)
    }

    @Test
    fun `the flame shows at once, and a refusal puts it back`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        restOnTarget(viewModel)

        viewModel.onAction(SpotMapAction.ToggleHot)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.spot?.isHot)
        assertEquals(13, viewModel.uiState.value.spot?.hotCount)
        // The card counts the same.
        assertEquals(13, viewModel.uiState.value.map.placeCard?.details?.hotCount)

        social.hotError = DataError.Network.NoInternet
        viewModel.onAction(SpotMapAction.ToggleHot)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.spot?.isHot)
        assertNotNull(viewModel.uiState.value.map.message)
    }

    @Test
    fun `a touch closes the card and keeps the pin, the fit button brings the card back`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        restOnTarget(viewModel)

        viewModel.onMapAction(MapAction.MapView.ScreenTouch)
        testScheduler.advanceUntilIdle()
        val touched = viewModel.uiState.value.map
        assertNull(touched.placeCard)
        assertTrue(touched.layers.placePins.any { it.place.id == EIFFEL })

        viewModel.onMapAction(MapAction.Days.FitDay)
        restOnTarget(viewModel)
        assertEquals(EIFFEL, viewModel.uiState.value.map.placeCard?.place?.id)
    }

    @Test
    fun `Around's ring first opens to fit the view, as on the trip map`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        restOnTarget(viewModel)
        // Zoomed in on the spot: about 1000 m tall and 1470 m wide, so 0.3 of the height (not the 500 m it opened at before).
        val view = GeoBounds(south = 48.8539, west = 2.2850, north = 48.8629, east = 2.3050)
        viewModel.onMapAction(MapAction.MapView.CameraRest(Coordinates(48.8584, 2.2945), 17f, view))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(SpotMapAction.Around)
        testScheduler.advanceUntilIdle()

        assertEquals(300, viewModel.uiState.value.map.aroundRing?.radiusMeters)
    }

    @Test
    fun `Around opens around the spot, a place found opens a card of its own, and closing it brings the spot back`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        restOnTarget(viewModel)

        viewModel.onAction(SpotMapAction.Around)
        testScheduler.advanceUntilIdle()
        val around = viewModel.uiState.value.map
        assertEquals(Coordinates(48.8584, 2.2945), around.aroundRing?.center)
        assertNull(around.placeCard)
        assertEquals(true, viewModel.uiState.value.spot?.routes?.isAroundOn)

        val louvre = MapPlace("fake-louvre", "Louvre", PlaceCategory("museum"), GeoPoint(48.8606, 2.3376), isTripinly = true, hotCount = 8, prominence = 97)
        viewModel.onMapAction(MapAction.Around.PlaceClick(louvre))
        restOnTarget(viewModel)
        // View only: nothing to add.
        assertEquals("fake-louvre", viewModel.uiState.value.map.placeCard?.place?.id)
        assertNull(viewModel.uiState.value.map.placeCard?.add)

        val moves = mutableListOf<CameraCommand>()
        backgroundScope.launch { viewModel.cameraCommands.collect { moves += it } }
        viewModel.onMapAction(MapAction.Around.Close)
        restOnTarget(viewModel)
        assertNull(viewModel.uiState.value.map.aroundRing)
        assertEquals(EIFFEL, viewModel.uiState.value.map.placeCard?.place?.id)
        // The camera waits for the map without Around's card, so the pin lands under where its card opens.
        assertTrue(moves.last() is CameraCommand.MoveAfterLayout)
    }

    @Test
    fun `Around closing brings the spot's card back only once the camera has landed on the spot`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        restOnTarget(viewModel)
        viewModel.onAction(SpotMapAction.Around)
        testScheduler.advanceUntilIdle()

        viewModel.onMapAction(MapAction.Around.Close)
        testScheduler.advanceUntilIdle()
        // The camera already points at the spot, but the sheet going moves the map's middle: the pin isn't there yet.
        assertNull(viewModel.uiState.value.map.placeCard)
        val zoom = viewModel.uiState.value.map.camera.zoom
        // The map rests once as the sheet goes, before the camera flies back to the spot.
        viewModel.onMapAction(MapAction.MapView.CameraRest(Coordinates(48.8620, 2.2945), zoom, null))
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.map.placeCard)

        viewModel.onMapAction(MapAction.MapView.CameraRest(Coordinates(48.8584, 2.2945), zoom, null))
        testScheduler.advanceUntilIdle()
        assertEquals(EIFFEL, viewModel.uiState.value.map.placeCard?.place?.id)
    }

    @Test
    fun `the fit button keeps an open card open and only zooms in on the spot`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        restOnTarget(viewModel)
        // Zoomed out, then the pin tapped: its card opens where the map is.
        val spot = assertNotNull(viewModel.uiState.value.map.layers.selectedPlace)
        viewModel.onMapAction(MapAction.MapView.CameraRest(Coordinates(48.8584, 2.2945), 14f, null))
        viewModel.onMapAction(MapAction.MapView.PlacePinClick(spot))
        testScheduler.advanceUntilIdle()
        assertEquals(EIFFEL, viewModel.uiState.value.map.placeCard?.place?.id)

        viewModel.onMapAction(MapAction.Days.FitDay)
        testScheduler.advanceUntilIdle()
        // Open all along, no waiting for the camera to rest.
        assertEquals(EIFFEL, viewModel.uiState.value.map.placeCard?.place?.id)
        assertEquals(16f, viewModel.uiState.value.map.camera.zoom)
    }

    @Test
    fun `Go here routes from me to the spot without a trip, and a second tap closes it with the card back`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        viewModel.onMapAction(MapAction.Location.PermissionChecked(LocationPermission.Granted))
        restOnTarget(viewModel)

        viewModel.onAction(SpotMapAction.GoHere)
        testScheduler.advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.spot?.routes?.isGoHereOn)
        // The spot map has no trip to leave out of the places along the way.
        assertEquals(listOf<String?>(null), routes.pointRouteTrips)

        viewModel.onAction(SpotMapAction.GoHere)
        restOnTarget(viewModel)
        assertEquals(false, viewModel.uiState.value.spot?.routes?.isGoHereOn)
        assertEquals(EIFFEL, viewModel.uiState.value.map.placeCard?.place?.id)
    }

    @Test
    fun `Go here and Around are Tripinly Pro, so without it the paywall opens`() = runTest(testDispatcher) {
        session = signedIn(entitlements = emptySet())
        val viewModel = viewModel()
        restOnTarget(viewModel)
        viewModel.events.test {
            viewModel.onAction(SpotMapAction.GoHere)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.OpenPaywall, awaitItem())
            viewModel.onAction(SpotMapAction.Around)
            testScheduler.advanceUntilIdle()
            assertEquals(MapEvent.OpenPaywall, awaitItem())
        }
        assertNull(viewModel.uiState.value.map.aroundRing)
        // The card stays as it was.
        assertEquals(EIFFEL, viewModel.uiState.value.map.placeCard?.place?.id)
    }

    @Test
    fun `the bar's + is about the spot also while its card is closed, and leaves the map as it was`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        restOnTarget(viewModel)
        viewModel.onMapAction(MapAction.MapView.ScreenTouch)
        testScheduler.advanceUntilIdle()

        // Without trips of mine there is nowhere to add it to.
        viewModel.onAction(SpotMapAction.Add)
        testScheduler.advanceUntilIdle()
        assertEquals<UiText?>(UiText.Resource(Res.string.map_add_to_trip_no_trips), viewModel.uiState.value.map.message?.text)
        assertNull(viewModel.uiState.value.map.placeCard)
        assertFalse(viewModel.uiState.value.map.layers.selectedPlace?.id == EIFFEL)
    }

    @Test
    fun `once the spot goes on one of my trips its trips row is asked for again`() = runTest(testDispatcher) {
        val mine = (backend.createTrip(NewTrip("Mine", LocalDate(2024, 2, 1), LocalDate(2024, 2, 2))) as AppResult.Success).data
        val viewModel = viewModel()
        restOnTarget(viewModel)
        val asked = places.detailRequests.count { it == EIFFEL }

        viewModel.onAction(SpotMapAction.Add)
        testScheduler.advanceUntilIdle()
        viewModel.onMapAction(MapAction.Sheet.PickTrip(mine.trip.id))
        testScheduler.advanceUntilIdle()
        viewModel.onMapAction(MapAction.Sheet.PickDay(mine.days[0].id))
        testScheduler.advanceUntilIdle()

        assertEquals(asked + 1, places.detailRequests.count { it == EIFFEL })
    }

    private companion object {
        const val EIFFEL = "fake-eiffel"
    }
}

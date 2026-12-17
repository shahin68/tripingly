package com.falcon.tripingly.feature.map.presentation.spot

import androidx.compose.ui.unit.dp
import app.cash.turbine.test
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.common.result.asSuccess
import com.falcon.tripingly.core.common.result.map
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
import com.falcon.tripingly.core.model.place.MySpot
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.RealQuestion
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.place.SpotField
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.core.model.route.ROUTES_ENTITLEMENT
import com.falcon.tripingly.core.model.route.RoutePlan
import com.falcon.tripingly.core.model.route.TransitTime
import com.falcon.tripingly.core.model.route.TravelMode
import com.falcon.tripingly.core.model.social.HotState
import com.falcon.tripingly.core.model.social.PlaceLiveChange
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.NewTrip
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_add_to_trip_no_trips
import com.falcon.tripingly.feature.map.presentation.component.CameraCommand
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapDialog
import com.falcon.tripingly.feature.map.presentation.map.MapEvent
import com.falcon.tripingly.feature.map.presentation.map.MapSheet
import com.falcon.tripingly.feature.map.presentation.map.PinAdd
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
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
        /** Set: "Is this spot real?" shows on it. */
        var realQuestion: RealQuestion? = null
        /** An OpenStreetMap place instead of a spot on Spotlight (the fake's sights are spots, with two comments). */
        var isFromOsm = false
        /** Its public album takes my photos. */
        var canAddPhotos = true
        /** Hot on Spotlight now, and a community spot. */
        var hot = false
        var community = false

        override suspend fun place(id: String, tripId: String?): AppResult<PlaceDetails, DataError.Network> {
            detailRequests += id
            // As the server answers: my own spot's flame is a count only.
            return if (failing) AppResult.Error(DataError.Network.NoInternet) else fake.place(id).map {
                it.copy(mySpot = mySpot, canMarkHot = mySpot == null, realQuestion = realQuestion, isFromOsm = isFromOsm, commentCount = 2, canAddPhotos = canAddPhotos, hot = hot, community = community)
            }
        }
    }

    /** Answers flames as the server would for the Eiffel Tower's 12; refuses them while [hotError] is set. */
    private class RefusingSocialRepository(val fake: FakeSocialRepository = FakeSocialRepository()) : SocialRepository by fake {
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

    private fun TestScope.viewModel(placeId: String = EIFFEL, showComments: Boolean = false) = SpotMapViewModel(
        placeId = placeId,
        showComments = showComments,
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
    fun `my approved spot has Edit spot in the bar and no Put on Spotlight`() = runTest(testDispatcher) {
        // Approved by votes, it stays on Spotlight (Two worlds, 2026-12-13): nothing to put on it.
        places.mySpot = MySpot(
            SpotState.APPROVED, isPublic = true, canPublish = false,
            editable = SpotField.entries.toSet(), hiddenReason = null, appeal = null, daysLeft = 0, madeAt = null, tripTitle = null,
            sharedBefore = true,
        )
        val viewModel = viewModel()
        restOnTarget(viewModel)
        assertEquals(SpotState.APPROVED, viewModel.uiState.value.spot?.mySpot?.state)

        viewModel.onAction(SpotMapAction.EditSpot)
        testScheduler.advanceUntilIdle()
        val sheet = assertIs<MapSheet.EditSpot>(viewModel.uiState.value.map.sheet)
        assertFalse(sheet.hasBack)
        assertEquals("Eiffel Tower", sheet.form.name.text.toString())
        viewModel.onMapAction(MapAction.Sheet.CloseAll)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(SpotMapAction.PutOnSpotlight)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.map.dialog)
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
        assertEquals(MapDialog.DeleteSpot("Eiffel Tower", keepsStops = false, isLocked = false), viewModel.uiState.value.map.dialog)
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
    fun `my trip spot goes on Spotlight only once Put on Spotlight is agreed`() = runTest(testDispatcher) {
        places.mySpot = MySpot(
            SpotState.PRIVATE, isPublic = false, canPublish = true,
            editable = SpotField.entries.toSet(), hiddenReason = null, appeal = null, daysLeft = null, madeAt = null, tripTitle = null,
        )
        val viewModel = viewModel()
        restOnTarget(viewModel)

        viewModel.onAction(SpotMapAction.PutOnSpotlight)
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.PutOnSpotlight("Eiffel Tower", days = 14), viewModel.uiState.value.map.dialog)
        assertTrue(spots.calls.isEmpty())

        spots.details = AppResult.Success(
            PlaceDetails(EIFFEL, "Eiffel Tower", PlaceCategory("landmark"), 12, null, null, emptyList(), showsHot = true, mySpot = places.mySpot?.copy(state = SpotState.NEW, isPublic = true, canPublish = false)),
        )
        viewModel.onMapAction(MapAction.Spot.ConfirmPutOnSpotlight)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("publish:$EIFFEL:false"), spots.calls)
        assertNull(viewModel.uiState.value.map.dialog)
        assertEquals(SpotState.NEW, viewModel.uiState.value.spot?.mySpot?.state)
        assertNotNull(viewModel.uiState.value.map.message)
    }

    @Test
    fun `the bar's Photos opens the public album without Add where the spot takes no photos of mine`() = runTest(testDispatcher) {
        places.canAddPhotos = false
        val viewModel = viewModel()
        restOnTarget(viewModel)
        // A touch on the map leaves nothing selected: the album still follows the spot's own details.
        viewModel.onMapAction(MapAction.MapView.ScreenTouch)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(SpotMapAction.OpenPhotos)
        testScheduler.advanceUntilIdle()

        assertFalse(assertIs<MapSheet.PlacePhotos>(viewModel.uiState.value.map.sheet).canAdd)
    }

    @Test
    fun `the bar's Photos has Add where the spot takes my photos`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        restOnTarget(viewModel)

        viewModel.onAction(SpotMapAction.OpenPhotos)
        testScheduler.advanceUntilIdle()

        assertTrue(assertIs<MapSheet.PlacePhotos>(viewModel.uiState.value.map.sheet).canAdd)
    }

    @Test
    fun `Put on Spotlight from the bar with a similar spot nearby goes back to the map not to details`() = runTest(testDispatcher) {
        places.mySpot = MySpot(
            SpotState.PRIVATE, isPublic = false, canPublish = true,
            editable = SpotField.entries.toSet(), hiddenReason = null, appeal = null, daysLeft = null, madeAt = null, tripTitle = null,
        )
        val bench = MapPlace("p-bench", "Eiffel view", PlaceCategory("viewpoint"), GeoPoint(48.858, 2.295), isTripinly = true, hotCount = 2, prominence = 0)
        spots.similar = AppResult.Success(listOf(SimilarSpot(bench, description = null, photoThumbUrls = emptyList(), tripCount = 0)))
        spots.details = AppResult.Error(DataError.Network.Api(409, SpotErrorCodes.SIMILAR_SPOTS_FOUND, "Similar spots nearby."))
        val viewModel = viewModel()
        restOnTarget(viewModel)

        viewModel.onAction(SpotMapAction.PutOnSpotlight)
        viewModel.onMapAction(MapAction.Spot.ConfirmPutOnSpotlight)
        testScheduler.advanceUntilIdle()
        assertIs<MapSheet.SimilarSpots>(viewModel.uiState.value.map.sheet)

        // Back: the map as it was, no details nobody opened.
        viewModel.onMapAction(MapAction.Sheet.Back)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.map.sheet)

        viewModel.onAction(SpotMapAction.PutOnSpotlight)
        viewModel.onMapAction(MapAction.Spot.ConfirmPutOnSpotlight)
        testScheduler.advanceUntilIdle()
        spots.details = AppResult.Success(
            PlaceDetails(EIFFEL, "Eiffel Tower", PlaceCategory("landmark"), 12, null, null, emptyList(), showsHot = true, mySpot = places.mySpot?.copy(state = SpotState.NEW, isPublic = true, canPublish = false)),
        )
        viewModel.onMapAction(MapAction.Spot.KeepName)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("publish:$EIFFEL:false", "publish:$EIFFEL:false", "publish:$EIFFEL:true"), spots.calls.filter { it.startsWith("publish") })
        assertNull(viewModel.uiState.value.map.sheet)
        assertEquals(SpotState.NEW, viewModel.uiState.value.spot?.mySpot?.state)
    }

    @Test
    fun `my spot others added to has Leave instead of Delete and leaving asks first`() = runTest(testDispatcher) {
        places.mySpot = MySpot(
            SpotState.HOT, isPublic = true, canPublish = false,
            editable = setOf(SpotField.DESCRIPTION), hiddenReason = null, appeal = null, daysLeft = null, madeAt = null, tripTitle = null,
            canDelete = false, canLeave = true,
        )
        val viewModel = viewModel()
        restOnTarget(viewModel)

        // Delete isn't offered: nothing happens.
        viewModel.onAction(SpotMapAction.DeleteSpot)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.map.dialog)

        viewModel.onAction(SpotMapAction.Leave)
        testScheduler.advanceUntilIdle()
        assertEquals(MapDialog.LeaveSpot("Eiffel Tower"), viewModel.uiState.value.map.dialog)
        assertTrue(spots.calls.isEmpty())

        viewModel.onMapAction(MapAction.Spot.ConfirmLeave)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("leave:$EIFFEL"), spots.calls)
        assertNull(viewModel.uiState.value.map.dialog)
    }

    @Test
    fun `my answer to Is this spot real spins until the server has it and a refusal puts the question back`() = runTest(testDispatcher) {
        places.realQuestion = RealQuestion(canVote = true, myVote = null)
        val viewModel = viewModel()
        restOnTarget(viewModel)
        assertEquals(RealQuestion(canVote = true, myVote = null), viewModel.uiState.value.spot?.realQuestion)

        val gate = CompletableDeferred<Unit>()
        spots.voted = AppResult.Error(DataError.Network.NoInternet)
        spots.voteGate = gate
        viewModel.onAction(SpotMapAction.Vote(real = true))
        testScheduler.advanceUntilIdle()
        // Asked, not answered yet: Yes spins, nothing thanks me before the server has it.
        assertEquals(RealQuestion(canVote = false, myVote = null, sending = true), viewModel.uiState.value.spot?.realQuestion)
        gate.complete(Unit)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("vote:$EIFFEL:true"), spots.calls)
        assertEquals(RealQuestion(canVote = true, myVote = null), viewModel.uiState.value.spot?.realQuestion)
        assertNotNull(viewModel.uiState.value.map.message)
    }

    @Test
    fun `a push about its comments opens them once the spot is there`() = runTest(testDispatcher) {
        // Someone else's spot on Spotlight has its own comments.
        val viewModel = viewModel(showComments = true)
        restOnTarget(viewModel)

        assertTrue(viewModel.uiState.value.spot?.hasComments == true)
        assertEquals(2, viewModel.uiState.value.spot?.commentCount)
        assertEquals(MapSheet.SpotComments(EIFFEL, "Eiffel Tower"), viewModel.uiState.value.map.sheet)
    }

    @Test
    fun `its card knows a hot spot and a community spot`() = runTest(testDispatcher) {
        places.hot = true
        places.community = true
        val viewModel = viewModel()
        restOnTarget(viewModel)

        assertTrue(viewModel.uiState.value.spot?.isHotSpot == true)
        assertTrue(viewModel.uiState.value.spot?.community == true)
    }

    @Test
    fun `an OpenStreetMap place has comments of its own and a push about them opens them`() = runTest(testDispatcher) {
        places.isFromOsm = true
        val viewModel = viewModel(showComments = true)
        restOnTarget(viewModel)

        assertTrue(viewModel.uiState.value.spot?.hasComments == true)
        assertEquals(MapSheet.SpotComments(EIFFEL, "Eiffel Tower"), viewModel.uiState.value.map.sheet)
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

    @Test
    fun `what someone else changes on the spot shows while its map is open`() = runTest(testDispatcher) {
        // Only the spot I open is live (Shahin, 2026-12-13): its details come again once per change, its card not twice.
        val viewModel = viewModel()
        restOnTarget(viewModel)
        assertEquals(setOf(EIFFEL), social.fake.watchedPlaces)
        assertFalse(viewModel.uiState.value.spot!!.community)
        val asked = places.detailRequests.count { it == EIFFEL }

        places.community = true
        social.fake.changePlace(EIFFEL, PlaceLiveChange.Comments)
        testScheduler.advanceUntilIdle()

        assertEquals(asked + 1, places.detailRequests.count { it == EIFFEL })
        assertTrue(viewModel.uiState.value.spot!!.community)
    }

    private companion object {
        const val EIFFEL = "fake-eiffel"
    }
}

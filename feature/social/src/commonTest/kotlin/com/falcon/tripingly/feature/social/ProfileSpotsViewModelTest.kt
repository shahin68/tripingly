package com.falcon.tripingly.feature.social

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.FakeSpotRepository
import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.core.data.tips.FakeTipRepository
import com.falcon.tripingly.core.data.tips.Tip
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.MySpot
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.ProfileSpot
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.feature.social.presentation.profile.ProfileSpotsViewModel
import com.falcon.tripingly.feature.social.presentation.profile.ProfileSpotsViewModel.Action
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSpotsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val spots = FakeSpotRepository()
    private val tips = FakeTipRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun mySpot(state: SpotState, canRetry: Boolean = false) = MySpot(
        state = state,
        isPublic = state != SpotState.PRIVATE,
        canPublish = false,
        canRetry = canRetry,
        offReason = null,
        editable = emptySet(),
        hiddenReason = null,
        appeal = null,
        daysLeft = null,
        madeAt = null,
        tripTitle = "Me3",
    )

    private fun spot(id: String, mine: MySpot?) =
        ProfileSpot(MapPlace(id, "Spot $id", PlaceCategory("viewpoint"), GeoPoint(48.2, 16.37), isTripinly = true, hotCount = 2, prominence = 0), mine)

    @Test
    fun `my profile lists my spots and someone else's lists theirs`() = runTest(dispatcher) {
        spots.spots = AppResult.Success(Page(listOf(spot("s1", mySpot(SpotState.HOT))), nextCursor = null))
        val mine = ProfileSpotsViewModel(username = null, spotRepository = spots, tipRepository = tips)
        val theirs = ProfileSpotsViewModel(username = "anna", spotRepository = spots, tipRepository = tips)
        advanceUntilIdle()

        assertEquals(listOf("mySpots", "spotsOf:anna"), spots.calls)
        assertEquals("s1", mine.uiState.value.spots.single().place.id)
        assertTrue(theirs.uiState.value.hasLoaded)
    }

    @Test
    fun `Retry spins until the server answers and then shows where the spot stands`() = runTest(dispatcher) {
        spots.spots = AppResult.Success(Page(listOf(spot("s1", mySpot(SpotState.OFF, canRetry = true))), nextCursor = null))
        spots.details = AppResult.Success(
            PlaceDetails("s1", "Spot s1", PlaceCategory("viewpoint"), 2, null, null, emptyList(), mySpot = mySpot(SpotState.NEW)),
        )
        val viewModel = ProfileSpotsViewModel(username = null, spotRepository = spots, tipRepository = tips)
        advanceUntilIdle()

        viewModel.onAction(Action.RetrySpot(viewModel.uiState.value.spots.single()))
        viewModel.onAction(Action.ConfirmRetry)
        assertEquals(setOf("s1"), viewModel.uiState.value.retrying)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.retrying.isEmpty())
        assertEquals(SpotState.NEW, viewModel.uiState.value.spots.single().mySpot?.state)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun `my note shows until its close button and then never again and someone else's profile has none`() = runTest(dispatcher) {
        val mine = ProfileSpotsViewModel(username = null, spotRepository = spots, tipRepository = tips)
        val theirs = ProfileSpotsViewModel(username = "anna", spotRepository = spots, tipRepository = tips)
        advanceUntilIdle()
        assertTrue(mine.uiState.value.isNoteShown)
        assertFalse(theirs.uiState.value.isNoteShown)

        mine.onAction(Action.DismissNote)
        assertFalse(mine.uiState.value.isNoteShown)
        advanceUntilIdle()

        assertEquals(setOf(Tip.ProfileSpots), tips.dismissed.value)
        val later = ProfileSpotsViewModel(username = null, spotRepository = spots, tipRepository = tips)
        advanceUntilIdle()
        assertFalse(later.uiState.value.isNoteShown)
    }

    @Test
    fun `Retry asks first and sends nothing until it is confirmed`() = runTest(dispatcher) {
        spots.spots = AppResult.Success(Page(listOf(spot("s1", mySpot(SpotState.OFF, canRetry = true))), nextCursor = null))
        val viewModel = ProfileSpotsViewModel(username = null, spotRepository = spots, tipRepository = tips)
        advanceUntilIdle()

        viewModel.onAction(Action.RetrySpot(viewModel.uiState.value.spots.single()))
        assertEquals("s1", viewModel.uiState.value.retryAsk?.place?.id)
        viewModel.onAction(Action.DismissRetry)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.retryAsk)
        assertEquals(listOf("mySpots"), spots.calls)
        assertTrue(viewModel.uiState.value.retrying.isEmpty())
    }

    @Test
    fun `a Retry used on another device loads the list again`() = runTest(dispatcher) {
        spots.spots = AppResult.Success(Page(listOf(spot("s1", mySpot(SpotState.OFF, canRetry = true))), nextCursor = null))
        val viewModel = ProfileSpotsViewModel(username = null, spotRepository = spots, tipRepository = tips)
        advanceUntilIdle()
        spots.details = AppResult.Error(DataError.Network.Api(409, SpotErrorCodes.RETRIAL_USED, "Its Retry is used."))
        spots.spots = AppResult.Success(Page(listOf(spot("s1", mySpot(SpotState.OFF))), nextCursor = null))

        viewModel.onAction(Action.RetrySpot(viewModel.uiState.value.spots.single()))
        viewModel.onAction(Action.ConfirmRetry)
        advanceUntilIdle()

        assertEquals(listOf("mySpots", "retry:s1", "mySpots"), spots.calls)
        assertEquals(false, viewModel.uiState.value.spots.single().mySpot?.canRetry)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun `a change to my spot made elsewhere loads my list again`() = runTest(dispatcher) {
        val viewModel = ProfileSpotsViewModel(username = null, spotRepository = spots, tipRepository = tips)
        advanceUntilIdle()

        spots.changesFlow.emit("s1")
        advanceUntilIdle()

        assertEquals(listOf("mySpots", "mySpots"), spots.calls)
        assertTrue(viewModel.uiState.value.hasLoaded)
    }

    @Test
    fun `a burst of changes refreshes my list once quietly and keeps the rows loaded after the first page`() = runTest(dispatcher) {
        spots.spots = AppResult.Success(Page(listOf(spot("s1", mySpot(SpotState.HOT))), nextCursor = "c1"))
        val viewModel = ProfileSpotsViewModel(username = null, spotRepository = spots, tipRepository = tips)
        advanceUntilIdle()
        spots.spots = AppResult.Success(Page(listOf(spot("s2", mySpot(SpotState.NEW))), nextCursor = null))
        viewModel.onAction(ProfileSpotsViewModel.Action.LoadMore)
        advanceUntilIdle()
        // Flames on s1, three in a row: the first page again, once.
        spots.spots = AppResult.Success(Page(listOf(spot("s1", mySpot(SpotState.HOT)).let { it.copy(place = it.place.copy(hotCount = 5)) }), nextCursor = "c1"))
        spots.calls.clear()

        repeat(3) { spots.changesFlow.emit("s1") }
        runCurrent()
        assertFalse(viewModel.uiState.value.isLoading)
        advanceUntilIdle()

        assertEquals(listOf("mySpots"), spots.calls)
        assertEquals(listOf("s1" to 5, "s2" to 2), viewModel.uiState.value.spots.map { it.place.id to it.place.hotCount })
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `someone else's spots refresh when their profile shows again and mine only by changes`() = runTest(dispatcher) {
        spots.spots = AppResult.Success(Page(listOf(spot("s1", null)), nextCursor = null))
        val theirs = ProfileSpotsViewModel(username = "anna", spotRepository = spots, tipRepository = tips)
        val mine = ProfileSpotsViewModel(username = null, spotRepository = spots, tipRepository = tips)
        // Shown before the first page is in: the first load answers it.
        theirs.onAction(ProfileSpotsViewModel.Action.Shown)
        advanceUntilIdle()
        assertEquals(listOf("spotsOf:anna", "mySpots"), spots.calls)
        spots.spots = AppResult.Success(Page(listOf(spot("s1", null), spot("s3", null)), nextCursor = null))

        theirs.onAction(ProfileSpotsViewModel.Action.Shown)
        mine.onAction(ProfileSpotsViewModel.Action.Shown)
        advanceUntilIdle()

        assertEquals(listOf("spotsOf:anna", "mySpots", "spotsOf:anna"), spots.calls)
        assertEquals(listOf("s1", "s3"), theirs.uiState.value.spots.map { it.place.id })
    }

    @Test
    fun `a failed first load says why and a reload tries again`() = runTest(dispatcher) {
        spots.spots = AppResult.Error(DataError.Network.NoInternet)
        val viewModel = ProfileSpotsViewModel(username = "anna", spotRepository = spots, tipRepository = tips)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.loadError)

        spots.spots = AppResult.Success(Page(listOf(spot("s2", null)), nextCursor = null))
        viewModel.onAction(Action.Reload)
        advanceUntilIdle()

        assertEquals(null, viewModel.uiState.value.loadError)
        assertEquals("s2", viewModel.uiState.value.spots.single().place.id)
    }
}

package com.falcon.tripingly.feature.map.presentation.spot

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.FakeSpotRepository
import com.falcon.tripingly.core.data.social.FakeSocialRepository
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.trip.Trip
import com.falcon.tripingly.core.model.trip.TripRole
import com.falcon.tripingly.core.model.trip.UserSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SpotTripsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val spots = FakeSpotRepository()
    private val social = FakeSocialRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(testDispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads the spot's trips, then the next page at the end of the list`() = runTest(testDispatcher) {
        spots.trips = AppResult.Success(Page(listOf(trip("t1"), trip("t2")), nextCursor = "c1"))
        val viewModel = SpotTripsViewModel("p1", null, spots, social)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("t1", "t2"), viewModel.uiState.value.trips?.map { it.trip.id })
        assertEquals(true, viewModel.uiState.value.hasMore)

        // The next page repeats one trip (a like moved it): it shows once.
        spots.trips = AppResult.Success(Page(listOf(trip("t2"), trip("t3")), nextCursor = null))
        viewModel.loadMore()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("t1", "t2", "t3"), viewModel.uiState.value.trips?.map { it.trip.id })
        assertFalse(viewModel.uiState.value.hasMore)
        assertEquals(listOf("trips:p1", "trips:p1"), spots.calls)

        // No more pages: nothing more is asked for.
        viewModel.loadMore()
        testScheduler.advanceUntilIdle()
        assertEquals(2, spots.calls.size)
    }

    @Test
    fun `a failed first page shows its line instead of the list and loads again when the sheet opens again`() = runTest(testDispatcher) {
        spots.trips = AppResult.Error(DataError.Network.NoInternet)
        val viewModel = SpotTripsViewModel("p1", null, spots, social)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.trips)
        assertNotNull(viewModel.uiState.value.loadError)

        // Opening the sheet again asks again, and the list replaces the line.
        spots.trips = AppResult.Success(Page(listOf(trip("t1")), nextCursor = null))
        viewModel.onShown()
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.loadError)
        assertEquals(listOf("t1"), viewModel.uiState.value.trips?.map { it.trip.id })

        // Shown again with the list there: nothing is asked for.
        viewModel.onShown()
        testScheduler.advanceUntilIdle()
        assertEquals(2, spots.calls.size)
    }

    @Test
    fun `a heart shows at once and stays`() = runTest(testDispatcher) {
        spots.trips = AppResult.Success(Page(listOf(trip("t1")), nextCursor = null))
        val viewModel = SpotTripsViewModel("p1", null, spots, social)
        testScheduler.advanceUntilIdle()

        viewModel.toggleLike("t1")
        val shown = viewModel.uiState.value.trips?.single()
        assertEquals(true, shown?.likedByMe)
        assertEquals(1, shown?.likeCount)
        testScheduler.advanceUntilIdle()

        assertEquals(true, viewModel.uiState.value.trips?.single()?.likedByMe)
        assertNull(viewModel.uiState.value.message)
    }

    private fun trip(id: String) = PublicTrip(
        trip = Trip(
            id = id,
            name = "Trip $id",
            startDate = null,
            endDate = null,
            visibility = TripVisibility.PUBLIC,
            role = TripRole.VIEWER,
            owner = UserSummary("u-$id", "owner$id", "Owner"),
            dayCount = 1,
            markerCount = 1,
            createdAt = Instant.fromEpochSeconds(1_790_000_000),
            updatedAt = Instant.fromEpochSeconds(1_790_000_000),
        ),
        likeCount = 0,
        likedByMe = false,
        saveCount = 0,
    )

    @Test
    fun `on a trip map the list leaves the trip on screen out`() = runTest(testDispatcher) {
        spots.trips = AppResult.Success(Page(listOf(trip("t1")), nextCursor = null))
        SpotTripsViewModel("p1", "t0", spots, social)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("trips:p1 without t0"), spots.calls)
    }
}

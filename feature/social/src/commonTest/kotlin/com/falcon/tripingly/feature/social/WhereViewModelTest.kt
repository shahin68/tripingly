package com.falcon.tripingly.feature.social

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.Flow
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.FakePlaceRepository
import com.falcon.tripingly.core.data.places.FakeRecentPlaceRepository
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.place.SearchResultType
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.feature.social.presentation.explore.WhereViewModel
import com.falcon.tripingly.feature.social.presentation.explore.WhereViewModel.Action
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class WhereViewModelTest {

    private val box = GeoBounds(south = 48.1, west = 16.2, north = 48.3, east = 16.6)
    private val wien = PlaceSearchResult("Wien", "Austria", GeoPoint(48.2, 16.37), SearchResultType.City, bounds = box)
    private val wienAgain = wien.copy(location = GeoPoint(48.21, 16.38))
    private val wienStreet = PlaceSearchResult("Wiener Straße", "Graz, Austria", GeoPoint(47.07, 15.43), SearchResultType.Street)

    /** A country Photon gives no box for: picked by its country code. */
    private val austria = PlaceSearchResult("Österreich", null, GeoPoint(47.6, 14.1), SearchResultType.Country, countryCode = "AT")

    /** What the destination search answers; null refuses it. */
    private var found: List<PlaceSearchResult>? = listOf(wien, wienAgain, wienStreet, austria)

    private val places = object : PlaceRepository by FakePlaceRepository() {
        override fun searchDestinations(query: String): Flow<AppResult<List<PlaceSearchResult>, DataError.Network>> =
            flowOf(found?.let { AppResult.Success(it) } ?: AppResult.Error(DataError.Network.NoInternet))
    }
    private val recents = FakeRecentPlaceRepository()

    private fun viewModel() = WhereViewModel(places, recents)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun typing_spinsUntilTheAnswer_thenListsOnlyPlacesWithACountryOrABox_oncePerNameAndAddress() = runTest {
        val viewModel = viewModel()

        viewModel.onAction(Action.QueryChanged("Wi"))
        assertTrue(viewModel.uiState.value.isTyped)
        assertTrue(viewModel.uiState.value.isSearching)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSearching)
        assertEquals(listOf(wien, austria), viewModel.uiState.value.results)
    }

    @Test
    fun aFailedSearch_saysSo_insteadOfNothingFound() = runTest {
        found = null
        val viewModel = viewModel()

        viewModel.onAction(Action.QueryChanged("Wi"))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasFailed)
        assertTrue(viewModel.uiState.value.results.isEmpty())
    }

    @Test
    fun anEmptiedField_showsTheRowsAgain_atOnce() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(Action.QueryChanged("Wi"))
        advanceUntilIdle()

        viewModel.onAction(Action.QueryChanged(" "))

        assertFalse(viewModel.uiState.value.isTyped)
        assertTrue(viewModel.uiState.value.results.isEmpty())
    }

    @Test
    fun aPickedPlace_goesFirstInTheRecents_andTheSheetOpensEmptyNextTime() = runTest {
        val viewModel = viewModel()
        viewModel.queryField.setTextAndPlaceCursorAtEnd("Wi")
        viewModel.onAction(Action.QueryChanged("Wi"))
        advanceUntilIdle()

        viewModel.onAction(Action.Picked(wien))
        advanceUntilIdle()

        assertEquals(listOf(wien), viewModel.uiState.value.recents)
        assertFalse(viewModel.uiState.value.isTyped)
        assertTrue(viewModel.uiState.value.results.isEmpty())
        assertEquals("", viewModel.queryField.text.toString())
    }

    @Test
    fun closingWithoutAPlace_keepsTheRecents_andClearsTheField() = runTest {
        val viewModel = viewModel()
        viewModel.queryField.setTextAndPlaceCursorAtEnd("Wi")
        viewModel.onAction(Action.QueryChanged("Wi"))

        viewModel.onAction(Action.Closed)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.recents.isEmpty())
        assertFalse(viewModel.uiState.value.isSearching)
        assertEquals("", viewModel.queryField.text.toString())
    }
}

package com.falcon.tripingly.feature.social

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.FakePlaceRepository
import com.falcon.tripingly.core.data.places.FakeSpotRepository
import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.presentation.appeal.AppealViewModel
import com.falcon.tripingly.feature.social.presentation.appeal.AppealViewModel.Action
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class AppealViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val spots = FakeSpotRepository()
    private val spot = AppealItem(AppealTarget.Spot("s1"), "Graffiti wall", reason = "offensive")

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `Send appeal spins sends the message once and then closes with a note`() = runTest(dispatcher) {
        val viewModel = AppealViewModel(item = spot, spotRepository = spots, placeRepository = FakePlaceRepository())
        viewModel.message.setTextAndPlaceCursorAtEnd("A public mural")

        viewModel.onAction(Action.Send)
        viewModel.onAction(Action.Send)
        assertTrue(viewModel.uiState.value.isSending)
        advanceUntilIdle()

        assertEquals(listOf("appeal:Spot:s1:A public mural"), spots.calls)
        assertIs<UiText.Note>(viewModel.uiState.value.sent)
    }

    @Test
    fun `an appeal sent meanwhile on another device closes the screen too`() = runTest(dispatcher) {
        spots.unit = AppResult.Error(DataError.Network.Api(409, SpotErrorCodes.ALREADY_APPEALED, "Already appealed."))
        val viewModel = AppealViewModel(item = spot, spotRepository = spots, placeRepository = FakePlaceRepository())

        viewModel.onAction(Action.Send)
        advanceUntilIdle()

        assertIs<UiText.Note>(viewModel.uiState.value.sent)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `a failed appeal says why and stays to try again`() = runTest(dispatcher) {
        spots.unit = AppResult.Error(DataError.Network.NoInternet)
        val viewModel = AppealViewModel(item = spot, spotRepository = spots, placeRepository = FakePlaceRepository())

        viewModel.onAction(Action.Send)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.sent)
        assertFalse(viewModel.uiState.value.isSending)
        assertNotNull(viewModel.uiState.value.message)
        viewModel.onAction(Action.DismissMessage)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `a hidden photo trip or stop is appealed as itself with the photo it came with`() = runTest(dispatcher) {
        val photo = AppealItem(AppealTarget.Photo("p1"), "Your photo", reason = "spam", photoUrl = "https://img/p1.jpg")
        val viewModel = AppealViewModel(item = photo, spotRepository = spots, placeRepository = FakePlaceRepository())
        advanceUntilIdle()
        assertEquals("https://img/p1.jpg", viewModel.uiState.value.photoUrl)

        viewModel.onAction(Action.Send)
        advanceUntilIdle()

        assertEquals(listOf("appeal:Photo:p1:"), spots.calls)
        assertIs<UiText.Note>(viewModel.uiState.value.sent)
    }
}

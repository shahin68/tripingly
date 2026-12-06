package com.falcon.tripingly.feature.auth

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.FakeSpotRepository
import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.feature.auth.generated.resources.Res
import com.falcon.tripingly.feature.auth.generated.resources.suspended_deleting
import com.falcon.tripingly.feature.auth.generated.resources.suspended_expired
import com.falcon.tripingly.feature.auth.presentation.common.UiMessage
import com.falcon.tripingly.feature.auth.presentation.suspended.Suspension
import com.falcon.tripingly.feature.auth.presentation.suspended.SuspensionAppeal
import com.falcon.tripingly.feature.auth.presentation.suspended.SuspendedViewModel
import com.falcon.tripingly.feature.auth.presentation.suspended.SuspendedViewModel.Action
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SuspendedViewModelTest {

    private val spots = FakeSpotRepository()
    private fun viewModel(appeal: SuspensionAppeal = SuspensionAppeal.NONE) =
        SuspendedViewModel(Suspension("t1", appeal, about = "Graffiti wall", username = "tester3"), spots)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun leaving_dropsTheTypedAppeal() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(Action.OpenAppeal)
        viewModel.message.setTextAndPlaceCursorAtEnd("Public art")

        viewModel.onAction(Action.Leave)

        assertEquals("", viewModel.message.text.toString())
        assertTrue(spots.calls.isEmpty())
    }

    @Test
    fun appealSent_showsItWaitsForTheAnswer() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(Action.OpenAppeal)
        assertTrue(viewModel.uiState.value.isAppealOpen)
        viewModel.message.setTextAndPlaceCursorAtEnd("Public art")

        viewModel.onAction(Action.SendAppeal)
        advanceUntilIdle()

        assertEquals(listOf("appealSuspension:Public art"), spots.calls)
        assertEquals(SuspensionAppeal.OPEN, viewModel.uiState.value.appeal)
        assertFalse(viewModel.uiState.value.isAppealOpen)
    }

    @Test
    fun appealedOrDeclined_hasNoAppealForm() = runTest {
        val viewModel = viewModel(SuspensionAppeal.UPHELD)

        viewModel.onAction(Action.OpenAppeal)

        assertFalse(viewModel.uiState.value.isAppealOpen)
    }

    @Test
    fun appealSentOnAnotherDevice_countsAsSent() = runTest {
        spots.unit = AppResult.Error(DataError.Network.Api(409, SpotErrorCodes.ALREADY_APPEALED, "Already."))
        val viewModel = viewModel()

        viewModel.onAction(Action.SendAppeal)
        advanceUntilIdle()

        assertEquals(SuspensionAppeal.OPEN, viewModel.uiState.value.appeal)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun expiredToken_goesBackToSignIn() = runTest {
        spots.unit = AppResult.Error(DataError.Network.Unauthorized)
        val viewModel = viewModel()

        viewModel.onAction(Action.SendAppeal)
        advanceUntilIdle()

        assertEquals(UiMessage.Resource(Res.string.suspended_expired), viewModel.uiState.value.closing)
    }

    @Test
    fun deleteAsksFirst_thenGoesBackSayingSo() = runTest {
        val viewModel = viewModel()

        viewModel.onAction(Action.Delete)
        assertTrue(viewModel.uiState.value.isConfirmingDelete)
        assertTrue(spots.calls.isEmpty())
        viewModel.onAction(Action.ConfirmDelete)
        advanceUntilIdle()

        assertEquals(listOf("deleteSuspended"), spots.calls)
        assertEquals(UiMessage.Resource(Res.string.suspended_deleting), viewModel.uiState.value.closing)
    }

    @Test
    fun failedDelete_saysWhyAndStays() = runTest {
        spots.unit = AppResult.Error(DataError.Network.NoInternet)
        val viewModel = viewModel()

        viewModel.onAction(Action.ConfirmDelete)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.message)
        assertNull(viewModel.uiState.value.closing)
        assertFalse(viewModel.uiState.value.isDeleting)
    }
}

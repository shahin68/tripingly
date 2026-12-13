package com.falcon.tripingly.feature.social

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.users.FakeUserRepository
import com.falcon.tripingly.core.model.social.StarState
import com.falcon.tripingly.feature.social.presentation.star.TrustStarViewModel
import com.falcon.tripingly.feature.social.presentation.star.TrustStarViewModel.Action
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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class TrustStarViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val users = FakeUserRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the screen shows what the server wrote`() = runTest(dispatcher) {
        val viewModel = TrustStarViewModel(users)
        assertTrue(viewModel.uiState.value.isLoading)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(StarState.Shown, state.screen?.state)
        assertEquals("You're a star!", state.screen?.title)
        assertNull(state.error)
    }

    @Test
    fun `a failed load shows why and Retry keeps it until the screen loads`() = runTest(dispatcher) {
        val loaded = users.starScreen
        users.starScreen = AppResult.Error(DataError.Network.NoInternet)
        val viewModel = TrustStarViewModel(users)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.screen)
        assertFalse(viewModel.uiState.value.isLoading)

        users.starScreen = loaded
        viewModel.onAction(Action.Retry)
        // The error stays on screen while it asks again.
        assertNotNull(viewModel.uiState.value.error)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
        assertEquals("You're a star!", viewModel.uiState.value.screen?.title)
    }
}

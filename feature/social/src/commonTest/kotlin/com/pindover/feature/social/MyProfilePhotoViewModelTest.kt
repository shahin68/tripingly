package com.pindover.feature.social

import com.pindover.core.common.error.DataError
import com.pindover.core.common.result.AppResult
import com.pindover.core.data.account.AccountRepository
import com.pindover.core.data.account.FakeAccountBackend
import com.pindover.core.model.account.Account
import com.pindover.core.model.account.ProfileUpdate
import com.pindover.core.model.photo.PickedImage
import com.pindover.feature.social.presentation.profile.MyProfilePhotoViewModel
import com.pindover.feature.social.presentation.profile.MyProfilePhotoViewModel.Action
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MyProfilePhotoViewModelTest {

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Onboarded, so the session is signed in. */
    private suspend fun signedIn() = FakeAccountBackend(today = { LocalDate(2026, 10, 31) }).also {
        it.signInForDevelopment("me", "Me")
        it.updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
        it.accept((it.legalDocuments("en") as AppResult.Success).data)
    }

    @Test
    fun choosingAPhoto_makesItMyAvatar() = runTest {
        val backend = signedIn()
        val viewModel = MyProfilePhotoViewModel(backend, backend)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.photo)

        viewModel.onAction(Action.Choose { byteArrayOf(1) })
        assertTrue(viewModel.uiState.value.isSaving)
        advanceUntilIdle()

        assertEquals("photo-1", viewModel.uiState.value.photo?.id)
        assertFalse(viewModel.uiState.value.isSaving)

        viewModel.onAction(Action.Remove)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.photo)
    }

    @Test
    fun aFailedUpload_keepsThePhoto_withAMessage() = runTest {
        val backend = signedIn()
        val failing = object : AccountRepository by backend {
            override suspend fun setProfilePhoto(image: PickedImage): AppResult<Account, DataError.Network> =
                AppResult.Error(DataError.Network.NoInternet)
        }
        val viewModel = MyProfilePhotoViewModel(failing, backend)

        viewModel.onAction(Action.Choose { byteArrayOf(1) })
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.photo)
        assertFalse(viewModel.uiState.value.isSaving)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun changingMyName_showsItAndClosesTheDialog() = runTest {
        val backend = signedIn()
        val viewModel = MyProfilePhotoViewModel(backend, backend)
        advanceUntilIdle()
        assertEquals("Me", viewModel.uiState.value.name)

        viewModel.onAction(Action.Rename.Open)
        val rename = assertNotNull(viewModel.uiState.value.rename)
        assertEquals("Me", rename.field.text.toString())
        rename.field.edit { replace(0, length, "  New me ") }
        viewModel.onAction(Action.Rename.Save)
        assertTrue(viewModel.uiState.value.rename?.isSaving == true)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.rename)
        assertEquals("New me", viewModel.uiState.value.name)
    }

    @Test
    fun theSameOrAnEmptyName_savesNothing() = runTest {
        val backend = signedIn()
        var calls = 0
        val counting = object : AccountRepository by backend {
            override suspend fun updateProfile(update: ProfileUpdate): AppResult<Account, DataError.Network> {
                calls++
                return backend.updateProfile(update)
            }
        }
        val viewModel = MyProfilePhotoViewModel(counting, backend)
        advanceUntilIdle()

        viewModel.onAction(Action.Rename.Open)
        viewModel.onAction(Action.Rename.Save)
        viewModel.uiState.value.rename!!.field.edit { replace(0, length, "   ") }
        viewModel.onAction(Action.Rename.Save)
        advanceUntilIdle()

        assertEquals(0, calls)
        assertNotNull(viewModel.uiState.value.rename)
    }

    @Test
    fun aFailedNameChange_keepsTheDialogWithAnError() = runTest {
        val backend = signedIn()
        val failing = object : AccountRepository by backend {
            override suspend fun updateProfile(update: ProfileUpdate): AppResult<Account, DataError.Network> =
                AppResult.Error(DataError.Network.NoInternet)
        }
        val viewModel = MyProfilePhotoViewModel(failing, backend)
        advanceUntilIdle()

        viewModel.onAction(Action.Rename.Open)
        viewModel.uiState.value.rename!!.field.edit { replace(0, length, "New me") }
        viewModel.onAction(Action.Rename.Save)
        advanceUntilIdle()

        val rename = assertNotNull(viewModel.uiState.value.rename)
        assertFalse(rename.isSaving)
        assertNotNull(rename.error)
        assertEquals("New me", rename.field.text.toString())
        assertEquals("Me", viewModel.uiState.value.name)
    }
}

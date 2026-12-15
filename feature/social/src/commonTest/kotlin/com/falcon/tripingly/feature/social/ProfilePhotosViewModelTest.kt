package com.falcon.tripingly.feature.social

import com.falcon.tripingly.core.data.photos.FakePhotoRepository
import com.falcon.tripingly.core.data.places.FakeSpotRepository
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PhotoShownIn
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.core.model.photo.PhotoWithPlace
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.model.place.HiddenInfo
import com.falcon.tripingly.feature.social.presentation.profile.ProfilePhotosViewModel
import com.falcon.tripingly.feature.social.presentation.profile.ProfilePhotosViewModel.Action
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProfilePhotosViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val photos = FakePhotoRepository()
    private val spots = FakeSpotRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun photo(id: String, shownIn: PhotoShownIn?) = PhotoWithPlace(
        Photo(
            id = id,
            owner = (shownIn as? PhotoShownIn.Place)?.let { PhotoOwner.Place(it.placeId) },
            status = PhotoStatus.Ready,
            thumbUrl = null,
            displayUrl = null,
            width = null,
            height = null,
            likeCount = 0,
            likedByMe = false,
            uploader = null,
            credit = null,
        ),
        shownIn,
    )

    @Test
    fun `my profile lists every photo of mine and someone else's lists theirs`() = runTest(dispatcher) {
        photos.mine = listOf(photo("p1", PhotoShownIn.Place("pl1", "Louvre")), photo("p2", null))
        photos.theirs = mapOf("anna" to listOf(photo("p3", PhotoShownIn.Place("pl1", "Louvre"))))
        val mine = ProfilePhotosViewModel(username = null, photoRepository = photos, spotRepository = spots)
        val theirs = ProfilePhotosViewModel(username = "anna", photoRepository = photos, spotRepository = spots)
        advanceUntilIdle()

        assertTrue(mine.uiState.value.isMine)
        assertEquals(listOf("p1", "p2"), mine.uiState.value.photos.map { it.photo.id })
        assertNull(mine.uiState.value.photos[1].shownIn)
        assertFalse(theirs.uiState.value.isMine)
        assertEquals(listOf("p3"), theirs.uiState.value.photos.map { it.photo.id })
    }

    @Test
    fun `deleting asks first and the viewer moves on to the next photo`() = runTest(dispatcher) {
        photos.mine = listOf(photo("p1", null), photo("p2", null), photo("p3", null))
        val viewModel = ProfilePhotosViewModel(username = null, photoRepository = photos, spotRepository = spots)
        advanceUntilIdle()
        viewModel.onAction(Action.Open("p2"))

        viewModel.onAction(Action.Delete(viewModel.uiState.value.photos[1].photo))
        assertEquals("p2", viewModel.uiState.value.photoToDelete?.id)
        viewModel.onAction(Action.ConfirmDelete)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.photoToDelete)
        assertEquals(listOf("p1", "p3"), state.photos.map { it.photo.id })
        assertEquals("p3", state.openPhotoId)
    }

    @Test
    fun `a like shows at once`() = runTest(dispatcher) {
        photos.mine = listOf(photo("p1", PhotoShownIn.Place("pl1", "Louvre")))
        val viewModel = ProfilePhotosViewModel(username = null, photoRepository = photos, spotRepository = spots)
        advanceUntilIdle()

        viewModel.onAction(Action.ToggleLike(viewModel.uiState.value.photos.single().photo))
        advanceUntilIdle()

        val liked = viewModel.uiState.value.photos.single().photo
        assertTrue(liked.likedByMe)
        assertEquals(1, liked.likeCount)
    }

    @Test
    fun `a link about my photo opens it once my photos have loaded`() = runTest(dispatcher) {
        photos.mine = listOf(photo("p1", null), photo("p2", null))
        val viewModel = ProfilePhotosViewModel(username = null, photoRepository = photos, spotRepository = spots)

        viewModel.onAction(Action.OpenWhenLoaded("p2"))
        assertNull(viewModel.uiState.value.openPhotoId)
        advanceUntilIdle()

        assertEquals("p2", viewModel.uiState.value.openPhotoId)
    }

    @Test
    fun `a link to a photo hidden since the list loaded opens it fresh with its hidden mark`() = runTest(dispatcher) {
        photos.mine = listOf(photo("p1", null))
        val viewModel = ProfilePhotosViewModel(username = null, photoRepository = photos, spotRepository = spots)
        advanceUntilIdle()

        val hidden = photo("p1", null).let { it.copy(photo = it.photo.copy(hidden = HiddenInfo(reason = "spam", appeal = null))) }
        photos.mine = listOf(hidden)
        viewModel.onAction(Action.OpenWhenLoaded("p1"))
        advanceUntilIdle()

        assertEquals("p1", viewModel.uiState.value.openPhotoId)
        assertEquals(HiddenInfo(reason = "spam", appeal = null), viewModel.uiState.value.photos.single().photo.hidden)
    }

    @Test
    fun `my hidden photo shows Appealed as soon as I appeal it`() = runTest(dispatcher) {
        val hidden = photo("p1", null).let { it.copy(photo = it.photo.copy(hidden = HiddenInfo(reason = "spam", appeal = null))) }
        photos.mine = listOf(hidden)
        val viewModel = ProfilePhotosViewModel(username = null, photoRepository = photos, spotRepository = spots)
        advanceUntilIdle()

        spots.appeal(AppealTarget.Photo("p1"), message = null)
        advanceUntilIdle()

        assertEquals(HiddenInfo(reason = "spam", appeal = AppealStatus.OPEN), viewModel.uiState.value.photos.single().photo.hidden)
    }
}

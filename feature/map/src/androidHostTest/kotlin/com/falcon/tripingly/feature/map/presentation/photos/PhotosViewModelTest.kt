package com.falcon.tripingly.feature.map.presentation.photos

import com.falcon.tripingly.core.data.account.FakeAccountBackend
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.photos.FakePhotoRepository
import com.falcon.tripingly.core.data.photos.PhotoRepository
import com.falcon.tripingly.core.data.photos.PhotoUpload
import com.falcon.tripingly.core.data.social.FakeSocialRepository
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.social.PlaceLiveChange
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.presentation.photos.PhotosViewModel.Action
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PhotosViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var photos: FakePhotoRepository
    private val social = FakeSocialRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        photos = FakePhotoRepository()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(owner: PhotoOwner = PhotoOwner.Stop(MARKER_ID)) =
        PhotosViewModel(owner, photos, social, FakeAccountBackend(today = { LocalDate(2026, 10, 16) }))
            .also { viewModel -> backgroundScope.launch { viewModel.uiState.collect {} } }

    private fun images(count: Int) = List(count) { i -> PickedImage { byteArrayOf(i.toByte()) } }

    @Test
    fun `opening a stop without photos loads its empty gallery`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.isLoading)

        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.photos.isEmpty())
    }

    @Test
    fun `added photos show in the gallery and open in the viewer`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(Action.OnAddPhotos(images(3)))
        testScheduler.advanceUntilIdle()
        val gallery = viewModel.uiState.value.photos
        assertEquals(3, gallery.size)

        viewModel.onAction(Action.OnOpenPhoto(gallery[1].id))
        testScheduler.advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.openPhotoIndex)

        viewModel.onAction(Action.OnClosePhoto)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.openPhotoIndex)
    }

    @Test
    fun `a photo opened from outside that the gallery doesn't know reloads it once`() = runTest(testDispatcher) {
        val counting = CountingPhotoRepository(photos)
        val viewModel = PhotosViewModel(PhotoOwner.Stop(MARKER_ID), counting, social, FakeAccountBackend(today = { LocalDate(2026, 10, 16) }))
            .also { viewModel -> backgroundScope.launch { viewModel.uiState.collect {} } }
        testScheduler.advanceUntilIdle()
        viewModel.onAction(Action.OnAddPhotos(images(1)))
        testScheduler.advanceUntilIdle()
        val known = viewModel.uiState.value.photos.single().id

        viewModel.onAction(Action.OnOpenPhoto(known))
        testScheduler.advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.openPhotoIndex)
        assertEquals(1, counting.loads)

        viewModel.onAction(Action.OnOpenPhoto("gone"))
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isFindingPhoto)
        assertNull(viewModel.uiState.value.openPhotoIndex)
        assertEquals(2, counting.loads)
    }

    @Test
    fun `a place's album loads again when someone changes its photos while the sheet shows it`() = runTest(testDispatcher) {
        val counting = CountingPhotoRepository(photos)
        val viewModel = PhotosViewModel(PhotoOwner.Place(PLACE_ID), counting, social, FakeAccountBackend(today = { LocalDate(2026, 10, 16) }))
        val shown = backgroundScope.launch { viewModel.uiState.collect {} }
        testScheduler.advanceUntilIdle()
        assertEquals(setOf(PLACE_ID), social.watchedPlaces)
        assertEquals(1, counting.loads)

        social.changePlace(PLACE_ID, PlaceLiveChange.Flames)
        testScheduler.advanceUntilIdle()
        assertEquals(1, counting.loads)

        social.changePlace(PLACE_ID, PlaceLiveChange.Photos)
        testScheduler.advanceUntilIdle()
        assertEquals(2, counting.loads)

        shown.cancel()
        testScheduler.advanceTimeBy(6_000)
        testScheduler.advanceUntilIdle()
        assertTrue(social.watchedPlaces.isEmpty())
    }

    @Test
    fun `a photo taken with the camera goes up and the camera closes`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(Action.OnOpenCamera)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isCameraOpen)

        viewModel.onAction(Action.OnAddPhotos(images(1)))
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isCameraOpen)
        assertEquals(1, viewModel.uiState.value.photos.size)
    }

    @Test
    fun `deleting asks first, and the viewer moves on to the next photo`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(Action.OnAddPhotos(images(3)))
        testScheduler.advanceUntilIdle()
        val gallery = viewModel.uiState.value.photos
        viewModel.onAction(Action.OnOpenPhoto(gallery[1].id))

        viewModel.onAction(Action.OnDeletePhoto(gallery[1]))
        testScheduler.advanceUntilIdle()
        assertEquals(gallery[1], viewModel.uiState.value.photoToDelete)
        assertEquals(3, viewModel.uiState.value.photos.size)

        viewModel.onAction(Action.OnConfirmDelete)
        testScheduler.advanceUntilIdle()
        val state = viewModel.uiState.value
        assertNull(state.photoToDelete)
        assertEquals(listOf(gallery[0].id, gallery[2].id), state.photos.map { it.id })
        assertEquals(gallery[2].id, state.viewable[state.openPhotoIndex!!].id)
    }

    @Test
    fun `deleting the only photo closes the viewer`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(Action.OnAddPhotos(images(1)))
        testScheduler.advanceUntilIdle()
        val photo = viewModel.uiState.value.photos.single()
        viewModel.onAction(Action.OnOpenPhoto(photo.id))

        viewModel.onAction(Action.OnDeletePhoto(photo))
        viewModel.onAction(Action.OnConfirmDelete)
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.photos.isEmpty())
        assertNull(viewModel.uiState.value.openPhotoIndex)
    }

    @Test
    fun `anyone adds photos to a place and likes them`() = runTest(testDispatcher) {
        val viewModel = viewModel(PhotoOwner.Place(PLACE_ID))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(Action.OnAddPhotos(images(1)))
        testScheduler.advanceUntilIdle()
        val photo = viewModel.uiState.value.photos.single()
        assertEquals(PhotoOwner.Place(PLACE_ID), photo.owner)

        viewModel.onAction(Action.OnToggleLike(photo))
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.photos.single().likedByMe)
        assertEquals(1, viewModel.uiState.value.photos.single().likeCount)

        viewModel.onAction(Action.OnToggleLike(photo))
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.photos.single().likedByMe)
        assertEquals(0, viewModel.uiState.value.photos.single().likeCount)
    }

    @Test
    fun `a stop's own photos are its trip album and its place's photos its public album`() = runTest(testDispatcher) {
        photos.seed(STOP, listOf(photo("p1", STOP), photo("p2", PhotoOwner.Place(PLACE_ID))))
        photos.publicAlbums.value = mapOf(MARKER_ID to true)
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("p1"), state.tripAlbum.map { it.id })
        assertEquals(listOf("p2"), state.publicAlbum.map { it.id })
        assertTrue(state.hasPublicAlbum)
    }

    @Test
    fun `a trip spot's stop has no public album`() = runTest(testDispatcher) {
        photos.seed(STOP, listOf(photo("p1", STOP)))
        photos.publicAlbums.value = mapOf(MARKER_ID to false)
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasPublicAlbum)
        assertTrue(viewModel.uiState.value.publicAlbum.isEmpty())
    }

    @Test
    fun `only the uploader deletes a photo and the trip owner removes others' from the stop`() {
        val mine = photo("p1", STOP, uploaderId = "me")
        val theirs = photo("p2", STOP, uploaderId = "u2")
        val theirPublic = photo("p3", PhotoOwner.Place(PLACE_ID), uploaderId = "u2")
        val state = PhotosViewModel.State(owner = STOP, myUserId = "me")

        assertTrue(state.canDelete(mine))
        assertFalse(state.canDelete(theirs))
        assertTrue(state.canRemove(theirs, isTripOwner = true))
        assertFalse(state.canRemove(theirs, isTripOwner = false))
        assertFalse(state.canRemove(mine, isTripOwner = true))
        assertFalse(state.canRemove(theirPublic, isTripOwner = true))
    }

    @Test
    fun `removing asks first and takes the photo off the stop`() = runTest(testDispatcher) {
        photos.seed(STOP, listOf(photo("p1", STOP, uploaderId = "u2")))
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val photo = viewModel.uiState.value.photos.single()

        viewModel.onAction(Action.OnRemovePhoto(photo))
        testScheduler.advanceUntilIdle()
        assertEquals(photo, viewModel.uiState.value.photoToRemove)
        assertEquals(1, viewModel.uiState.value.photos.size)

        viewModel.onAction(Action.OnConfirmRemove)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.photoToRemove)
        assertTrue(viewModel.uiState.value.photos.isEmpty())
    }

    @Test
    fun `a photo over a limit Pro lifts leaves the uploads and the banner offers Get Pro`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val limit = DataError.Network.Api(422, "PHOTO_LIMIT_REACHED", "You reached the upload limit.", mapOf("scope" to "location", "upgrade" to "true"))

        photos.sending.value = listOf(
            PhotoUpload("over", STOP, PhotoUpload.State.Failed(limit)),
            PhotoUpload("offline", STOP, PhotoUpload.State.Failed(DataError.Network.NoInternet)),
        )
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("offline"), viewModel.uiState.value.uploads.map { it.key })
        assertEquals(UiText.ProOffer(UiText.Server("You reached the upload limit.")), viewModel.uiState.value.message)
    }

    @Test
    fun `a Pro member over the limit gets the message without Get Pro`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        val limit = DataError.Network.Api(422, "PHOTO_LIMIT_REACHED", "You reached the upload limit.", mapOf("scope" to "location"))

        photos.sending.value = listOf(PhotoUpload("over", STOP, PhotoUpload.State.Failed(limit)))
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.uploads.isEmpty())
        assertEquals(UiText.Server("You reached the upload limit."), viewModel.uiState.value.message)
    }

    private fun photo(id: String, owner: PhotoOwner, uploaderId: String = "u1") = Photo(
        id = id,
        owner = owner,
        status = PhotoStatus.Ready,
        thumbUrl = null,
        displayUrl = null,
        width = null,
        height = null,
        likeCount = 0,
        likedByMe = false,
        uploader = UserSummary(id = uploaderId, username = uploaderId, displayName = uploaderId),
        credit = null,
    )

    private companion object {
        const val MARKER_ID = "marker-1"
        const val PLACE_ID = "place-1"
        val STOP = PhotoOwner.Stop(MARKER_ID)
    }
}

private class CountingPhotoRepository(private val inner: PhotoRepository) : PhotoRepository by inner {
    var loads = 0

    override suspend fun loadPhotos(owner: PhotoOwner): AppResult<List<Photo>, DataError.Network> {
        loads++
        return inner.loadPhotos(owner)
    }
}

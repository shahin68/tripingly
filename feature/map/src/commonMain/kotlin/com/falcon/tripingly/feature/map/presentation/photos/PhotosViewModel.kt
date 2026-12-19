package com.falcon.tripingly.feature.map.presentation.photos

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.account.SessionRepository
import com.falcon.tripingly.core.data.photos.PhotoErrorCodes
import com.falcon.tripingly.core.data.photos.PhotoRepository
import com.falcon.tripingly.core.data.photos.PhotoUpload
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.data.trips.hasCode
import com.falcon.tripingly.core.model.account.SessionState
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.social.PlaceLiveChange
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_error_delete_photo
import com.falcon.tripingly.feature.map.generated.resources.map_error_like_photo
import com.falcon.tripingly.feature.map.generated.resources.map_error_load_photos
import com.falcon.tripingly.feature.map.generated.resources.map_error_remove_photo
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The photos of a stop or a place in the sheet: the gallery, the photos picked on this device still going up, and the
 * full-screen viewer. The gallery loads when the sheet first opens. A stop's is its trip album, then its place's public
 * album (read only there); a place's is its public album. A stop's owners and editors add photos to its trip album
 * (picked or taken with the in-app camera); anyone adds photos to a place. Every photo belongs to whoever took it: only
 * they delete it, and the trip owner can take someone else's off the stop without deleting it (Two worlds,
 * 2026-12-13). Everyone likes photos. The server checks all of it too.
 */
class PhotosViewModel(
    private val owner: PhotoOwner,
    private val photoRepository: PhotoRepository,
    private val socialRepository: SocialRepository,
    sessionRepository: SessionRepository,
) : ViewModel() {

    private val ui = MutableStateFlow(UiState())

    private val myUserId = (sessionRepository.session.value as? SessionState.SignedIn)?.account?.id

    val uiState: StateFlow<State> = combine(
        photoRepository.photos(owner),
        photoRepository.uploads(owner),
        if (owner is PhotoOwner.Stop) photoRepository.hasPublicAlbum(owner.markerId) else flowOf(false),
        ui,
        ::toState,
    ).whileLive().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), State())

    init {
        load()
        // A photo over the limit doesn't go up by retrying: it leaves the uploads and the banner says why, with Get Pro
        // when Pro lifts the limit (Shahin, 2026-12-19).
        viewModelScope.launch {
            photoRepository.uploads(owner).collect { uploads ->
                uploads.forEach { upload ->
                    val error = (upload.state as? PhotoUpload.State.Failed)?.error
                    if (error?.hasCode(PhotoErrorCodes.PHOTO_LIMIT_REACHED) == true) {
                        photoRepository.dismissUpload(upload.key)
                        ui.update { it.copy(message = error.toUiText()) }
                    }
                }
            }
        }
    }

    fun onAction(action: Action) {
        when (action) {
            is Action.OnAddPhotos -> addPhotos(action.images)
            is Action.OnOpenCamera -> ui.update { it.copy(isCameraOpen = true) }
            is Action.OnCloseCamera -> ui.update { it.copy(isCameraOpen = false) }
            is Action.OnRetryUpload -> photoRepository.retryUpload(action.key)
            is Action.OnRemoveUpload -> photoRepository.dismissUpload(action.key)
            is Action.OnOpenPhoto -> openPhoto(action.photoId)
            is Action.OnClosePhoto -> ui.update { it.copy(openPhotoId = null) }
            is Action.OnDeletePhoto -> ui.update { it.copy(photoToDelete = action.photo) }
            is Action.OnConfirmDelete -> takeOff(isDelete = true)
            is Action.OnDismissDelete -> ui.update { it.copy(photoToDelete = null) }
            is Action.OnRemovePhoto -> ui.update { it.copy(photoToRemove = action.photo) }
            is Action.OnConfirmRemove -> takeOff(isDelete = false)
            is Action.OnDismissRemove -> ui.update { it.copy(photoToRemove = null) }
            is Action.OnToggleLike -> toggleLike(action.photo)
            is Action.OnDismissMessage -> ui.update { it.copy(message = null) }
        }
    }

    private fun toState(photos: List<Photo>?, uploads: List<PhotoUpload>, hasPublicAlbum: Boolean?, ui: UiState): State {
        // A photo still "uploading" is either one this device is sending (shown from its upload) or one
        // another device never finished; neither has anything to show yet.
        val gallery = photos.orEmpty().filter { it.status != PhotoStatus.Uploading }
        val viewable = gallery.filter { it.status == PhotoStatus.Ready }
        // A stop's own photos are its trip album; the rest are its place's public album.
        val (tripAlbum, publicAlbum) = if (owner is PhotoOwner.Stop) gallery.partition { it.owner == owner } else emptyList<Photo>() to gallery
        return State(
            owner = owner,
            photos = gallery.toImmutableList(),
            tripAlbum = tripAlbum.toImmutableList(),
            publicAlbum = publicAlbum.toImmutableList(),
            hasPublicAlbum = hasPublicAlbum == true,
            uploads = uploads.toImmutableList(),
            isLoading = photos == null && ui.isLoading,
            isFindingPhoto = ui.isFindingPhoto,
            viewable = viewable.toImmutableList(),
            openPhotoId = ui.openPhotoId,
            openPhotoIndex = viewable.indexOfFirst { it.id == ui.openPhotoId }.takeIf { it >= 0 },
            photoToDelete = ui.photoToDelete,
            photoToRemove = ui.photoToRemove,
            myUserId = myUserId,
            isSaving = ui.isSaving,
            isCameraOpen = ui.isCameraOpen,
            message = ui.message,
        )
    }

    /**
     * A place's public album is live while the sheet shows it (Shahin, 2026-12-13: "Even people uploading photos on it
     * should come in live"): what others add, delete or like there loads it again. A stop's photos come live with its trip.
     */
    private fun <T> Flow<T>.whileLive(): Flow<T> {
        if (owner !is PhotoOwner.Place) return this
        return channelFlow {
            launch {
                socialRepository.placeChanges(owner.placeId)
                    .filter { it == PlaceLiveChange.Photos || it == PlaceLiveChange.All }
                    .conflate()
                    .collect { photoRepository.loadPhotos(owner) }
            }
            collect { send(it) }
        }
    }

    private fun addPhotos(images: List<PickedImage>) {
        ui.update { it.copy(isCameraOpen = false) }
        if (images.isNotEmpty()) photoRepository.upload(owner, images)
    }

    private fun load() {
        viewModelScope.launch {
            val result = photoRepository.loadPhotos(owner)
            ui.update { it.copy(isLoading = false, message = (result as? AppResult.Error)?.error?.toUiText(Res.string.map_error_load_photos)) }
        }
    }

    /**
     * Opened from outside the sheet (the place card), the photo can be newer than the gallery this device
     * already has, so a photo the gallery doesn't know reloads it once. The first load counts as that reload.
     */
    private fun openPhoto(photoId: String) {
        val wasLoading = ui.value.isLoading
        ui.update { it.copy(openPhotoId = photoId, isFindingPhoto = true) }
        viewModelScope.launch {
            ui.first { !it.isLoading }
            val isKnown = photoRepository.photos(owner).first().orEmpty().any { it.id == photoId }
            val result = if (isKnown || wasLoading) null else photoRepository.loadPhotos(owner)
            ui.update { state ->
                state.copy(
                    isFindingPhoto = false,
                    message = (result as? AppResult.Error)?.error?.toUiText(Res.string.map_error_load_photos) ?: state.message,
                )
            }
        }
    }

    /**
     * Deletes my photo ([isDelete]) or takes someone else's off the stop, once confirmed. In the viewer, the viewer moves
     * on to the photo that takes its place (or the one before); it closes with the last one.
     */
    private fun takeOff(isDelete: Boolean) {
        val photo = (if (isDelete) ui.value.photoToDelete else ui.value.photoToRemove) ?: return
        val viewable = uiState.value.viewable
        val index = viewable.indexOfFirst { it.id == photo.id }
        val remaining = viewable.filterNot { it.id == photo.id }
        val next = remaining.getOrNull(index.coerceAtMost(remaining.size - 1))?.id
        ui.update { it.copy(photoToDelete = null, photoToRemove = null, isSaving = true) }
        viewModelScope.launch {
            val result = if (isDelete) photoRepository.deletePhoto(photo) else photoRepository.removeFromTrip(photo)
            val error = if (isDelete) Res.string.map_error_delete_photo else Res.string.map_error_remove_photo
            ui.update { state ->
                state.copy(
                    isSaving = false,
                    message = (result as? AppResult.Error)?.error?.toUiText(error),
                    openPhotoId = if (result is AppResult.Success && state.openPhotoId == photo.id) next else state.openPhotoId,
                )
            }
        }
    }

    /** Shows at once; see [PhotoRepository.setLiked]. */
    private fun toggleLike(photo: Photo) {
        val current = uiState.value.photos.firstOrNull { it.id == photo.id } ?: photo
        viewModelScope.launch {
            val result = photoRepository.setLiked(current, !current.likedByMe)
            if (result is AppResult.Error) ui.update { it.copy(message = result.error.toUiText(Res.string.map_error_like_photo)) }
        }
    }

    private data class UiState(
        val isLoading: Boolean = true,
        val openPhotoId: String? = null,
        val isFindingPhoto: Boolean = false,
        val photoToDelete: Photo? = null,
        val photoToRemove: Photo? = null,
        val isSaving: Boolean = false,
        val isCameraOpen: Boolean = false,
        val message: UiText? = null,
    )

    @Immutable
    data class State(
        /** Whose photos these are; null until the first state. */
        val owner: PhotoOwner? = null,
        /** The gallery as the server ranks it: a stop's [tripAlbum] then [publicAlbum]; a place's public album. */
        val photos: ImmutableList<Photo> = persistentListOf(),
        /**
         * A stop's trip album: members' uploads in progress first, then the trip owner's photos, then everyone else's,
         * each most liked, then first uploaded. Empty for a place.
         */
        val tripAlbum: ImmutableList<Photo> = persistentListOf(),
        /** The place's public album: people's photos most liked, then first uploaded, then Commons images. */
        val publicAlbum: ImmutableList<Photo> = persistentListOf(),
        /** A stop's place has a public album (not a trip spot's); always false for a place's own sheet. */
        val hasPublicAlbum: Boolean = false,
        /** Photos picked on this device that the server doesn't have yet. */
        val uploads: ImmutableList<PhotoUpload> = persistentListOf(),
        /** The gallery hasn't loaded yet. */
        val isLoading: Boolean = true,
        /** The photo asked for is being looked up, see [Action.OnOpenPhoto]. */
        val isFindingPhoto: Boolean = false,
        /** The photos the viewer pages through: the ready ones. */
        val viewable: ImmutableList<Photo> = persistentListOf(),
        /** The photo asked for with [Action.OnOpenPhoto], until it closes. */
        val openPhotoId: String? = null,
        /** The viewer is open on this index of [viewable]. */
        val openPhotoIndex: Int? = null,
        /** Waiting for the user to confirm. */
        val photoToDelete: Photo? = null,
        /** Someone else's photo the trip owner takes off the stop, waiting for them to confirm. */
        val photoToRemove: Photo? = null,
        /** Only the person who took a photo deletes it. */
        val myUserId: String? = null,
        /** A delete or remove is waiting for the server. */
        val isSaving: Boolean = false,
        /** The in-app camera is open; its photo comes back as [Action.OnAddPhotos]. */
        val isCameraOpen: Boolean = false,
        val message: UiText? = null,
    )

    sealed interface Action {
        /** Picked, or taken with the camera (which then closes). */
        data class OnAddPhotos(val images: List<PickedImage>) : Action
        data object OnOpenCamera : Action
        data object OnCloseCamera : Action
        data class OnRetryUpload(val key: String) : Action
        data class OnRemoveUpload(val key: String) : Action
        data class OnOpenPhoto(val photoId: String) : Action
        data object OnClosePhoto : Action
        /** Asks first; see [OnConfirmDelete]. */
        data class OnDeletePhoto(val photo: Photo) : Action
        data object OnConfirmDelete : Action
        data class OnToggleLike(val photo: Photo) : Action
        data object OnDismissDelete : Action
        /** The trip owner takes someone else's photo off the stop; asks first, see [OnConfirmRemove]. */
        data class OnRemovePhoto(val photo: Photo) : Action
        data object OnConfirmRemove : Action
        data object OnDismissRemove : Action
        data object OnDismissMessage : Action
    }
}

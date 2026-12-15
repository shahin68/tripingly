package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.photos.PhotoRepository
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoWithPlace
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_error_delete_photo
import com.falcon.tripingly.feature.social.generated.resources.social_error_like_photo
import com.falcon.tripingly.feature.social.generated.resources.social_error_load_photos
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A profile's Photos segment, newest first, a page at a time (Two worlds, 2026-12-13): [username] null is mine, every
 * photo I took with where it shows (or nowhere); someone else's are their photos in public albums. A photo opens in the
 * viewer, where I like it, delete my own, and open where it shows. My photo hidden after reports has a crossed-out eye
 * and Appeal (or a greyed Appealed) in the viewer.
 */
class ProfilePhotosViewModel(
    private val username: String?,
    private val photoRepository: PhotoRepository,
    spotRepository: SpotRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(State(isMine = username == null))
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private var cursor: String? = null
    private var loading: Job? = null

    /** A photo to open once the first page has it (a link about it). */
    private var openWhenLoaded: String? = null

    init {
        load(first = true)
        // The server sends no event for an appeal: my photo appealed here shows Appealed at once.
        viewModelScope.launch {
            spotRepository.appealed.filterIsInstance<AppealTarget.Photo>().collect { target ->
                change(target.id) { it.copy(hidden = it.hidden?.copy(appeal = AppealStatus.OPEN)) }
            }
        }
    }

    fun onAction(action: Action) {
        when (action) {
            Action.LoadMore -> if (cursor != null) load(first = false)
            Action.Reload -> load(first = true)
            is Action.Open -> _uiState.update { it.copy(openPhotoId = action.photoId) }
            is Action.OpenWhenLoaded -> openWhenLoaded(action.photoId)
            Action.Close -> _uiState.update { it.copy(openPhotoId = null) }
            is Action.ToggleLike -> toggleLike(action.photo)
            is Action.Delete -> _uiState.update { it.copy(photoToDelete = action.photo) }
            Action.ConfirmDelete -> delete()
            Action.DismissDelete -> _uiState.update { it.copy(photoToDelete = null) }
            Action.DismissMessage -> _uiState.update { it.copy(message = null) }
        }
    }

    /** A first page replaces any load on its way; a next page waits for it. */
    private fun load(first: Boolean) {
        if (first) loading?.cancel() else if (loading?.isActive == true) return
        loading = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            val page = if (first) null else cursor
            val result = if (username == null) photoRepository.myPhotos(page) else photoRepository.photosOf(username, page)
            when (result) {
                is AppResult.Success -> {
                    cursor = result.data.nextCursor
                    _uiState.update { state ->
                        val photos = if (first) result.data.items else state.photos + result.data.items.filterNot { new -> state.photos.any { it.photo.id == new.photo.id } }
                        state.copy(photos = photos.toImmutableList(), isLoading = false, hasLoaded = true)
                    }
                    if (first) {
                        openWhenLoaded?.let { photoId ->
                            openWhenLoaded = null
                            if (_uiState.value.photos.any { it.photo.id == photoId }) _uiState.update { it.copy(openPhotoId = photoId) }
                        }
                    }
                }
                is AppResult.Error -> _uiState.update {
                    // Nothing shown yet: the error line with a retry; photos already shown stay, with a banner.
                    val message = result.error.toUiText(Res.string.social_error_load_photos)
                    if (it.photos.isEmpty()) it.copy(isLoading = false, loadError = message) else it.copy(isLoading = false, message = message)
                }
            }
        }
    }

    /**
     * A notice's link to one of my photos: the list loads afresh (the notice says something changed, e.g. it was hidden,
     * which the kept list doesn't know yet) and [photoId] opens from it; one not on its first page just leaves my Photos showing.
     */
    private fun openWhenLoaded(photoId: String) {
        openWhenLoaded = photoId
        load(first = true)
    }

    /** Shows at once and goes back on a refusal. */
    private fun toggleLike(photo: Photo) {
        val before = _uiState.value.photos.firstOrNull { it.photo.id == photo.id }?.photo ?: return
        val liked = !before.likedByMe
        change(photo.id) { it.copy(likedByMe = liked, likeCount = (it.likeCount + if (liked) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            if (photoRepository.setLiked(before, liked) is AppResult.Error) {
                change(photo.id) { it.copy(likedByMe = before.likedByMe, likeCount = before.likeCount) }
                _uiState.update { it.copy(message = UiText.Resource(Res.string.social_error_like_photo)) }
            }
        }
    }

    /** My photo goes everywhere it shows; the viewer moves on to the next photo (or the one before) and closes with the last. */
    private fun delete() {
        val photo = _uiState.value.photoToDelete ?: return
        val photos = _uiState.value.photos
        val index = photos.indexOfFirst { it.photo.id == photo.id }
        val remaining = photos.filterNot { it.photo.id == photo.id }
        val next = remaining.getOrNull(index.coerceAtMost(remaining.size - 1))?.photo?.id
        _uiState.update { it.copy(photoToDelete = null, isSaving = true) }
        viewModelScope.launch {
            val result = photoRepository.deletePhoto(photo)
            _uiState.update { state ->
                if (result is AppResult.Error) {
                    state.copy(isSaving = false, message = result.error.toUiText(Res.string.social_error_delete_photo))
                } else {
                    state.copy(
                        isSaving = false,
                        photos = state.photos.filterNot { it.photo.id == photo.id }.toImmutableList(),
                        openPhotoId = if (state.openPhotoId == photo.id) next else state.openPhotoId,
                    )
                }
            }
        }
    }

    private fun change(photoId: String, change: (Photo) -> Photo) = _uiState.update { state ->
        state.copy(photos = state.photos.map { if (it.photo.id == photoId) it.copy(photo = change(it.photo)) else it }.toImmutableList())
    }

    @Immutable
    data class State(
        /** My own Photos: every photo I took, with a mark on those shown nowhere; I delete them. */
        val isMine: Boolean = false,
        val photos: ImmutableList<PhotoWithPlace> = persistentListOf(),
        val isLoading: Boolean = false,
        val hasLoaded: Boolean = false,
        val loadError: UiText? = null,
        /** The viewer is open on this photo. */
        val openPhotoId: String? = null,
        /** Waiting for me to confirm. */
        val photoToDelete: Photo? = null,
        /** A delete is waiting for the server. */
        val isSaving: Boolean = false,
        val message: UiText? = null,
    )

    sealed interface Action {
        data object LoadMore : Action
        data object Reload : Action
        data class Open(val photoId: String) : Action
        /** Opens it once my photos have loaded (a link about it). */
        data class OpenWhenLoaded(val photoId: String) : Action
        data object Close : Action
        data class ToggleLike(val photo: Photo) : Action
        /** Asks first; see [ConfirmDelete]. */
        data class Delete(val photo: Photo) : Action
        data object ConfirmDelete : Action
        data object DismissDelete : Action
        data object DismissMessage : Action
    }
}

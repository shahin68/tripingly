package com.falcon.tripingly.core.data.photos

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.photo.PhotoWithPlace
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.uuid.Uuid

/** Photos in memory, ready at once and without images, for building and demoing without the server. */
class FakePhotoRepository : PhotoRepository {
    private val galleries = MutableStateFlow<Map<PhotoOwner, List<Photo>>>(emptyMap())

    override fun photos(owner: PhotoOwner): Flow<List<Photo>?> = galleries.map { it[owner] }

    /** What the server would send as [owner]'s grid. */
    fun seed(owner: PhotoOwner, photos: List<Photo>) = galleries.update { it + (owner to photos) }

    /** Stops whose place has a public album, as the server would say. */
    val publicAlbums = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    override fun hasPublicAlbum(markerId: String): Flow<Boolean?> = publicAlbums.map { it[markerId] }

    /** Photos this device is sending (the fake's own uploads finish at once, so only tests put any here). */
    val sending = MutableStateFlow<List<PhotoUpload>>(emptyList())

    override fun uploads(owner: PhotoOwner): Flow<List<PhotoUpload>> = sending.map { uploads -> uploads.filter { it.owner == owner } }

    /** Every grid asked for from the server, in order. */
    val loads = mutableListOf<PhotoOwner>()

    override suspend fun loadPhotos(owner: PhotoOwner): AppResult<List<Photo>, DataError.Network> {
        loads += owner
        galleries.update { if (owner in it) it else it + (owner to emptyList()) }
        return AppResult.Success(galleries.value.getValue(owner))
    }

    override fun upload(owner: PhotoOwner, images: List<PickedImage>) {
        galleries.update { all ->
            val gallery = all[owner].orEmpty()
            all + (owner to images.map { photo(owner) } + gallery)
        }
    }

    override fun retryUpload(key: String) = Unit

    override fun dismissUpload(key: String) = sending.update { uploads -> uploads.filterNot { it.key == key } }

    /** What the server would send as my profile's photos, and as someone's ([theirs], by username). */
    var mine: List<PhotoWithPlace> = emptyList()
    var theirs: Map<String, List<PhotoWithPlace>> = emptyMap()

    override suspend fun deletePhoto(photo: Photo): AppResult<Unit, DataError.Network> {
        galleries.update { all -> all.mapValues { (_, gallery) -> gallery.filterNot { it.id == photo.id } } }
        mine = mine.filterNot { it.photo.id == photo.id }
        return AppResult.Success(Unit)
    }

    override suspend fun removeFromTrip(photo: Photo): AppResult<Unit, DataError.Network> {
        galleries.update { all -> all.mapValues { (_, gallery) -> gallery.filterNot { it.id == photo.id } } }
        return AppResult.Success(Unit)
    }

    override suspend fun myPhotos(cursor: String?): AppResult<Page<PhotoWithPlace>, DataError.Network> = AppResult.Success(Page(mine, null))

    override suspend fun photosOf(username: String, cursor: String?): AppResult<Page<PhotoWithPlace>, DataError.Network> =
        AppResult.Success(Page(theirs[username].orEmpty(), null))

    override suspend fun setLiked(photo: Photo, liked: Boolean): AppResult<Unit, DataError.Network> {
        galleries.update { all ->
            all.mapValues { (_, gallery) ->
                gallery.map {
                    if (it.id != photo.id || it.likedByMe == liked) it
                    else it.copy(likedByMe = liked, likeCount = (it.likeCount + if (liked) 1 else -1).coerceAtLeast(0))
                }
            }
        }
        return AppResult.Success(Unit)
    }

    private fun photo(owner: PhotoOwner) = Photo(
        id = Uuid.random().toString(),
        owner = owner,
        status = PhotoStatus.Ready,
        thumbUrl = null,
        displayUrl = null,
        width = null,
        height = null,
        likeCount = 0,
        likedByMe = false,
        uploader = null,
        credit = null,
    )
}

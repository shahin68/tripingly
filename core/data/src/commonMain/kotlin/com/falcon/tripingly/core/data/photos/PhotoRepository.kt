package com.falcon.tripingly.core.data.photos

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.photo.PhotoWithPlace
import kotlinx.coroutines.flow.Flow

/**
 * Photos in stops' trip albums and places' public albums. Every photo belongs to whoever took it: only they delete it.
 * Uploads run from the app scope, so leaving a screen doesn't stop them: each picked image is shrunk and stripped of its
 * metadata on the phone, sent straight to storage, then processed by the server. A stop's cover (kept by the server)
 * and photo count in the trips cache follow its photos.
 */
interface PhotoRepository {
    /**
     * The gallery as the server last sent it, null until loaded. A stop's is its trip album (members' uploads still
     * processing or failed first, then the trip owner's photos, then everyone else's), then its place's public album
     * (people's photos, then Commons); each photo's owner says which album it is in. A place's is its public album
     * (with my own processing and failed ones). New uploads join at the top.
     */
    fun photos(owner: PhotoOwner): Flow<List<Photo>?>

    /**
     * Whether a stop's place has a public album (an OpenStreetMap place or a spot on the map; a trip spot has none), as
     * its photos last said; null until they load.
     */
    fun hasPublicAlbum(markerId: String): Flow<Boolean?>

    /** Images picked for [owner] that the server doesn't have yet. */
    fun uploads(owner: PhotoOwner): Flow<List<PhotoUpload>>

    suspend fun loadPhotos(owner: PhotoOwner): AppResult<List<Photo>, DataError.Network>

    /** Queues the picked [images] for [owner]. */
    fun upload(owner: PhotoOwner, images: List<PickedImage>)

    fun retryUpload(key: String)

    fun dismissUpload(key: String)

    /** Deletes one of my photos. */
    suspend fun deletePhoto(photo: Photo): AppResult<Unit, DataError.Network>

    /** The trip owner takes someone else's photo off its stop; it isn't deleted, it stays with whoever took it. */
    suspend fun removeFromTrip(photo: Photo): AppResult<Unit, DataError.Network>

    /** My photos, newest first, a page at a time, each with where it shows. */
    suspend fun myPhotos(cursor: String?): AppResult<Page<PhotoWithPlace>, DataError.Network>

    /** Someone's photos in public albums, newest first. */
    suspend fun photosOf(username: String, cursor: String?): AppResult<Page<PhotoWithPlace>, DataError.Network>

    /** Likes or unlikes; the heart and count change in the gallery at once and go back on a refusal. */
    suspend fun setLiked(photo: Photo, liked: Boolean): AppResult<Unit, DataError.Network>
}

/** The photo answers the app handles by code. */
object PhotoErrorCodes {
    /** My photos at this stop, place or spot, or in total, reached the limit: retrying doesn't help. */
    const val PHOTO_LIMIT_REACHED = "PHOTO_LIMIT_REACHED"
}

/** Turns a picked image into the JPEG that's uploaded; see [prepareJpeg]. */
fun interface PhotoPreparer {
    fun prepare(image: ByteArray, maxEdge: Int, quality: Int): ByteArray?
}

internal val PlatformPhotoPreparer = PhotoPreparer(::prepareJpeg)

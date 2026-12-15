package com.falcon.tripingly.core.network.photos

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.network.model.PhotoDto
import com.falcon.tripingly.core.network.model.ProfilePhotoPageDto
import com.falcon.tripingly.core.network.model.StopPhotosDto
import com.falcon.tripingly.core.network.model.UploadUrlRequestDto
import com.falcon.tripingly.core.network.model.UploadUrlResponseDto
import de.jensklingenberg.ktorfit.http.Body
import de.jensklingenberg.ktorfit.http.DELETE
import de.jensklingenberg.ktorfit.http.GET
import de.jensklingenberg.ktorfit.http.Headers
import de.jensklingenberg.ktorfit.http.POST
import de.jensklingenberg.ktorfit.http.Path
import de.jensklingenberg.ktorfit.http.Query

/** Photos on markers, places and my profile. The file itself goes straight to storage, see [StorageClient]. */
interface PhotosApi {
    /** A new photo, waiting for its upload, and the signed URL to `PUT` the file to (10 minutes). */
    @POST("markers/{id}/photos/upload-url")
    @Headers("Content-Type: application/json")
    suspend fun uploadUrl(
        @Path("id") markerId: String,
        @Body body: UploadUrlRequestDto,
    ): AppResult<UploadUrlResponseDto, DataError.Network>

    /** Like [uploadUrl], for a photo on a place (no trip); at most the server's daily number per person. */
    @POST("places/{id}/photos/upload-url")
    @Headers("Content-Type: application/json")
    suspend fun placeUploadUrl(
        @Path("id") placeId: String,
        @Body body: UploadUrlRequestDto,
    ): AppResult<UploadUrlResponseDto, DataError.Network>

    /** Like [uploadUrl], for my profile photo; it becomes my avatar once processed (also during onboarding). */
    @POST("me/avatar/upload-url")
    @Headers("Content-Type: application/json")
    suspend fun profilePhotoUploadUrl(@Body body: UploadUrlRequestDto): AppResult<UploadUrlResponseDto, DataError.Network>

    /** Back to the letter avatar. */
    @DELETE("me/avatar")
    suspend fun removeProfilePhoto(): AppResult<Unit, DataError.Network>

    /** The file is in storage: the server makes the thumbnail and display sizes. */
    @POST("photos/{id}/complete")
    suspend fun complete(@Path("id") id: String): AppResult<PhotoDto, DataError.Network>

    /**
     * The stop's trip album (members' uploads still processing or failed first, then the trip owner's photos, then
     * everyone else's, each most liked first) and its place's public album (people's photos, then Commons).
     */
    @GET("markers/{id}/photos")
    suspend fun photos(@Path("id") markerId: String): AppResult<StopPhotosDto, DataError.Network>

    /** The place's public album, most liked first; my own processing and failed ones too. */
    @GET("places/{id}/photos")
    suspend fun placePhotos(@Path("id") placeId: String): AppResult<List<PhotoDto>, DataError.Network>

    /** Only the uploader deletes a photo. */
    @DELETE("photos/{id}")
    suspend fun delete(@Path("id") id: String): AppResult<Unit, DataError.Network>

    /** The trip owner takes someone else's photo off the stop; it isn't deleted, it stays with its uploader. */
    @DELETE("markers/{id}/photos/{photoId}")
    suspend fun removeFromTrip(@Path("id") markerId: String, @Path("photoId") photoId: String): AppResult<Unit, DataError.Network>

    /** Every photo of mine, newest first, each with where it shows. */
    @GET("me/photos")
    suspend fun myPhotos(@Query("cursor") cursor: String?, @Query("limit") limit: Int): AppResult<ProfilePhotoPageDto, DataError.Network>

    /** Someone's photos in public albums, newest first. */
    @GET("users/{username}/photos")
    suspend fun photosOf(
        @Path("username") username: String,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
    ): AppResult<ProfilePhotoPageDto, DataError.Network>
}

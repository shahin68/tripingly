package com.falcon.tripingly.core.network.social

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.network.IDEMPOTENCY_KEY_HEADER
import com.falcon.tripingly.core.network.model.CommentDto
import com.falcon.tripingly.core.network.model.CommentPageDto
import com.falcon.tripingly.core.network.model.CreateCommentDto
import com.falcon.tripingly.core.network.model.CreateReportDto
import com.falcon.tripingly.core.network.model.ExplorePageDto
import com.falcon.tripingly.core.network.model.HotStateDto
import com.falcon.tripingly.core.network.model.LikeStateDto
import com.falcon.tripingly.core.network.model.ReportDto
import de.jensklingenberg.ktorfit.http.Body
import de.jensklingenberg.ktorfit.http.DELETE
import de.jensklingenberg.ktorfit.http.GET
import de.jensklingenberg.ktorfit.http.Header
import de.jensklingenberg.ktorfit.http.Headers
import de.jensklingenberg.ktorfit.http.POST
import de.jensklingenberg.ktorfit.http.PUT
import de.jensklingenberg.ktorfit.http.Path
import de.jensklingenberg.ktorfit.http.Query

/** Explore, comments, likes and reports. */
interface SocialApi {
    /**
     * Explore's one list (Shahin, 2026-12-03): public trips and spots ([kind] `all`, `trips` or `spots`), best first, the
     * ranking frozen from the first page on. [period] (trips only) is a key from app-config `explorePeriods`. [lat] and
     * [lng] (Near me, not stored) or a picked place narrow it to a place: [country] (ISO code) matches what each stop and
     * spot saved, [area] (`region` or `city`, named by the server from [areaLat]/[areaLng]) narrows it to a region or
     * city in it, and [bbox] (`minLng,minLat,maxLng,maxLat`) to a smaller area inside the country (Shahin, 2026-12-06).
     * [border] (`way/<id>` or `relation/<id>`, the picked place's own OSM id) goes with them: where the server has that
     * border (the countries it imports) it decides alone, at any level, typed search too.
     * [query] (2–100 characters) searches trip titles and spot names. [cursor] continues it with the same filters.
     */
    @GET("explore")
    suspend fun explore(
        @Query("kind") kind: String,
        @Query("period") period: String?,
        @Query("lat") lat: Double?,
        @Query("lng") lng: Double?,
        @Query("country") country: String?,
        @Query("area") area: String?,
        @Query("areaLat") areaLat: Double?,
        @Query("areaLng") areaLng: Double?,
        @Query("bbox") bbox: String?,
        @Query("border") border: String?,
        @Query("q") query: String?,
        @Query("cursor") cursor: String?,
    ): AppResult<ExplorePageDto, DataError.Network>

    /** Main comments, most liked first, then newest first; comments by people with a block with me are left out. */
    @GET("markers/{id}/comments")
    suspend fun comments(
        @Path("id") markerId: String,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
    ): AppResult<CommentPageDto, DataError.Network>

    /** A main comment's replies, oldest first. */
    @GET("comments/{id}/replies")
    suspend fun replies(
        @Path("id") commentId: String,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
    ): AppResult<CommentPageDto, DataError.Network>

    @POST("markers/{id}/comments")
    @Headers("Content-Type: application/json")
    suspend fun addComment(
        @Path("id") markerId: String,
        @Body body: CreateCommentDto,
        @Header(IDEMPOTENCY_KEY_HEADER) idempotencyKey: String,
    ): AppResult<CommentDto, DataError.Network>

    /** A spot's own comments (Two worlds, 2026-12-13), like a stop's: main comments, most liked first, then newest first. */
    @GET("places/{id}/comments")
    suspend fun placeComments(
        @Path("id") placeId: String,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
    ): AppResult<CommentPageDto, DataError.Network>

    @POST("places/{id}/comments")
    @Headers("Content-Type: application/json")
    suspend fun addPlaceComment(
        @Path("id") placeId: String,
        @Body body: CreateCommentDto,
        @Header(IDEMPOTENCY_KEY_HEADER) idempotencyKey: String,
    ): AppResult<CommentDto, DataError.Network>

    /** The author, the trip's owner, or on a spot its maker. */
    @DELETE("comments/{id}")
    suspend fun deleteComment(@Path("id") commentId: String): AppResult<Unit, DataError.Network>

    /** [targetType]: `trip`, `photo`, `comment` or `place_image`. Idempotent. */
    @PUT("likes/{targetType}/{targetId}")
    suspend fun like(
        @Path("targetType") targetType: String,
        @Path("targetId") targetId: String,
    ): AppResult<LikeStateDto, DataError.Network>

    @DELETE("likes/{targetType}/{targetId}")
    suspend fun unlike(
        @Path("targetType") targetType: String,
        @Path("targetId") targetId: String,
    ): AppResult<LikeStateDto, DataError.Network>

    /** A stop's flame marks its place. Idempotent. */
    @PUT("places/{id}/hot")
    suspend fun markHot(@Path("id") placeId: String): AppResult<HotStateDto, DataError.Network>

    @DELETE("places/{id}/hot")
    suspend fun unmarkHot(@Path("id") placeId: String): AppResult<HotStateDto, DataError.Network>

    /** An open report by me on the same target is answered again (200). 20 a day. */
    @POST("reports")
    @Headers("Content-Type: application/json")
    suspend fun report(@Body body: CreateReportDto): AppResult<ReportDto, DataError.Network>
}

package com.falcon.tripingly.core.network.spots

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.network.model.AccountDeletionDto
import com.falcon.tripingly.core.network.model.AppealDto
import com.falcon.tripingly.core.network.model.AppealTokenDto
import com.falcon.tripingly.core.network.model.CreateAppealDto
import com.falcon.tripingly.core.network.model.CreateSpotDto
import com.falcon.tripingly.core.network.model.MySpotPinsDto
import com.falcon.tripingly.core.network.model.PlaceDetailDto
import com.falcon.tripingly.core.network.model.ProfileSpotPageDto
import com.falcon.tripingly.core.network.model.PublishSpotDto
import com.falcon.tripingly.core.network.model.SimilarSpotsBodyDto
import com.falcon.tripingly.core.network.model.SimilarSpotsDto
import com.falcon.tripingly.core.network.model.StopSpotDto
import com.falcon.tripingly.core.network.model.SuspensionAppealDto
import com.falcon.tripingly.core.network.model.TripSummaryPageDto
import com.falcon.tripingly.core.network.model.UpdateSpotDto
import com.falcon.tripingly.core.network.model.VoteSpotDto
import de.jensklingenberg.ktorfit.http.Body
import de.jensklingenberg.ktorfit.http.DELETE
import de.jensklingenberg.ktorfit.http.GET
import de.jensklingenberg.ktorfit.http.Headers
import de.jensklingenberg.ktorfit.http.PATCH
import de.jensklingenberg.ktorfit.http.POST
import de.jensklingenberg.ktorfit.http.Path
import de.jensklingenberg.ktorfit.http.Query

/** Custom spots on Spotlight: the similar-spot check, making and sharing, editing, votes, leaving, lists, appeals. */
interface SpotsApi {
    /** OSM places and spots on the map near the point with a similar name, nearest first. The point isn't stored. */
    @POST("places/similar")
    @Headers("Content-Type: application/json")
    suspend fun similar(@Body body: SimilarSpotsBodyDto): AppResult<SimilarSpotsDto, DataError.Network>

    /**
     * A spot on Spotlight at once, outside any trip (the only way to make a public spot): 409 SIMILAR_SPOTS_FOUND unless
     * confirmed, 403 SPOT_MAP_LIMIT, 429 SPOT_MAP_COOLDOWN. A refusal saves nothing.
     */
    @POST("spots")
    @Headers("Content-Type: application/json")
    suspend fun create(@Body body: CreateSpotDto): AppResult<PlaceDetailDto, DataError.Network>

    /**
     * Put on Spotlight on my stop at a quick tap or an address: my new spot there, only this stop moved onto it. 409
     * SIMILAR_SPOTS_FOUND unless confirmed, 403 SPOT_MAP_LIMIT, 429 SPOT_MAP_COOLDOWN; a refusal saves nothing.
     */
    @POST("markers/{id}/spot")
    @Headers("Content-Type: application/json")
    suspend fun fromStop(@Path("id") markerId: String, @Body body: StopSpotDto): AppResult<PlaceDetailDto, DataError.Network>

    /** "Is this spot real?", once: 409 SPOT_VOTE_CLOSED, 403 VOTE_ACCOUNT_TOO_NEW. Answers the spot. */
    @POST("places/{id}/vote")
    @Headers("Content-Type: application/json")
    suspend fun vote(@Path("id") placeId: String, @Body body: VoteSpotDto): AppResult<PlaceDetailDto, DataError.Network>

    /** My spot others added to stays for them without my name; my comments on it go. 409 SPOT_NO_CONTRIBUTIONS. */
    @POST("places/{id}/leave")
    suspend fun leave(@Path("id") placeId: String): AppResult<Unit, DataError.Network>

    /** My trip spot goes on Spotlight: 409 SIMILAR_SPOTS_FOUND unless confirmed, 403 SPOT_MAP_LIMIT, 429 SPOT_MAP_COOLDOWN. */
    @POST("places/{id}/publish")
    @Headers("Content-Type: application/json")
    suspend fun publish(@Path("id") placeId: String, @Body body: PublishSpotDto): AppResult<PlaceDetailDto, DataError.Network>

    /** Edit spot: only what changed; 409 SPOT_NOT_EDITABLE for a field the state doesn't allow, 409 SIMILAR_SPOTS_FOUND on a rename. */
    @PATCH("places/{id}")
    @Headers("Content-Type: application/json")
    suspend fun update(@Path("id") placeId: String, @Body body: UpdateSpotDto): AppResult<PlaceDetailDto, DataError.Network>

    /**
     * My spot goes for everyone, while nobody else added to it (409 SPOT_HAS_CONTRIBUTIONS: leave it instead); my stops on
     * it go too, others keep theirs as plain stops. 404 for a place not my spot.
     */
    @DELETE("places/{id}")
    suspend fun delete(@Path("id") placeId: String): AppResult<Unit, DataError.Network>

    /** Trips with the spot, most liked first: mine (private too) and others' public ones, never [tripId] (the trip on screen). */
    @GET("places/{id}/trips")
    suspend fun trips(
        @Path("id") placeId: String,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
        @Query("tripId") tripId: String? = null,
    ): AppResult<TripSummaryPageDto, DataError.Network>

    /** Every spot of mine that was ever shared, most flames first, each with its mySpot. */
    @GET("me/spots")
    suspend fun mySpots(@Query("cursor") cursor: String?, @Query("limit") limit: Int): AppResult<ProfileSpotPageDto, DataError.Network>

    /** Every spot of mine in [bbox] (`minLng,minLat,maxLng,maxLat`), private too, most flames first: the "My spots" chip. */
    @GET("me/spots/in-view")
    suspend fun mySpotsInView(@Query("bbox") bbox: String): AppResult<MySpotPinsDto, DataError.Network>

    /** Someone's spots on the map. */
    @GET("users/{username}/spots")
    suspend fun spotsOf(
        @Path("username") username: String,
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
    ): AppResult<ProfileSpotPageDto, DataError.Network>

    /** Appeal a hidden spot or photo of mine, once. 409 ALREADY_APPEALED. */
    @POST("appeals")
    @Headers("Content-Type: application/json")
    suspend fun appeal(@Body body: CreateAppealDto): AppResult<AppealDto, DataError.Network>

    /** Signed out: appeal my suspension with the sign-in's appeal token. 401 APPEAL_TOKEN_INVALID, 409 ALREADY_APPEALED. */
    @POST("auth/appeal")
    @Headers("Content-Type: application/json")
    suspend fun appealSuspension(@Body body: SuspensionAppealDto): AppResult<AppealDto, DataError.Network>

    /** Signed out: delete my suspended account with the appeal token. 401 APPEAL_TOKEN_INVALID. */
    @POST("auth/appeal/delete-account")
    @Headers("Content-Type: application/json")
    suspend fun deleteSuspended(@Body body: AppealTokenDto): AppResult<AccountDeletionDto, DataError.Network>
}

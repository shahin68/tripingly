package com.falcon.tripingly.core.data.places

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.ProfileSpot
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.place.SpotEdit
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlinx.coroutines.flow.Flow

/**
 * Custom spots on the public map, one call per action of the maker. Errors stay [DataError.Network], handled by
 * code ([SpotErrorCodes]).
 */
interface SpotRepository {
    /** Ids of my spots that moved on the map, on any device of mine (live), or that I appealed here, so lists and open details reload. */
    val changes: Flow<String>

    /** Spots near [at] named like [name], nearest first; the point is used for the request only. */
    suspend fun similar(name: String, at: GeoPoint, excludePlaceId: String? = null): AppResult<List<SimilarSpot>, DataError.Network>

    /** Public on for my spot; [confirmed] is "Mine is new". */
    suspend fun publish(placeId: String, confirmed: Boolean = false): AppResult<PlaceDetails, DataError.Network>

    suspend fun edit(placeId: String, edit: SpotEdit): AppResult<PlaceDetails, DataError.Network>

    /** Deletes my spot for good, in any state (Shahin, 2026-12-04): my stops on it go, other people keep theirs. */
    suspend fun delete(placeId: String): AppResult<Unit, DataError.Network>

    /** Trips with the spot, most liked first: mine (private too) and others' public ones, never [tripId] (the trip on screen). */
    suspend fun trips(placeId: String, cursor: String?, tripId: String? = null): AppResult<Page<PublicTrip>, DataError.Network>

    /** Every spot of mine that was ever shared, with where it stands. */
    suspend fun mySpots(cursor: String?): AppResult<Page<ProfileSpot>, DataError.Network>

    /**
     * Pins of every spot of mine in [bounds], private ones too (only I see them), most flames first: "My spots" on the map.
     * Always asks the server; the answer is kept for [cachedMyPinsIn].
     */
    suspend fun myPinsIn(bounds: GeoBounds): AppResult<List<MapPlace>, DataError.Network>

    /**
     * My spots in [bounds] from the answers of [myPinsIn] this session, at once and without a request, so "My spots" shows
     * them while the server is asked again. A spot that changed is left out until the server answers again.
     */
    fun cachedMyPinsIn(bounds: GeoBounds): List<MapPlace>

    /** Drops the kept spots: they were the signed-in user's. */
    fun forgetMyPins()

    /** Someone's spots on the map. */
    suspend fun spotsOf(username: String, cursor: String?): AppResult<Page<ProfileSpot>, DataError.Network>

    /** Appeal a hidden spot or photo of mine; [message] is optional. */
    suspend fun appeal(target: AppealTarget, message: String?): AppResult<Unit, DataError.Network>

    /** Signed out, with the suspended sign-in's [appealToken]: appeal the suspension. */
    suspend fun appealSuspension(appealToken: String, message: String?): AppResult<Unit, DataError.Network>

    /** Signed out, with the suspended sign-in's [appealToken]: delete the account. */
    suspend fun deleteSuspendedAccount(appealToken: String): AppResult<Unit, DataError.Network>
}

/** The spot answers the app handles by code. */
object SpotErrorCodes {
    /** Similar spots are nearby; ask again with "Mine is new" ([SpotRepository.similar] lists them). */
    const val SIMILAR_SPOTS_FOUND = "SIMILAR_SPOTS_FOUND"
    /** The week after my first spot: it stays private. */
    const val SPOT_MAP_LIMIT = "SPOT_MAP_LIMIT"
    /** The hidden share cap: it stays private. */
    const val SPOT_MAP_COOLDOWN = "SPOT_MAP_COOLDOWN"
    /** A field its state doesn't let me change any more. */
    const val SPOT_NOT_EDITABLE = "SPOT_NOT_EDITABLE"
    /** It was appealed already. */
    const val ALREADY_APPEALED = "ALREADY_APPEALED"
    /** The suspended sign-in's appeal token expired, or the account is no longer suspended. */
    const val APPEAL_TOKEN_INVALID = "APPEAL_TOKEN_INVALID"
}

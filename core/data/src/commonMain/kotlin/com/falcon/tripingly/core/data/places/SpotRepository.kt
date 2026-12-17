package com.falcon.tripingly.core.data.places

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.NewSpot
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

    /**
     * What I appealed here (sent now, or already sent on another device): the server sends no event for an appeal, so
     * the screens showing that photo, trip or stop mark it Appealed from this.
     */
    val appealed: Flow<AppealTarget>

    /** Spots near [at] named like [name], nearest first; the point is used for the request only. */
    suspend fun similar(name: String, at: GeoPoint, excludePlaceId: String? = null): AppResult<List<SimilarSpot>, DataError.Network>

    /** A spot on Spotlight, outside any trip; [confirmed] is "Mine is new". A refusal saves nothing. */
    suspend fun create(spot: NewSpot, confirmed: Boolean = false): AppResult<PlaceDetails, DataError.Network>

    /**
     * Put on Spotlight on my stop at a quick tap or an address (`canBecomeSpot`): my new spot at the stop's point (the
     * server's, [spot]'s location isn't sent), only this stop moved onto it; [confirmed] is "Mine is new". A refusal
     * saves nothing.
     */
    suspend fun fromStop(markerId: String, spot: NewSpot, confirmed: Boolean = false): AppResult<PlaceDetails, DataError.Network>

    /** Put on Spotlight for my trip spot; [confirmed] is "Mine is new". */
    suspend fun publish(placeId: String, confirmed: Boolean = false): AppResult<PlaceDetails, DataError.Network>

    /** "Is this spot real?": [real] Yes or No, once. Answers the spot. */
    suspend fun vote(placeId: String, real: Boolean): AppResult<PlaceDetails, DataError.Network>

    /** Leave this spot: others added to it, so it stays for them without my name. */
    suspend fun leave(placeId: String): AppResult<Unit, DataError.Network>

    suspend fun edit(placeId: String, edit: SpotEdit): AppResult<PlaceDetails, DataError.Network>

    /** Deletes my spot for good while nobody else added to it: my stops on it go, other people keep theirs. */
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

    /** Appeal a hidden spot, photo, trip or stop of mine; [message] is optional. */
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
    /** An out spot never goes back on Spotlight. */
    const val SPOT_CANT_RETURN = "SPOT_CANT_RETURN"
    /** The spot can't be voted on any more (approved, or off Spotlight). */
    const val SPOT_VOTE_CLOSED = "SPOT_VOTE_CLOSED"
    /** My account is too new to answer "Is this spot real?". */
    const val VOTE_ACCOUNT_TOO_NEW = "VOTE_ACCOUNT_TOO_NEW"
    /** Others added to my spot meanwhile: it can only be left, not deleted. */
    const val SPOT_HAS_CONTRIBUTIONS = "SPOT_HAS_CONTRIBUTIONS"
    /** Nobody else added to my spot: it is deleted, not left. */
    const val SPOT_NO_CONTRIBUTIONS = "SPOT_NO_CONTRIBUTIONS"
    /** It was appealed already. */
    const val ALREADY_APPEALED = "ALREADY_APPEALED"
    /** The suspended sign-in's appeal token expired, or the account is no longer suspended. */
    const val APPEAL_TOKEN_INVALID = "APPEAL_TOKEN_INVALID"
}

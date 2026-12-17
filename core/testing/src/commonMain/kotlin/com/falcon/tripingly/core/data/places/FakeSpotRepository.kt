package com.falcon.tripingly.core.data.places

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.NewSpot
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.ProfileSpot
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.place.SpotEdit
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** Answers what the test sets; [calls] records every call by name and its main argument. */
class FakeSpotRepository : SpotRepository {
    val calls = mutableListOf<String>()
    var similar: AppResult<List<SimilarSpot>, DataError.Network> = AppResult.Success(emptyList())
    var details: AppResult<PlaceDetails, DataError.Network> = AppResult.Success(PlaceDetails("p1", "Spot", PlaceCategory("other"), 0, null, null, emptyList()))
    var trips: AppResult<Page<PublicTrip>, DataError.Network> = AppResult.Success(Page(emptyList(), null))
    var spots: AppResult<Page<ProfileSpot>, DataError.Network> = AppResult.Success(Page(emptyList(), null))
    var myPins: AppResult<List<MapPlace>, DataError.Network> = AppResult.Success(emptyList())
    var unit: AppResult<Unit, DataError.Network> = AppResult.Success(Unit)
    val lastEdits = mutableListOf<SpotEdit>()
    /** Set: an edit waits for it, so a test sees what shows while the server answers. */
    var editGate: CompletableDeferred<Unit>? = null
    /** Holds a delete's answer until completed. */
    var deleteGate: CompletableDeferred<Unit>? = null
    val changesFlow = MutableSharedFlow<String>(extraBufferCapacity = 8)
    override val changes: Flow<String> get() = changesFlow
    val appealedFlow = MutableSharedFlow<AppealTarget>(extraBufferCapacity = 8)
    override val appealed: Flow<AppealTarget> get() = appealedFlow

    override suspend fun similar(name: String, at: GeoPoint, excludePlaceId: String?) = similar.also { calls += "similar:$name" }
    /** What [create] answers; [details] when unset. */
    var created: AppResult<PlaceDetails, DataError.Network>? = null
    val lastNewSpots = mutableListOf<NewSpot>()
    override suspend fun create(spot: NewSpot, confirmed: Boolean): AppResult<PlaceDetails, DataError.Network> {
        calls += "create:${spot.name}:$confirmed"
        lastNewSpots += spot
        return created ?: details
    }
    override suspend fun fromStop(markerId: String, spot: NewSpot, confirmed: Boolean): AppResult<PlaceDetails, DataError.Network> {
        calls += "fromStop:$markerId:${spot.name}:$confirmed"
        lastNewSpots += spot
        return created ?: details
    }
    override suspend fun publish(placeId: String, confirmed: Boolean) = details.also { calls += "publish:$placeId:$confirmed" }
    /** What [vote] answers; [details] when unset. */
    var voted: AppResult<PlaceDetails, DataError.Network>? = null
    /** Holds a vote's answer until completed. */
    var voteGate: CompletableDeferred<Unit>? = null
    override suspend fun vote(placeId: String, real: Boolean): AppResult<PlaceDetails, DataError.Network> {
        calls += "vote:$placeId:$real"
        voteGate?.await()
        return voted ?: details
    }
    override suspend fun leave(placeId: String) = unit.also { calls += "leave:$placeId" }
    override suspend fun edit(placeId: String, edit: SpotEdit): AppResult<PlaceDetails, DataError.Network> {
        calls += "edit:$placeId"
        lastEdits += edit
        editGate?.await()
        return details
    }
    override suspend fun delete(placeId: String): AppResult<Unit, DataError.Network> {
        calls += "delete:$placeId"
        deleteGate?.await()
        return unit
    }
    override suspend fun trips(placeId: String, cursor: String?, tripId: String?) = trips.also { calls += "trips:$placeId" + tripId?.let { " without $it" }.orEmpty() }
    override suspend fun mySpots(cursor: String?) = spots.also { calls += "mySpots" }
    override suspend fun myPinsIn(bounds: GeoBounds) = myPins.also { calls += "myPinsIn" }
    /** What [cachedMyPinsIn] answers, as the real one would have kept from earlier answers. */
    var cachedMyPins: List<MapPlace> = emptyList()
    override fun cachedMyPinsIn(bounds: GeoBounds) = cachedMyPins.filter { it.location in bounds }
    override fun forgetMyPins() {
        cachedMyPins = emptyList()
    }
    override suspend fun spotsOf(username: String, cursor: String?) = spots.also { calls += "spotsOf:$username" }
    override suspend fun appeal(target: AppealTarget, message: String?) = unit.also {
        calls += "appeal:${target::class.simpleName}:${target.id}:$message"
        if (it is AppResult.Success) appealedFlow.tryEmit(target)
    }
    override suspend fun appealSuspension(appealToken: String, message: String?) = unit.also { calls += "appealSuspension:$message" }
    override suspend fun deleteSuspendedAccount(appealToken: String) = unit.also { calls += "deleteSuspended" }
}

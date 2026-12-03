package com.falcon.tripingly.core.data.trips

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.trip.MarkerUpdate
import com.falcon.tripingly.core.model.trip.NewMarker
import com.falcon.tripingly.core.model.trip.TripMarker
import kotlinx.coroutines.flow.Flow

/**
 * Markers on a trip's days (owners and editors).
 *
 * Adding, changing, deleting, clearing a day and reordering show in [TripRepository.observeTrip]
 * at once and are sent to the server in the background, in order. A change the
 * server refuses, or that can't reach it, is undone on the device and reported
 * on [failures].
 */
interface MarkerRepository {
    /** Changes that were undone. Nothing is replayed to late collectors. */
    val failures: Flow<MarkerChangeFailure>

    /**
     * New spots added with Public on, once the server saved their stop: on the map, or kept private over a share limit
     * (then the stop stays, so nothing is undone). Nothing is replayed to late collectors.
     */
    val spotsShared: Flow<SpotShared>

    /** Adds the marker at the end of the day with an ID chosen here, and returns it. */
    suspend fun addMarker(tripId: String, dayId: String, marker: NewMarker): TripMarker

    suspend fun updateMarker(markerId: String, update: MarkerUpdate)

    /**
     * Only the stop's creator or the trip's owner. When other people's photos, comments or likes
     * are on it, the server refuses ([MarkerChangeFailure.needsConfirm]); [deleteAnyway] sends it again.
     * [confirm]: the user already agreed that other people's things go too (someone else's stop).
     */
    suspend fun deleteMarker(markerId: String, confirm: Boolean = false)

    /** Deletes all of the day's markers, sent as one request; refused like [deleteMarker]. */
    suspend fun clearDay(tripId: String, dayId: String)

    /** Sends a refused delete or cleared day again, deleting other people's photos, comments and likes too. */
    suspend fun deleteAnyway(failure: MarkerChangeFailure)

    /** [markerIds] is the day's complete marker list in the new order. */
    suspend fun reorderMarkers(tripId: String, dayId: String, markerIds: List<String>)

    /** Shows a failed change again and sends it once more. */
    suspend fun retry(failure: MarkerChangeFailure)

    /** Copies someone's marker into a day of one of my trips; waits for the server. */
    suspend fun copyMarker(markerId: String, targetDayId: String): AppResult<TripMarker, DataError.Network>

    /** The trip a marker belongs to (a push about a stop opens its trip); asks the server when it isn't cached. */
    suspend fun tripIdOfMarker(markerId: String): AppResult<String, DataError.Network>
}

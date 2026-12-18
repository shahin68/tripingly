package com.falcon.tripingly.core.data.realtime

import com.falcon.tripingly.core.data.photos.DefaultPhotoRepository
import com.falcon.tripingly.core.data.trips.PendingTripWrites
import com.falcon.tripingly.core.data.trips.TripLocalDataSource
import com.falcon.tripingly.core.data.trips.TripRepository
import com.falcon.tripingly.core.data.trips.toMarker
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.network.realtime.RealtimeClient
import com.falcon.tripingly.core.network.realtime.RealtimeEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

/**
 * Applies the live connection's events to the cache, where the screens see them. Stops come with the
 * event and are saved as they are; other trip changes reload the trip, once per burst. This user's own
 * changes come back as events too and are skipped: the app applied them already. After a reconnect,
 * what was missed meanwhile is reloaded.
 */
internal class RealtimeSync(
    private val realtime: RealtimeClient,
    private val trips: TripRepository,
    private val local: TripLocalDataSource,
    private val pending: PendingTripWrites,
    private val photos: DefaultPhotoRepository,
    /** The signed-in user's id. */
    private val currentUserId: () -> String?,
    private val scope: CoroutineScope,
    /** What I appealed on this device (SpotRepository.appealed): the server sends no event for an appeal. */
    private val appeals: Flow<AppealTarget> = emptyFlow(),
) : LiveUpdates {

    private var listening: Job? = null

    /** The first connection after sign-in or launch needs no catching up; the screens load what they show. */
    private var hasConnected = false

    private val tripRefreshes = Coalescer(scope) { trips.refreshTrip(it) }
    private val myTripsRefreshes = Coalescer(scope) { trips.refreshMyTrips() }

    override fun start() {
        if (listening == null) {
            listening = scope.launch {
                launch { realtime.events.collect { apply(it) } }
                launch { appeals.collect { onAppealed(it) } }
                realtime.connections.collect { onConnected() }
            }
        }
        realtime.start()
    }

    override fun stop() = realtime.stop()

    internal suspend fun apply(event: RealtimeEvent) {
        when (event) {
            is RealtimeEvent.InTrip -> applyInTrip(event)
            is RealtimeEvent.ToMe -> photos.applyLive(event)
            is RealtimeEvent.MyTripsChanged -> myTripsRefreshes.request(MY_TRIPS)
            // For the screens showing people; nothing cached changes.
            // Someone asks to join my trip: its count (the map's join pill) comes with the trip. The owner decided on my
            // request: the trip says so (Ask to join goes, or I'm on the trip now) (Shahin, 2026-11-19).
            is RealtimeEvent.NotificationCreated -> event.tripId?.let { tripId ->
                if (event.entry?.type in TRIP_RELOADING_NOTIFICATIONS && local.trip(tripId) != null) tripRefreshes.request(tripId)
            }
            // Pro is the Pro repository's.
            // My spots are the spot screens' (SpotRepository.changes); an open place is its screen's (SocialRepository.placeChanges).
            is RealtimeEvent.SpotChanged, is RealtimeEvent.PlaceChanged,
            is RealtimeEvent.FollowsChanged, is RealtimeEvent.NotificationsChanged, is RealtimeEvent.ProChanged, RealtimeEvent.MeChanged -> Unit
        }
    }

    /** My hidden trip or stop reloads with its appeal; my photo shows Appealed in its galleries. A spot or a comment is its screens'. */
    internal suspend fun onAppealed(target: AppealTarget) {
        when (target) {
            is AppealTarget.Trip -> {
                if (local.trip(target.id) != null) tripRefreshes.request(target.id)
                myTripsRefreshes.request(MY_TRIPS)
            }
            is AppealTarget.Stop -> local.tripIdOfMarker(target.id)?.let { tripRefreshes.request(it) }
            is AppealTarget.Photo -> photos.markAppealed(target.id)
            is AppealTarget.Spot, is AppealTarget.Comment -> Unit
        }
    }

    private suspend fun applyInTrip(event: RealtimeEvent.InTrip) {
        val byMe = event.actorId != null && event.actorId == currentUserId()
        when (event) {
            is RealtimeEvent.MarkerSaved -> if (!byMe) {
                saveInCachedTrip(event.tripId) {
                    // The event's hotByMe is always false, and its cover is only a picked one: the place's image
                    // depends on who looks. Both stay as they were; a new stop without a picked cover is loaded.
                    val cached = local.marker(event.marker.id)
                    // canBecomeSpot is only for whoever added it and always false in events: kept while the place is the same.
                    val marker = event.marker.toMarker().copy(canBecomeSpot = cached?.takeIf { it.placeId == event.marker.placeId }?.canBecomeSpot ?: false)
                    local.saveMarkers(
                        listOf(
                            if (marker.coverPhotoId != null || cached == null) marker.copy(hotByMe = cached?.hotByMe ?: false)
                            else marker.copy(hotByMe = cached.hotByMe, coverPhotoId = cached.coverPhotoId, coverThumbUrl = cached.coverThumbUrl),
                        ),
                    )
                    if (cached == null && marker.coverPhotoId == null) photos.refreshStop(marker.id)
                }
            }
            is RealtimeEvent.MarkerDeleted -> if (!byMe) saveInCachedTrip(event.tripId) { local.deleteMarkers(listOf(event.markerId)) }
            is RealtimeEvent.MarkersReordered -> if (!byMe) saveInCachedTrip(event.tripId) { local.reorderMarkers(event.markerIds) }
            is RealtimeEvent.TripChanged -> if (!byMe && local.trip(event.tripId) != null) tripRefreshes.request(event.tripId)
            // A spot of a stop went on or off the map, or was hidden: the stops' marks come with the trip.
            is RealtimeEvent.PlaceStateChanged -> if (local.trip(event.tripId) != null) tripRefreshes.request(event.tripId)
            is RealtimeEvent.TripDeleted -> local.deleteTrip(event.tripId)
            // My own comments were counted when the server took them.
            // A spot's comment (no stop) has no count to keep here.
            is RealtimeEvent.CommentAdded -> event.comment.markerId?.let { if (!byMe) local.addToCommentCount(it, 1) }
            // The server sends the stop's count with it; one from before 2026-12-01 doesn't.
            is RealtimeEvent.CommentDeleted -> when (val count = event.commentCount) {
                null -> if (!byMe) local.addToCommentCount(event.markerId, -1)
                else -> local.saveCommentCount(event.markerId, count)
            }
            is RealtimeEvent.CommentHidden -> local.saveCommentCount(event.markerId, event.commentCount)
            // My own flame showed at once; an echo of an earlier tap would move it.
            is RealtimeEvent.PlaceHotChanged -> if (!byMe) local.savePlaceHot(event.placeId, event.hotCount, hotByMe = null)
            is RealtimeEvent.LikeCountChanged -> photos.applyLive(event, byMe)
            is RealtimeEvent.PhotoSaved,
            is RealtimeEvent.PhotoFailed,
            is RealtimeEvent.PhotoDeleted,
            is RealtimeEvent.MarkerCoverChanged,
            -> photos.applyLive(event, byMe)
        }
    }

    /** Only trips on the device keep stops; while this device's own changes are on their way, it reloads after. */
    private suspend fun saveInCachedTrip(tripId: String, save: suspend () -> Unit) {
        if (local.trip(tripId) == null) return
        pending.saveIfNothingPending(tripId, save)
    }

    private fun onConnected() {
        if (!hasConnected) {
            hasConnected = true
            return
        }
        myTripsRefreshes.request(MY_TRIPS)
        realtime.watchedTrips.forEach { tripRefreshes.request(it) }
        photos.catchUp()
    }

    /** The next account's first connection is a first one again. */
    fun clear() {
        hasConnected = false
    }

    private companion object {
        const val MY_TRIPS = "myTrips"

        /** Notifications whose trip changed for me: a request to join it, or the owner's answer to mine. */
        val TRIP_RELOADING_NOTIFICATIONS = setOf("join_requested", "join_accepted", "join_declined")
    }
}

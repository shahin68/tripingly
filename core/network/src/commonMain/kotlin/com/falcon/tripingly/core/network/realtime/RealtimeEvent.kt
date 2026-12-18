package com.falcon.tripingly.core.network.realtime

import com.falcon.tripingly.core.network.NetworkJson
import com.falcon.tripingly.core.network.model.CommentDto
import com.falcon.tripingly.core.network.model.MarkerDto
import com.falcon.tripingly.core.network.model.PhotoDto
import com.falcon.tripingly.core.network.push.NotificationEntryDto
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.decodeFromJsonElement

/** What the server says changed (docs/knowledge/04-realtime-and-push.md). Events the app doesn't use aren't parsed. */
sealed interface RealtimeEvent {

    /** Sent to everyone watching [tripId]; [actorId] is who changed it (null for the system). */
    sealed interface InTrip : RealtimeEvent {
        val tripId: String
        val actorId: String?
    }

    /** `marker.created`, `marker.updated`. */
    data class MarkerSaved(override val tripId: String, override val actorId: String?, val marker: MarkerDto) : InTrip

    data class MarkerDeleted(override val tripId: String, override val actorId: String?, val markerId: String) : InTrip

    data class MarkersReordered(override val tripId: String, override val actorId: String?, val markerIds: List<String>) : InTrip

    data class MarkerCoverChanged(override val tripId: String, override val actorId: String?, val markerId: String) : InTrip

    /** `photo.processing`, `photo.ready`; the actor of `photo.ready` is the uploader. */
    data class PhotoSaved(override val tripId: String, override val actorId: String?, val photo: PhotoDto) : InTrip

    data class PhotoFailed(
        override val tripId: String,
        override val actorId: String?,
        val photoId: String,
        val markerId: String,
    ) : InTrip

    data class PhotoDeleted(
        override val tripId: String,
        override val actorId: String?,
        val photoId: String,
        val markerId: String,
    ) : InTrip

    /** `comment.created`; the comment is viewer-neutral (`likedByMe` and `canDelete` false). */
    data class CommentAdded(override val tripId: String, override val actorId: String?, val comment: CommentDto) : InTrip

    /**
     * `comment.deleted`: [deletion] `deleted` or `removed` when it stays as a grey line, null when it's gone for good;
     * [commentCount] the stop's count now (null from a server before 2026-12-01).
     */
    data class CommentDeleted(
        override val tripId: String,
        override val actorId: String?,
        val commentId: String,
        val markerId: String,
        val deletion: String? = null,
        val commentCount: Int? = null,
    ) : InTrip

    /**
     * `comment.hidden`: a stop's comment was hidden after reports, or is back (Shahin, 2026-12-18); others see it as a
     * removed grey line, its writer marked with Appeal, so the open comments load again. [commentCount] the stop's count now.
     */
    data class CommentHidden(
        override val tripId: String,
        override val actorId: String?,
        val commentId: String,
        val markerId: String,
        val commentCount: Int,
    ) : InTrip

    /** `like.count_changed` for a trip, photo or comment: [targetType] as in `PUT /likes/{targetType}/…`. */
    data class LikeCountChanged(
        override val tripId: String,
        override val actorId: String?,
        val targetType: String,
        val targetId: String,
        val count: Int,
    ) : InTrip

    /** `place.hot_changed`: a place's hot count, sent to every trip with a stop there. */
    data class PlaceHotChanged(
        override val tripId: String,
        override val actorId: String?,
        val placeId: String,
        val hotCount: Int,
    ) : InTrip

    /** `place.state_changed`: a custom spot with a stop in the trip moved on the public map (new, hot, off, hidden…). */
    data class PlaceStateChanged(
        override val tripId: String,
        override val actorId: String?,
        val placeId: String,
    ) : InTrip

    /** The trip itself, its days or its members changed (`trip.updated`, `day.*`, `member.*`). */
    data class TripChanged(override val tripId: String, override val actorId: String?) : InTrip

    data class TripDeleted(override val tripId: String, override val actorId: String?) : InTrip

    /** `trips.changed`, to the user: a trip was added to or removed from My Trips. */
    data class MyTripsChanged(val tripId: String) : RealtimeEvent

    /** Sent to me alone. */
    sealed interface ToMe : RealtimeEvent

    /** `photo.ready` for my photo on a place (place photos have no trip room). */
    data class PlacePhotoSaved(val photo: PhotoDto) : ToMe

    /** `photo.failed` for my photo on a place. */
    data class PlacePhotoFailed(val photoId: String, val placeId: String) : ToMe

    /** `follows.changed`, to both people: [followerId] started ([following]) or stopped following [followeeId]. */
    data class FollowsChanged(val followerId: String, val followeeId: String, val following: Boolean) : RealtimeEvent

    /**
     * `pro.changed`: my Pro as the server has it now, sent on every (re)connect and whenever a purchase, renewal,
     * cancellation or refund changes it. [proExpiresAt] null: it never ends, or there's none.
     */
    data class ProChanged(val entitlements: Set<String>, val proExpiresAt: Instant?) : RealtimeEvent

    /**
     * `place.changed`, to whoever has [placeId] open: what changed on it, [change] `flames`, `comments`, `photos` or `spot`
     * (its state or an edit). [actorId] is who changed it.
     */
    data class PlaceChanged(val placeId: String, val actorId: String?, val change: String) : RealtimeEvent

    /** `spot.changed`: one of my spots moved on the map, on any device of mine. */
    data class SpotChanged(val placeId: String) : RealtimeEvent

    /** `me.changed`: my account (`GET /me`) changed, e.g. on another device; nothing in it, the account is asked again. */
    data object MeChanged : RealtimeEvent

    /**
     * `notification.created`, new or back on top: [entry] for the notification center (null when it can't be
     * read). About a stop ([markerId] in [tripId]) it gets a "new" mark on my map; [newsKind]: where it is seen
     * (`comments`, `photos`, `hot`, `other`).
     */
    data class NotificationCreated(
        val tripId: String?,
        val markerId: String?,
        val newsKind: String = OTHER_NEWS,
        val entry: NotificationEntryDto? = null,
    ) : RealtimeEvent

    /**
     * `notifications.changed`: my notifications [ids] were read, removed, all removed ([Change.Cleared], no ids) or the
     * center was opened ([Change.Seen]), here or on another device. Stop marks of [tripIds] may have gone;
     * [unseenCount] is what waits unseen now.
     */
    data class NotificationsChanged(
        val change: Change,
        val ids: List<String>,
        val tripIds: List<String>,
        val unseenCount: Int,
    ) : RealtimeEvent {
        enum class Change { Read, Removed, Cleared, Seen }
    }
}

/** What every event carries on the wire. */
@Serializable
private data class Envelope(
    val tripId: String? = null,
    val actorId: String? = null,
    val data: JsonElement = JsonNull,
)

@Serializable
private data class MarkerData(val marker: MarkerDto)

@Serializable
private data class PlaceChangeData(val placeId: String, val change: String = "spot")

@Serializable
private data class MarkerIdData(val markerId: String)

@Serializable
private data class MarkerOrderData(val markerIds: List<String>)

@Serializable
private data class PhotoData(val photo: PhotoDto)

@Serializable
private data class PhotoIdData(val photoId: String, val markerId: String? = null, val placeId: String? = null)

@Serializable
private data class CommentData(val comment: CommentDto)

@Serializable
private data class CommentIdData(val commentId: String, val markerId: String, val deletion: String? = null, val commentCount: Int? = null)

@Serializable
private data class CommentHiddenData(val commentId: String, val markerId: String? = null, val commentCount: Int = 0)

@Serializable
private data class LikeCountData(val targetType: String, val targetId: String, val count: Int)

@Serializable
private data class PlaceHotData(val placeId: String, val hotCount: Int)

@Serializable
private data class TripIdData(val tripId: String)

@Serializable
private data class PlaceIdData(val placeId: String)

@Serializable
private data class NotificationData(val markerId: String? = null, val aboutComments: Boolean = false, val newsKind: String? = null)

/** News seen when its stop opens. */
private const val OTHER_NEWS = "other"

@Serializable
private data class NotificationsChangedData(
    val change: String,
    val ids: List<String> = emptyList(),
    val tripIds: List<String> = emptyList(),
    val unseenCount: Int = 0,
)

@Serializable
private data class ProData(val entitlements: List<String> = emptyList(), val proExpiresAt: Instant? = null)

@Serializable
private data class FollowData(val followerId: String, val followeeId: String, val following: Boolean)

/** The event, or null when the app doesn't use it or it can't be read. */
internal fun parseRealtimeEvent(name: String, payload: JsonElement): RealtimeEvent? = try {
    val envelope = NetworkJson.decodeFromJsonElement<Envelope>(payload)
    val data = envelope.data
    val tripId = envelope.tripId
    val actorId = envelope.actorId
    fun <T> inTrip(build: (String) -> T): T? = tripId?.let(build)
    when (name) {
        "marker.created", "marker.updated" ->
            inTrip { RealtimeEvent.MarkerSaved(it, actorId, NetworkJson.decodeFromJsonElement<MarkerData>(data).marker) }
        "marker.deleted" ->
            inTrip { RealtimeEvent.MarkerDeleted(it, actorId, NetworkJson.decodeFromJsonElement<MarkerIdData>(data).markerId) }
        "markers.reordered" ->
            inTrip { RealtimeEvent.MarkersReordered(it, actorId, NetworkJson.decodeFromJsonElement<MarkerOrderData>(data).markerIds) }
        "marker.cover_changed" ->
            inTrip { RealtimeEvent.MarkerCoverChanged(it, actorId, NetworkJson.decodeFromJsonElement<MarkerIdData>(data).markerId) }
        "photo.processing", "photo.ready" -> {
            val photo = NetworkJson.decodeFromJsonElement<PhotoData>(data).photo
            when {
                tripId != null -> RealtimeEvent.PhotoSaved(tripId, actorId, photo)
                photo.placeId != null -> RealtimeEvent.PlacePhotoSaved(photo)
                // My profile photo: saving it waits for the server itself.
                else -> null
            }
        }
        "photo.failed" -> {
            val ids = NetworkJson.decodeFromJsonElement<PhotoIdData>(data)
            when {
                tripId != null && ids.markerId != null -> RealtimeEvent.PhotoFailed(tripId, actorId, ids.photoId, ids.markerId)
                ids.placeId != null -> RealtimeEvent.PlacePhotoFailed(ids.photoId, ids.placeId)
                else -> null
            }
        }
        "photo.deleted" -> {
            val ids = NetworkJson.decodeFromJsonElement<PhotoIdData>(data)
            ids.markerId?.let { markerId -> inTrip { RealtimeEvent.PhotoDeleted(it, actorId, ids.photoId, markerId) } }
        }
        "comment.created" ->
            inTrip { RealtimeEvent.CommentAdded(it, actorId, NetworkJson.decodeFromJsonElement<CommentData>(data).comment) }
        "comment.deleted" -> inTrip {
            val ids = NetworkJson.decodeFromJsonElement<CommentIdData>(data)
            RealtimeEvent.CommentDeleted(it, actorId, ids.commentId, ids.markerId, ids.deletion, ids.commentCount)
        }
        // A spot's comment (no stop) comes as `place.changed` instead.
        "comment.hidden" -> {
            val ids = NetworkJson.decodeFromJsonElement<CommentHiddenData>(data)
            ids.markerId?.let { markerId -> inTrip { RealtimeEvent.CommentHidden(it, actorId, ids.commentId, markerId, ids.commentCount) } }
        }
        "like.count_changed" -> inTrip {
            val like = NetworkJson.decodeFromJsonElement<LikeCountData>(data)
            RealtimeEvent.LikeCountChanged(it, actorId, like.targetType, like.targetId, like.count)
        }
        "place.hot_changed" -> inTrip {
            val hot = NetworkJson.decodeFromJsonElement<PlaceHotData>(data)
            RealtimeEvent.PlaceHotChanged(it, actorId, hot.placeId, hot.hotCount)
        }
        "place.state_changed" -> inTrip { RealtimeEvent.PlaceStateChanged(it, actorId, NetworkJson.decodeFromJsonElement<PlaceIdData>(data).placeId) }
        "place.changed" -> NetworkJson.decodeFromJsonElement<PlaceChangeData>(data).let {
            RealtimeEvent.PlaceChanged(it.placeId, actorId, it.change)
        }
        "spot.changed" -> RealtimeEvent.SpotChanged(NetworkJson.decodeFromJsonElement<PlaceIdData>(data).placeId)
        "trip.updated", "day.created", "day.deleted", "member.added", "member.removed" ->
            inTrip { RealtimeEvent.TripChanged(it, actorId) }
        "trip.deleted" -> inTrip { RealtimeEvent.TripDeleted(it, actorId) }
        "trips.changed" -> RealtimeEvent.MyTripsChanged(NetworkJson.decodeFromJsonElement<TripIdData>(data).tripId)
        "notification.created" -> NetworkJson.decodeFromJsonElement<NotificationData>(data).let { notification ->
            val entry = try {
                NetworkJson.decodeFromJsonElement<NotificationEntryDto>(data)
            } catch (_: SerializationException) {
                null
            }
            // A server from before newsKind says only whether it is about comments.
            val kind = notification.newsKind ?: if (notification.aboutComments) "comments" else OTHER_NEWS
            RealtimeEvent.NotificationCreated(tripId, notification.markerId, kind, entry)
        }
        "notifications.changed" -> NetworkJson.decodeFromJsonElement<NotificationsChangedData>(data).let { changed ->
            RealtimeEvent.NotificationsChanged.Change.entries.firstOrNull { it.name.equals(changed.change, ignoreCase = true) }?.let {
                RealtimeEvent.NotificationsChanged(it, changed.ids, changed.tripIds, changed.unseenCount)
            }
        }
        "follows.changed" -> NetworkJson.decodeFromJsonElement<FollowData>(data).let {
            RealtimeEvent.FollowsChanged(it.followerId, it.followeeId, it.following)
        }
        "pro.changed" -> NetworkJson.decodeFromJsonElement<ProData>(data).let {
            RealtimeEvent.ProChanged(it.entitlements.toSet(), it.proExpiresAt)
        }
        "me.changed" -> RealtimeEvent.MeChanged
        else -> null
    }
} catch (_: SerializationException) {
    null
}

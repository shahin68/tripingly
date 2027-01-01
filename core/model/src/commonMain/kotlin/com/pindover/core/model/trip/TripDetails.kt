package com.pindover.core.model.trip

import com.pindover.core.model.place.GeoBounds
import com.pindover.core.model.place.HiddenInfo
import com.pindover.core.model.place.PlaceCategory
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** A trip with its days, markers and members (`GET /trips/{id}`). */
data class TripDetails(
    val trip: Trip,
    /** In order; a trip always has at least one day. */
    val days: List<TripDay>,
    val members: List<TripMember>,
    /** My request to join someone else's trip; null when I have none (or once I'm a member). */
    val myJoinRequest: JoinRequestStatus? = null,
    /** Requests waiting for the owner; 0 for everyone else. */
    val pendingJoinRequestCount: Int = 0,
    /** Where the trip goes, if the owner picked a place; the map opens there while the trip has no stops. */
    val destination: Destination? = null,
    /** People who liked the trip, shown on its trip card. */
    val likeCount: Int = 0,
    /** I like it (someone else's trip: its heart on the map). */
    val likedByMe: Boolean = false,
    /** People who saved it to their trips. */
    val saveCount: Int = 0,
)

data class TripDay(
    val id: String,
    /** 0-based. */
    val position: Int,
    /** Null when the trip has no dates. */
    val date: LocalDate?,
    /** In visiting order. */
    val markers: List<TripMarker>,
)

data class TripMarker(
    val id: String,
    val tripId: String,
    val dayId: String,
    val placeId: String,
    val name: String,
    val location: GeoPoint,
    /** `HH:mm`, or null. */
    val time: String? = null,
    /** 0-based within its day. */
    val position: Int,
    /** The cover photo's ID: images are cached by it, since its signed URL changes. */
    val coverPhotoId: String? = null,
    val coverThumbUrl: String? = null,
    val photoCount: Int = 0,
    /** How many people marked the place hot: a stop's flame marks its place, so every stop there shows the same count. */
    val hotCount: Int = 0,
    val hotByMe: Boolean = false,
    /** Anyone may flame its place: false for a custom spot that is only in private trips and a hidden one (no flame). */
    val showsHot: Boolean = true,
    /** [showsHot], and it isn't my own spot: the flame is a button; else its count only shows. */
    val canMarkHot: Boolean = true,
    val commentCount: Int = 0,
    /** Who added the stop; null after they deleted their account. Only they and the trip's owner may delete it. */
    val createdById: String? = null,
    /** [createdById]'s name, @handle and photo, shown as "added by"; null after a deleted account or a block either way. */
    val createdBy: UserSummary? = null,
    /** Its place's kind, for the stop's icon; null from a server that doesn't send it yet. */
    val category: PlaceCategory? = null,
    /** I made this stop's spot and it is on the public map (new or hot). */
    val spotOnMap: Boolean = false,
    /** I made this stop's spot and reports hid it. */
    val spotHidden: Boolean = false,
    /** I made this stop's spot and it is a trip spot, never on Spotlight: it goes with its last stop (2026-12-13). */
    val spotPrivate: Boolean = false,
    /** A stop I added at a quick tap or an address, no spot yet: Put on Spotlight turns it into my spot (2026-12-17). */
    val canBecomeSpot: Boolean = false,
    /** Who made this stop's custom spot; null for other places. Delete dialogs say what happens to my own spots. */
    val spotMadeById: String? = null,
    /** The custom spot's own photos (its maker's, once public): they stay with the spot when the stop goes. */
    val spotPhotoCount: Int = 0,
    /** A stop I added, hidden after reports: only I still see it, marked, with Appeal. */
    val hidden: HiddenInfo? = null,
)

data class GeoPoint(val lat: Double, val lng: Double)

/**
 * A trip's destination, e.g. "Paris", picked from a place search. [view] is what the map shows while the trip has no
 * stops, sized by the server to the city or country; null when it doesn't know it.
 */
data class Destination(val name: String, val location: GeoPoint, val view: GeoBounds? = null)

data class TripMember(val user: UserSummary, val role: TripRole)

enum class JoinRequestStatus {
    /** Waiting for the owner. */
    PENDING,

    /** The owner said no; it can't be sent again. */
    DECLINED,
}

/** Someone asking the owner to join a trip as an editor. */
data class JoinRequest(
    val id: String,
    val tripId: String,
    val user: UserSummary,
    val createdAt: Instant,
)

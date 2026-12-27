package com.pindover.core.model.social

import com.pindover.core.model.place.HiddenInfo
import com.pindover.core.model.place.PlaceCategory
import com.pindover.core.model.place.PlaceImageSource
import com.pindover.core.model.place.PlaceSearchResult
import com.pindover.core.model.trip.GeoPoint
import com.pindover.core.model.trip.Trip
import com.pindover.core.model.trip.UserSummary
import kotlin.time.Instant

/** Someone else's public trip, as Explore and profiles list it. */
data class PublicTrip(
    val trip: Trip,
    val likeCount: Int,
    val likedByMe: Boolean,
    /** People who saved it to their trips; whether I did is [Trip.savedByMe]. */
    val saveCount: Int,
)

/** What Explore lists (Shahin, 2026-12-03): trips and spots mixed, or one of them. [key] is the server's `kind`. */
enum class ExploreKind(val key: String) { All("all"), Trips("trips"), Spots("spots") }

/**
 * Explore's filters, sent together with every request (Shahin, 2026-12-03: the app never changes them on its own).
 * [period] is a key from the server's list (`GET /app-config` `explorePeriods`), sent only with [ExploreKind.Trips];
 * [near] (Near me, used for the request only, never stored) or [place] (a picked country, region, city or smaller area)
 * narrows it to that place; [query] is a search phrase of two characters or more.
 */
data class ExploreFilter(
    val kind: ExploreKind = ExploreKind.All,
    val period: String? = null,
    val near: GeoPoint? = null,
    val place: PlaceSearchResult? = null,
    val query: String? = null,
)

/** One entry of Explore's list, in the server's order; [key] tells a trip and a spot with the same id apart. */
sealed interface ExploreItem {
    val key: String

    data class TripItem(val trip: PublicTrip) : ExploreItem {
        override val key: String get() = "t:${trip.trip.id}"
    }

    data class SpotItem(val spot: NearbyPlace) : ExploreItem {
        override val key: String get() = "s:${spot.id}"
    }
}

/** A person's profile (`GET /users/{username}`) with the first page of their public trips. */
data class Profile(
    val user: UserSummary,
    val followerCount: Int,
    val followingCount: Int,
    /** I follow them. */
    val isFollowing: Boolean,
    val followsMe: Boolean,
    /** We follow each other. */
    val isFriend: Boolean,
    val publicTripCount: Int,
    /** People we both follow each other with, as in my friends list. */
    val friendCount: Int = 0,
    /** Their spots on the map; on my own profile every spot of mine that was ever shared. */
    val spotCount: Int = 0,
    val trips: List<PublicTrip>,
    val nextCursor: String?,
)

/** The people lists of the signed-in user. */
enum class PeopleList {
    /** People I follow who follow me back. */
    Friends,
    Following,
    Followers,
}

data class Comment(
    val id: String,
    /** The stop it is on; null on a spot's own comment ([placeId]). */
    val markerId: String?,
    /** Empty once deleted. */
    val body: String,
    /** Null once deleted. */
    val author: UserSummary?,
    val likeCount: Int,
    val likedByMe: Boolean,
    /** The author, or the trip's owner. */
    val canDelete: Boolean,
    val createdAt: Instant,
    /** The main comment this replies to; null for a main comment. */
    val parentId: String? = null,
    /** Replies I can see; 0 on replies. */
    val replyCount: Int = 0,
    /** Usernames of the trip people the body @mentions; other handles are plain text. */
    val mentions: List<String> = emptyList(),
    /** Set once deleted: it stays as a grey line, so its replies keep their place (Shahin, 2026-12-01). */
    val deletion: CommentDeletion? = null,
    /** The spot it is on, for a spot's own comment (Two worlds, 2026-12-13); null on a stop's. */
    val placeId: String? = null,
    /**
     * Mine, hidden after reports (Shahin, 2026-12-18): only I still see it, marked, with Appeal ([HiddenInfo.appeal]).
     * Everyone else gets it as a removed grey line ([deletion]).
     */
    val hidden: HiddenInfo? = null,
)

/** Where comments are: a stop in a trip, or a spot on Spotlight (Two worlds, 2026-12-13). */
sealed interface CommentTarget {
    data class Stop(val markerId: String) : CommentTarget

    data class Spot(val placeId: String) : CommentTarget
}

/** Who took a comment down: its writer, or the trip's owner or moderation. */
enum class CommentDeletion { Deleted, Removed }

/** [PlaceImage]: a place's Wikimedia Commons image. Places aren't liked but marked hot ([HotState]). */
enum class LikeTarget { Trip, Photo, Comment, PlaceImage }

/** A like as the server counted it. */
data class LikeState(val liked: Boolean, val likeCount: Int)

/** A place's hot mark as the server counted it; a stop's flame marks its place. */
data class HotState(val hot: Boolean, val hotCount: Int)

/** What can be reported; [key] is how the server names it, also in a reason's targets. */
enum class ReportTarget(val key: String) {
    User("user"), Trip("trip"), Marker("marker"), Photo("photo"), Comment("comment"), PlaceImage("place_image"), Place("place"),
}

/** A spot in Explore (`GET /explore`): around the user (with its distance), in a picked place, or found by name. */
data class NearbyPlace(
    val id: String,
    val name: String,
    val category: PlaceCategory,
    val location: GeoPoint,
    /** A hot spot on Pindover; the others are OpenStreetMap sights that top up a thin area. */
    val isPindover: Boolean,
    val hotCount: Int,
    val hotByMe: Boolean,
    /** The cover's ID: a trip photo's or a Commons image's. */
    val coverImageId: String?,
    val coverSource: PlaceImageSource?,
    val coverThumbUrl: String?,
    /** The cover at 640 px for Explore's cards; null until the server has made it. */
    val coverCardUrl: String? = null,
    /** From the user; null for a spot found by name without the location. */
    val distanceMeters: Int?,
    /** From OpenStreetMap's address, shown instead of a distance without the location; null when OSM has none. */
    val city: String? = null,
)

/**
 * Someone in people search or the Search tab's people rows, with what they are to me.
 * Friends is worked out from both follows, so a follow or unfollow tap switches Friend and Follows you at once.
 */
data class Person(val user: UserSummary, val isFollowing: Boolean, val followsMe: Boolean) {
    val isFriend: Boolean get() = isFollowing && followsMe
}

/** A page of people, with how many match in all, counted up to [PeoplePage.TOTAL_CAP] ("999+"). */
data class PeoplePage(val people: List<Person>, val total: Int, val nextCursor: String?) {
    companion object {
        const val TOTAL_CAP = 999
    }
}

/** A change to a stop's comments by someone else, live from the trip, or to an open spot's ([Reload]). */
sealed interface CommentChange {
    val markerId: String?

    data class Added(val comment: Comment) : CommentChange {
        override val markerId: String? get() = comment.markerId
    }

    /** [deletion] when it stays as a grey line, null when it's gone for good. */
    data class Deleted(override val markerId: String, val commentId: String, val deletion: CommentDeletion?) : CommentChange

    /**
     * They load again: a spot's comments changed (one added, deleted or liked) and the server says only that, or a stop's
     * comment ([markerId]) was hidden after reports or came back (Shahin, 2026-12-18).
     */
    data class Reload(override val markerId: String? = null) : CommentChange
}

/**
 * What changed on the one place open on screen, live while it is (Shahin, 2026-12-13: "Just make the spot I open
 * live"): its flames, its comments, its public album's photos, or the spot itself (its state, an edit). [All] after
 * the connection came back, as anything may have changed meanwhile.
 */
enum class PlaceLiveChange { Flames, Comments, Photos, Spot, All }

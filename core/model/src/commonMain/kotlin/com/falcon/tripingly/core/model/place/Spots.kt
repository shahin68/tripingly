package com.falcon.tripingly.core.model.place

import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.UserSummary
import kotlin.time.Instant

/**
 * Where my custom spot stands, as a word for its line (Two worlds, 2026-12-13). [PRIVATE]: a trip spot, only in its
 * trips. [NEW], [NOTICED], [ALMOST]: on Spotlight for its days. [HOT]: on trip maps too. [APPROVED]: people said it is
 * real, so it stays on Spotlight. [OUT]: it left Spotlight ([MySpot.outReason]) and only I see it. [HIDDEN]: after
 * reports.
 */
enum class SpotState { PRIVATE, NEW, NOTICED, ALMOST, HOT, APPROVED, OUT, HIDDEN }

/** Why my spot is out of Spotlight: it wasn't approved in its days ([FADED]), or people said it isn't real ([VOTES]). */
enum class SpotOutReason { FADED, VOTES }

/** What Edit spot may change. */
enum class SpotField { NAME, CATEGORY, DESCRIPTION }

enum class AppealStatus { OPEN, UPHELD, RESTORED }

/**
 * One of my own photos, trips or stops hidden after reports: only I still see it (Shahin, 2026-12-13, "I only should be
 * able to visibly see it needs an appeal"). Why ([reason], a report reason key; null when unknown) and its [appeal]: none
 * offers Appeal, open shows a greyed Appealed, upheld nothing.
 */
data class HiddenInfo(val reason: String?, val appeal: AppealStatus?)

/**
 * What only the maker sees of their spot. Its days as new on the map run from its first share and never restart:
 * [daysLeft] is what is left while new or private (0 once over: Public on then brings it back public, or hot at its
 * bar).
 */
data class MySpot(
    val state: SpotState,
    val isPublic: Boolean,
    val canPublish: Boolean,
    val editable: Set<SpotField>,
    /** A report reason key (app-config `reportReasons`) while hidden. */
    val hiddenReason: String?,
    val appeal: AppealStatus?,
    val daysLeft: Int?,
    val madeAt: Instant?,
    /** My first trip with a stop on it ("in Me3"). */
    val tripTitle: String?,
    /** It was on the map before, so the week after my first spot doesn't hold it back. */
    val sharedBefore: Boolean = false,
    /** How many trips have a stop of mine on it, [tripTitle] first: they keep it after Delete from Spotlight, and its dialog says so. */
    val myTripCount: Int = 0,
    /** Delete from Spotlight shows: it is on Spotlight (or out, hidden) and nobody else added to it. Else [canLeave]. */
    val canDelete: Boolean = true,
    /** Leave this spot shows: others added to it, so it stays for them without my name. */
    val canLeave: Boolean = false,
    /** Why it is out of Spotlight; null unless [SpotState.OUT]. */
    val outReason: SpotOutReason? = null,
)

/**
 * A spot near a new one: one of mine in any state and with any name ([isMine], "You already have this spot"), or one
 * on the map with a similar name. The maker uses it, or says theirs is new.
 */
data class SimilarSpot(
    val place: MapPlace,
    val description: String?,
    val photoThumbUrls: List<String>,
    val tripCount: Int,
    val isMine: Boolean = false,
    /** A custom spot someone made; false: an OpenStreetMap place ("Map place", credited to OpenStreetMap). */
    val isSpot: Boolean = true,
    /** Who made it ("Spot by"), for a spot on the map; null for map places and my own spots off the map. */
    val addedBy: UserSummary? = null,
)

/**
 * A spot on a profile's Spots list; [mySpot] only on my own. [tripTitle]: the first of the maker's own trips holding it
 * ("in Bb", public ones only on someone else's profile), [moreTrips] when more do ("in Bb and more"; Shahin, 2026-12-01).
 */
data class ProfileSpot(
    val place: MapPlace,
    val mySpot: MySpot?,
    val madeAt: Instant? = null,
    val tripTitle: String? = null,
    val moreTrips: Boolean = false,
    /** A hot spot: someone else's spot then says "Hot spot", else new ([MapPlace.isNew]) or public. */
    val isHot: Boolean = false,
)

/** Edit spot's changes; null fields stay unchanged. [confirmed] says "Mine is new". */
data class SpotEdit(
    val name: String? = null,
    val category: PlaceCategory? = null,
    val description: String? = null,
    val confirmed: Boolean = false,
)

/** A spot made on Spotlight, outside any trip (POST /spots). */
data class NewSpot(val name: String, val category: PlaceCategory, val location: GeoPoint, val description: String? = null)

/** "Is this spot real?" on a spot on Spotlight not yet approved, for someone who may answer. */
data class RealQuestion(
    /** I can still answer; false once I did. */
    val canVote: Boolean,
    /** My answer: true Yes, false No, null not answered. */
    val myVote: Boolean?,
    /** My answer on its way to the server, its button spinning until the server has it (Shahin, 2026-12-13). */
    val sending: Boolean? = null,
)

/** What an appeal is about: a hidden spot, photo, trip, stop or comment of mine. */
sealed interface AppealTarget {
    val id: String

    data class Spot(override val id: String) : AppealTarget
    data class Photo(override val id: String) : AppealTarget
    data class Trip(override val id: String) : AppealTarget
    data class Stop(override val id: String) : AppealTarget
    data class Comment(override val id: String) : AppealTarget
}

/**
 * The appeal screen's top: what is appealed ([target]), its [name] and its photo. Never why it was hidden: reasons are
 * talked about outside the app (Shahin, 2026-12-18).
 */
data class AppealItem(val target: AppealTarget, val name: String, val photoUrl: String? = null)

/** My spot is on Spotlight: new, hot or approved. Off it while a trip spot, out or hidden. */
val MySpot.isOnMap: Boolean get() = state in OnMapStates

private val OnMapStates = setOf(SpotState.NEW, SpotState.NOTICED, SpotState.ALMOST, SpotState.HOT, SpotState.APPROVED)

/** My trip spot can go on Spotlight ("Put on Spotlight"): the server lets it. An out spot never goes back. */
val MySpot.canPutOnSpotlight: Boolean get() = state == SpotState.PRIVATE && canPublish

/**
 * A place with comments of its own (a stop's comments stay on the stop): an OpenStreetMap place (Shahin, 2026-12-13),
 * or a custom spot on Spotlight, not deleted and not one of mine off it.
 */
val PlaceDetails.hasSpotComments: Boolean
    get() = isFromOsm || (!spotDeleted && pin?.isTripinly == true && (mySpot?.isOnMap ?: true))

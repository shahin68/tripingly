package com.falcon.tripingly.core.model.place

import com.falcon.tripingly.core.model.trip.UserSummary
import kotlin.time.Instant

/**
 * Where my custom spot stands, as a word for its line ("New on the map", "Hot spot", "Public"…). [PUBLIC]: past its
 * first days, still on the map, ranked by its flames (Shahin, 2026-12-04: nothing leaves the map by itself).
 */
enum class SpotState { PRIVATE, NEW, NOTICED, ALMOST, HOT, PUBLIC, HIDDEN }

/** What Edit spot may change. */
enum class SpotField { NAME, CATEGORY, DESCRIPTION }

enum class AppealStatus { OPEN, UPHELD, RESTORED }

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
    /** How many trips have a stop of mine on it, [tripTitle] first: Delete spot takes those stops, and its dialog says so. */
    val myTripCount: Int = 0,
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

/** Edit spot's changes; null fields stay unchanged. [isPublic] switches Public; [confirmed] says "Mine is new". */
data class SpotEdit(
    val name: String? = null,
    val category: PlaceCategory? = null,
    val description: String? = null,
    val isPublic: Boolean? = null,
    val confirmed: Boolean = false,
)

/** What an appeal is about: a hidden spot or photo of mine. */
sealed interface AppealTarget {
    val id: String

    data class Spot(override val id: String) : AppealTarget
    data class Photo(override val id: String) : AppealTarget
}

/** My spot is on the public map: new, hot or public. Off it only while private (taken off) or hidden. */
val MySpot.isOnMap: Boolean get() = state in OnMapStates

private val OnMapStates = setOf(SpotState.NEW, SpotState.NOTICED, SpotState.ALMOST, SpotState.HOT, SpotState.PUBLIC)

/**
 * My spot taken off the public map can go back on with one tap ("Put back on the public map", Shahin 2026-12-01):
 * private after being on it, and the server lets Public on. A spot never shared goes on through Edit spot.
 */
val MySpot.canPutBack: Boolean get() = state == SpotState.PRIVATE && sharedBefore && canPublish

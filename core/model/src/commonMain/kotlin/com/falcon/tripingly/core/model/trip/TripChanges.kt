package com.falcon.tripingly.core.model.trip

import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.place.OsmRef
import com.falcon.tripingly.core.model.place.PlaceCategory
import kotlinx.datetime.LocalDate

/**
 * A new trip. Without [visibility] the server uses the user's default. [memberUsernames] (up to 20)
 * join as editors right away; unknown or blocked ones fail with `VALIDATION_FAILED` on
 * `fields.memberUsernames.<index>` (`notFound`, `blocked`).
 */
data class NewTrip(
    val name: String,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val visibility: TripVisibility? = null,
    val destination: Destination? = null,
    val memberUsernames: List<String> = emptyList(),
)

/** Owner changes to a trip; null fields stay unchanged. */
data class TripUpdate(
    val name: String? = null,
    val dates: TripDates? = null,
    val visibility: TripVisibility? = null,
)

/**
 * New trip dates. The server adds empty days or removes trailing ones; it refuses
 * to remove days that still have markers.
 */
data class TripDates(val startDate: LocalDate, val endDate: LocalDate)

/** A marker the user drops on the map or picks from a search result or a place on the map. */
data class NewMarker(
    /** Empty for a tap on the map: the server names the stop after the place or address there. */
    val name: String,
    val location: GeoPoint,
    val time: String? = null,
    /** One of our places; the server then takes its location from the place. */
    val placeId: String? = null,
    /** An address from search, so stops at the same address share a place. */
    val osm: OsmRef? = null,
    /** The kind of place for a new spot (a long press); the server makes it "Spot" when none is given. */
    val category: PlaceCategory? = null,
    /** A photo for the new stop, uploaded once the server has the stop. */
    val photo: PickedImage? = null,
    /** A new spot's description, shown to everyone once it is on the map. */
    val description: String? = null,
    /** Put the new spot on the public map (Public on). */
    val putOnMap: Boolean = false,
    /** The maker saw the similar spots nearby and said theirs is new. */
    val newSpotConfirmed: Boolean = false,
)

/** Changes to a marker; null fields stay unchanged. [dayId] moves it to another day of the same trip. */
data class MarkerUpdate(
    val name: String? = null,
    val location: GeoPoint? = null,
    val dayId: String? = null,
)

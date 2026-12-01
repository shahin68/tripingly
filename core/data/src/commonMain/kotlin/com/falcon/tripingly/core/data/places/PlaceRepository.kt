package com.falcon.tripingly.core.data.places

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.config.AppConfig
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.PlaceSearch
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.place.PlaceSquare
import com.falcon.tripingly.core.model.place.PlacesAround
import com.falcon.tripingly.core.model.place.PlacesInView
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlinx.coroutines.flow.Flow

/** Places on the server: search (our places, then OpenStreetMap addresses and cities) and the map's places. */
interface PlaceRepository {
    /**
     * From the first letter; a blank query returns nothing without asking the server. Results [near] a
     * point (the map's center) rank first, and places come from its city only; the point isn't stored.
     */
    suspend fun search(query: String, near: GeoPoint? = null): AppResult<PlaceSearch, DataError.Network>

    /** Where a trip can head: countries, regions, cities and districts, cities first; no addresses or places. */
    suspend fun searchDestinations(query: String): AppResult<List<PlaceSearchResult>, DataError.Network>

    /**
     * The places of map [squares]. Squares asked for at about the same time, by any caller, go to the server
     * together (up to 16 a request). Answers are kept and shared, so a square waits for the server only the
     * first time; one older than the server's refresh time ([AppConfig.placesRefresh]) is answered as it is
     * and reloaded in the background, and [changedSquares] says when that brought something new. A caller
     * that stops waiting doesn't stop the request: its answer is kept for the next one. Fails when any of
     * the squares has never loaded and can't be loaded now.
     */
    suspend fun placesIn(squares: Collection<PlaceSquare>): AppResult<Map<PlaceSquare, PlacesInView>, DataError.Network>

    /** Squares whose places changed when they were reloaded in the background. */
    val changedSquares: Flow<PlaceSquare>

    /**
     * The kept [squares] load again in the background, now, and [changedSquares] says what changed: a stop that goes
     * shows its place, which may be a spot that went public after its square loaded (Shahin, 2026-11-30).
     */
    suspend fun reload(squares: Collection<PlaceSquare>)

    /** The [squares] already loaded, without asking the server. */
    suspend fun loadedPlacesIn(squares: Collection<PlaceSquare>): Map<PlaceSquare, PlacesInView>

    suspend fun place(id: String): AppResult<PlaceDetails, DataError.Network>

    /**
     * A place that left the public map (my spot taken off it, or deleted) leaves the squares loaded so far, so no pin
     * brings it back; [changedSquares] tells the maps showing it.
     */
    suspend fun forget(placeId: String)

    /**
     * The Search tab's grid (`GET /places/spots` without a query): with [near] (Near me on) the places around it in the map's
     * order, with their distance, topped up with OpenStreetMap sights where Tripinly has few; without it popular spots from
     * everywhere, with their city. The point is used for the request only.
     */
    suspend fun popularSpots(near: GeoPoint?, cursor: String?): AppResult<Page<NearbyPlace>, DataError.Network>

    /**
     * The Search tab's spot search: our spots named like [query] (two characters at least; shorter returns nothing without
     * asking), from anywhere, hot spots first. With [near] nearer ones rank higher and carry their distance; without
     * it they carry their city. The point is used for the request only.
     */
    suspend fun spots(query: String, near: GeoPoint?, cursor: String? = null): AppResult<Page<NearbyPlace>, DataError.Network>

    /**
     * Tripinly Pro: every place within [radiusMeters] of [point] (a stop), hot first, Tripinly spots before OpenStreetMap,
     * then nearest; only of [categories] (empty: every kind), with how many of each kind the circle holds. The pin itself
     * ([excludePlaceId]) is neither listed nor counted. The point is used for the request only.
     */
    suspend fun around(point: GeoPoint, radiusMeters: Int, categories: Set<PlaceCategory> = emptySet(), excludePlaceId: String? = null): AppResult<PlacesAround, DataError.Network>
}

package com.pindover.core.data.places

import com.pindover.core.common.error.DataError
import com.pindover.core.common.result.AppResult
import com.pindover.core.model.config.AppConfig
import com.pindover.core.model.place.PlaceCategory
import com.pindover.core.model.place.PlaceDetails
import com.pindover.core.model.place.PlaceSearch
import com.pindover.core.model.place.PlaceSearchResult
import com.pindover.core.model.place.PlaceSquare
import com.pindover.core.model.place.PlacesAround
import com.pindover.core.model.place.PlacesInView
import com.pindover.core.model.trip.GeoPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** Places on the server: search (our places, then OpenStreetMap addresses and cities) and the map's places. */
interface PlaceRepository {
    /**
     * From the first letter; a blank query returns nothing without asking the server. Results [near] a
     * point (the map's center) rank first, and places come from its city only; the point isn't stored. Our places as a
     * trip map shows them (OpenStreetMap places and hot spots), or every listed spot on Spotlight ([isSpotlight]).
     * One request answered in parts (Shahin, 2026-12-15): what the server's database has at once, then the full
     * answer once Photon is in; the last one is the answer, and the flow ends with it. A failure after the first part
     * comes as an error the caller can skip, keeping what it has. Collecting again asks again; cancelling closes it.
     */
    fun search(query: String, near: GeoPoint? = null, isSpotlight: Boolean = false): Flow<AppResult<PlaceSearch, DataError.Network>>

    /** Where a trip can head: countries, regions, cities and districts, cities first; no addresses or places. In parts like [search]. */
    fun searchDestinations(query: String): Flow<AppResult<List<PlaceSearchResult>, DataError.Network>>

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

    /** One place's details; [tripId], the trip on screen, is left out of its "In N other trips" row; its opening hours are for [date], today when null. */
    suspend fun place(id: String, tripId: String? = null, date: LocalDate? = null): AppResult<PlaceDetails, DataError.Network>

    /**
     * A place that left the public map (my spot taken off it, or deleted) leaves the squares loaded so far, so no pin
     * brings it back; [changedSquares] tells the maps showing it.
     */
    suspend fun forget(placeId: String)

    /**
     * Pindover Pro: every place within [radiusMeters] of [point] (a stop), hot first, Pindover spots before OpenStreetMap,
     * then nearest; only of [categories] (empty: every kind), with how many of each kind the circle holds. The pin itself
     * ([excludePlaceId]) is neither listed nor counted. The point is used for the request only.
     */
    suspend fun around(point: GeoPoint, radiusMeters: Int, categories: Set<PlaceCategory> = emptySet(), excludePlaceId: String? = null): AppResult<PlacesAround, DataError.Network>
}

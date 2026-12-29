package com.pindover.core.network.places

import com.pindover.core.common.error.DataError
import com.pindover.core.common.result.AppResult
import com.pindover.core.network.model.AroundResponseDto
import com.pindover.core.network.model.PlaceDetailDto
import com.pindover.core.network.model.SearchResponseDto
import com.pindover.core.network.model.TilesResponseDto
import com.pindover.core.network.apiStream
import de.jensklingenberg.ktorfit.http.GET
import de.jensklingenberg.ktorfit.http.Path
import de.jensklingenberg.ktorfit.http.Query
import de.jensklingenberg.ktorfit.http.Streaming
import io.ktor.client.statement.HttpStatement

/** Places from OpenStreetMap: our own places and Photon addresses and cities. */
interface PlacesApi {
    /**
     * Our places first, then Photon results. `q` is 1–100 characters (one letter: Photon only); 60 requests
     * a minute per user. With [lat] and [lng], results near that point rank first. [scope] `destination`
     * returns only countries, regions, cities and districts (Photon), cities first. [map] `spotlight` finds every
     * listed spot; null (a trip map) only OpenStreetMap places and hot spots.
     */
    @GET("places/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null,
        @Query("scope") scope: String? = null,
        @Query("map") map: String? = null,
    ): AppResult<SearchResponseDto, DataError.Network>

    /**
     * The same search as [search], answered in parts on one request (newline-delimited JSON): what the server's
     * database has at once, then the full answer once Photon is in (Shahin, 2026-12-15). Read it with [apiStream].
     */
    @Streaming
    @GET("places/search/stream")
    suspend fun searchStream(
        @Query("q") query: String,
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null,
        @Query("scope") scope: String? = null,
        @Query("map") map: String? = null,
    ): HttpStatement

    /**
     * Places to draw for up to 16 map squares at once, each answered on its own. [tiles] is a comma-separated
     * list of `level/x/y` squares (side `360 / 2^level` degrees); [limit] (10–200) caps each square. Below
     * zoom 14 only Pindover places (clustered when there are many) and notable OpenStreetMap places; from 14
     * OpenStreetMap places too. [categories] (comma-separated, null: all) keeps only places of those kinds. [name]
     * (2–100 characters) keeps only places whose name matches as in search, at any zoom and without clusters, and
     * ignores [categories]. [map] `spotlight` lists every listed spot; null (a trip map) only OpenStreetMap places and
     * hot spots.
     */
    @GET("places/tiles")
    suspend fun tiles(
        @Query("tiles") tiles: String,
        @Query("zoom") zoom: Int,
        @Query("limit") limit: Int,
        @Query("categories") categories: String? = null,
        @Query("q") name: String? = null,
        @Query("map") map: String? = null,
    ): AppResult<TilesResponseDto, DataError.Network>

    /** One place, with its OpenStreetMap details; [tripId], the trip on screen, is left out of its trips row, [date] (today when null) is the day its opening hours are for. */
    @GET("places/{id}")
    suspend fun place(@Path("id") id: String, @Query("tripId") tripId: String? = null, @Query("date") date: String? = null): AppResult<PlaceDetailDto, DataError.Network>

    /**
     * Pindover Pro (`403 PREMIUM_REQUIRED` otherwise): every place within [radiusMeters] (50–5000) of [lat], [lng],
     * hot first, Pindover spots before OpenStreetMap, then nearest, at most the server's `APP_AROUND_MAX_PINS` (default 150), spread over the ring; [categories] (comma-separated,
     * null: all) keeps only those kinds, while `categoryCounts` always counts every kind; [excludePlaceId], the pin the
     * ring is around, is left out of both. The point isn't stored.
     */
    @GET("places/around")
    suspend fun around(
        @Query("lat") lat: Double,
        @Query("lng") lng: Double,
        @Query("radiusMeters") radiusMeters: Int,
        @Query("categories") categories: String?,
        @Query("excludePlaceId") excludePlaceId: String?,
    ): AppResult<AroundResponseDto, DataError.Network>
}

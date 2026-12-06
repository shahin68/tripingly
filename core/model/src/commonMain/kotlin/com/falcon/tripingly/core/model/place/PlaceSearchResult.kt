package com.falcon.tripingly.core.model.place

import com.falcon.tripingly.core.model.trip.GeoPoint

/**
 * A search's results, best first, and the box of the city the map's centre is in when the server knows it: places,
 * streets and addresses come from there only, cities and countries from anywhere (Shahin, 2026-11-20).
 */
data class PlaceSearch(
    val results: List<PlaceSearchResult>,
    val city: GeoBounds? = null,
)

/** A place search hit: one of our places, or an address or city from OpenStreetMap. */
data class PlaceSearchResult(
    val name: String,
    /** Street, city and country, to tell results with the same name apart; null for our own places. */
    val address: String?,
    val location: GeoPoint,
    /** What it is, so the map can show a country whole and a café up close. */
    val type: SearchResultType = SearchResultType.Other,
    /** One of our places, shown with its card; null for an address or city. */
    val place: MapPlace? = null,
    /** The OpenStreetMap feature of an address or city. */
    val osm: OsmRef? = null,
    /** An area's box: Explore filters a picked district, county or village by it, inside [countryCode]; null for anything else. */
    val bounds: GeoBounds? = null,
    /**
     * ISO code of the country an address or area is in; null for our own places. A picked country, region or city
     * matches what each stop and spot saved, never a box (Shahin, 2026-12-06: no country mixups).
     */
    val countryCode: String? = null,
)

enum class SearchResultType { Place, House, Street, Locality, District, City, County, State, Country, Other }

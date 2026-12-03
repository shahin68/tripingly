package com.falcon.tripingly.feature.map.presentation.map.state

import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceSearchResult

/** How an address's id starts: an address from search is no place of ours. */
private const val ADDRESS_ID_PREFIX = "address:"

/** An address from search as a place on the map: an id of its own from where it is, its name, no kind. */
internal fun PlaceSearchResult.toAddressPlace() = MapPlace(
    id = "$ADDRESS_ID_PREFIX${location.lat},${location.lng}",
    name = name,
    category = PlaceCategory.Other,
    location = location,
    isTripinly = false,
    hotCount = 0,
    prominence = 0,
)

/** An address from search: the server knows no place by its id, so it has no details and is no route's end place. */
internal val MapPlace.isAddress: Boolean get() = id.startsWith(ADDRESS_ID_PREFIX)

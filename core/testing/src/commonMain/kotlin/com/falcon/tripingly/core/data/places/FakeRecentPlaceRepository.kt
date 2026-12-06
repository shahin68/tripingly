package com.falcon.tripingly.core.data.places

import com.falcon.tripingly.core.model.place.PlaceSearchResult
import kotlinx.coroutines.flow.MutableStateFlow

class FakeRecentPlaceRepository : RecentPlaceRepository {
    override val recents = MutableStateFlow(emptyList<PlaceSearchResult>())

    override suspend fun add(place: PlaceSearchResult) {
        if (place.countryCode == null && place.bounds == null) return
        recents.value = (listOf(place) + recents.value.filterNot { it.name == place.name && it.address == place.address }).take(RecentPlaceRepository.MAX)
    }
}

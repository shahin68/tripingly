package com.falcon.tripingly.core.data.places

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.place.SearchResultType
import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RecentPlaceRepositoryTest {

    private val repository = DataStoreRecentPlaceRepository(MemoryStore())

    private fun place(name: String, address: String? = "Austria", bounds: GeoBounds? = GeoBounds(48.1, 16.2, 48.3, 16.6)) =
        PlaceSearchResult(name, address, GeoPoint(48.2, 16.37), SearchResultType.City, bounds = bounds)

    @Test
    fun aPickedPlace_comesBackAsItWas_newestFirst() = runTest {
        repository.add(place("Vienna"))
        repository.add(place("Lisbon", address = null))

        assertEquals(listOf(place("Lisbon", address = null), place("Vienna")), repository.recents.first())
    }

    @Test
    fun picking_aPlaceAgain_movesItToTheTop_andOnlyTheLastFiveStay() = runTest {
        listOf("A", "B", "C", "D", "E", "F").forEach { repository.add(place(it)) }
        repository.add(place("D"))

        assertEquals(listOf("D", "F", "E", "C", "B"), repository.recents.first().map { it.name })
    }

    @Test
    fun aPlaceWithoutBounds_isNotKept_andNamesWithLineBreaksStayOneEntry() = runTest {
        repository.add(place("Stephansdom", bounds = null))
        repository.add(place("New\nYork"))

        assertEquals(listOf("New York"), repository.recents.first().map { it.name })
    }

    /** DataStore in memory: what `edit` writes, `data` reads back. */
    private class MemoryStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(state.value).also { state.value = it }
    }
}

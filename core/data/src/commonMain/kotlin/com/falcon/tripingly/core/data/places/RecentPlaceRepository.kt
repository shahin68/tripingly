package com.falcon.tripingly.core.data.places

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.place.SearchResultType
import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The cities, regions and countries last picked in Explore's Where sheet, newest first, at most [MAX] (Shahin, 2026-12-03).
 * On the device only; wiped with the rest of the local data when the session ends.
 */
interface RecentPlaceRepository {
    val recents: Flow<List<PlaceSearchResult>>

    /** Puts [place] first; a place without bounds isn't kept, as Explore can't filter by it. */
    suspend fun add(place: PlaceSearchResult)

    companion object {
        const val MAX = 5
    }
}

/** One value in the UI state DataStore, under `explore:recentPlaces`: a line per place. */
internal class DataStoreRecentPlaceRepository(private val store: DataStore<Preferences>) : RecentPlaceRepository {

    override val recents: Flow<List<PlaceSearchResult>> = store.data.map { decode(it[KEY]) }.distinctUntilChanged()

    override suspend fun add(place: PlaceSearchResult) {
        if (place.bounds == null) return
        store.edit { values ->
            val others = decode(values[KEY]).filterNot { it.name == place.name && it.address == place.address }
            values[KEY] = (listOf(place) + others).take(RecentPlaceRepository.MAX).joinToString("\n") { encode(it) }
        }
    }

    private fun encode(place: PlaceSearchResult): String {
        val bounds = place.bounds ?: return ""
        return listOf(
            place.name.clean(),
            place.address.orEmpty().clean(),
            place.type.name,
            place.location.lat,
            place.location.lng,
            bounds.south,
            bounds.west,
            bounds.north,
            bounds.east,
        ).joinToString(SEPARATOR)
    }

    private fun decode(value: String?): List<PlaceSearchResult> = value.orEmpty().lines().mapNotNull { line ->
        val parts = line.split(SEPARATOR)
        val numbers = parts.drop(3).mapNotNull { it.toDoubleOrNull() }
        if (parts.size != 9 || numbers.size != 6) return@mapNotNull null
        PlaceSearchResult(
            name = parts[0],
            address = parts[1].ifEmpty { null },
            location = GeoPoint(numbers[0], numbers[1]),
            type = SearchResultType.entries.firstOrNull { it.name == parts[2] } ?: SearchResultType.Other,
            bounds = GeoBounds(south = numbers[2], west = numbers[3], north = numbers[4], east = numbers[5]),
        )
    }

    /** Names never hold the separators. */
    private fun String.clean() = replace('\n', ' ').replace(SEPARATOR, " ")

    private companion object {
        val KEY = stringPreferencesKey("explore:recentPlaces")
        const val SEPARATOR = "\u001F"
    }
}

package com.falcon.tripingly.core.data.places

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.OsmRef
import com.falcon.tripingly.core.model.place.OsmType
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

    /** Puts [place] first; a place with neither a country nor bounds isn't kept, as Explore can't filter by it. */
    suspend fun add(place: PlaceSearchResult)

    companion object {
        const val MAX = 5
    }
}

/** One value in the UI state DataStore, under `explore:recentPlaces`: a line per place. */
internal class DataStoreRecentPlaceRepository(private val store: DataStore<Preferences>) : RecentPlaceRepository {

    override val recents: Flow<List<PlaceSearchResult>> = store.data.map { decode(it[KEY]) }.distinctUntilChanged()

    override suspend fun add(place: PlaceSearchResult) {
        if (place.countryCode == null && place.bounds == null) return
        store.edit { values ->
            val others = decode(values[KEY]).filterNot { it.name == place.name && it.address == place.address }
            values[KEY] = (listOf(place) + others).take(RecentPlaceRepository.MAX).joinToString("\n") { encode(it) }
        }
    }

    /**
     * Name, address, type, lat, lng, then the box (south, west, north, east; empty without one), the country and the
     * OSM feature (`Relation/1244004`; empty without one), so a recent place filters like a fresh pick.
     */
    private fun encode(place: PlaceSearchResult): String {
        val bounds = place.bounds
        return listOf(
            place.name.clean(),
            place.address.orEmpty().clean(),
            place.type.name,
            place.location.lat,
            place.location.lng,
            bounds?.south ?: "",
            bounds?.west ?: "",
            bounds?.north ?: "",
            bounds?.east ?: "",
            place.countryCode.orEmpty(),
            place.osm?.let { "${it.type.name}/${it.id}" }.orEmpty(),
        ).joinToString(SEPARATOR)
    }

    /** Lines saved before the country (nine parts, always a box) or the OSM feature (ten) still read. */
    private fun decode(value: String?): List<PlaceSearchResult> = value.orEmpty().lines().mapNotNull { line ->
        val parts = line.split(SEPARATOR)
        if (parts.size !in 9..11) return@mapNotNull null
        val lat = parts[3].toDoubleOrNull() ?: return@mapNotNull null
        val lng = parts[4].toDoubleOrNull() ?: return@mapNotNull null
        val box = parts.subList(5, 9).mapNotNull { it.toDoubleOrNull() }
        val bounds = box.takeIf { it.size == 4 }?.let { GeoBounds(south = it[0], west = it[1], north = it[2], east = it[3]) }
        val countryCode = parts.getOrNull(9)?.ifEmpty { null }
        val osm = parts.getOrNull(10)?.split('/')?.takeIf { it.size == 2 }
            ?.let { (type, id) -> OsmType.entries.firstOrNull { it.name == type }?.let { OsmRef(it, id) } }
        if (bounds == null && countryCode == null) return@mapNotNull null
        PlaceSearchResult(
            name = parts[0],
            address = parts[1].ifEmpty { null },
            location = GeoPoint(lat, lng),
            type = SearchResultType.entries.firstOrNull { it.name == parts[2] } ?: SearchResultType.Other,
            bounds = bounds,
            countryCode = countryCode,
            osm = osm,
        )
    }

    /** Names never hold the separators. */
    private fun String.clean() = replace('\n', ' ').replace(SEPARATOR, " ")

    private companion object {
        val KEY = stringPreferencesKey("explore:recentPlaces")
        const val SEPARATOR = "\u001F"
    }
}

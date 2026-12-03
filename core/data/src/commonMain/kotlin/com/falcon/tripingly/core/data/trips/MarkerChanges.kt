package com.falcon.tripingly.core.data.trips

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.place.OsmRef
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.trip.MarkerUpdate
import com.falcon.tripingly.core.model.trip.TripMarker

/** A marker change shown on the device before the server confirms it (public for the test fakes). */
sealed interface MarkerChange {
    val tripId: String
    val markerId: String
    val markerName: String

    /**
     * [osm]: the address's OpenStreetMap feature, sent with a stop added from search. [category]: a new spot's kind of
     * place. [photo]: uploaded to the stop once the server has it. [spot]: a new spot's description and Public switch.
     */
    data class Add(
        val marker: TripMarker,
        val osm: OsmRef? = null,
        val category: PlaceCategory? = null,
        val photo: PickedImage? = null,
        val spot: NewSpot? = null,
    ) : MarkerChange {
        override val tripId get() = marker.tripId
        override val markerId get() = marker.id
        override val markerName get() = marker.name
    }

    data class Update(val before: TripMarker, val after: TripMarker, val update: MarkerUpdate) : MarkerChange {
        override val tripId get() = before.tripId
        override val markerId get() = before.id
        override val markerName get() = after.name
    }

    /** [confirm]: other people's photos, comments and likes on it go too. */
    data class Delete(val marker: TripMarker, val confirm: Boolean = false) : MarkerChange {
        override val tripId get() = marker.tripId
        override val markerId get() = marker.id
        override val markerName get() = marker.name
    }

    /** Deletes all of a day's [markers]; [confirm] as for [Delete]. */
    data class ClearDay(
        override val tripId: String,
        val dayId: String,
        val markers: List<TripMarker>,
        val confirm: Boolean = false,
    ) : MarkerChange {
        override val markerId get() = dayId
        override val markerName get() = ""
    }

    data class Reorder(
        override val tripId: String,
        val dayId: String,
        val before: List<String>,
        val after: List<String>,
    ) : MarkerChange {
        override val markerId get() = dayId
        override val markerName get() = ""
    }
}

/** What a new custom spot carries beyond its stop: [putOnMap] is Public on, [confirmed] the maker's "Mine is new". */
data class NewSpot(val description: String?, val putOnMap: Boolean, val confirmed: Boolean)

/** What happened to a new spot with Public on, once the server has its stop. */
data class SpotShared(val tripId: String, val markerId: String, val spotName: String, val outcome: Outcome) {
    enum class Outcome {
        /** On the map for everyone. */
        ON_MAP,

        /** Kept private in the week after my first spot ("You've shared your first spot…"). */
        SHARE_WAIT,

        /** Kept private over the hidden share cap ("Take a short break from sharing spots…"). */
        COOLDOWN,
    }
}

/**
 * A marker change the server refused or that couldn't reach it. It has already
 * been undone on the device; [MarkerRepository.retry] tries it again.
 */
class MarkerChangeFailure(
    val tripId: String,
    /** The stop's name, empty for a reorder or a cleared day. */
    val markerName: String,
    val error: DataError.Network,
    val change: MarkerChange,
) {
    /** The connection failed, so trying again can help; a refusal by the server won't change. */
    val isConnectionProblem: Boolean get() = error.isConnectionProblem()

    /** A delete the server refused because of other people's content; [MarkerRepository.deleteAnyway] sends it again. */
    val needsConfirm: Boolean get() = error.hasCode(TripErrorCodes.STOP_HAS_OTHERS_CONTENT)
}

/**
 * A delete the server may refuse because other people's photos, comments or likes would go too: only stops with photos
 * or comments can carry them. It shows on the device only once the server took it, so a stop never vanishes before
 * the "Delete for everyone?" dialog (Shahin, 2026-11-13). Every other change shows at once.
 */
internal val MarkerChange.waitsForServer: Boolean
    get() = when (this) {
        is MarkerChange.Delete -> !confirm && marker.hasContent()
        is MarkerChange.ClearDay -> !confirm && markers.any { it.hasContent() }
        else -> false
    }

private fun TripMarker.hasContent() = photoCount > 0 || commentCount > 0

/** [change] once more, deleting other people's content too; null for a change that isn't a delete. */
fun MarkerChange.confirmed(): MarkerChange? = when (this) {
    is MarkerChange.Delete -> copy(confirm = true)
    is MarkerChange.ClearDay -> copy(confirm = true)
    else -> null
}

internal fun DataError.Network.isConnectionProblem(): Boolean =
    this is DataError.Network.NoInternet ||
        this is DataError.Network.RequestTimeout ||
        this is DataError.Network.ServerError

/** Shows [change] in the cache. */
internal suspend fun TripLocalDataSource.apply(change: MarkerChange) {
    when (change) {
        is MarkerChange.Add -> saveMarkers(listOf(change.marker))
        is MarkerChange.Update -> saveMarkers(listOf(change.after))
        is MarkerChange.Delete -> deleteMarkers(listOf(change.markerId))
        is MarkerChange.ClearDay -> deleteMarkers(change.markers.map { it.id })
        is MarkerChange.Reorder -> reorderMarkers(change.after)
    }
}

/** Takes [change] back out of the cache. */
internal suspend fun TripLocalDataSource.undo(change: MarkerChange) {
    when (change) {
        is MarkerChange.Add -> deleteMarkers(listOf(change.markerId))
        is MarkerChange.Update -> saveMarkers(listOf(change.before))
        is MarkerChange.Delete -> saveMarkers(listOf(change.marker))
        is MarkerChange.ClearDay -> saveMarkers(change.markers)
        is MarkerChange.Reorder -> reorderMarkers(change.before)
    }
}

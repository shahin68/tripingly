package com.falcon.tripingly.feature.map.presentation.map.state

import com.falcon.tripingly.core.model.trip.TripDay
import com.falcon.tripingly.core.model.trip.TripDetails
import com.falcon.tripingly.core.model.trip.TripRole
import com.falcon.tripingly.core.ui.UiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What [MapViewModel] and its helpers share: the trip, the screen's [model], the scope one-off work runs in ([scope]:
 * a tap's save, a load it asks for) and the work that follows the screen ([whileShown]).
 */
internal class MapContext(
    /** The trip; empty on the spot map, which has none. */
    val tripId: String,
    val scope: CoroutineScope,
    val trip: StateFlow<TripDetails?>,
    val model: MutableStateFlow<MapModel> = MutableStateFlow(MapModel()),
) {
    /** The trip on screen, left out of a place's "In N other trips"; null on the spot map. */
    val shownTripId: String? get() = tripId.ifEmpty { null }

    fun days(): List<TripDay> = trip.value?.days.orEmpty()

    /** The open day; the first one if it's gone. */
    fun activeDay(): TripDay? = days().getOrNull(activeDayIndex(days().size, model.value.activeDayIndex))

    fun canEdit(): Boolean = trip.value?.trip?.role?.canEdit == true

    /**
     * Someone else's trip I'm not on: the map is about their trip, so finding, filtering and routing places are off
     * (Shahin, 2026-11-22). Read live: once a request to join is accepted the trip reloads and every feature is back.
     */
    fun isVisitor(): Boolean = trip.value?.trip?.role == TripRole.VIEWER

    fun update(change: (MapModel) -> MapModel) = model.update(change)

    private val shownWork = mutableListOf<suspend CoroutineScope.() -> Unit>()

    /**
     * Work that lasts as long as the screen shows the map: watching the trip, the server's news, the route to load. It runs
     * while the map's state is collected ([withShownWork]) and stops with it, so a map covered by another one keeps no
     * trip room, query or load going (Shahin, 2026-12-09: maps opened on top of maps). Started again when the map shows
     * again, it carries on from what its part kept, and reads the trip anew.
     */
    fun whileShown(work: suspend CoroutineScope.() -> Unit) {
        shownWork += work
    }

    /** [whileShown]'s work, until the collection stops. */
    private suspend fun runShownWork(): Nothing = coroutineScope {
        shownWork.forEach { launch(block = it) }
        awaitCancellation()
    }

    /** This screen state, with [whileShown]'s work running while it is collected. */
    fun <T> withShownWork(state: Flow<T>): Flow<T> = channelFlow {
        launch { runShownWork() }
        state.collect { send(it) }
    }

    fun showMessage(message: UiText?) = model.update { it.copy(message = message) }
}

/** [index] kept within the trip's [dayCount] days. */
internal fun activeDayIndex(dayCount: Int, index: Int): Int = index.coerceIn(0, (dayCount - 1).coerceAtLeast(0))

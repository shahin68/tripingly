package com.falcon.tripingly.feature.map.presentation.map.state

import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.trips.TripMapViewRepository
import com.falcon.tripingly.core.data.trips.TripRepository
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.trip.TripDetails
import com.falcon.tripingly.core.model.trip.TripMapView
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_error_load_trip
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/**
 * Loads the trip and opens it on the day and Route button it was left with ([mapViews]), framed like a tap on that
 * day's tab ([MapCamera.showOpenDay]). Saves them when they change, so they're there after the app is closed too.
 * A push opens it on its stop instead ([stopId]: that day, the camera on the stop, its card closed so the stop's
 * "new" mark shows; or its comments open, [showComments]), or with the Members sheet open ([showMembers]). A map
 * that was on screen before and only got a new ViewModel (further down the back stack, see
 * rememberAwakeMapsNavEntryDecorator) opens where its camera was ([keptCamera]), the push's stop and sheets done already.
 * Each time the map shows, the trip is asked for again: changes made while another map covered it come then.
 */
internal class MapOpening(
    private val context: MapContext,
    private val camera: MapCamera,
    private val tripRepository: TripRepository,
    private val mapViews: TripMapViewRepository,
    private val hasRoutes: () -> Boolean,
    private val stopId: String? = null,
    private val showMembers: Boolean = false,
    private val showComments: Boolean = false,
    private val keptCamera: KeptCamera? = null,
) {
    init {
        if (keptCamera == null && showMembers) context.update { it.copy(sheet = Sheet.Members) }
        if (keptCamera == null && showComments && stopId != null) context.update { it.copy(sheet = Sheet.StopComments(stopId)) }
        // Opening waits for the trip's days, so it waits while the map shows, not while another map covers it.
        context.whileShown { if (!isOpen) open() }
        context.whileShown { refresh() }
        context.whileShown { rememberView() }
    }

    /** The map opened on its day, Route button and camera: done once. */
    private var isOpen = false

    private suspend fun open() {
        val left = mapViews.get(context.tripId)
        val details = context.trip.first { it != null && it.days.isNotEmpty() } ?: return
        if (left != null) restoreView(left, details)
        val stop = stopId?.takeIf { keptCamera == null }?.let { id -> findStop(id) ?: context.model.first { !it.isLoadingTrip }.let { findStop(id) } }
        when {
            keptCamera != null -> camera.moveTo(keptCamera.target, keptCamera.zoom)
            stop != null -> {
                context.update { it.copy(activeDayIndex = stop.first) }
                camera.moveTo(stop.second, STOP_ZOOM)
            }
            else -> camera.showOpenDay()
        }
        isOpen = true
    }

    /** The day [markerId] is on and where it is; a stop added since the trip was cached shows once it reloaded. */
    private fun findStop(markerId: String): Pair<Int, Coordinates>? = context.days().withIndex().firstNotNullOfOrNull { (index, day) ->
        day.markers.firstOrNull { it.id == markerId }?.let { index to Coordinates(it.location.lat, it.location.lng) }
    }

    /**
     * A failure is a message over the map, never a screen instead of it: the map shows what the device has of the trip,
     * also nothing (Shahin, 2026-11-22: "let's not block the Maps with error screen").
     */
    private suspend fun refresh() {
        val result = tripRepository.refreshTrip(context.tripId)
        val error = (result as? AppResult.Error)?.error?.toUiText(Res.string.map_error_load_trip)
        context.update { it.copy(isLoadingTrip = false) }
        // Asked again each time the map shows: an answer that went fine leaves a message already showing alone.
        if (error != null) context.showMessage(error)
        // A failure, or a trip without days: there's nothing to fit first, the map opens on what it has.
        if (result is AppResult.Error || (result as? AppResult.Success)?.data?.days?.isEmpty() == true) camera.showAsItIs()
    }

    /** The open day (the first one if it's gone) and the Route button, as they were left. */
    private fun restoreView(left: TripMapView, details: TripDetails) {
        context.update {
            it.copy(
                activeDayIndex = details.days.indexOfFirst { day -> day.id == left.dayId }.coerceAtLeast(0),
                // Routes are Pro: one left on stays off once Pro is gone.
                route = it.route.copy(isDayRouteShown = left.isRouteShown && hasRoutes(), travelMode = left.travelMode),
            )
        }
    }

    /** Saves the view once it settles, not on every quick change. */
    private suspend fun rememberView() {
        combine(context.trip, context.model, ::viewOf).distinctUntilChanged().collectLatest { view ->
            view ?: return@collectLatest
            delay(SAVE_VIEW_DELAY)
            mapViews.save(context.tripId, view)
        }
    }

    /** Null until the map shows the trip. */
    private fun viewOf(details: TripDetails?, model: MapModel): TripMapView? {
        if (!model.camera.isReady) return null
        val day = details?.days?.getOrNull(model.activeDayIndex) ?: return null
        return TripMapView(
            dayId = day.id,
            isRouteShown = model.route.isDayRouteShown,
            travelMode = model.route.travelMode,
        )
    }

    private companion object {
        /** How long the view stays the same before it's saved. */
        val SAVE_VIEW_DELAY = 500.milliseconds
        /** A stop with its street around it. */
        const val STOP_ZOOM = 16f
    }
}

/** Where a map's camera rested last, kept with its screen for a new ViewModel ([MapOpening]). */
data class KeptCamera(val target: Coordinates, val zoom: Float)

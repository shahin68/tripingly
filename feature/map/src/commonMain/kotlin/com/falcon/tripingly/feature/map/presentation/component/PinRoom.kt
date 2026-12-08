package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

/**
 * Rank and room (Shahin, 2026-12-08): from [floorZoom] on, a pin grows from its dot only where its full size has room,
 * the best first ([PinOrder]: ours, then flames, then the best known), like Google Maps grows its icons. A pin that would
 * touch a stop, the tapped place or a pin already grown (with [PinGap] between) stays a dot. Below [floorZoom] every
 * pin is a dot, as before.
 *
 * The tapped place takes the room of its bigger copy, and its own pin under it counts as grown.
 * Pins kept as pins ([PlacePin.isKept]: route ends, search results, Around's pin) always grow and take their room
 * first; pins that are dots anyway ([PlacePin.isDot], while a route shows) take none. The rest go strictly best first,
 * whatever grew before: the same pins at the same zoom always grow the same, zooming in or out, so a pin that turned
 * into its dot comes back at the zoom it left (Shahin, 2026-12-08: a pin grown earlier kept a better one a dot).
 *
 * Distances on screen depend only on the zoom ([screenPoint]), not on where the camera is, so panning changes nothing.
 */
internal fun grownPinIds(
    pins: List<PlacePin>,
    stops: List<MapMarker>,
    selectedPlace: MapPlace?,
    zoom: Float,
    floorZoom: Float,
): Set<String> {
    if (zoom < floorZoom) return emptySet()
    val taken = ArrayList<Room>(stops.size + pins.size + 1)
    stops.forEach { taken += Room(screenPoint(it.position.latitude, it.position.longitude, zoom), stopPinRadius(it.coverPhotoId != null)) }
    selectedPlace?.let { taken += Room(screenPoint(it.location, zoom), SelectedPinSize / 2) }
    val candidates = pins.filter { !it.isDot && it.place.id != selectedPlace?.id }
    val (kept, rest) = candidates.partition { it.isKept }
    // The tapped place's own pin stays as it is under its bigger copy, and stays grown once the card closes.
    val result = HashSet<String>().apply { selectedPlace?.let { add(it.id) } }
    kept.forEach { pin ->
        taken += pin.room(zoom)
        result += pin.place.id
    }
    rest.sortedWith(compareBy(PinOrder) { it.place }).forEach { pin ->
        val room = pin.room(zoom)
        if (taken.none { it.touches(room) }) {
            taken += room
            result += pin.place.id
        }
    }
    return result
}

/**
 * The pins grown at the camera's [zoom] ([grownPinIds]), worked out again only when the pins, the stops or the tapped
 * place change, or the zoom crosses a [ROOM_ZOOM_STEPS] step: never while the map only pans. Worked out off the main
 * thread (Shahin, 2026-12-08), so zooming never waits for it: the map keeps the last answer until the new one is ready
 * (a frame or two), an answer already out of date is dropped, and a map just opened shows dots for that moment.
 */
@Composable
internal fun rememberGrownPins(
    pins: List<PlacePin>,
    stops: List<MapMarker>,
    selectedPlace: MapPlace?,
    zoomStep: Float,
    floorZoom: Float,
): Set<String> {
    val grown by produceState(emptySet<String>(), pins, stops, selectedPlace, zoomStep, floorZoom) {
        value = withContext(Dispatchers.Default) { grownPinIds(pins, stops, selectedPlace, zoomStep, floorZoom) }
    }
    return grown
}

/** [zoom] rounded down to a [ROOM_ZOOM_STEPS] step: the zoom the pins' room is worked out at. */
internal fun roomZoomStep(zoom: Float): Float = floor(zoom * ROOM_ZOOM_STEPS) / ROOM_ZOOM_STEPS

/** Drawn as its dot: a dot anyway while a route shows, a pin when kept, else a dot unless it has room ([grownPinIds]). */
internal fun PlacePin.isDotIn(grown: Set<String>) = isDot || (!isKept && place.id !in grown)

/** Between grown pins (and stops), so they never touch. */
internal val PinGap: Dp = 4.dp

/** The pins' room is worked out again every quarter zoom step. */
private const val ROOM_ZOOM_STEPS = 4

/** A circle on screen in dp: where a pin is and how far it reaches. */
private class Room(val x: Double, val y: Double, val radius: Dp) {
    constructor(point: Pair<Double, Double>, radius: Dp) : this(point.first, point.second, radius)

    fun touches(other: Room): Boolean = hypot(x - other.x, y - other.y) < (radius + other.radius + PinGap).value
}

private fun PlacePin.room(zoom: Float) = Room(screenPoint(place.location, zoom), size / 2)

private fun screenPoint(location: GeoPoint, zoom: Float) = screenPoint(location.lat, location.lng, zoom)

/** Where a point is on a [zoom]'s whole world in dp: Web Mercator, a 256 dp world at zoom 0, as the map SDKs draw it. */
private fun screenPoint(latitude: Double, longitude: Double, zoom: Float): Pair<Double, Double> {
    val world = 256.0 * 2.0.pow(zoom.toDouble())
    val x = (longitude + 180) / 360 * world
    val y = (1 - ln(tan(PI / 4 + latitude * PI / 360)) / PI) / 2 * world
    return x to y
}

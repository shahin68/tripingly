package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Rank and room (Shahin, 2026-12-08): from [floorZoom] on, a pin grows from its dot only where its full size has room,
 * the best first ([PinOrder]: ours, then flames, then the best known), like Google Maps grows its icons. A pin that would
 * touch a stop, the tapped place or a better pin already grown (with [PinGap] between) stays a dot. Below [floorZoom]
 * every pin is a dot, as before. From [allFromZoom] on every pin is full, room or not, so the small ones show what they
 * are when zoomed in deep (Shahin, 2026-12-09).
 *
 * Each pin has one grow zoom ([growZooms]): it is full at that zoom and every zoom above, a dot below, so a pin never
 * flips between full and dot, zooming in or out (Shahin picked "one grow zoom per pin", 2026-12-08).
 */
internal fun grownPinIds(
    pins: List<PlacePin>,
    stops: List<MapMarker>,
    selectedPlace: MapPlace?,
    zoom: Float,
    floorZoom: Float,
    allFromZoom: Float,
): Set<String> = growZooms(pins, stops, selectedPlace).grownAt(zoom, floorZoom, allFromZoom)

/**
 * The zoom each pin grows from, worked out once for the pins, stops and tapped place, never per zoom.
 *
 * Stops, the tapped place (with the room of its bigger copy) and kept pins ([PlacePin.isKept]: route ends, search
 * results, Around's pin) are there at every zoom: kept pins and the tapped place's own pin grow at any zoom, and every
 * other pin waits until it clears them. Pins that are dots anyway ([PlacePin.isDot], while a route shows) take no room.
 * The rest go best first: a pin grows from the zoom where no better pin will ever bump it again, so a better pin that
 * grows further in only makes a lesser one wait, never hide again, and a lesser pin never holds room a better one needs.
 * Zooms are rounded up to a [ROOM_ZOOM_STEPS] step, like the camera's ([roomZoomStep]).
 *
 * Distances on screen depend only on the zoom (double per level, [screenPoint]), not on where the camera is, so
 * panning changes nothing.
 */
internal fun growZooms(pins: List<PlacePin>, stops: List<MapMarker>, selectedPlace: MapPlace?): Map<String, Float> {
    val always = ArrayList<Room>(stops.size + pins.size + 1)
    stops.forEach { always += Room(screenPoint(it.position.latitude, it.position.longitude, 0f), stopPinRadius(it.coverPhotoId != null) * 2) }
    val candidates = pins.filter { !it.isDot && it.place.id != selectedPlace?.id }
    val (kept, rest) = candidates.partition { it.isKept }
    val result = HashMap<String, Float>(pins.size + 1)
    // The tapped place's own pin stays as it is under its bigger copy, and stays grown once the card closes.
    selectedPlace?.let {
        always += Room(screenPoint(it.location, 0f), SelectedPinSize)
        result[it.id] = Float.NEGATIVE_INFINITY
    }
    kept.forEach { pin ->
        always += pin.room()
        result[pin.place.id] = Float.NEGATIVE_INFINITY
    }
    val better = ArrayList<Pair<Room, Float>>(rest.size)
    rest.sortedWith(compareBy(PinOrder) { it.place }).forEach { pin ->
        val room = pin.room()
        var from = always.maxOfOrNull { room.apartZoom(it) } ?: Float.NEGATIVE_INFINITY
        better.forEach { (other, otherFrom) ->
            // That better pin would bump this one from its own grow zoom until they are apart.
            val apart = room.apartZoom(other)
            if (apart > otherFrom) from = maxOf(from, apart)
        }
        result[pin.place.id] = from
        better += room to from
    }
    return result
}

/** The pins full at [zoom]: none below [floorZoom], every pin from [allFromZoom] on, else those whose grow zoom ([growZooms]) is reached. */
internal fun Map<String, Float>.grownAt(zoom: Float, floorZoom: Float, allFromZoom: Float): Set<String> = when {
    zoom < floorZoom -> emptySet()
    zoom >= allFromZoom -> keys
    else -> filterValues { it <= zoom }.keys
}

/**
 * The pins grown at the camera's zoom step ([grownPinIds]). The grow zooms are worked out off the main thread
 * (Shahin, 2026-12-08) and only when the pins, the stops or the tapped place change; zooming only compares numbers and
 * panning changes nothing. Until the first answer is ready (a frame or two after the map opens) every pin is a dot.
 */
@Composable
internal fun rememberGrownPins(
    pins: List<PlacePin>,
    stops: List<MapMarker>,
    selectedPlace: MapPlace?,
    zoomStep: Float,
    floorZoom: Float,
    allFromZoom: Float,
): Set<String> {
    val growZooms by produceState(emptyMap<String, Float>(), pins, stops, selectedPlace) {
        value = withContext(Dispatchers.Default) { growZooms(pins, stops, selectedPlace) }
    }
    return remember(growZooms, zoomStep, floorZoom, allFromZoom) { growZooms.grownAt(zoomStep, floorZoom, allFromZoom) }
}

/** [zoom] rounded down to a [ROOM_ZOOM_STEPS] step: the zoom the pins' room is worked out at. */
internal fun roomZoomStep(zoom: Float): Float = floor(zoom * ROOM_ZOOM_STEPS) / ROOM_ZOOM_STEPS

/** Drawn as its dot: a dot anyway while a route shows, a pin when kept, else a dot unless it has room ([grownPinIds]). */
internal fun PlacePin.isDotIn(grown: Set<String>) = isDot || (!isKept && place.id !in grown)

/** Between grown pins (and stops), so they never touch. */
internal val PinGap: Dp = 4.dp

/** The pins' room is worked out again every quarter zoom step. */
private const val ROOM_ZOOM_STEPS = 4

/**
 * A pin's circle on screen in dp: where its place is at zoom 0, how far the circle reaches and how far its middle is
 * above the place ([pinLift]: the point's tip is on the place), for a pin [size] across.
 */
private class Room(val x: Double, val y: Double, size: Dp) {
    constructor(point: Pair<Double, Double>, size: Dp) : this(point.first, point.second, size)

    val radius = size / 2
    val lift = pinLift(size)

    /**
     * The first [ROOM_ZOOM_STEPS] step from which the two circles no longer touch (with [PinGap] between), for good.
     * At zoom z the places are 2^z = s times as far apart as at zoom 0 and the circles sit their lifts above them, so
     * the circles' middles are (dx·s, dy·s − d) apart, d the lifts' difference: they are apart once
     * (dx² + dy²)·s² − 2·dy·d·s + d² − reach² ≥ 0, from the larger root on. Never for two at the same spot unless
     * their lifts alone keep them apart.
     */
    fun apartZoom(other: Room): Float {
        val dx = x - other.x
        val dy = y - other.y
        val d = (lift - other.lift).value.toDouble()
        val reach = (radius + other.radius + PinGap).value.toDouble()
        val a = dx * dx + dy * dy
        if (a == 0.0) return if (abs(d) >= reach) Float.NEGATIVE_INFINITY else Float.POSITIVE_INFINITY
        val b = -2 * dy * d
        val c = d * d - reach * reach
        val discriminant = b * b - 4 * a * c
        if (discriminant < 0) return Float.NEGATIVE_INFINITY
        val scale = (-b + sqrt(discriminant)) / (2 * a)
        if (scale <= 0) return Float.NEGATIVE_INFINITY
        return (ceil(log2(scale) * ROOM_ZOOM_STEPS) / ROOM_ZOOM_STEPS).toFloat()
    }
}

/** Where the pin is and how big it is, at zoom 0. */
private fun PlacePin.room() = Room(screenPoint(place.location, 0f), size)

private fun screenPoint(location: GeoPoint, zoom: Float) = screenPoint(location.lat, location.lng, zoom)

/** Where a point is on a [zoom]'s whole world in dp: Web Mercator, a 256 dp world at zoom 0, as the map SDKs draw it. */
private fun screenPoint(latitude: Double, longitude: Double, zoom: Float): Pair<Double, Double> {
    val world = 256.0 * 2.0.pow(zoom.toDouble())
    val x = (longitude + 180) / 360 * world
    val y = (1 - ln(tan(PI / 4 + latitude * PI / 360)) / PI) / 2 * world
    return x to y
}

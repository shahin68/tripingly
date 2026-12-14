package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCluster
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.Flow

@Composable
expect fun GoogleMapView(
    modifier: Modifier = Modifier,
    /** Where the map starts; it moves only by [cameraCommands] and the user's fingers after that. */
    initialTarget: Coordinates,
    initialZoom: Float,
    /** Each move runs once, in order; fits are worked out into moves by the screen (see [fittedCamera]). */
    cameraCommands: Flow<CameraCommand.Move>,
    /**
     * The parts the screen's header and cards cover. The camera centers and fits within the rest, and Google's
     * logo stays clear of them.
     */
    contentPadding: PaddingValues,
    /**
     * What the header and cards really cover, without the camera's own room for a tapped pin's card: a held pin pulls
     * the camera only near the edges of the rest.
     */
    freePadding: PaddingValues,
    layers: MapLayersState,
    /**
     * Around's ring (Tripinly Pro), null while Around is closed. Read only by the ring's own layer, so a drag of its
     * handle redraws the ring alone, not the map's pins and lines.
     */
    aroundRing: () -> AroundRing?,
    /** The camera's center, zoom and visible area (null while the map can't tell yet). */
    onCameraMove: (Coordinates, Float, GeoBounds?) -> Unit,
    /** The area the whole view shows and the zoom, every frame while the camera moves: keep it cheap. */
    onCameraMoving: (GeoBounds, Float) -> Unit,
    /** Which way the map is turned, degrees clockwise from north, every frame it turns (for the compass): keep it cheap. */
    onBearingChange: (Float) -> Unit,
    /**
     * A finger touched the map: a tap, a long press, or a drag or pinch starting, reported before the
     * click. Only iOS calls it: Compose doesn't see touches on the iOS map view, while on Android they
     * also reach the screen's own touch handling.
     */
    onMapTouch: () -> Unit,
    /** A finger started moving the camera (a pan, a pinch, a turn): whatever the camera followed stops following. */
    onUserMove: () -> Unit,
    /** A tap on the map, not on a pin. */
    onMapClick: (Coordinates) -> Unit,
    onPlacePinClick: (MapPlace) -> Unit,
    onClusterClick: (PlaceCluster) -> Unit,
    onMapLongClick: (Coordinates) -> Unit,
    onMarkerClick: (MapMarker) -> Unit,
    /**
     * A stop's or a place's pin was held, pulled onto another pin and let go there: a route from one to the other. Null
     * where a map has no routes between pins (the spot map): a pin held there is a plain long press.
     */
    onPinDrop: ((from: PinEnd, to: PinEnd) -> Unit)?,
    /** The Around ring's handle was dragged to this many metres from its pin. */
    onAroundRadius: (meters: Int, isFinal: Boolean) -> Unit,
)

/** What the map draws. */
@Immutable
data class MapLayersState(
    /** The open day's stops, numbered. */
    val stops: ImmutableList<MapMarker> = persistentListOf(),
    /**
     * Place pins in view, the most liked and best known first, and the places along a route: our places and
     * OpenStreetMap places, drawn under the stops as markers that keep their size on screen, the first ones on top.
     */
    val placePins: ImmutableList<PlacePin> = persistentListOf(),
    /** Below this camera zoom the place pins are small dots (server value); above it each grows where it has room ([grownPinIds]). */
    val pinDotBelowZoom: Float = 14f,
    /** Bubbles of liked places when zoomed out. */
    val placeClusters: ImmutableList<PlaceCluster> = persistentListOf(),
    /** The tapped place, drawn bigger on top. */
    val selectedPlace: MapPlace? = null,
    /** A real route, or the day's stops joined in order; null for none. */
    val line: MapLine? = null,
    val isMyLocationEnabled: Boolean = false,
    /** The ends of an A→B route shown or being set up, each its pin in a halo of the way of travelling's colour. */
    val routeEnds: ImmutableList<RouteEndMark> = persistentListOf(),
    /** The day's route shows: each stop stands in a soft halo of the route's colour; null for none. */
    val stopHalo: Color? = null,
    /** Around a pin shows (Tripinly Pro): its ring is drawn from the map view's own `aroundRing`. */
    val isAroundShown: Boolean = false,
    /**
     * The map searched by name: its results ([PlacePin.isSearchResult]) red and clear, everything else (stops, the line,
     * other pins) see-through at [SearchDimAlpha] until the search closes (Shahin, 2026-11-19). Around dims the same way.
     */
    val isSearchShown: Boolean = false,
    /** The stop whose card is open: clear while the rest is see-through, so the card never stands over a faded pin. */
    val selectedStopId: String? = null,
    /** While Around shows: its places and the stop or place it is around, clear while the rest dims (Shahin, 2026-11-21). */
    val aroundIds: ImmutableSet<String> = persistentSetOf(),
    /** From this camera zoom on every place pin is full, room or not (server value). */
    val pinGrowAllFromZoom: Float = 18f,
    /**
     * The stops the place pins make room for ([rememberGrownPins]): [stops], and right after another day opens also the
     * stops of the day the pins were still built for, until they are rebuilt for the open day. Last, so the Android map
     * view's destructuring of the first fields keeps its order.
     */
    val roomStops: ImmutableList<MapMarker> = stops,
)

/** How much of [stop] shows: clear while its card is open or Around is around it, else as everything that isn't a search result. */
internal fun MapLayersState.stopAlpha(stop: MapMarker): Float = if (stop.id == selectedStopId || stop.id in aroundIds) 1f else dimAlpha

/** Whether [this] pin stays clear while the map dims: a search result, or one of Around's ([aroundIds]). */
internal fun PlacePin.isClearWhileDimmed(aroundIds: Set<String>): Boolean = isSearchResult || place.id in aroundIds

/** How much of what isn't a search result or Around's shows: see-through while the map is searched by name or Around shows. */
internal val MapLayersState.dimAlpha: Float get() = if (isSearchShown || isAroundShown) SearchDimAlpha else 1f

/** Room kept free around the points of a fit, inside the content padding. */
internal val FitMargin = 48.dp

/** How long the camera takes to fly to a pin, a search result, the user's location or a fit. */
internal const val CAMERA_MOVE_MILLIS = 180

/**
 * Where a fit of [bounds] puts the camera in a view [width] by [height] that the map sees after its content padding,
 * worked out the way the map SDKs fit (a 256 dp world at zoom 0, Web Mercator, [FitMargin] inside). The screen fits
 * this way every time, so a new map starts already fitted and a fit can keep out of what floats over the map: with
 * [raise], the bounds sit that far above the middle of the padded map, for a [height] that is less than it.
 */
internal fun fittedCamera(bounds: GeoBounds, width: Dp, height: Dp, raise: Dp = 0.dp): Pair<Coordinates, Float> {
    fun mercatorY(latitude: Double) = ln(tan(PI / 4 + latitude * PI / 360))
    val north = mercatorY(bounds.north)
    val south = mercatorY(bounds.south)
    val spanX = (bounds.east - bounds.west) / 360
    val spanY = (north - south) / (2 * PI)
    val fitWidth = (width - FitMargin * 2).value.coerceAtLeast(1f)
    val fitHeight = (height - FitMargin * 2).value.coerceAtLeast(1f)
    val zoom = log2(min(fitWidth / (WORLD_DP * spanX), fitHeight / (WORLD_DP * spanY))).toFloat().coerceIn(MIN_ZOOM, MAX_ZOOM)
    val center = Coordinates(latitude = atan(sinh((north + south) / 2)) * 180 / PI, longitude = (bounds.west + bounds.east) / 2)
    // The camera's target is the middle of the padded map; moving it south by [raise] lifts the bounds by as much.
    return center.shiftedSouth(raise, zoom) to zoom
}

/** The point [by] south of this one on a map at [zoom] (north for a negative [by]), along Web Mercator as the SDKs draw. */
internal fun Coordinates.shiftedSouth(by: Dp, zoom: Float): Coordinates {
    // No shift is the point itself: the projection there and back would leave a rounding error in the last digits.
    if (by == 0.dp) return this
    val y = ln(tan(PI / 4 + latitude * PI / 360)) - by.value / (WORLD_DP * 2.0.pow(zoom.toDouble())) * 2 * PI
    return Coordinates(latitude = atan(sinh(y)) * 180 / PI, longitude = longitude)
}

/** The point [by] east of this one on a map at [zoom] (west for a negative [by]). */
internal fun Coordinates.shiftedEast(by: Dp, zoom: Float): Coordinates {
    val east = longitude + by.value / (WORLD_DP * 2.0.pow(zoom.toDouble())) * 360
    return Coordinates(latitude = latitude, longitude = (east + 540) % 360 - 180)
}

/** Within a point of [other] on a map at [zoom]: a camera here sent there has nowhere to go. */
internal fun Coordinates.isNear(other: Coordinates, zoom: Float): Boolean {
    val pointsPerDegree = WORLD_DP * 2.0.pow(zoom.toDouble()) / 360
    val dx = (other.longitude - longitude) * pointsPerDegree
    val dy = (other.latitude - latitude) * pointsPerDegree / cos(latitude * PI / 180)
    return dx * dx + dy * dy <= 1.0
}

/** How wide the whole world is at zoom 0. */
private const val WORLD_DP = 256.0
private const val MIN_ZOOM = 2f
private const val MAX_ZOOM = 21f

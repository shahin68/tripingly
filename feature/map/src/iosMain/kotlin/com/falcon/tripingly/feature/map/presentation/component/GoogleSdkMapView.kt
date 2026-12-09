package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.animation.core.Animatable
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.Icons
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import androidx.lifecycle.compose.LifecycleStartEffect
import com.falcon.tripingly.core.designsystem.component.AppIconIds
import com.falcon.tripingly.core.designsystem.component.LocalPlaceKinds
import com.falcon.tripingly.core.designsystem.component.appIcon
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCluster
import com.falcon.tripingly.core.model.place.PlaceKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import platform.UIKit.UIColor
import platform.UIKit.UIImage

/**
 * Google's map on iOS, driven like the Android one: place pins as markers that keep their size on
 * screen, stops as numbered markers, the tapped place as a bigger marker on top.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun GoogleSdkMapView(
    googleMaps: GoogleMapsSdk,
    modifier: Modifier,
    initialTarget: Coordinates,
    initialZoom: Float,
    cameraCommands: Flow<CameraCommand.Move>,
    contentPadding: PaddingValues,
    freePadding: PaddingValues,
    markers: List<MapMarker>,
    placePins: List<PlacePin>,
    pinDotBelowZoom: Float,
    placeClusters: List<PlaceCluster>,
    selectedPlace: MapPlace?,
    line: MapLine?,
    isMyLocationEnabled: Boolean,
    routeEnds: List<RouteEndMark>,
    stopHalo: Color?,
    /** How much shows of everything but the search results (see-through while the map is searched by name). */
    dimAlpha: Float,
    /** The stop whose card is open, clear while the rest is see-through. */
    selectedStopId: String?,
    /** While Around shows: its places and the stop or place it is around, clear while the rest is see-through. */
    aroundIds: Set<String>,
    onCameraMove: (Coordinates, Float, GeoBounds?) -> Unit,
    onCameraMoving: (GeoBounds, Float) -> Unit,
    onBearingChange: (Float) -> Unit,
    onMapTouch: () -> Unit,
    onUserMove: () -> Unit,
    onMapClick: (Coordinates) -> Unit,
    onPlacePinClick: (MapPlace) -> Unit,
    onClusterClick: (PlaceCluster) -> Unit,
    onMapLongClick: (Coordinates) -> Unit,
    onMarkerClick: (MapMarker) -> Unit,
    onPinDrop: (from: PinEnd, to: PinEnd) -> Unit,
    aroundRing: () -> AroundRing?,
    onAroundRadius: (meters: Int, isFinal: Boolean) -> Unit,
) {
    val currentMarkers by rememberUpdatedState(markers)
    val currentSelectedPlace by rememberUpdatedState(selectedPlace)
    val currentOnPinDrop by rememberUpdatedState(onPinDrop)
    val currentPlacePins by rememberUpdatedState(placePins)
    val currentPlaceClusters by rememberUpdatedState(placeClusters)
    val currentOnPlacePinClick by rememberUpdatedState(onPlacePinClick)
    val currentOnClusterClick by rememberUpdatedState(onClusterClick)
    val currentOnCameraMove by rememberUpdatedState(onCameraMove)
    val currentOnCameraMoving by rememberUpdatedState(onCameraMoving)
    val currentOnBearingChange by rememberUpdatedState(onBearingChange)
    val currentOnMapTouch by rememberUpdatedState(onMapTouch)
    val currentOnUserMove by rememberUpdatedState(onUserMove)
    val currentOnMapClick by rememberUpdatedState(onMapClick)
    val currentOnMapLongClick by rememberUpdatedState(onMapLongClick)
    val currentOnMarkerClick by rememberUpdatedState(onMarkerClick)

    // The SDK keeps its camera in the middle of its padding and moves the map whenever the padding changes, a frame
    // apart from any move that would undo it. So the map gets the same padding at the top and the bottom, and its
    // camera stays in the middle of the view's height; the target the screen means (the middle of what its padding
    // leaves free: above the cards) is that far from it. The sides get the screen's own padding (the panel in
    // landscape), which only changes on a rotation, so the camera is in the free middle sideways and the Google logo
    // sits beside the panel, not under it.
    val top = contentPadding.calculateTopPadding()
    val bottom = contentPadding.calculateBottomPadding()
    val left = contentPadding.calculateLeftPadding(LayoutDirection.Ltr)
    val right = contentPadding.calculateRightPadding(LayoutDirection.Ltr)
    val freeMiddle = DpOffset(x = 0.dp, y = (top - bottom) / 2)
    val currentFreeMiddle by rememberUpdatedState(freeMiddle)
    // Where the camera last rested, to report it again when the free middle moves.
    var rest by remember { mutableStateOf<Triple<Coordinates, Float, GeoBounds>?>(null) }
    // The map has rested once, so it has its size: a camera move flies from then on.
    var isMapReady by remember { mutableStateOf(false) }
    // The camera's zoom as it moves, read only to tell when the pins turn into dots and back.
    var liveZoom by remember { mutableStateOf(initialZoom) }
    // Which way the map is turned now: the free middle's offset turns with it, and moves keep it (as on Android).
    var liveBearing by remember { mutableFloatStateOf(0f) }
    // Pins grow from their dots where they have room, the best first (rank and room, see grownPinIds). Read at quarter
    // zoom steps, so the camera's moves don't recompose this.
    val zoomStep by remember { derivedStateOf { roomZoomStep(liveZoom) } }
    val grown = rememberGrownPins(placePins, markers, selectedPlace, zoomStep, pinDotBelowZoom)
    val currentGrown by rememberUpdatedState(grown)
    // The place whose card just closed shrinks back into its pin (rememberLeavingPin).
    val leaving = rememberLeavingPin(selectedPlace, placePins, grown)
    val currentLeaving by rememberUpdatedState(leaving)
    // Counts the camera's moves, read where something on top of the map has to follow it.
    var cameraFrame by remember { mutableStateOf(0) }
    // A pin held to pull a route from it (see PinHoldLayer), started by the map's long press on a pin.
    val holder = remember { PinHolder() }
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    // The map works in points, the layer on top in px.
    lateinit var map: GoogleMap
    fun project(point: Coordinates): Offset =
        map.screenPoint(point.latitude, point.longitude).let { Offset(it.x.toFloat() * density.density, it.y.toFloat() * density.density) }
    fun shownPins(): List<ShownPin> = MapLayersState(
        stops = currentMarkers.toImmutableList(),
        placePins = currentPlacePins.toImmutableList(),
        selectedPlace = currentSelectedPlace,
    ).shownPins(currentGrown, density, ::project)
    fun reportRest() {
        val (center, zoom, bounds) = rest ?: return
        currentOnCameraMove(center.shiftedBy(currentFreeMiddle, zoom, liveBearing), zoom, bounds)
    }
    map = remember(googleMaps) {
        googleMaps.createMap(
            IOS_MAP_ID,
            object : GoogleMapListener {
                override fun onCameraIdle(
                    latitude: Double,
                    longitude: Double,
                    zoom: Float,
                    south: Double,
                    west: Double,
                    north: Double,
                    east: Double,
                ) {
                    val bounds = GeoBounds(south, west, north, east)
                    isMapReady = true
                    rest = Triple(Coordinates(latitude, longitude), zoom, bounds)
                    // Not while a held pin moves the camera: once it's let go.
                    if (holder.hold == null) reportRest()
                }

                override fun onBearingChange(bearing: Double) {
                    liveBearing = bearing.toFloat()
                    currentOnBearingChange(liveBearing)
                }

                override fun onGestureStart() {
                    currentOnMapTouch()
                    currentOnUserMove()
                }

                override fun onCameraChange(zoom: Float, south: Double, west: Double, north: Double, east: Double) {
                    liveZoom = zoom
                    cameraFrame++
                    // The map pans itself while a pin is pulled: the handle may be near another pin now.
                    if (holder.hold != null) holder.retarget(shownPins(), density)
                    currentOnCameraMoving(GeoBounds(south, west, north, east), zoom)
                }

                override fun onTap(latitude: Double, longitude: Double) {
                    currentOnMapTouch()
                    currentOnMapClick(Coordinates(latitude, longitude))
                }

                override fun onLongPress(latitude: Double, longitude: Double, x: Double, y: Double): Boolean {
                    currentOnMapTouch()
                    val touch = Offset(x.toFloat() * density.density, y.toFloat() * density.density)
                    // On a pin: it's held to pull a route from it, no pin dropped.
                    val pin = shownPins().shownAt(touch)
                    if (pin != null) {
                        holder.start(pin, touch)
                        return true
                    }
                    currentOnMapLongClick(Coordinates(latitude, longitude))
                    return false
                }

                override fun onPinTap(x: Double, y: Double): Boolean {
                    val pin = shownPins().pinAt(Offset(x.toFloat() * density.density, y.toFloat() * density.density)) ?: return false
                    currentOnMapTouch()
                    haptics.tick()
                    when (pin) {
                        is PinEnd.Stop -> currentOnMarkerClick(pin.stop)
                        // A tap on a place's pin always opens its card, the open one's too: the finger going down closed it (Shahin, 2026-11-10).
                        is PinEnd.Place -> currentOnPlacePinClick(pin.place)
                    }
                    return true
                }

                override fun onPinHoldMove(x: Double, y: Double) {
                    holder.move(Offset(x.toFloat() * density.density, y.toFloat() * density.density), shownPins(), density)
                }

                override fun onPinHoldEnd() {
                    holder.end()?.let { (from, to) -> currentOnPinDrop(from, to) }
                    reportRest()
                }

                override fun onMarkerTap(key: String) {
                    // Read before the touch closes it.
                    val selected = currentSelectedPlace
                    currentOnMapTouch()
                    haptics.tick()
                    when {
                        // The open place's own pin, drawn bigger on top: a tap on it opens its card again, as on any pin.
                        // A second tap within the double-tap time comes this way, not as the quick tap (Shahin, 2026-11-11).
                        key == SELECTED_PLACE_KEY -> selected?.let(currentOnPlacePinClick)
                        // The closed place while it shrinks: opens its card again, growing it from where it is.
                        key == LEAVING_PLACE_KEY -> currentLeaving?.place?.let(currentOnPlacePinClick)
                        key.startsWith(PLACE_KEY) ->
                            currentPlacePins.find { PLACE_KEY + it.place.id == key }?.let { currentOnPlacePinClick(it.place) }
                        key.startsWith(CLUSTER_KEY) ->
                            currentPlaceClusters.find { it.key() == key }?.let(currentOnClusterClick)
                        else -> currentMarkers.find { it.id == key }?.let(currentOnMarkerClick)
                    }
                }
            },
        )
    }

    /** Keeps the map turned as it is, unless [bearing] says otherwise (a fit turns it north up). */
    fun moveCamera(target: Coordinates, zoom: Float, animated: Boolean, bearing: Float = liveBearing) {
        val center = target.shiftedBy(DpOffset(-currentFreeMiddle.x, -currentFreeMiddle.y), zoom, bearing)
        val isThere = bearing == liveBearing && rest?.let { (shown, shownZoom) -> abs(shownZoom - zoom) < 0.01f && shown.isNear(center, zoom) } == true
        map.moveCamera(center.latitude, center.longitude, zoom, bearing.toDouble(), animated)
        // Already there: the map doesn't move, so it says it rests now (a card waiting for the camera opens).
        if (animated && isThere) reportRest()
    }
    LaunchedEffect(map) { moveCamera(initialTarget, initialZoom, animated = false) }
    // Frees the map once it leaves the screen for good (see GoogleMap.dispose).
    DisposableEffect(map) { onDispose { map.dispose() } }
    LaunchedEffect(cameraCommands) {
        cameraCommands.collect { command ->
            when (command) {
                // Until the map has rested once, it starts there instead of flying there.
                is CameraCommand.MoveTo ->
                    moveCamera(command.target, command.zoom, animated = isMapReady, bearing = if (command.upright) 0f else liveBearing)
                CameraCommand.NorthUp -> map.turnNorthUp()
            }
        }
    }

    LaunchedEffect(isMyLocationEnabled) { map.setMyLocationEnabled(isMyLocationEnabled) }
    // As much at the top as at the bottom, so the camera stays in the middle: what the logo needs to sit above the cards.
    // Not the top's: in landscape it's most of the height (a tapped pin goes low), which would leave the map no middle.
    val padding = bottom.value.toDouble()
    LaunchedEffect(padding, left, right) { map.setPadding(padding, left.value.toDouble(), padding, right.value.toDouble()) }
    // The middle of what's free moved. A rotation moves the sides (the panel takes or gives back the left half): like
    // Android's map with its padding, what was in the middle of what's free goes back there. Otherwise the map stays
    // put and the view model learns where the target now is.
    var shown by remember { mutableStateOf(Triple(freeMiddle, left, right)) }
    LaunchedEffect(freeMiddle, left, right) {
        val (before, leftBefore, rightBefore) = shown
        shown = Triple(freeMiddle, left, right)
        val (center, zoom, bounds) = rest ?: return@LaunchedEffect
        if (left != leftBefore || right != rightBefore) {
            moveCamera(center.shiftedBy(before, zoom, liveBearing), zoom, animated = false)
        } else {
            currentOnCameraMove(center.shiftedBy(freeMiddle, zoom, liveBearing), zoom, bounds)
        }
    }

    // Every pin look is drawn once and shared by every pin that looks the same.
    // One painter per icon in the app's table; a kind's icon ID comes with the server's kinds, Spot when unknown.
    val kinds = LocalPlaceKinds.current
    val iconPainters = AppIconIds.associateWith { rememberVectorPainter(appIcon(it)) }
    val flame = rememberVectorPainter(Icons.Filled.LocalFireDepartment)
    val placeColor = MaterialTheme.extendedColors.place
    val onPlaceColor = MaterialTheme.colorScheme.onSecondary
    val hotSpotColor = MaterialTheme.extendedColors.place
    val stopColor = MaterialTheme.extendedColors.stop
    val onStopColor = MaterialTheme.extendedColors.onStop
    val onHotSpotColor = MaterialTheme.colorScheme.onTertiary
    val layoutDirection = LocalLayoutDirection.current

    // The line under every pin, with its arrows, as on Android.
    val themedLine = line?.themed()
    // See-through while the map is searched by name; that alone doesn't run the streak again.
    val shownLine = themedLine?.withAlpha(dimAlpha)
    val sweptLine = remember { arrayOfNulls<MapLine>(1) }
    LaunchedEffect(shownLine) {
        val themedLine = shownLine
        if (themedLine == null || themedLine.points.size < 2) {
            map.setLine(emptyList(), stopColor.toUIColor(), 0.0, emptyList(), null, null)
            map.setLineParts(emptyList(), 0.0)
            map.setLineSweep(emptyList(), MapLineSweepColor.toUIColor(), 0.0)
            return@LaunchedEffect
        }
        val points = themedLine.points.map { GoogleMapPoint(it.latitude, it.longitude) }
        val width = themedLine.style.width.value.toDouble()
        // Public transport: its rides and walks instead of one line.
        map.setLineParts(themedLine.parts.map { part -> GoogleMapLinePart(part.points.map { GoogleMapPoint(it.latitude, it.longitude) }, part.color.toUIColor(), part.isDotted) }, width)
        map.setLine(
            points = points.takeIf { themedLine.parts.isEmpty() }.orEmpty(),
            color = themedLine.style.color.toUIColor(),
            width = width,
            arrows = themedLine.arrows.map { GoogleMapArrow(it.position.latitude, it.position.longitude, it.bearing.toDouble()) },
            arrowIcon = drawPathArrow(density, layoutDirection, themedLine.style.color).toUIImage(density.density),
            capIcon = drawLineCap(density, layoutDirection, themedLine.style).toUIImage(density.density),
        )
        // Once, like a progress bar; then nothing moves.
        val sweepColor = MapLineSweepColor.toUIColor()
        val isNewLine = sweptLine[0] != line
        sweptLine[0] = line
        if (!isNewLine) {
            map.setLineSweep(emptyList(), sweepColor, width)
            return@LaunchedEffect
        }
        Animatable(0f).animateTo(1f, tween(MAP_LINE_SWEEP_MILLIS, easing = LinearEasing)) {
            map.setLineSweep(sweepOf(points, value), sweepColor, width)
        }
        map.setLineSweep(emptyList(), sweepColor, width)
    }
    val textMeasurer = rememberTextMeasurer()
    val pinPhotos = rememberPinPhotos(placePins)
    val brandLogos = rememberBrandLogos(placePins)
    val mineEdge = minePinEdge
    // Each look's image with its anchor, the point's tip ([PinImage]).
    val pinIcons = remember(placeColor, hotSpotColor, mineEdge, density) { mutableMapOf<PlacePinLook, MarkerImage>() }
    fun pinImage(look: PlacePinLook): PinImage {
        val fill = when {
            look.isSearchResult -> SearchResultPinColor
            look.isAlongTheWay -> AlongTheWayPinColor
            look.isTripinly -> hotSpotColor
            else -> placeColor
        }
        val photo = look.photoId?.let { pinPhotos[it] }
        val logo = look.logoUrl?.let { brandLogos[it] }
        // One when, so the mine look below reaches every kind of pin, dots included: a .let after an if/else-if
        // chain only reached its last if (Shahin, 2026-12-08).
        val bitmap = when {
            look.isDot -> drawPlaceDot(look.size, fill, density, layoutDirection)
            logo != null -> drawPlaceLogoPin(logo, look.size, density, layoutDirection)
            photo != null -> drawPlacePhotoPin(photo, look.size, density, layoutDirection)
            else -> drawPlacePin(
                icon = iconPainters[kinds.of(look.category).icon] ?: iconPainters.getValue(PlaceKind.SPOT_ICON),
                size = look.size,
                fill = fill,
                iconColor = when {
                    look.isSearchResult || look.isAlongTheWay -> Color.White
                    look.isTripinly -> onHotSpotColor
                    else -> onPlaceColor
                },
                density = density,
                layoutDirection = layoutDirection,
            )
        }
        return look.finish(bitmap, mineEdge, flame, density, layoutDirection)
    }
    fun PinImage.icon() = MarkerImage(bitmap.toUIImage(density.density), anchorY)
    fun pinIcon(look: PlacePinLook) = pinIcons.getOrPutBounded(look, MAX_PIN_ICONS) { pinImage(look).icon() }
    // A photo pin that couldn't load its photo shows its icon.
    fun photoId(place: MapPlace, photo: Boolean) = place.coverImageId?.takeIf { photo && pinPhotos[it] != null }
    val clusterIcons = remember(hotSpotColor, density) { mutableMapOf<Int, UIImage>() }
    // The tapped place, bigger and on top.
    fun placeLook(place: MapPlace) = PlacePinLook(
        place.category,
        place.isTripinly,
        SelectedPinSize,
        photoId(place, placePins.any { it.photo && it.place.id == place.id }),
        isAlongTheWay = placePins.any { it.isAlongTheWay && it.place.id == place.id },
        isSearchResult = placePins.any { it.isSearchResult && it.place.id == place.id },
        logoUrl = place.shownLogo(brandLogos),
        isNew = place.isNew,
        isMine = place.isMine,
    )
    val selectedLook = selectedPlace?.let(::placeLook)
    // It grows once out of the pin as it is on screen (rememberPinBounce): only its icon changes, frame by frame.
    val bounceStartSize = remember(selectedPlace?.id) {
        selectedPlace?.let { place -> leaving?.takeIf { it.place.id == place.id }?.size ?: placePins.tappedPinSize(place.id, grown) }
    }
    val bounceFrame by rememberPinBounce(selectedPlace?.id, bounceStartSize)
    val bounceFrames = remember(selectedPlace?.id) {
        if (bounceFrame == null || bounceStartSize == null || selectedLook == null) emptyList()
        else bounceScales(bounceStartSize).map { pinImage(selectedLook).scaledBy(it).icon() }
    }
    fun selectedIcon(look: PlacePinLook) = bounceFrames.getOrNull(bounceFrame ?: -1) ?: pinIcon(look)
    val leavingFrames = remember(leaving?.place?.id, leaving?.endSize) {
        leaving?.let { gone -> shrinkScales(gone.endSize).map { pinImage(placeLook(gone.place)).scaledBy(it).icon() } }.orEmpty()
    }

    // A stop's pin is drawn once per number and color.
    // By number, cover photo (once its thumbnail has loaded), "new" dot and my own look.
    val stopIcons = remember(density, stopColor, stopHalo, mineEdge) { mutableMapOf<StopIconKey, MarkerImage>() }
    val coverThumbs = rememberCoverThumbs(markers)
    val stopTitles = markers.map { it.title.asString() }
    // The route ends' halos, one per pin size and way of travelling's colour.
    val halos = remember(density) { mutableMapOf<Pair<Dp, Color>, UIImage>() }
    // Public transport: the rides' badges and their rings, one icon per look.
    val lineMarks = themedLine?.marks.orEmpty()
    val markIcons = remember(density) { mutableMapOf<LineMark, UIImage>() }
    LaunchedEffect(markers, stopTitles, coverThumbs, pinPhotos, brandLogos, selectedPlace, placePins, placeClusters, pinIcons, clusterIcons, grown, routeEnds, lineMarks, stopIcons, dimAlpha, selectedStopId, aroundIds, leaving?.place?.id) {
        val stops = markers.mapIndexed { index, marker ->
            val icon = marker.coverPhotoId?.let { coverThumbs[it] }.let { cover ->
                stopIcons.getOrPut(StopIconKey(marker.orderNumber, marker.coverPhotoId.takeIf { cover != null }, marker.isNew, marker.isMine)) {
                    val edge = mineEdge.takeIf { marker.isMine }
                    if (cover == null) {
                        drawTripPin(marker.orderNumber, marker.isNew, stopColor, onStopColor, stopHalo, edge, density.density, density.fontScale)
                    } else {
                        drawCoverPin(marker.orderNumber, cover, marker.isNew, stopColor, onStopColor, stopHalo, edge, density.density, density.fontScale)
                    }
                }
            }
            GoogleMapMarker(
                key = marker.id,
                latitude = marker.position.latitude,
                longitude = marker.position.longitude,
                title = stopTitles[index],
                icon = icon.image,
                // The point's tip on the stop.
                anchorX = 0.5,
                anchorY = icon.anchorY.toDouble(),
                // Above the places.
                zIndex = 1,
                // The stop's card shows instead.
                showsInfoWindow = false,
                fadesIn = false,
                opacity = if (marker.id == selectedStopId || marker.id in aroundIds) 1f else dimAlpha,
            )
        }
        // The first pins (the most liked, then the best known) on top. A photo pin waits for its photo. The tapped
        // place's pin stays as it is and a bigger copy is drawn over it below, as on Android. Without room (see grown
        // above), zoomed out below pinDotBelowZoom, or while a route shows ([PlacePin.isDot]), a pin is its dot; the map
        // fades a pin into its new look.
        val pins = placePins.mapNotNull { pin ->
            if (!pin.isReady(pinPhotos, brandLogos)) return@mapNotNull null
            val icon = pinIcon(
                if (pin.isDotIn(grown)) pin.dotLook() else PlacePinLook(pin.place.category, pin.place.isTripinly, pin.size, photoId(pin.place, pin.photo), pin.isAlongTheWay, isSearchResult = pin.isSearchResult, logoUrl = pin.place.shownLogo(brandLogos), isNew = pin.place.isNew, isMine = pin.place.isMine),
            )
            GoogleMapMarker(
                key = PLACE_KEY + pin.place.id,
                latitude = pin.place.location.lat,
                longitude = pin.place.location.lng,
                title = pin.place.name,
                icon = icon.image,
                // The point's tip on the place.
                anchorX = 0.5,
                anchorY = icon.anchorY.toDouble(),
                // A route's end and the places tapped while routing on top of the other places.
                // The places searched for over everything but the tapped place, so nothing covers a result.
                zIndex = when {
                    pin.isSearchResult -> SEARCH_RESULT_Z
                    pin.isKept -> KEPT_PIN_Z
                    // The place's own order, not its place in the list: an answer that re-sorts the list changes no pin's
                    // zIndex, and iOS redraws a marker whose zIndex changes (Shahin, 2026-11-22: pins blinked).
                    else -> pin.place.stackZ()
                },
                showsInfoWindow = false,
                // Places along the way show at once with their route (Shahin, 2026-11-10).
                fadesIn = !pin.isAlongTheWay,
                // While the map is searched by name or Around shows, only the results and Around's places stay clear; a dot
                // is see-through while a route shows.
                opacity = (if (pin.isClearWhileDimmed(aroundIds)) 1f else dimAlpha) * (if (pin.isDotIn(grown)) pin.dotAlpha else 1f),
            )
        }
        val clusters = placeClusters.map { cluster ->
            GoogleMapMarker(
                key = cluster.key(),
                latitude = cluster.location.lat,
                longitude = cluster.location.lng,
                title = cluster.count.toString(),
                icon = clusterIcons.getOrPut(cluster.count) {
                    drawClusterPin(cluster.count, hotSpotColor, onHotSpotColor, textMeasurer, density, layoutDirection).toUIImage(density.density)
                },
                anchorX = 0.5,
                anchorY = 0.5,
                zIndex = 0,
                showsInfoWindow = false,
                fadesIn = true,
                opacity = dimAlpha,
            )
        }
        // The tapped place, bigger and on top. No info window and no camera move of the map's own: the
        // card and the camera are ours.
        val place = selectedPlace?.let {
            val icon = selectedIcon(selectedLook ?: return@let null)
            GoogleMapMarker(
                key = SELECTED_PLACE_KEY,
                latitude = it.location.lat,
                longitude = it.location.lng,
                title = it.name,
                icon = icon.image,
                anchorX = 0.5,
                anchorY = icon.anchorY.toDouble(),
                // Over everything, the places searched for too.
                zIndex = 3,
                showsInfoWindow = false,
                fadesIn = false,
            )
        }
        // The closed place while it shrinks, under the tapped one.
        val gone = leaving?.let { left ->
            val icon = leavingFrames.getOrNull(left.frame) ?: return@let null
            GoogleMapMarker(
                key = LEAVING_PLACE_KEY,
                latitude = left.place.location.lat,
                longitude = left.place.location.lng,
                title = left.place.name,
                icon = icon.image,
                anchorX = 0.5,
                anchorY = icon.anchorY.toDouble(),
                zIndex = 3,
                showsInfoWindow = false,
                fadesIn = false,
            )
        }
        // The route's ends: a halo under each end's pin, in the route's colour.
        val ends = routeEnds.mapIndexed { index, end ->
            GoogleMapMarker(
                key = ROUTE_END_KEY + index,
                latitude = end.position.lat,
                longitude = end.position.lng,
                title = "",
                icon = halos.getOrPut(end.pinSize to end.color) { drawRouteEndHalo(end.pinSize, end.color, density, layoutDirection).toUIImage(density.density) },
                // Round the circle of the end's pin, above the point's tip.
                anchorX = 0.5,
                anchorY = density.routeEndAnchorY(end.pinSize).toDouble(),
                zIndex = ROUTE_END_Z,
                showsInfoWindow = false,
                fadesIn = false,
                opacity = dimAlpha,
            )
        }
        // Rings first, so the badges come later and draw over them at the same zIndex.
        val marks = lineMarks.sortedBy { it is LineMark.Badge }.mapIndexed { index, mark ->
            val look = when (mark) {
                is LineMark.Ring -> mark.copy(position = Coordinates(0.0, 0.0))
                is LineMark.Badge -> mark.copy(position = Coordinates(0.0, 0.0))
            }
            val icon = markIcons.getOrPut(look) {
                when (mark) {
                    is LineMark.Ring -> drawLineRing(mark.color, density, layoutDirection)
                    is LineMark.Badge -> drawLineBadge(mark.name, mark.color, mark.textColor, textMeasurer, density, layoutDirection)
                }.toUIImage(density.density)
            }
            GoogleMapMarker(
                key = LINE_MARK_KEY + index,
                latitude = mark.position.latitude,
                longitude = mark.position.longitude,
                title = "",
                icon = icon,
                anchorX = 0.5,
                anchorY = 0.5,
                // Over the line, under the stops.
                zIndex = 0,
                showsInfoWindow = false,
                fadesIn = false,
                opacity = dimAlpha,
            )
        }
        map.setMarkers(marks + pins + clusters + stops + listOfNotNull(gone, place) + ends)
    }
    // The shrink's next frame on the closing pin alone.
    LaunchedEffect(leaving?.frame) {
        val left = leaving ?: return@LaunchedEffect
        val icon = leavingFrames.getOrNull(left.frame) ?: return@LaunchedEffect
        map.setMarkerIcon(LEAVING_PLACE_KEY, icon.image, icon.anchorY.toDouble())
    }
    // The bounce's next frame on the tapped pin alone, after the markers above (set with the frame shown then).
    LaunchedEffect(bounceFrame) {
        if (bounceFrames.isEmpty() || selectedLook == null) return@LaunchedEffect
        val icon = selectedIcon(selectedLook)
        map.setMarkerIcon(SELECTED_PLACE_KEY, icon.image, icon.anchorY.toDouble())
    }

    // Stopped (another screen covers the map, or the app is in the background): the map draws nothing.
    LifecycleStartEffect(map) {
        map.view.hidden = false
        onStopOrDispose { map.view.hidden = true }
    }
    var viewSize by remember { mutableStateOf(Size.Zero) }
    Box(modifier.fillMaxSize().onSizeChanged { viewSize = Size(it.width.toFloat(), it.height.toFloat()) }) {
        UIKitView(
            factory = { map.view },
            modifier = Modifier.fillMaxSize(),
            // The map takes every touch at once, without waiting to see whether Compose scrolls.
            properties = UIKitInteropProperties(interactionMode = UIKitInteropInteractionMode.NonCooperative),
        )
        AroundRingLayer(
            ring = aroundRing,
            project = { point ->
                // Read, so the ring follows the camera.
                cameraFrame
                project(point)
            },
            onRadius = onAroundRadius,
        )
        PinHoldLayer(
            holder = holder,
            freeArea = freeArea(viewSize, freePadding, density, LocalLayoutDirection.current),
            project = { point ->
                // Read, so the line follows the camera.
                cameraFrame
                project(point)
            },
            pins = ::shownPins,
            // The map moves itself on its own display frames at this speed: stepping it from Compose's frames jitters.
            onPan = { velocity, _ -> map.setPanVelocity(velocity.x.toDouble() / density.density, velocity.y.toDouble() / density.density) },
        )
    }
}

private fun PlaceCluster.key() = "$CLUSTER_KEY${location.lat},${location.lng}"

// Marker keys that aren't stop ids: stop ids are UUIDs.
private const val SELECTED_PLACE_KEY = "selected-place"
private const val LEAVING_PLACE_KEY = "leaving-place"
private const val ROUTE_END_KEY = "route-end:"
private const val LINE_MARK_KEY = "line-mark:"

/**
 * A place's own stacking order, the same in every answer: liked places first, then the most liked, then the best known.
 * Always under 0, so under the clusters, stops and route ends.
 */
private fun MapPlace.stackZ(): Int =
    (if (isTripinly) 100_000 else 0) + hotCount.coerceIn(0, 999) * 100 + prominence.coerceIn(0, 99) - 200_000

/** A route end's halo: under its own pin (kept places and stops at 1), over the other places. */
private const val ROUTE_END_Z = 0

/** A route's ends and the places kept while routing: over the other places (and the flag), with the stops. */
private const val KEPT_PIN_Z = 1

/** The places the map was searched for: over the stops (1), under the tapped place (3). */
private const val SEARCH_RESULT_Z = 2
private const val PLACE_KEY = "place:"
private const val CLUSTER_KEY = "cluster:"

private fun Color.toUIColor(): UIColor = UIColor.colorWithRed(red.toDouble(), green.toDouble(), blue.toDouble(), alpha.toDouble())

/**
 * The point [offset] from this one on a map at [zoom] turned by [bearing] (degrees clockwise from north): right and down
 * on the screen for positive x and y.
 */
private fun Coordinates.shiftedBy(offset: DpOffset, zoom: Float, bearing: Float = 0f): Coordinates {
    val turn = bearing * PI.toFloat() / 180f
    val east = offset.x * cos(turn) - offset.y * sin(turn)
    val south = offset.x * sin(turn) + offset.y * cos(turn)
    return shiftedEast(east, zoom).shiftedSouth(south, zoom)
}

/** A stop's pin image is drawn once per number, cover photo, "new" dot and my own look. */
private data class StopIconKey(val orderNumber: Int, val coverPhotoId: String?, val isNew: Boolean, val isMine: Boolean)

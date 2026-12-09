package com.falcon.tripingly.feature.map.presentation.component

import android.graphics.Point
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.Icons
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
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
import com.google.android.gms.maps.CameraUpdate
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dot
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker as GmsMarker
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

@Composable
actual fun GoogleMapView(
    modifier: Modifier,
    initialTarget: Coordinates,
    initialZoom: Float,
    cameraCommands: Flow<CameraCommand.Move>,
    contentPadding: PaddingValues,
    freePadding: PaddingValues,
    layers: MapLayersState,
    aroundRing: () -> AroundRing?,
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
    onAroundRadius: (meters: Int, isFinal: Boolean) -> Unit,
) {
    val (markers, placePins, pinDotBelowZoom, placeClusters, selectedPlace, line, isMyLocationEnabled) = layers
    // Everything but the search results see-through while the map is searched by name.
    val dimAlpha = layers.dimAlpha
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(initialTarget.latitude, initialTarget.longitude), initialZoom)
    }

    // The area the whole view shows. The map's visible region leaves out its padding (see contentPadding).
    var mapSize by remember { mutableStateOf(IntSize.Zero) }
    fun viewBounds(): GeoBounds? {
        val projection = cameraPositionState.projection ?: return null
        if (mapSize == IntSize.Zero) return null
        val corners = listOf(Point(0, 0), Point(mapSize.width, 0), Point(0, mapSize.height), Point(mapSize.width, mapSize.height))
            .map(projection::fromScreenLocation)
        return GeoBounds(
            south = corners.minOf { it.latitude },
            west = corners.minOf { it.longitude },
            north = corners.maxOf { it.latitude },
            east = corners.maxOf { it.longitude },
        )
    }

    // Pins grow from their dots where they have room, the best first (rank and room, see grownPinIds). Read at quarter
    // zoom steps, so the map's moves don't recompose this.
    val zoomStep by remember { derivedStateOf { roomZoomStep(cameraPositionState.position.zoom) } }
    val grown = rememberGrownPins(placePins, markers, selectedPlace, zoomStep, pinDotBelowZoom)
    val currentGrown by rememberUpdatedState(grown)

    // Where the last touch began on the map, to tell which of two overlapping pins the finger was aimed at.
    var lastTouch by remember { mutableStateOf<Offset?>(null) }
    // The second tap of a double tap (double tap and drag zooms) is no tap or long press of its own.
    var isDoubleTap by remember { mutableStateOf(false) }

    // A pin held to pull a route from it (see PinHoldLayer). The map's own long press starts it when the finger is on a
    // pin, instead of dropping a named pin; the map doesn't move under the finger while it's held.
    val holder = remember { PinHolder() }
    val isHolding = holder.hold != null
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    val currentLayers by rememberUpdatedState(layers)
    val currentOnPinDrop by rememberUpdatedState(onPinDrop)
    val currentOnMarkerClick by rememberUpdatedState(onMarkerClick)
    val currentOnPlacePinClick by rememberUpdatedState(onPlacePinClick)
    // This touch was a tap on a pin, handled as the finger lifted: the map's own click, which comes a moment later
    // (it waits to see whether a second tap follows), does nothing.
    var isTapHandled by remember { mutableStateOf(false) }
    fun project(point: Coordinates): Offset? =
        cameraPositionState.projection?.toScreenLocation(LatLng(point.latitude, point.longitude))?.let { Offset(it.x.toFloat(), it.y.toFloat()) }
    fun shownPins(): List<ShownPin> = currentLayers.shownPins(currentGrown, density, ::project)
    /** A tap on a pin at [touch]: a tick and the pin opens at once. False when no pin is there. */
    fun tapPin(touch: Offset): Boolean {
        val pin = shownPins().pinAt(touch) ?: return false
        haptics.tick()
        when (pin) {
            is PinEnd.Stop -> currentOnMarkerClick(pin.stop)
            // A tap on a place's pin always opens its card, the open one's too: the finger going down closed it (Shahin, 2026-11-10).
            is PinEnd.Place -> currentOnPlacePinClick(pin.place)
        }
        return true
    }

    // A camera animation started before the map has loaded doesn't run (on a fresh start the trip's stops arrive
    // first), so until then the camera jumps instead.
    var isMapLoaded by remember { mutableStateOf(false) }

    fun reportCamera() {
        val position = cameraPositionState.position
        onCameraMove(
            Coordinates(position.target.latitude, position.target.longitude),
            position.zoom,
            viewBounds(),
        )
    }

    // Sync camera position back to ViewModel when it stops moving
    // Every frame while the camera moves (a finger, a flight, a held pin pulling it), so places load on the way.
    val currentOnCameraMoving by rememberUpdatedState(onCameraMoving)
    LaunchedEffect(cameraPositionState) {
        snapshotFlow { cameraPositionState.position }.collect { position ->
            if (cameraPositionState.isMoving || holder.hold != null) viewBounds()?.let { currentOnCameraMoving(it, position.zoom) }
        }
    }

    val currentOnBearingChange by rememberUpdatedState(onBearingChange)
    LaunchedEffect(cameraPositionState) {
        snapshotFlow { cameraPositionState.position.bearing }.collect { currentOnBearingChange(it) }
    }

    // A finger moving the map, not a flight the screen asked for nor a held pin pulling it.
    val currentOnUserMove by rememberUpdatedState(onUserMove)
    LaunchedEffect(cameraPositionState.isMoving) {
        if (cameraPositionState.isMoving && cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE) currentOnUserMove()
    }

    // Not while a held pin moves the camera: once it's let go.
    LaunchedEffect(cameraPositionState.isMoving, isHolding) {
        if (!cameraPositionState.isMoving && !isHolding) reportCamera()
    }

    val uiSettings = remember(isHolding) {
        MapUiSettings(
            zoomControlsEnabled = false,
            myLocationButtonEnabled = false,
            // Our own compass sits with the map buttons (MapCompass).
            compassEnabled = false,
            mapToolbarEnabled = false,
            // While a pin is held the finger pulls its line; only the hold moves the camera.
            scrollGesturesEnabled = !isHolding,
            zoomGesturesEnabled = !isHolding,
            rotationGesturesEnabled = !isHolding,
            tiltGesturesEnabled = !isHolding,
        )
    }

    val mapProperties = remember(isMyLocationEnabled) { MapProperties(isMyLocationEnabled = isMyLocationEnabled) }

    suspend fun runCamera(update: CameraUpdate) {
        // Before the map has loaded, the camera starts there instead of flying.
        if (!isMapLoaded) {
            cameraPositionState.move(update)
        } else {
            try {
                val before = cameraPositionState.position
                cameraPositionState.animate(update, durationMs = CAMERA_MOVE_MILLIS)
                // Already there: the map didn't move, so it says it rests now (a card waiting for the camera opens).
                if (cameraPositionState.position == before) reportCamera()
            } catch (e: CancellationException) {
                // A finger stopped the flight; the next move still runs.
                currentCoroutineContext().ensureActive()
            }
        }
    }

    LaunchedEffect(cameraCommands) {
        cameraCommands.collect { command ->
            val position = cameraPositionState.position
            runCamera(
                when (command) {
                    is CameraCommand.MoveTo -> {
                        val target = LatLng(command.target.latitude, command.target.longitude)
                        if (command.upright) CameraUpdateFactory.newCameraPosition(CameraPosition(target, command.zoom, position.tilt, 0f))
                        else CameraUpdateFactory.newLatLngZoom(target, command.zoom)
                    }
                    CameraCommand.NorthUp -> CameraUpdateFactory.newCameraPosition(CameraPosition(position.target, position.zoom, position.tilt, 0f))
                },
            )
        }
    }

    Box(modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { mapSize = it }
                .pointerInput(Unit) {
                    var lastDownMillis = Long.MIN_VALUE / 2
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        lastTouch = down.position
                        isDoubleTap = down.uptimeMillis - lastDownMillis < DOUBLE_TAP_MILLIS
                        lastDownMillis = down.uptimeMillis
                        isTapHandled = false
                        var isTap = true
                        // Follows the finger to the end of the gesture, for a pin it may hold.
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) isTap = false
                            if (!change.pressed) {
                                // A quick tap on a pin opens it as the finger lifts; a long press isn't a tap.
                                val isQuick = change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                                if (isTap && isQuick && !isDoubleTap && holder.hold == null) isTapHandled = tapPin(change.position)
                                break
                            }
                            lastTouch = change.position
                            if (holder.hold != null) holder.move(change.position, shownPins(), density)
                        }
                        holder.end()?.let { (from, to) -> currentOnPinDrop(from, to) }
                    }
                },
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = uiSettings,
            contentPadding = contentPadding,
            // Dark map in dark mode, so the light status bar icons stay readable.
            // The style lives with the Map ID in Google Cloud Console: light or dark with the phone's theme.
            googleMapOptionsFactory = { GoogleMapOptions().mapId(ANDROID_MAP_ID) },
            mapColorScheme = ComposeMapColorScheme.FOLLOW_SYSTEM,
            onMapClick = { latLng ->
                if (!isDoubleTap && !isTapHandled) onMapClick(Coordinates(latitude = latLng.latitude, longitude = latLng.longitude))
            },
            onMapLongClick = { latLng ->
                val touch = lastTouch
                val pin = touch?.let { shownPins().shownAt(it) }
                when {
                    isDoubleTap -> Unit
                    // On a pin: it's held to pull a route from it, no pin dropped.
                    pin != null && touch != null -> holder.start(pin, touch)
                    else -> onMapLongClick(Coordinates(latitude = latLng.latitude, longitude = latLng.longitude))
                }
            },
            // The first camera report comes before the map can tell its bounds, so the squares around the view load from here.
            onMapLoaded = {
                isMapLoaded = true
                reportCamera()
            },
        ) {
            // Every pin look is drawn once, here where the map can take icons, and shared by every pin that looks the same.
            // One painter per icon in the app's table; a kind's icon ID comes with the server's kinds, Spot when unknown.
            val kinds = LocalPlaceKinds.current
            val iconPainters = AppIconIds.associateWith { rememberVectorPainter(appIcon(it)) }
            val flame = rememberVectorPainter(Icons.Filled.LocalFireDepartment)
            val placeColor = MaterialTheme.extendedColors.place
            val onPlaceColor = MaterialTheme.colorScheme.onSecondary
            val hotSpotColor = MaterialTheme.extendedColors.place
            val onHotSpotColor = MaterialTheme.colorScheme.onTertiary
            val layoutDirection = LocalLayoutDirection.current
            val textMeasurer = rememberTextMeasurer()
            val pinPhotos = rememberPinPhotos(placePins)
            val brandLogos = rememberBrandLogos(placePins)
            val mineEdge = minePinEdge
            // Each look's icon with its anchor, the point's tip ([PinImage]).
            val pinIcons = remember(placeColor, hotSpotColor, mineEdge, density) { mutableMapOf<PlacePinLook, Pair<BitmapDescriptor, Float>>() }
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
            fun PinImage.icon() = BitmapDescriptorFactory.fromBitmap(bitmap.asAndroidBitmap()) to anchorY
            fun pinIcon(look: PlacePinLook) = pinIcons.getOrPutBounded(look, MAX_PIN_ICONS) { pinImage(look).icon() }
            // A photo pin that couldn't load its photo shows its icon.
            fun photoId(place: MapPlace, photo: Boolean) = place.coverImageId?.takeIf { photo && pinPhotos[it] != null }
            val clusterIcons = remember(hotSpotColor, density) { mutableMapOf<Int, BitmapDescriptor>() }

            // Place pins are markers, so they keep their size on screen while the camera zooms. The first ones
            // (the most liked, then the best known) are drawn on top; a new pin fades in. Changing a pin's icon makes
            // every pin on the map blink, so a pin whose look changes comes back as a new pin, a photo pin waits for its
            // photo (and a brand store's pin for its logo), and the tapped place's pin stays as it is under a bigger copy.
            //
            val readyPins = placePins.filter { it.isReady(pinPhotos, brandLogos) }

            // The map hands a tap on overlapping pins to the one on top; the finger picks as everywhere else ([pinAt]):
            // the top drawn pin it's on, so a dot hidden under a big pin never takes the tap (Shahin, 2026-12-08).
            fun aimedPin(tapped: PlacePin): MapPlace {
                val touch = lastTouch ?: return tapped.place
                return (shownPins().pinAt(touch) as? PinEnd.Place)?.place ?: tapped.place
            }

            // One click for every pin, kept across compositions and reading the latest state when tapped: a pin whose
            // inputs didn't change is skipped instead of being sent to the map again (Shahin's trace, 2026-11-21: every
            // pin, hidden ones too, went to the map again on each change, as each got a new click lambda).
            // No info window and no camera move of the map's own: the card and the camera are ours.
            val onPinClick: (PlacePin) -> Boolean = remember(density) {
                { pin ->
                    if (!isTapHandled) {
                        haptics.tick()
                        currentOnPlacePinClick(aimedPin(pin))
                    }
                    true
                }
            }

            // All pins go on the map in the same frame, along-the-way ones too, so a change shows at once (Shahin, 2026-11-10).
            // A pin that leaves is only hidden, up to MAX_HIDDEN_PINS of the latest ones: making a native marker is the
            // costly part, so a pin coming back (a pan back, the route switched off) just shows again.
            val hiddenPins = rememberHiddenPins(readyPins)
            (readyPins.map { it to true } + hiddenPins.map { it to false }).forEach { (pin, isShown) ->
                val look = PlacePinLook(pin.place.category, pin.place.isTripinly, pin.size, photoId(pin.place, pin.photo), pin.isAlongTheWay, isSearchResult = pin.isSearchResult, logoUrl = pin.place.shownLogo(brandLogos), isNew = pin.place.isNew, isMine = pin.place.isMine)
                val dotLook = pin.dotLook()
                key(pin.place.id) {
                    PlacePinMarkers(
                        pin = pin,
                        look = look,
                        icon = pinIcon(look),
                        dotLook = dotLook,
                        dotIcon = pinIcon(dotLook),
                        isShown = isShown,
                        // A pin without room (see grown above), or every pin below pinDotBelowZoom, is its dot. Each pin has
                        // its dot marker from the start, hidden, so the swap only shows one and hides the other, at once:
                        // no markers are made or dropped while the fingers move.
                        isDot = pin.isDotIn(grown),
                        // While the map is searched by name or Around shows, only the results and Around's places stay clear.
                        alpha = if (pin.isClearWhileDimmed(layers.aroundIds)) 1f else dimAlpha,
                        onClick = onPinClick,
                    )
                }
            }
            placeClusters.forEach { cluster ->
                key(cluster.location) {
                    Marker(
                        state = rememberUpdatedMarkerState(position = LatLng(cluster.location.lat, cluster.location.lng)),
                        icon = clusterIcons.getOrPut(cluster.count) {
                            BitmapDescriptorFactory.fromBitmap(
                                drawClusterPin(cluster.count, hotSpotColor, onHotSpotColor, textMeasurer, density, layoutDirection).asAndroidBitmap(),
                            )
                        },
                        anchor = Offset(0.5f, 0.5f),
                        alpha = dimAlpha,
                        zIndex = PLACE_PINS_Z,
                        onClick = {
                            haptics.tick()
                            onClusterClick(cluster)
                            true
                        },
                    )
                }
            }

            // Under every pin.
            if (line != null && line.points.size > 1) MapLineView(line.themed(), alpha = dimAlpha)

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
            // The place whose card just closed shrinks back into its pin (rememberLeavingPin), frame markers as below.
            val leaving = rememberLeavingPin(selectedPlace, placePins, grown)
            leaving?.let { gone ->
                key("leaving", gone.place.id) {
                    val look = placeLook(gone.place)
                    val frames = remember(gone.endSize) { shrinkScales(gone.endSize).map { pinImage(look).scaledBy(it).icon() } }
                    val position = LatLng(gone.place.location.lat, gone.place.location.lng)
                    frames.forEachIndexed { index, (frameIcon, frameAnchorY) ->
                        key(index) {
                            Marker(
                                state = rememberUpdatedMarkerState(position = position),
                                icon = frameIcon,
                                title = gone.place.name,
                                anchor = Offset(0.5f, frameAnchorY),
                                visible = gone.frame == index,
                                zIndex = 2f,
                                // A tap on it opens its card again, growing it from where it is.
                                onClick = {
                                    if (!isTapHandled) {
                                        haptics.tick()
                                        currentOnPlacePinClick(gone.place)
                                    }
                                    true
                                },
                            )
                        }
                    }
                }
            }
            selectedPlace?.let { place ->
                key(place.id) {
                    val look = placeLook(place)
                    val (icon, anchorY) = pinIcon(look)
                    val position = LatLng(place.location.lat, place.location.lng)
                    // It grows once out of the pin as it is on screen (rememberPinBounce). Changing a marker's icon makes
                    // every pin blink, so each frame is its own marker, shown in turn, and they go once it's grown.
                    val startSize = remember { leaving?.takeIf { it.place.id == place.id }?.size ?: placePins.tappedPinSize(place.id, grown) }
                    val frame by rememberPinBounce(place.id, startSize)
                    val frames = remember { if (frame == null || startSize == null) emptyList() else bounceScales(startSize).map { pinImage(look).scaledBy(it).icon() } }
                    if (frame != null) {
                        frames.forEachIndexed { index, (frameIcon, frameAnchorY) ->
                            key("bounce", index) {
                                Marker(
                                    state = rememberUpdatedMarkerState(position = position),
                                    icon = frameIcon,
                                    title = place.name,
                                    anchor = Offset(0.5f, frameAnchorY),
                                    visible = frame == index,
                                    zIndex = 2f,
                                    onClick = { true },
                                )
                            }
                        }
                    }
                    Marker(
                        state = rememberUpdatedMarkerState(position = position),
                        icon = icon,
                        title = place.name,
                        anchor = Offset(0.5f, anchorY),
                        visible = frame == null || frames.isEmpty(),
                        zIndex = 2f,
                        onClick = { true },
                    )
                }
            }
            // The route's ends: a halo under each end's pin, in the route's colour.
            val halos = remember(density, layoutDirection) { mutableMapOf<Pair<Dp, Color>, BitmapDescriptor>() }
            layers.routeEnds.forEachIndexed { index, end ->
                key("route-end", index) {
                    Marker(
                        state = rememberUpdatedMarkerState(position = LatLng(end.position.lat, end.position.lng)),
                        icon = halos.getOrPut(end.pinSize to end.color) {
                            BitmapDescriptorFactory.fromBitmap(drawRouteEndHalo(end.pinSize, end.color, density, layoutDirection).asAndroidBitmap())
                        },
                        // Round the circle of the end's pin, above the point's tip.
                        anchor = Offset(0.5f, density.routeEndAnchorY(end.pinSize)),
                        alpha = dimAlpha,
                        zIndex = ROUTE_END_Z,
                        // Only a mark: its pin above takes the taps.
                        onClick = { true },
                    )
                }
            }
            val coverThumbs = rememberCoverThumbs(markers)
            // A stop that comes back on screen while the camera moves isn't drawn by the map until the camera rests
            // (Shahin's recordings, 2026-11-10), so its marker is made anew as it comes back: stops never go missing.
            val stopsOnScreen by remember(markers) {
                derivedStateOf {
                    cameraPositionState.position
                    val bounds = cameraPositionState.projection?.visibleRegion?.latLngBounds
                    markers.filter { bounds?.contains(LatLng(it.position.latitude, it.position.longitude)) == true }.mapTo(HashSet()) { it.id }
                }
            }
            markers.forEach { marker ->
                key(marker.id, marker.id in stopsOnScreen) {
                    val position = LatLng(marker.position.latitude, marker.position.longitude)
                    val markerState = rememberUpdatedMarkerState(position = position)
                    // The icon is drawn once and redrawn only when its number or cover changes.
                    val cover = marker.coverPhotoId?.let { coverThumbs[it] }
                    MarkerComposable(
                        marker.orderNumber,
                        // Empty until the cover's thumbnail has loaded.
                        marker.coverPhotoId.takeIf { cover != null }.orEmpty(),
                        marker.isNew,
                        layers.stopHalo ?: Color.Unspecified,
                        mineEdge.takeIf { marker.isMine } ?: Color.Unspecified,
                        state = markerState,
                        title = marker.title.asString(),
                        // The point's tip on the stop (see stopMarkerAnchorY).
                        anchor = Offset(0.5f, density.stopMarkerAnchorY(cover != null, marker.isNew, layers.stopHalo != null)),
                        alpha = layers.stopAlpha(marker),
                        // Above the places.
                        zIndex = 1f,
                        onClick = {
                            if (!isTapHandled) {
                                haptics.tick()
                                onMarkerClick(marker)
                            }
                            // No info window and no camera move of the map's own: the card and the camera are ours.
                            true
                        }
                    ) {
                        TripMarkerIcon(
                            orderNumber = marker.orderNumber,
                            cover = cover,
                            isNew = marker.isNew,
                            halo = layers.stopHalo,
                            mineEdge = mineEdge.takeIf { marker.isMine },
                        )
                    }
                }
            }
        }
        AroundRingLayer(
            ring = aroundRing,
            project = { point ->
                // Read, so the ring follows the camera.
                cameraPositionState.position
                project(point)
            },
            onRadius = onAroundRadius,
        )
        PinHoldLayer(
            holder = holder,
            freeArea = freeArea(Size(mapSize.width.toFloat(), mapSize.height.toFloat()), freePadding, density, LocalLayoutDirection.current),
            project = { point ->
                // Read, so the line follows the camera.
                cameraPositionState.position
                project(point)
            },
            pins = ::shownPins,
            onPan = { velocity, seconds -> if (velocity != Offset.Zero) cameraPositionState.move(CameraUpdateFactory.scrollBy(velocity.x * seconds, velocity.y * seconds)) },
        )
    }
}

/**
 * A line with rounded ends and arrows pointing the way; a streak runs along it once when it changes. [alpha]: how much
 * of it shows (see-through while the map is searched by name), without running the streak again.
 */
@Composable
@GoogleMapComposable
private fun MapLineView(line: MapLine, alpha: Float) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val points = remember(line) { line.points.map { LatLng(it.latitude, it.longitude) } }
    val width = with(density) { line.style.width.toPx() }
    if (line.parts.isEmpty()) {
        Polyline(points = points, color = line.style.color.copy(alpha = alpha), width = width, jointType = JointType.ROUND, startCap = RoundCap(), endCap = RoundCap())
    } else {
        // Public transport: each ride in its line's colour, each walk dotted.
        val dotted = remember(width) { listOf(Dot(), Gap(width * DOT_GAP_WIDTHS)) }
        line.parts.forEachIndexed { index, part ->
            key(index) {
                Polyline(
                    points = remember(part) { part.points.map { LatLng(it.latitude, it.longitude) } },
                    color = part.color.copy(alpha = alpha),
                    width = width,
                    jointType = JointType.ROUND,
                    startCap = RoundCap(),
                    endCap = RoundCap(),
                    pattern = dotted.takeIf { part.isDotted },
                )
            }
        }
    }

    // Flat, so they turn with the map and keep pointing along the line; under every pin (z 0).
    val arrowColor = line.style.color
    val arrowIcon = remember(density, arrowColor) {
        BitmapDescriptorFactory.fromBitmap(drawPathArrow(density, layoutDirection, arrowColor).asAndroidBitmap())
    }
    line.arrows.forEach { arrow ->
        key(arrow) {
            Marker(
                state = rememberUpdatedMarkerState(position = LatLng(arrow.position.latitude, arrow.position.longitude)),
                icon = arrowIcon,
                rotation = arrow.bearing,
                flat = true,
                anchor = Offset(0.5f, 0.5f),
                alpha = alpha,
                onClick = { true },
            )
        }
    }

    // Public transport: the rides' badges and their rings, standing up, above the line and under the pins.
    val textMeasurer = rememberTextMeasurer()
    val markIcons = remember(density) { mutableMapOf<LineMark, BitmapDescriptor>() }
    line.marks.forEach { mark ->
        key(mark) {
            val look = when (mark) {
                is LineMark.Ring -> mark.copy(position = NoPosition)
                is LineMark.Badge -> mark.copy(position = NoPosition)
            }
            val icon = markIcons.getOrPut(look) {
                val bitmap = when (mark) {
                    is LineMark.Ring -> drawLineRing(mark.color, density, layoutDirection)
                    is LineMark.Badge -> drawLineBadge(mark.name, mark.color, mark.textColor, textMeasurer, density, layoutDirection)
                }
                BitmapDescriptorFactory.fromBitmap(bitmap.asAndroidBitmap())
            }
            Marker(
                state = rememberUpdatedMarkerState(position = LatLng(mark.position.latitude, mark.position.longitude)),
                icon = icon,
                anchor = Offset(0.5f, 0.5f),
                alpha = alpha,
                // Badges over rings, under the stops.
                zIndex = if (mark is LineMark.Badge) LINE_BADGE_Z else LINE_RING_Z,
                onClick = { true },
            )
        }
    }

    LineStreak(points, width)
}

/**
 * A streak running once along [points], like a progress bar; then nothing moves. Its own composable, so each frame of
 * the run redraws only the streak, not every ride, badge and arrow of the line (Shahin's recording, 2026-11-21).
 */
@Composable
@GoogleMapComposable
private fun LineStreak(points: List<LatLng>, width: Float) {
    val sweep = remember(points) { Animatable(0f) }
    LaunchedEffect(points) { sweep.animateTo(1f, tween(MAP_LINE_SWEEP_MILLIS, easing = LinearEasing)) }
    val streak = sweepOf(points, sweep.value)
    if (streak.size > 1) {
        Polyline(
            points = streak,
            color = MapLineSweepColor,
            width = width,
            jointType = JointType.ROUND,
            startCap = RoundCap(),
            endCap = RoundCap(),
            zIndex = 1f,
        )
    }
}

/**
 * A place's pin and its dot, one shown: the dot zoomed out ([isDot]), see-through while a route shows ([PlacePin.dotAlpha]).
 * Its own composable with stable inputs, so a pin that didn't change is skipped when the map's pins change.
 */
@Composable
@GoogleMapComposable
private fun PlacePinMarkers(
    pin: PlacePin,
    look: PlacePinLook,
    icon: Pair<BitmapDescriptor, Float>,
    dotLook: PlacePinLook,
    dotIcon: Pair<BitmapDescriptor, Float>,
    isShown: Boolean,
    isDot: Boolean,
    alpha: Float,
    onClick: (PlacePin) -> Boolean,
) {
    // Places along the way show at once with their route (Shahin, 2026-11-10).
    val fadeIn = remember { Animatable(if (pin.isAlongTheWay) 1f else 0f) }
    LaunchedEffect(Unit) { fadeIn.animateTo(1f, tween(PIN_FADE_MILLIS)) }
    val position = LatLng(pin.place.location.lat, pin.place.location.lng)
    // Under the clusters and the stops. Taken from the place, not from its place in the list, so a pin's z-order stays the
    // same when pins come and go: changing it makes pins vanish for a frame. A route's end and the places tapped while
    // routing on top of the other places; the places searched for over everything but the tapped place.
    val zIndex = when {
        pin.isSearchResult -> SEARCH_RESULT_Z
        pin.isKept -> KEPT_PINS_Z
        else -> PLACE_PINS_Z * pinRank(pin.place)
    }
    val onMarkerClick = remember(pin, onClick) { { _: GmsMarker -> onClick(pin) } }
    key(look) {
        Marker(
            state = rememberUpdatedMarkerState(position = position),
            icon = icon.first,
            title = pin.place.name,
            // The point's tip on the place.
            anchor = Offset(0.5f, icon.second),
            alpha = fadeIn.value * alpha,
            visible = isShown && !isDot,
            zIndex = zIndex,
            onClick = onMarkerClick,
        )
    }
    key(dotLook) {
        Marker(
            state = rememberUpdatedMarkerState(position = position),
            icon = dotIcon.first,
            title = pin.place.name,
            anchor = Offset(0.5f, dotIcon.second),
            alpha = fadeIn.value * alpha * pin.dotAlpha,
            visible = isShown && isDot,
            zIndex = zIndex,
            onClick = onMarkerClick,
        )
    }
}

/**
 * The latest pins that left [shown], newest last, at most [MAX_HIDDEN_PINS]: their markers stay on the map, hidden. A pin
 * back in [shown] leaves this list.
 */
@Composable
private fun rememberHiddenPins(shown: List<PlacePin>): List<PlacePin> {
    val hidden = remember { LinkedHashMap<String, PlacePin>() }
    val previous = remember { arrayOf(emptyList<PlacePin>()) }
    return remember(shown) {
        val shownIds = shown.mapTo(HashSet()) { it.place.id }
        previous[0].filter { it.place.id !in shownIds }.forEach { pin ->
            hidden.remove(pin.place.id)
            hidden[pin.place.id] = pin
        }
        shownIds.forEach(hidden::remove)
        while (hidden.size > MAX_HIDDEN_PINS) hidden.remove(hidden.keys.first())
        previous[0] = shown
        hidden.values.toList()
    }
}

/** Hidden markers cost a little memory and nothing to draw; enough for a pan back and forth over a full map. */
private const val MAX_HIDDEN_PINS = 300

/** Line marks' zIndex: markers always draw over lines; above the kept pins (0.75), under the stops (1) and the tapped place (2). */
private const val LINE_RING_Z = 0.8f
private const val LINE_BADGE_Z = 0.85f

/** A mark's look without its place, to share one drawn icon. */
private val NoPosition = Coordinates(0.0, 0.0)

/** A dotted walk's gaps, in line widths. */
private const val DOT_GAP_WIDTHS = 1.5f

/** A new place pin fades in, as Google's own pins do. */
private const val PIN_FADE_MILLIS = 250


/** Between 0 and 1, higher for a better place: liked places by their likes above the others by how well known. */
private fun pinRank(place: MapPlace): Float =
    if (place.hotCount > 0) 0.5f + minOf(place.hotCount, 1000) / 2500f else place.prominence / 250f

/** Two touches this close together are a double tap: the first tap's length plus the platform's double tap time. */
private const val DOUBLE_TAP_MILLIS = 500L

/** How far outside a pin's circle a touch still counts as aimed at it. */

/** Place pins sit under this, the stops at 1 and the tapped place at 2. */
private const val PLACE_PINS_Z = 0.5f

/** A route's ends and the places kept while routing: over the other places, under the stops. */
private const val KEPT_PINS_Z = 0.75f

/**
 * The places the map was searched for: over the stops (1), the line's badges and the route's ends, under the tapped place
 * (2), so nothing covers a result (Shahin, 2026-11-21).
 */
private const val SEARCH_RESULT_Z = 1.5f

/** A route end's halo: over the other places, under its own pin (kept places and stops). */
private const val ROUTE_END_Z = 0.7f



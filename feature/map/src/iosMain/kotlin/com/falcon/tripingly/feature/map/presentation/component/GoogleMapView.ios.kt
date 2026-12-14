package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCluster
import kotlinx.coroutines.flow.Flow
import org.koin.compose.getKoin

/** Google's map once the app has handed the SDK its key (see [GoogleMapsSdk]), else Apple's. */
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
    onPinDrop: ((from: PinEnd, to: PinEnd) -> Unit)?,
    onAroundRadius: (meters: Int, isFinal: Boolean) -> Unit,
) {
    val koin = getKoin()
    val googleMaps = remember(koin) { koin.getOrNull<GoogleMapsSdk>() }
    if (googleMaps != null) {
        GoogleSdkMapView(
            googleMaps = googleMaps,
            modifier = modifier,
            initialTarget = initialTarget,
            initialZoom = initialZoom,
            cameraCommands = cameraCommands,
            contentPadding = contentPadding,
            freePadding = freePadding,
            markers = layers.stops,
            roomStops = layers.roomStops,
            placePins = layers.placePins,
            pinDotBelowZoom = layers.pinDotBelowZoom,
            pinGrowAllFromZoom = layers.pinGrowAllFromZoom,
            placeClusters = layers.placeClusters,
            selectedPlace = layers.selectedPlace,
            line = layers.line,
            isMyLocationEnabled = layers.isMyLocationEnabled,
            routeEnds = layers.routeEnds,
            stopHalo = layers.stopHalo,
            dimAlpha = layers.dimAlpha,
            selectedStopId = layers.selectedStopId,
            aroundIds = layers.aroundIds,
            aroundRing = aroundRing,
            onCameraMove = onCameraMove,
            onCameraMoving = onCameraMoving,
            onBearingChange = onBearingChange,
            onMapTouch = onMapTouch,
            onUserMove = onUserMove,
            onMapClick = onMapClick,
            onPlacePinClick = onPlacePinClick,
            onClusterClick = onClusterClick,
            onMapLongClick = onMapLongClick,
            onMarkerClick = onMarkerClick,
            onPinDrop = onPinDrop,
            onAroundRadius = onAroundRadius,
        )
    } else {
        AppleMapView(
            modifier = modifier,
            initialTarget = initialTarget,
            initialZoom = initialZoom,
            cameraCommands = cameraCommands,
            markers = layers.stops,
            placePins = layers.placePins,
            placeClusters = layers.placeClusters,
            selectedPlace = layers.selectedPlace,
            isMyLocationEnabled = layers.isMyLocationEnabled,
            onCameraMove = onCameraMove,
            onMapClick = onMapClick,
            onMapLongClick = onMapLongClick,
            onMarkerClick = onMarkerClick,
        )
    }
}

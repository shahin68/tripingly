package com.pindover.feature.map.presentation.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.pindover.core.designsystem.theme.extendedColors
import com.pindover.core.location.model.Coordinates
import com.pindover.core.model.place.GeoBounds
import com.pindover.core.model.place.MapPlace
import com.pindover.core.model.place.PlaceCluster
import kotlin.math.log2
import kotlin.math.pow
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.MapKit.MKAnnotationProtocol
import platform.MapKit.MKAnnotationView
import platform.MapKit.MKCoordinateRegionMakeWithDistance
import platform.MapKit.MKFeatureDisplayPriorityDefaultLow
import platform.MapKit.MKMapView
import platform.MapKit.MKMapViewDelegateProtocol
import platform.MapKit.MKMarkerAnnotationView
import platform.MapKit.MKPointAnnotation
import platform.MapKit.MKPointOfInterestFilter
import platform.UIKit.UIColor
import platform.darwin.NSObject

/**
 * Apple's map, shown when the app has no Google Maps key (`MAPS_API_KEY_IOS` in local.properties)
 * or package. Stops and place pins only: it takes no taps.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
internal fun AppleMapView(
    modifier: Modifier,
    initialTarget: Coordinates,
    initialZoom: Float,
    cameraCommands: Flow<CameraCommand.Move>,
    markers: List<MapMarker>,
    placePins: List<PlacePin>,
    placeClusters: List<PlaceCluster>,
    selectedPlace: MapPlace?,
    isMyLocationEnabled: Boolean,
    onCameraMove: (Coordinates, Float, GeoBounds?) -> Unit,
    onMapClick: (Coordinates) -> Unit,
    onMapLongClick: (Coordinates) -> Unit,
    onMarkerClick: (MapMarker) -> Unit,
) {
    val stopColor = MaterialTheme.extendedColors.stop
    val currentOnCameraMove by rememberUpdatedState(onCameraMove)
    // One delegate for the map's life: a new one on a light/dark switch would never reach the map made once below.
    val delegate = remember {
        object : NSObject(), MKMapViewDelegateProtocol {
            /** The stops by their title, which is all an annotation keeps. */
            var currentMarkers: Map<String, MapMarker> = emptyMap()
            var stopTint: Color = Color.Unspecified
            /** Annotations of places and clusters, drawn smaller and grey under the stops. */
            var placeAnnotations: Set<MKPointAnnotation> = emptySet()
            var stopAnnotations: List<MKPointAnnotation> = emptyList()
            /** What the annotations show now: an update that changes nothing leaves them alone. */
            var shownStops: Pair<List<MapMarker>, Color>? = null
            var shownPlaces: Pair<List<PlacePin>, List<PlaceCluster>>? = null

            override fun mapViewDidChangeVisibleRegion(mapView: MKMapView) {
                val coordinate = mapView.centerCoordinate
                val center = coordinate.useContents {
                    Coordinates(latitude, longitude)
                }
                // The inverse of the region set below, so a zoom the camera was sent to stays.
                val latitudeMeters = mapView.region.useContents { span.latitudeDelta } * 111_320.0
                val bounds = mapView.region.useContents {
                    GeoBounds(
                        south = center.latitude - span.latitudeDelta / 2,
                        west = center.longitude - span.longitudeDelta / 2,
                        north = center.latitude + span.latitudeDelta / 2,
                        east = center.longitude + span.longitudeDelta / 2,
                    )
                }
                val zoom = log2(40_000_000.0 / latitudeMeters).toFloat()
                currentOnCameraMove(center, zoom, bounds)
            }

            override fun mapView(mapView: MKMapView, viewForAnnotation: MKAnnotationProtocol): MKAnnotationView? {
                if (viewForAnnotation is MKPointAnnotation && viewForAnnotation in placeAnnotations) {
                    val identifier = "Place"
                    val annotationView = mapView.dequeueReusableAnnotationViewWithIdentifier(identifier) as? MKMarkerAnnotationView
                        ?: MKMarkerAnnotationView(viewForAnnotation, identifier)
                    annotationView.annotation = viewForAnnotation
                    annotationView.canShowCallout = true
                    annotationView.markerTintColor = UIColor.grayColor
                    annotationView.glyphText = viewForAnnotation.subtitle
                    annotationView.displayPriority = MKFeatureDisplayPriorityDefaultLow
                    return annotationView
                }
                if (viewForAnnotation is MKPointAnnotation) {
                    val identifier = "TripMarker"
                    var annotationView = mapView.dequeueReusableAnnotationViewWithIdentifier(identifier) as? MKMarkerAnnotationView
                    if (annotationView == null) {
                        annotationView = MKMarkerAnnotationView(viewForAnnotation, identifier)
                        annotationView.canShowCallout = true
                    } else {
                        annotationView.annotation = viewForAnnotation
                    }

                    // Find corresponding marker to set color and glyph
    val marker = currentMarkers[viewForAnnotation.title]

                    marker?.let { 
                        annotationView.glyphText = it.orderNumber.toString()
                        annotationView.markerTintColor = stopTint.let { color ->
                            UIColor(red = color.red.toDouble(), green = color.green.toDouble(), blue = color.blue.toDouble(), alpha = 1.0)
                        }
                    }

                    return annotationView
                }
                return null
            }
        }
    }

    val mapView = remember {
        MKMapView().apply {
            this.delegate = delegate
            // Places on our map come from our server only.
            pointOfInterestFilter = MKPointOfInterestFilter(includingCategories = emptyList<Any>())
            setRegion(regionAround(initialTarget, initialZoom), animated = false)
        }
    }
    // MapKit has no padding for the camera, so the target sits in the middle of the whole view.
    LaunchedEffect(cameraCommands) {
        // The fallback map keeps Apple's own compass; it has none of ours to turn back.
        cameraCommands.filterIsInstance<CameraCommand.MoveTo>().collect { command ->
            mapView.setRegion(mapView.regionThatFits(regionAround(command.target, command.zoom)), animated = true)
        }
    }
    val titles = markers.map { it.title.asString() }
    UIKitView(
        factory = { mapView },
        modifier = modifier.fillMaxSize(),
        update = { mapView ->
            mapView.showsUserLocation = isMyLocationEnabled
            // Only what changed is drawn again: the stops (a new theme tints them anew), then the places.
            if (delegate.shownStops != markers to stopColor) {
                delegate.shownStops = markers to stopColor
                delegate.currentMarkers = titles.zip(markers).toMap()
                delegate.stopTint = stopColor
                mapView.removeAnnotations(delegate.stopAnnotations)
                delegate.stopAnnotations = markers.mapIndexed { index, marker ->
                    MKPointAnnotation().apply {
                        setCoordinate(CLLocationCoordinate2DMake(marker.position.latitude, marker.position.longitude))
                        setTitle(titles[index])
                        setSubtitle(marker.snippet)
                    }
                }
                mapView.addAnnotations(delegate.stopAnnotations)
            }
            if (delegate.shownPlaces == placePins to placeClusters) return@UIKitView
            delegate.shownPlaces = placePins to placeClusters
            mapView.removeAnnotations(delegate.placeAnnotations.toList())
            val placeAnnotations = placePins.map { pin ->
                MKPointAnnotation().apply {
                    setCoordinate(CLLocationCoordinate2DMake(pin.place.location.lat, pin.place.location.lng))
                    setTitle(pin.place.name)
                }
            } + placeClusters.map { cluster ->
                MKPointAnnotation().apply {
                    setCoordinate(CLLocationCoordinate2DMake(cluster.location.lat, cluster.location.lng))
                    // Shown as the glyph.
                    setSubtitle(cluster.count.toString())
                }
            }
            delegate.placeAnnotations = placeAnnotations.toSet()
            mapView.addAnnotations(placeAnnotations)
        },
        // VoiceOver reads the pins.
        properties = UIKitInteropProperties(isNativeAccessibilityEnabled = true),
    )
}

/** [zoom] as Google's: the world is 40,000 km wide at zoom 0. */
@OptIn(ExperimentalForeignApi::class)
private fun regionAround(target: Coordinates, zoom: Float) = MKCoordinateRegionMakeWithDistance(
    CLLocationCoordinate2DMake(target.latitude, target.longitude),
    40_000_000.0 / 2.0.pow(zoom.toDouble()),
    40_000_000.0 / 2.0.pow(zoom.toDouble()),
)

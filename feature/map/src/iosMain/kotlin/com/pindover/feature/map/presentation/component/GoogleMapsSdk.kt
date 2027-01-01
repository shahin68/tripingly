@file:OptIn(ExperimentalObjCName::class)

package com.pindover.feature.map.presentation.component

import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UIView
import kotlin.experimental.ExperimentalObjCName
import kotlin.native.ObjCName

/**
 * The Google Maps SDK for iOS. It has no Kotlin binding, so the app's Swift code drives it
 * (`iosApp/GoogleMapsSdk.swift`) and the shared code tells it what to show.
 */
@ObjCName("GoogleMapsSdk", exact = true)
interface GoogleMapsSdk {
    /** Hands the SDK its key at launch. False without the GoogleMaps package or a key: the map is Apple's then. */
    fun start(apiKey: String): Boolean

    /**
     * A map drawn in the style of [mapId], light or dark with the phone's theme (Google Cloud Console). Google bills
     * each one; without a Map ID it's free, and [GoogleMap.setStyle] gives it its look.
     */
    fun createMap(mapId: String?, listener: GoogleMapListener): GoogleMap
}

/** One map view. Called on the main thread. */
@ObjCName("GoogleMap", exact = true)
interface GoogleMap {
    val view: UIView

    /** A JSON map style, as on Android, for a map without a Map ID. */
    fun setStyle(json: String)

    fun setMyLocationEnabled(enabled: Boolean)

    /** Points at the top, sides and bottom the map keeps its logo and controls out of. */
    fun setPadding(top: Double, left: Double, bottom: Double, right: Double)

    /** [bearing] in degrees clockwise from north: which way the map is turned once there. */
    fun moveCamera(latitude: Double, longitude: Double, zoom: Float, bearing: Double, animated: Boolean)

    /** Turns the map back to north up where it is (the compass), as fast as a camera move. */
    fun turnNorthUp()

    /** Replaces the markers; a marker with the same key is moved or updated. */
    fun setMarkers(markers: List<GoogleMapMarker>)

    /**
     * Replaces the line drawn under the markers (a route, or the stops joined in order) and its [arrows]: flat
     * markers showing [arrowIcon] (pointing north) turned by their bearing. [capIcon], a dot as wide as the line,
     * sits on both ends to round them. [width] is in points; fewer than two points draw none.
     */
    fun setLine(points: List<GoogleMapPoint>, color: UIColor, width: Double, arrows: List<GoogleMapArrow>, arrowIcon: UIImage?, capIcon: UIImage?)

    /**
     * Replaces the public transport route's [parts], drawn instead of the line: rides solid in their colours, walks dotted;
     * none draws none. [width] is in points.
     */
    fun setLineParts(parts: List<GoogleMapLinePart>, width: Double)

    /** Replaces the streak running along the line, on top of it; fewer than two points draw none. */
    fun setLineSweep(points: List<GoogleMapPoint>, color: UIColor, width: Double)

    /** Where a point is on the view now, in points from its top left. */
    fun screenPoint(latitude: Double, longitude: Double): GoogleMapScreenPoint

    /**
     * Pans the camera at this speed, points per second (right and down for positive values), moving it on each of the
     * map's own display frames so it stays smooth; zero stops it.
     */
    fun setPanVelocity(dx: Double, dy: Double)

    /**
     * The map is gone from the screen for good: it drops its listener, markers and lines and stops its pan. The
     * listener and the Swift map hold each other, a loop the Kotlin memory manager can't free on its own. Not named
     * release: NSObject has its own, and Swift can't tell them apart.
     */
    fun dispose()
}

@ObjCName("GoogleMapPoint", exact = true)
class GoogleMapPoint(val latitude: Double, val longitude: Double)

/** A point on the map view, in points from its top left. */
@ObjCName("GoogleMapScreenPoint", exact = true)
class GoogleMapScreenPoint(val x: Double, val y: Double)

/** A public transport ride in its line's [color], or a walk ([isDotted]). */
@ObjCName("GoogleMapLinePart", exact = true)
class GoogleMapLinePart(val points: List<GoogleMapPoint>, val color: UIColor, val isDotted: Boolean)

/** [bearing] in degrees clockwise from north. */
@ObjCName("GoogleMapArrow", exact = true)
class GoogleMapArrow(val latitude: Double, val longitude: Double, val bearing: Double)

@ObjCName("GoogleMapMarker", exact = true)
class GoogleMapMarker(
    val key: String,
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val icon: UIImage,
    /** Where the icon touches its point, as a share of its width and height. */
    val anchorX: Double,
    val anchorY: Double,
    val zIndex: Int,
    /** A tap shows the title and centers the marker; else the tap is only reported. */
    val showsInfoWindow: Boolean,
    /** Fades in when it first shows, as Google's own pins do. */
    val fadesIn: Boolean,
    /** How much of it shows: see-through while the map is searched by name, unless it's a result. */
    val opacity: Float = 1f,
)

@ObjCName("GoogleMapListener", exact = true)
interface GoogleMapListener {
    /** The camera stopped: its center, zoom and the area the whole view shows. */
    fun onCameraIdle(latitude: Double, longitude: Double, zoom: Float, south: Double, west: Double, north: Double, east: Double)

    /** Which way the map is turned, degrees clockwise from north, every frame it changes and at rest. */
    fun onBearingChange(bearing: Double)

    /** A finger started moving the camera. */
    fun onGestureStart()

    /** The camera's zoom and the area the whole view shows while it moves, every frame: keep it cheap. */
    fun onCameraChange(zoom: Float, south: Double, west: Double, north: Double, east: Double)

    fun onTap(latitude: Double, longitude: Double)

    /**
     * A long press at this point on the map, and at [x], [y] on the view (points). True when it was on a pin, which is
     * then held: the map's own gestures stop until [onPinHoldEnd], and [onPinHoldMove] reports the finger.
     */
    fun onLongPress(latitude: Double, longitude: Double, x: Double, y: Double): Boolean

    fun onMarkerTap(key: String)

    /** A quick tap at [x], [y] on the view (points), as the finger lifted. True when it was on a pin, which opened. */
    fun onPinTap(x: Double, y: Double): Boolean

    /** The finger holding a pin moved to [x], [y] on the view (points). */
    fun onPinHoldMove(x: Double, y: Double)

    /** The finger holding a pin was lifted. */
    fun onPinHoldEnd()
}

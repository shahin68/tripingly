package com.pindover.feature.map.presentation.map.state

import com.pindover.core.location.model.Coordinates
import com.pindover.core.model.place.GeoBounds
import com.pindover.core.model.trip.GeoPoint
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pindover.feature.map.presentation.component.CameraCommand
import com.pindover.feature.map.presentation.component.shiftedSouth
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Sends the map's camera where the screen needs it and keeps where it rests. The map fits and flies by
 * itself; this only says where to.
 */
internal class MapCamera(private val context: MapContext) {
    private val _commands = Channel<CameraCommand>(capacity = Channel.BUFFERED)
    val commands: Flow<CameraCommand> = _commands.receiveAsFlow()

    /** The bounds the camera last fitted, while it still shows them: no finger or other move since. */
    private var shownFit: CameraCommand.Fit? = null

    /** Where the camera last went (a tapped pin, where I am), while it still rests there: no finger or fit since. */
    private var shownMove: CameraCommand.MoveTo? = null

    val target: Coordinates get() = context.model.value.camera.target
    val zoom: Float get() = context.model.value.camera.zoom

    /**
     * Moves the camera somewhere else than where I am: the map stops following me. [afterLayout]: once what closes
     * with it is laid out ([CameraCommand.MoveAfterLayout]).
     */
    fun moveTo(target: Coordinates, zoom: Float, afterLayout: Boolean = false) {
        stopFollowing()
        follow(target, zoom, afterLayout)
    }

    /**
     * How much higher than usual a tapped pin goes, for the next tap: on the trip map while its plan sheet is fully
     * open with a route, on the spot map half of how far its sheet rests pulled up (Shahin, 2026-12-07). The map's
     * padding stays as it is, so the map never jumps; the camera looks that far south of the pin instead.
     */
    var pinRaise: Dp = 0.dp

    /** After a sheet closed: where the camera flies with the pin. Its card waits until the camera lands there. */
    private var landingPin: Coordinates? = null

    /**
     * A tapped pin: the camera goes to it, [pinRaise] higher than usual, its card lifted with it. True when the camera
     * is already there (its card can show at once).
     */
    fun centerPin(location: Coordinates, zoom: Float, afterLayout: Boolean = false): Boolean {
        val target = location.shiftedSouth(pinRaise, zoom)
        // After a sheet closed the map's middle moves too, so the pin moves even when the camera stays: its card waits
        // until the pin has landed, so it opens out of the pin (Shahin, 2026-12-08).
        val isThere = !afterLayout && context.model.value.camera.isReady && isAt(GeoPoint(target.latitude, target.longitude), zoom)
        landingPin = target.takeIf { afterLayout }
        stopFollowing()
        follow(target, zoom, afterLayout, pinRaise)
        return isThere
    }

    /** Moves the camera to where I am, following me (see [MapLocation]). */
    fun follow(target: Coordinates, zoom: Float, afterLayout: Boolean = false, raise: Dp = 0.dp) {
        shownFit = null
        shownMove = CameraCommand.MoveTo(target, zoom)
        context.update { it.copy(camera = it.camera.copy(target = target, zoom = zoom, isReady = true, pinRaise = raise)) }
        _commands.trySend(if (afterLayout) CameraCommand.MoveAfterLayout(target, zoom) else CameraCommand.MoveTo(target, zoom))
    }

    /** A finger moved the map, or the screen showed something else: the camera no longer follows me. */
    fun stopFollowing() = context.update { it.copy(location = it.location.copy(isFollowing = false, isSignalLost = false, isWaitingForFirst = false)) }

    /** Shows all of [points]; without points the camera stays where it is. A new map opens on them already fitted. */
    fun frame(points: List<Coordinates>) {
        if (points.isEmpty()) return
        stopFollowing()
        val fit = CameraCommand.fit(points)
        shownFit = fit
        shownMove = null
        if (context.model.value.camera.isReady) {
            _commands.trySend(fit)
        } else {
            context.update { it.copy(camera = it.camera.copy(openingBounds = fit.bounds, isReady = true)) }
        }
    }

    /** Shows [points] again only while the camera still shows the last fit (no finger or other move since). */
    fun reframe(points: List<Coordinates>) {
        if (shownFit != null) frame(points)
    }

    /**
     * Shows the open day: its stops; the whole trip's while that day has none; the trip's destination (its whole view, when the server knows it) while the
     * trip has no stops at all; else the map stays where it is. Opening a trip and tapping a day tab both show a day
     * this way, so they frame alike.
     */
    fun showOpenDay(also: List<Coordinates> = emptyList()) {
        val details = context.trip.value ?: return showAsItIs()
        val stops = context.activeDay()?.markers.orEmpty().ifEmpty { details.days.flatMap { it.markers } }
        val destination = details.destination
        val view = destination?.view
        when {
            stops.isNotEmpty() -> frame(stops.map { Coordinates(it.location.lat, it.location.lng) } + also)
            view != null -> frame(listOf(Coordinates(view.south, view.west), Coordinates(view.north, view.east)))
            destination != null -> moveTo(Coordinates(destination.location.lat, destination.location.lng), DESTINATION_ZOOM)
            else -> showAsItIs()
        }
    }

    /** A finger moved the map: it no longer shows a fit, nor follows me. */
    /** The compass: north up where the map is, keeping its center and zoom. */
    fun northUp() {
        _commands.trySend(CameraCommand.NorthUp)
    }

    fun onUserMove() {
        shownFit = null
        shownMove = null
        landingPin = null
        stopFollowing()
    }

    /**
     * The screen switched layouts (a rotation, a split screen), so the free part of the map has another shape: a fit
     * still showing is fitted again to it, and a map built anew opens on it already fitted (Shahin, 2026-11-14); a
     * tapped pin the camera still rests on goes back under its card, once the new layout is measured (Shahin,
     * 2026-11-30). One move at most; a camera a finger moved stays where it is, the part looked at kept.
     */
    fun onLayoutChange() {
        shownFit?.let { fit ->
            context.update { it.copy(camera = it.camera.copy(openingBounds = fit.bounds)) }
            _commands.trySend(fit)
            return
        }
        shownMove?.let { _commands.trySend(CameraCommand.MoveAfterLayout(it.target, it.zoom)) }
    }

    /** The map opens where it is: it has nothing to show first. */
    fun showAsItIs() = context.update { it.copy(camera = it.camera.copy(isReady = true)) }

    /** Where the map came to rest, and what it shows ([view], kept from before when the map doesn't say). */
    fun onRest(target: Coordinates, zoom: Float, view: GeoBounds?) =
        context.update { it.copy(camera = it.camera.copy(target = target, zoom = zoom, view = view ?: it.camera.view, openingBounds = null)) }

    /**
     * A pin's card may open on this rest: not while the camera is still on its way to the pin after a sheet closed (the
     * map rests once as the sheet goes, before it flies). Only the position counts, so a zoom the map can't reach does too.
     */
    fun hasLanded(): Boolean {
        val pin = landingPin ?: return true
        return isCentered(GeoPoint(pin.latitude, pin.longitude), target, zoom).also { if (it) landingPin = null }
    }

    /** The camera already rests on [location] at [zoom], so it won't move. */
    fun isAt(location: GeoPoint, zoom: Float): Boolean =
        abs(this.zoom - zoom) < 0.01f && isCentered(location, target, zoom)

    /** [location] is within a couple of screen points of the camera's [center]. */
    private fun isCentered(location: GeoPoint, center: Coordinates, zoom: Float): Boolean {
        val pointsPerDegree = 256 * 2.0.pow(zoom.toDouble()) / 360
        val dx = (location.lng - center.longitude) * pointsPerDegree
        val dy = (location.lat - center.latitude) * pointsPerDegree / cos(center.latitude * PI / 180)
        return sqrt(dx * dx + dy * dy) <= CENTERED_POINTS
    }

    private companion object {
        /** How far the camera may rest from a place it flew to and still count as on it (rounding). */
        const val CENTERED_POINTS = 2.0
        /** A city fills the screen. */
        const val DESTINATION_ZOOM = 12f
    }
}

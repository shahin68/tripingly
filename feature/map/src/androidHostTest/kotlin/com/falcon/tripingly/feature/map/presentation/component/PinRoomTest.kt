package com.falcon.tripingly.feature.map.presentation.component

import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PinRoomTest {

    // 0.001° of longitude apart: about 23 dp at zoom 15 (36 dp pins touch), about 47 dp at zoom 16 (room for both).
    private val hot = pin("hot", lng = 16.370, hotCount = 5)
    private val known = pin("known", lng = 16.371, prominence = 90)
    private val far = pin("far", lng = 16.400, prominence = 10)

    private fun pin(id: String, lng: Double, hotCount: Int = 0, prominence: Int = 0) = PlacePin(
        MapPlace(id, id, PlaceCategory("attraction"), GeoPoint(48.2, lng), isTripinly = hotCount > 0, hotCount = hotCount, prominence = prominence),
        size = PinSizes[2],
    )

    /** Web Mercator dp per degree of longitude at zoom 15: 256 dp × 2^15 / 360. */
    private val dpPerDegreeAtZoom15 = 256.0 * 32768 / 360

    private fun grown(vararg pins: PlacePin, zoom: Float, stops: List<MapMarker> = emptyList(), selected: MapPlace? = null, allFromZoom: Float = 23f) =
        grownPinIds(pins.toList(), stops, selected, zoom, floorZoom = 14f, allFromZoom = allFromZoom)

    @Test
    fun `from the grow-all zoom every pin is full, room or not, and below it rank and room still decide`() {
        assertEquals(setOf("hot", "far"), grown(known, far, hot, zoom = 15f, allFromZoom = 18f))
        assertEquals(setOf("hot", "far", "known"), grown(known, far, hot, zoom = 18f, allFromZoom = 18f))
        // A dot while a route shows stays a dot.
        assertEquals(setOf("hot", "far"), grown(known.copy(isDot = true), far, hot, zoom = 18f, allFromZoom = 18f))
    }

    @Test
    fun `of two pins that would touch only the better one grows, in any list order`() {
        assertEquals(setOf("hot", "far"), grown(known, far, hot, zoom = 15f))
    }

    @Test
    fun `zoomed in until they are apart both grow`() {
        assertEquals(setOf("hot", "known", "far"), grown(hot, known, far, zoom = 16f))
    }

    @Test
    fun `below the floor every pin is a dot`() {
        assertEquals(emptySet(), grown(hot, known, far, zoom = 13.75f))
    }

    @Test
    fun `a pin waits until no better pin will bump it again`() {
        // At 15 third would fit (45 dp from best), but second grows at 15.5 (30 dp from best) and touches it (15 dp)
        // until 16.5: third waits for 16.5 instead of showing at 15 and hiding again.
        val second = pin("second", lng = 16.370 + 30 / dpPerDegreeAtZoom15, prominence = 90)
        val third = pin("third", lng = 16.370 + 45 / dpPerDegreeAtZoom15, prominence = 10)
        assertEquals(setOf("hot"), grown(hot, second, third, zoom = 15f))
        assertEquals(setOf("hot", "second"), grown(hot, second, third, zoom = 16f))
        assertEquals(setOf("hot", "second", "third"), grown(third, second, hot, zoom = 16.5f))
    }

    @Test
    fun `a full pin stays full at every zoom above and grown pins never touch`() {
        val random = Random(7)
        val pins = (0 until 60).map { i ->
            val location = GeoPoint(48.20 + random.nextDouble() * 0.01, 16.36 + random.nextDouble() * 0.02)
            val place = MapPlace("p$i", "p$i", PlaceCategory("attraction"), location, isTripinly = false, hotCount = random.nextInt(0, 3), prominence = random.nextInt(0, 100))
            PlacePin(place, size = PinSizes[i % PinSizes.size])
        }
        val zooms = growZooms(pins, stops = emptyList(), selectedPlace = null)
        var before = emptySet<String>()
        for (step in 0..32) {
            val zoom = 14f + step / 4f
            val now = zooms.grownAt(zoom, floorZoom = 14f, allFromZoom = 23f)
            assertTrue(now.containsAll(before), "a pin full at ${zoom - 0.25f} is a dot at $zoom")
            val shown = pins.filter { it.place.id in now }
            shown.forEachIndexed { i, a ->
                shown.drop(i + 1).forEach { b -> assertFalse(touchAt(a, b, zoom), "${a.place.id} touches ${b.place.id} at $zoom") }
            }
            before = now
        }
    }

    private fun touchAt(a: PlacePin, b: PlacePin, zoom: Float): Boolean {
        val scale = 256.0 * 2.0.pow(zoom.toDouble())
        fun y(lat: Double) = (1 - ln(tan(PI / 4 + lat * PI / 360)) / PI) / 2 * scale
        val dx = (a.place.location.lng - b.place.location.lng) / 360 * scale
        // Each circle sits its lift above its place (the point's tip is on the place).
        val dy = (y(a.place.location.lat) - pinLift(a.size).value) - (y(b.place.location.lat) - pinLift(b.size).value)
        return hypot(dx, dy) < (a.size / 2 + b.size / 2 + PinGap).value - 1e-3
    }

    @Test
    fun `a big pin parts later from a small one just north of it than from one just south, its circle lifted toward it`() {
        // Same longitude, the smaller one north of the bigger one: the bigger circle sits higher above its place, so
        // their circles are closer than their places and they part later than flat circles would; one south of it parts sooner.
        val big = pin("big", lng = 16.370, hotCount = 5).copy(size = PinSizes.last())
        val north = PlacePin(MapPlace("north", "north", PlaceCategory("attraction"), GeoPoint(48.2003, 16.370), isTripinly = false, hotCount = 0, prominence = 10), size = PinSizes[0])
        val south = PlacePin(MapPlace("south", "south", PlaceCategory("attraction"), GeoPoint(48.1997, 16.370), isTripinly = false, hotCount = 0, prominence = 10), size = PinSizes[0])
        val zooms = growZooms(listOf(big, north, south), stops = emptyList(), selectedPlace = null)
        assertTrue(zooms.getValue("north") > zooms.getValue("south"), "north ${zooms["north"]}, south ${zooms["south"]}")
    }

    @Test
    fun `a lesser pin never keeps a better one a dot`() {
        // A small pin next to the better one: the better one grows, whatever the list order.
        val small = pin("small", lng = 16.3705).copy(size = PinSizes[0])
        assertEquals(setOf("hot", "far"), grown(small, far, hot, zoom = 15f))
    }

    @Test
    fun `kept pins always grow and take their room first`() {
        val result = known.copy(isKept = true, isSearchResult = true)
        assertEquals(setOf("known", "far"), grown(hot, result, far, zoom = 15f))
    }

    @Test
    fun `dots while a route shows never grow and take no room`() {
        assertEquals(setOf("known", "far"), grown(hot.copy(isDot = true), known, far, zoom = 15f))
    }

    @Test
    fun `a stop takes its room`() {
        val stop = MapMarker("s1", Coordinates(48.2, 16.370), UiText.Server("Stop"), 1)
        assertEquals(setOf("known", "far"), grown(hot, known, far, zoom = 16f, stops = listOf(stop)))
    }

    @Test
    fun `the tapped place counts as grown and takes the room of its bigger copy`() {
        assertEquals(setOf("known", "far"), grown(hot, known, far, zoom = 15f, selected = known.place))
    }

    @Test
    fun `a pin is its dot unless it has room or is kept`() {
        assertTrue(hot.isDotIn(emptySet()))
        assertFalse(hot.isDotIn(setOf("hot")))
        assertFalse(hot.copy(isKept = true).isDotIn(emptySet()))
        assertTrue(hot.copy(isDot = true, isKept = true).isDotIn(setOf("hot")))
    }

    @Test
    fun `the room is worked out at quarter zoom steps`() {
        assertEquals(15.5f, roomZoomStep(15.74f))
        assertEquals(16f, roomZoomStep(16f))
    }
}

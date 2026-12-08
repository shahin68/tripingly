package com.falcon.tripingly.feature.map.presentation.component

import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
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

    private fun grown(vararg pins: PlacePin, zoom: Float, stops: List<MapMarker> = emptyList(), selected: MapPlace? = null) =
        grownPinIds(pins.toList(), stops, selected, zoom, floorZoom = 14f)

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
    fun `the same zoom grows the same pins, zooming in or out`() {
        // Zoomed in, both had room; back at 15 the better one keeps it, as it would coming from further out.
        assertEquals(setOf("hot", "far"), grown(hot, known, far, zoom = 15f))
        assertEquals(setOf("hot", "known", "far"), grown(hot, known, far, zoom = 16f))
        assertEquals(setOf("hot", "far"), grown(hot, known, far, zoom = 15f))
    }

    @Test
    fun `a pin grown at a lower zoom keeps its room when a better one gets room higher up`() {
        // At zoom 15: best (hot) blocks second (30 dp apart), third grows (45 dp from best, 15 dp from second).
        // Zooming in, second gets room from best (from 15.5) but would touch third: it waits until 16.5, third stays.
        val second = pin("second", lng = 16.370 + 30 / dpPerDegreeAtZoom15, prominence = 90)
        val third = pin("third", lng = 16.370 + 45 / dpPerDegreeAtZoom15, prominence = 10)
        assertEquals(setOf("hot", "third"), grown(hot, second, third, zoom = 15f))
        assertEquals(setOf("hot", "third"), grown(hot, second, third, zoom = 16f))
        assertEquals(setOf("hot", "second", "third"), grown(third, second, hot, zoom = 16.5f))
    }

    @Test
    fun `after one more zoom level rank decides again`() {
        // Third is full at 15 (41 dp from best) and keeps second (30 dp from best, 11 dp from third) waiting at 16.
        // At 16.5 the answer starts fresh at 15.5, where second has room from best first: rank wins again.
        val second = pin("second", lng = 16.370 + 30 / dpPerDegreeAtZoom15, prominence = 90)
        val third = pin("third", lng = 16.370 + 41 / dpPerDegreeAtZoom15, prominence = 10)
        assertEquals(setOf("hot", "third"), grown(hot, second, third, zoom = 16f))
        assertEquals(setOf("hot", "second"), grown(hot, second, third, zoom = 16.5f))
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

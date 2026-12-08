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

    private fun grown(vararg pins: PlacePin, zoom: Float, last: Set<String> = emptySet(), stops: List<MapMarker> = emptyList(), selected: MapPlace? = null) =
        grownPinIds(pins.toList(), stops, selected, zoom, floorZoom = 14f, grown = last)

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
    fun `a grown pin stays grown while it has room, even before a better one`() {
        // Zooming in or a reload never shrinks a pin already grown: the better one waits for room.
        assertEquals(setOf("known", "far"), grown(hot, known, far, zoom = 15f, last = setOf("known", "far")))
    }

    @Test
    fun `zooming out, of two grown pins that now touch the better one stays`() {
        assertEquals(setOf("hot", "far"), grown(hot, known, far, zoom = 15f, last = setOf("hot", "known", "far")))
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

package com.falcon.tripingly.feature.map.presentation.map

import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.feature.map.presentation.map.ui.MapsApp
import com.falcon.tripingly.feature.map.presentation.map.ui.TransitDirections
import kotlin.test.Test
import kotlin.test.assertEquals

class TransitHandOffTest {
    private val directions = TransitDirections(GeoPoint(51.5074, -0.0001), GeoPoint(-33.8688, 151.2093))

    @Test
    fun `google maps link, coordinates near zero keep plain decimals, never Double's exponent`() {
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&origin=51.507400,-0.000100&destination=-33.868800,151.209300&travelmode=transit",
            MapsApp.GoogleMaps.link(directions),
        )
    }

    @Test
    fun `apple maps link asks for public transport`() {
        assertEquals(
            "https://maps.apple.com/?saddr=51.507400,-0.000100&daddr=-33.868800,151.209300&dirflg=r",
            MapsApp.AppleMaps.link(directions),
        )
    }

    @Test
    fun `iphone google maps app link opens its own directions by public transport`() {
        assertEquals(
            "comgooglemaps://?saddr=51.507400,-0.000100&daddr=-33.868800,151.209300&directionsmode=transit",
            MapsApp.GoogleMapsApp.link(directions),
        )
    }
}

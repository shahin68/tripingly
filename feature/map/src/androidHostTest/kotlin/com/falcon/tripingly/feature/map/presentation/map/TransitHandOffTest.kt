package com.falcon.tripingly.feature.map.presentation.map

import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals

class TransitHandOffTest {
    @Test
    fun `coordinates near zero keep plain decimals, never Double's exponent`() {
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&origin=51.507400,-0.000100&destination=-33.868800,151.209300&travelmode=transit",
            transitHandOffUrl(GeoPoint(51.5074, -0.0001), GeoPoint(-33.8688, 151.2093)),
        )
    }
}

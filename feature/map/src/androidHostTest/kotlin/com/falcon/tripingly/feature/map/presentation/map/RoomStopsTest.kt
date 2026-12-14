package com.falcon.tripingly.feature.map.presentation.map

import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.config.AppConfig
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.Trip
import com.falcon.tripingly.core.model.trip.TripDay
import com.falcon.tripingly.core.model.trip.TripDetails
import com.falcon.tripingly.core.model.trip.TripMarker
import com.falcon.tripingly.core.model.trip.TripRole
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.feature.map.presentation.component.PlacePin
import com.falcon.tripingly.feature.map.presentation.map.state.MapModel
import com.falcon.tripingly.feature.map.presentation.map.state.PinsModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/** A day switch (Shahin, 2026-12-14): the stops the place pins make room for, and which place pins show at once. */
class RoomStopsTest {
    private fun stop(id: String, dayId: String) = TripMarker(id, "trip", dayId, "p-$id", "Place $id", GeoPoint(48.2, 16.37), position = 0)

    private val day1 = TripDay("d1", 0, null, listOf(stop("m1", "d1"), stop("m2", "d1")))
    private val day2 = TripDay("d2", 1, null, listOf(stop("m3", "d2")))
    private val details = TripDetails(
        trip = Trip(
            id = "trip",
            name = "Vienna",
            startDate = null,
            endDate = null,
            visibility = TripVisibility.PUBLIC,
            role = TripRole.OWNER,
            owner = UserSummary("u1", "me", "Me"),
            dayCount = 2,
            markerCount = 3,
            createdAt = Instant.fromEpochSeconds(0),
            updatedAt = Instant.fromEpochSeconds(0),
        ),
        days = listOf(day1, day2),
        members = emptyList(),
    )

    private fun layers(activeDay: Int, pinsDayId: String?) =
        MapStateMapper(details, MapModel(activeDayIndex = activeDay, pins = PinsModel(dayId = pinsDayId)), AppConfig(), myUserId = "u1").layers()

    @Test
    fun `until the pins follow another day, the room counts the stops they were built around too`() {
        val layers = layers(activeDay = 1, pinsDayId = "d1")
        assertEquals(listOf("m3"), layers.stops.map { it.id })
        assertEquals(listOf("m3", "m1", "m2"), layers.roomStops.map { it.id })
    }

    @Test
    fun `once the pins are built for the open day, the room counts only its stops`() {
        assertEquals(listOf("m3"), layers(activeDay = 1, pinsDayId = "d2").roomStops.map { it.id })
        assertEquals(listOf("m3"), layers(activeDay = 1, pinsDayId = null).roomStops.map { it.id })
    }

    @Test
    fun `a stop's place on another day shows at once, other places fade in`() {
        fun pin(id: String) = PlacePin(MapPlace(id, id, PlaceCategory.Other, GeoPoint(48.2, 16.37), isTripinly = false, hotCount = 0, prominence = 0), 32.dp)
        val model = MapModel(activeDayIndex = 1, pins = PinsModel(pins = listOf(pin("p-m1"), pin("cafe")), dayId = "d2"))
        val pins = MapStateMapper(details, model, AppConfig(), myUserId = "u1").layers().placePins.associateBy { it.place.id }
        assertTrue(pins.getValue("p-m1").isTripStop)
        assertFalse(pins.getValue("cafe").isTripStop)
    }
}

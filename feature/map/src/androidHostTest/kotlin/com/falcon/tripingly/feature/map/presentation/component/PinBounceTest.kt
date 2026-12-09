package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PinBounceTest {

    private fun pin(id: String, size: Dp, isDot: Boolean = false) = PlacePin(
        MapPlace(id, id, PlaceCategory("attraction"), GeoPoint(48.2, 16.37), isTripinly = false, hotCount = 0, prominence = 0),
        size = size,
        isDot = isDot,
    )

    private fun assertClose(expected: BounceScale, actual: BounceScale) {
        assertTrue(abs(expected.x - actual.x) < 0.001f && abs(expected.y - actual.y) < 0.001f, "$expected != $actual")
    }

    private fun List<BounceScale>.widest() = maxOf { abs(it.x - 1) + abs(it.y - 1) }

    @Test
    fun `the bounce starts at the pin's size on screen and ends at the full pin`() {
        val frames = bounceScales(PinSizes[1])
        assertEquals(BOUNCE_FRAMES, frames.size)
        assertClose(BounceScale(PinSizes[1] / SelectedPinSize, PinSizes[1] / SelectedPinSize), frames.first())
        assertClose(BounceScale(1f, 1f), frames.last())
    }

    @Test
    fun `a dot wobbles more than a photo pin, which only settles a little`() {
        val dot = bounceScales(PlaceDotSize).drop(4)
        val photo = bounceScales(PhotoPinSize).drop(4)
        assertTrue(dot.widest() > photo.widest())
        assertTrue(photo.widest() > 0f)
    }

    @Test
    fun `the start size is the pin as shown, its dot when it has no room, none when it isn't a pin`() {
        val pins = listOf(pin("grown", PinSizes[2]), pin("crowded", PinSizes[2]), pin("dot", PinSizes[1], isDot = true))
        assertEquals(PinSizes[2], pins.tappedPinSize("grown", grown = setOf("grown", "dot")))
        assertEquals(PlaceDotSize, pins.tappedPinSize("crowded", grown = setOf("grown", "dot")))
        assertEquals(PlaceDotSize, pins.tappedPinSize("dot", grown = setOf("grown", "dot")))
        assertNull(pins.tappedPinSize("searched", grown = emptySet()))
    }

    @Test
    fun `a pin bigger than the tapped size never starts above full`() {
        assertClose(BounceScale(1f, 1f), bounceScales(60.dp).first())
    }

    @Test
    fun `the shrink starts at the full pin and ends at the pin's size on screen, getting smaller every frame`() {
        val frames = shrinkScales(PlaceDotSize)
        assertEquals(SHRINK_FRAMES, frames.size)
        assertClose(BounceScale(1f, 1f), frames.first())
        assertClose(BounceScale(PlaceDotSize / SelectedPinSize, PlaceDotSize / SelectedPinSize), frames.last())
        assertTrue(frames.zipWithNext().all { (a, b) -> b.x < a.x && a.x == a.y })
    }

    @Test
    fun `a pin tapped again while it shrinks grows from where it is`() {
        val place = pin("p", PinSizes[0]).place
        assertEquals(SelectedPinSize, LeavingPin(place, PinSizes[0], frame = 0).size)
        assertTrue(LeavingPin(place, PinSizes[0], frame = 4).size in PinSizes[0]..SelectedPinSize)
    }
}

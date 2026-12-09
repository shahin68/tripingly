package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

class PinDragTest {

    private val density = Density(1f)
    private val stephansdom = PinEnd.Stop(MapMarker("s1", Coordinates(48.2085, 16.3731), UiText.Server("Stephansdom"), 1, placeId = "p-dom"))
    private val opera = PinEnd.Stop(MapMarker("s2", Coordinates(48.2031, 16.3691), UiText.Server("Oper"), 2))
    private val dom = PinEnd.Place(MapPlace("p-dom", "Stephansdom", PlaceCategory("attraction"), GeoPoint(48.2085, 16.3731), isTripinly = false, hotCount = 0, prominence = 90))

    // At 1 px per dp: Stephansdom at (100, 400), the opera at (300, 400).
    private val pins = listOf(ShownPin(stephansdom, Offset(100f, 400f), 22f, PinLayer.Stop), ShownPin(opera, Offset(300f, 400f), 22f, PinLayer.Stop))

    @Test
    fun `a finger on a stop and a place holds the stop, drawn on top`() {
        val layers = MapLayersState(stops = persistentListOf(stephansdom.stop), selectedPlace = dom.place)
        val shown = layers.shownPins(grown = emptySet(), density = density) { Offset(100f, 400f) }
        assertEquals(stephansdom, shown.pinAt(Offset(104f, 398f)))
        assertNull(shown.pinAt(Offset(160f, 400f)))
    }

    private fun place(id: String, lng: Double) = MapPlace(id, id, PlaceCategory("attraction"), GeoPoint(48.2, lng), isTripinly = false, hotCount = 0, prominence = 50)

    // A full 36 dp pin "big"; a dot "under" it and a dot "beside" it. On screen (shownPins test): 100, 105 and 130 px.
    private val big = PlacePin(place("big", 16.370), size = PinSizes[2])
    private val under = PlacePin(place("under", 16.37005), size = PinSizes[0])
    private val beside = PlacePin(place("beside", 16.3703), size = PinSizes[0])

    @Test
    fun `a finger on a full pin picks it, never a dot hidden under it`() {
        val shown = listOf(
            ShownPin(PinEnd.Place(big.place), Offset(100f, 400f), 24f, PinLayer.Full),
            ShownPin(PinEnd.Place(under.place), Offset(110f, 400f), 10f, PinLayer.Dot),
        )
        // The finger right on the dot's middle, inside the big pin: the big pin, drawn on top.
        assertEquals(PinEnd.Place(big.place), shown.pinAt(Offset(110f, 400f)))
    }

    @Test
    fun `a dot under a full pin is left out, one beside it stays and is picked off the pin`() {
        val layers = MapLayersState(placePins = persistentListOf(big, under, beside))
        // 1 px per 0.00001° of longitude from 16.369: the big pin at 100 px, the dots 5 and 30 px from it. Each circle sits
        // above its place: the big one 21.6 px (18 + its point's 3.6), a dot 5.6 px (4 + its point's 1.6).
        val shown = layers.shownPins(grown = setOf("big"), density = density) { Offset(((it.longitude - 16.369) * 100_000).toFloat(), 400f) }
        assertEquals(listOf("big" to PinLayer.Full, "beside" to PinLayer.Dot), shown.map { (it.end as PinEnd.Place).place.id to it.layer })
        // Off the big pin (24 + 6 px), on the dot beside it: the dot.
        assertEquals(PinEnd.Place(beside.place), shown.pinAt(Offset(133f, 400f)))
        // The circles' middles, lifted above their places.
        assertEquals(378.4f, shown[0].middle.y, 0.001f)
        assertEquals(394.4f, shown[1].middle.y, 0.001f)
    }

    @Test
    fun `a finger on a pin's circle above its place picks it, one below the tip doesn't`() {
        val layers = MapLayersState(placePins = persistentListOf(big))
        val shown = layers.shownPins(grown = setOf("big"), density = density) { Offset(100f, 400f) }
        // The circle's middle is 21.6 px above the place: its top edge, 18 px further up, still holds.
        assertEquals(PinEnd.Place(big.place), shown.pinAt(Offset(100f, 362f)))
        // 30 px below the place: off the pin, though as far from the place as the top edge.
        assertNull(shown.pinAt(Offset(100f, 430f)))
    }

    @Test
    fun `a held pin's line starts at its lifted circle`() {
        val holder = PinHolder()
        val shown = ShownPin(stephansdom, Offset(100f, 380.8f), 22f, PinLayer.Stop, lift = 19.2f)
        holder.start(shown, Offset(100f, 381f))
        assertEquals(19.2f, holder.hold?.lift)
        assertEquals(stephansdom, holder.hold?.from)
    }

    @Test
    fun `of two dots the nearest one is picked`() {
        val shown = listOf(
            ShownPin(PinEnd.Place(under.place), Offset(100f, 400f), 10f, PinLayer.Dot),
            ShownPin(PinEnd.Place(beside.place), Offset(108f, 400f), 10f, PinLayer.Dot),
        )
        assertEquals(PinEnd.Place(beside.place), shown.pinAt(Offset(105f, 400f)))
    }

    @Test
    fun `the handle on a full pin targets it, not a nearer dot`() {
        val shown = listOf(
            ShownPin(PinEnd.Place(big.place), Offset(300f, 400f), 24f, PinLayer.Full),
            ShownPin(PinEnd.Place(beside.place), Offset(318f, 400f), 10f, PinLayer.Dot),
        )
        val holder = PinHolder()
        holder.start(stephansdom, Offset(100f, 400f))
        // The handle at (316, 400): 2 px from the dot, 16 px from the big pin's middle, but on the big pin.
        holder.move(Offset(316f, 456f), shown, density)
        assertEquals(PinEnd.Place(big.place), holder.hold?.target?.end)
        // Off every pin, within the snap distance: the nearest, as before.
        holder.move(Offset(300f, 486f), shown, density)
        assertEquals(PinEnd.Place(big.place), holder.hold?.target?.end)
    }

    @Test
    fun `the handle snaps onto a pin near it once the finger has moved`() {
        val holder = PinHolder()
        holder.start(stephansdom, Offset(100f, 400f))
        // Held still on the pin: nothing to snap to, even with the opera under the handle.
        holder.retarget(pins, density)
        assertNull(holder.hold?.target)

        // The handle floats 56 px above the finger: a finger at (300, 456) has it on the opera.
        holder.move(Offset(300f, 456f), pins, density)
        assertEquals(opera, holder.hold?.target?.end)
        holder.move(Offset(200f, 600f), pins, density)
        assertNull(holder.hold?.target)
    }

    @Test
    fun `the target holds on until another pin is clearly nearer`() {
        val graben = PinEnd.Place(MapPlace("p-graben", "Graben", PlaceCategory("attraction"), GeoPoint(48.2087, 16.3699), isTripinly = false, hotCount = 0, prominence = 70))
        val near = listOf(ShownPin(opera, Offset(200f, 400f), 22f, PinLayer.Stop), ShownPin(graben, Offset(215f, 400f), 22f, PinLayer.Stop))
        val holder = PinHolder()
        holder.start(stephansdom, Offset(100f, 400f))
        holder.move(Offset(200f, 456f), near, density)
        assertEquals(opera, holder.hold?.target?.end)
        // The handle at (209, 400): the place is 3 px nearer, not enough to take over.
        holder.move(Offset(209f, 456f), near, density)
        assertEquals(opera, holder.hold?.target?.end)
        holder.move(Offset(214f, 456f), near, density)
        assertEquals(graben, holder.hold?.target?.end)
    }

    @Test
    fun `lifting on a pin gives both ends, elsewhere nothing`() {
        val holder = PinHolder()
        holder.start(stephansdom, Offset(100f, 400f))
        holder.move(Offset(300f, 456f), pins, density)
        assertEquals(stephansdom to opera, holder.end())
        assertNull(holder.hold)

        holder.start(stephansdom, Offset(100f, 400f))
        holder.move(Offset(200f, 700f), pins, density)
        assertNull(holder.end())
        assertNull(holder.end())
    }

    @Test
    fun `neither the held pin nor its stop's own place is a target`() {
        val holder = PinHolder()
        holder.start(stephansdom, Offset(100f, 300f))
        holder.move(Offset(100f, 456f), listOf(ShownPin(stephansdom, Offset(100f, 400f), 22f, PinLayer.Stop), ShownPin(dom, Offset(100f, 400f), 22f, PinLayer.Full)), density)
        assertNull(holder.hold?.target)
    }

    @Test
    fun `the camera stays still in the middle of the free map and speeds up toward its edges`() {
        // A 400 x 800 map with a 100 px header and a 300 px plan: the free part is 400 x 400, its middle at (200, 300).
        val free = freeArea(Size(400f, 800f), PaddingValues(top = 100.dp, bottom = 300.dp), density, LayoutDirection.Ltr)
        assertEquals(Rect(0f, 100f, 400f, 500f), free)
        assertEquals(Offset.Zero, edgePanVelocity(Offset(200f, 300f), free, density))
        // Sideways the still middle reaches 35 % of the way to the sides, up and down only 28 %.
        assertEquals(Offset.Zero, edgePanVelocity(Offset(260f, 300f), free, density))
        assertTrue(edgePanVelocity(Offset(280f, 300f), free, density).x > 0f)
        assertEquals(Offset.Zero, edgePanVelocity(Offset(200f, 250f), free, density))
        assertTrue(edgePanVelocity(Offset(200f, 210f), free, density).y < 0f)
        val near = edgePanVelocity(Offset(330f, 300f), free, density)
        val edge = edgePanVelocity(Offset(400f, 300f), free, density)
        assertTrue(near.x > 0f && near.y == 0f)
        assertTrue(edge.x > near.x)
        assertEquals(PAN_MAX_SPEED.value, edge.x, 0.01f)
        // Over the header: as fast as at the edge.
        assertEquals(PAN_MAX_SPEED.value, -edgePanVelocity(Offset(200f, 20f), free, density).y, 0.01f)
    }
}

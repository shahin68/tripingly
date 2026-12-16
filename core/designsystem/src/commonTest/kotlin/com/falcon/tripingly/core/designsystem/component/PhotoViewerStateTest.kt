package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.core.tween
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PhotoViewerStateTest {

    @Test
    fun aGallery_opensOnce_evenWhenTwoOpenersAskForIt() {
        val layer = PhotoViewerLayer()
        val gallery = Any()
        layer.show(gallery) {}
        val first = layer.entry
        layer.show(gallery) {}
        assertSame(first, layer.entry)
        assertEquals(1, layer.generation)
        assertTrue(layer.isOpen)
    }

    @Test
    fun anotherGallery_opensAnew_andSheetsOpenBeforeItHide() {
        val layer = PhotoViewerLayer()
        layer.show("a") {}
        val sheetOpenedAt = layer.generation
        layer.show("b") {}
        assertEquals("b", layer.entry?.key)
        assertTrue(sheetOpenedAt < layer.generation)
    }

    @Test
    fun theViewer_growsOutOfTheTappedCopy_andClosesIntoTheSamePlace() {
        val layer = PhotoViewerLayer()
        val sheet = Any()
        val card = Any()
        val tile = Any()
        val otherCard = Any()
        layer.register("p1", origin(card, sheet = null))
        layer.register("p1", origin(tile, sheet))
        layer.register("p2", origin(Any(), sheet))
        layer.register("p2", origin(otherCard, sheet = null))
        // Tapped in the card, though the sheet's tile was laid out last.
        layer.pressed(card, sheet = null)
        layer.show("gallery") {}
        assertSame(card, layer.origin("p1")?.owner)
        // Swiped to another photo: it closes into the card's copy too.
        assertSame(otherCard, layer.origin("p2")?.owner)
        layer.remove(layer.entry)
        // Tapped in the sheet, though the card was laid out last.
        layer.register("p1", origin(card, sheet = null))
        layer.pressed(tile, sheet)
        layer.show("gallery", sheet) {}
        assertSame(tile, layer.origin("p1")?.owner)
    }

    @Test
    fun onlyTheViewerItself_isRemoved() {
        val layer = PhotoViewerLayer()
        layer.show("a") {}
        val old = layer.entry
        layer.remove(null)
        assertSame(old, layer.entry)
        layer.remove(old)
        assertNull(layer.entry)
        assertFalse(layer.isOpen)
    }

    @Test
    fun askingToClose_withNothingOpen_doesNothing() {
        val layer = PhotoViewerLayer()
        layer.requestClose()
        assertEquals(0, layer.closeRequests)
        layer.show("a") {}
        layer.requestClose()
        assertEquals(1, layer.closeRequests)
    }

    @Test
    fun aViewerAboveASheet_remembersThatSheet() {
        val layer = PhotoViewerLayer()
        val sheet = Any()
        layer.show("a", sheet) {}
        assertSame(sheet, layer.entry?.sheet)
        layer.show("a") {} // the same gallery's other opener, from outside the sheet
        assertSame(sheet, layer.entry?.sheet)
    }

    @Test
    fun aViewerAboveASheet_shrinksIntoThatSheetsTile_notACardShowingTheSamePhoto() {
        val layer = PhotoViewerLayer()
        val sheet = Any()
        val tile = origin(owner = "tile", sheet = sheet)
        val card = origin(owner = "card", sheet = null)
        layer.register("p", tile)
        layer.register("p", card)
        assertSame(card, layer.origin("p")) // nothing open: the one laid out last
        layer.show("gallery", sheet) {}
        assertSame(tile, layer.origin("p"))
    }

    @Test
    fun anOrigin_laidOutAgain_replacesItself_andLeavesTheOthers() {
        val layer = PhotoViewerLayer()
        val first = origin(owner = "tile", sheet = null)
        val card = origin(owner = "card", sheet = null)
        layer.register("p", first)
        layer.register("p", card)
        val moved = origin(owner = "tile", sheet = null)
        layer.register("p", moved)
        assertSame(moved, layer.origin("p"))
        layer.unregister("p", "tile")
        assertSame(card, layer.origin("p"))
        layer.unregister("p", "card")
        assertNull(layer.origin("p"))
    }

    @Test
    fun aPinch_keepsThePointUnderTheFingers() {
        val zoom = zoomState()
        val fingers = Offset(300f, 500f)
        zoom.transform(centroid = fingers, pan = Offset.Zero, zoom = 2f)
        assertEquals(2f, zoom.scale)
        // The photo point under the fingers was 100 px right of the middle; at 2× it would be 200 px out, so the photo moves 100 px left.
        assertEquals(Offset(-100f, 0f), zoom.offset)
        assertFalse(zoom.isWhole)
    }

    @Test
    fun aZoomedPhoto_neverMovesPastItsEdges() {
        val zoom = zoomState()
        zoom.transform(centroid = Offset(200f, 500f), pan = Offset.Zero, zoom = 2f)
        zoom.pan(Offset(10_000f, -10_000f))
        // 400 × 300 at 2× is 800 × 600 in a 400 × 1000 page: 200 px of room sideways, none up or down (-0 counts as 0).
        assertEquals(200f, zoom.offset.x, absoluteTolerance = 0.001f)
        assertEquals(0f, zoom.offset.y, absoluteTolerance = 0.001f)
    }

    @Test
    fun aPinch_stopsAFewSteps_pastEitherEnd() {
        val zoom = zoomState()
        zoom.transform(Offset(200f, 500f), Offset.Zero, 100f)
        assertEquals(MAX_ZOOM * 1.25f, zoom.scale)
        zoom.transform(Offset(200f, 500f), Offset.Zero, 0.001f)
        assertEquals(0.75f, zoom.scale)
        assertTrue(zoom.isWhole)
    }

    @Test
    fun reset_showsTheWholePhoto() {
        val zoom = zoomState()
        zoom.transform(Offset(100f, 100f), Offset.Zero, 3f)
        zoom.reset()
        assertEquals(1f, zoom.scale)
        assertEquals(Offset.Zero, zoom.offset)
        assertTrue(zoom.isWhole)
    }

    @Test
    fun zoomOut_endsOnTheWholePhoto_inTheGivenTime() = runTest {
        val zoom = zoomState()
        zoom.transform(Offset(100f, 100f), Offset.Zero, 3f)
        val clock = StepClock()
        withContext(clock) { zoom.zoomOut(tween(300)) }
        assertEquals(1f, zoom.scale)
        assertEquals(Offset.Zero, zoom.offset)
        assertTrue(zoom.isWhole)
        // 300 ms in 16 ms frames: about 20 frames, not the zoom's own timing.
        assertTrue(clock.frames in 18..25, "frames: ${clock.frames}")
    }

    /** Frames 16 ms apart, so an animation runs to its end without a real screen. */
    private class StepClock : MonotonicFrameClock {
        var frames = 0
        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R = onFrame(16_000_000L * frames++)
    }

    /** A 400 × 1000 page with a 400 × 300 photo fitted in its middle. */
    private fun zoomState() = ZoomState().apply {
        layoutSize = Size(400f, 1000f)
        contentSize = Size(400f, 300f)
    }

    private fun origin(owner: Any, sheet: Any?) =
        PhotoOrigin(Rect(0f, 0f, 10f, 10f), cornerPx = 0f, url = null, size = PhotoSize.Thumb, owner = owner, sheet = sheet)
}

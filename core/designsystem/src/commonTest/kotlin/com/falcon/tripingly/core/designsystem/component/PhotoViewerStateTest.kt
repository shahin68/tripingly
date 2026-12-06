package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

    /** A 400 × 1000 page with a 400 × 300 photo fitted in its middle. */
    private fun zoomState() = ZoomState().apply {
        layoutSize = Size(400f, 1000f)
        contentSize = Size(400f, 300f)
    }
}

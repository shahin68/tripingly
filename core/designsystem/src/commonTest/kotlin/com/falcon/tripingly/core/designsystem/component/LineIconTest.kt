package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LineIconTest {

    @Test
    fun everyPartPath_readsAsAShapeThatStartsSomewhere() {
        LineParts.forEach { part ->
            part.pathData.forEach { data ->
                val nodes = PathParser().parsePathString(data).toNodes()
                assertTrue(nodes.isNotEmpty(), "no path in \"$data\"")
                assertTrue(nodes.first() is PathNode.MoveTo || nodes.first() is PathNode.RelativeMoveTo, "\"$data\" doesn't start with a move")
            }
        }
    }

    @Test
    fun everyPart_isDrawnOnce() {
        assertEquals(LineParts.size, LineParts.toSet().size)
    }

    @Test
    fun aKindTheAppDoesntKnow_showsTheSpotIcon() {
        assertSame(appIcon(1), appIcon(9_999))
        assertSame(appIcon(1), appIcon(null))
    }

    @Test
    fun kindsDrawnLikeAScreenIcon_areThatIcon() {
        assertSame(TripinlyIcons.Camera, appIcon(2))
        assertSame(TripinlyIcons.Heart, appIcon(3))
        assertSame(TripinlyIcons.Train, appIcon(31))
    }
}

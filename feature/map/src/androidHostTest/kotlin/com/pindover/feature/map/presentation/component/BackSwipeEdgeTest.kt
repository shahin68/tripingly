package com.pindover.feature.map.presentation.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class BackSwipeEdgeTest {

    @Test
    fun `a drag from the edge never reaches the map, one from beside it does`() = runComposeUiTest {
        var mapTouches = 0
        setContent {
            Box(Modifier.size(200.dp).testTag("screen")) {
                Box(Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        mapTouches++
                    }
                })
                BackSwipeEdge(Alignment.CenterStart, Modifier.width(20.dp))
            }
        }
        fun dragFrom(x: Float) {
            onNodeWithTag("screen").performTouchInput {
                down(Offset(x.dp.toPx(), centerY))
                moveTo(center)
                up()
            }
            waitForIdle()
        }

        dragFrom(10f)
        assertEquals(0, mapTouches)
        dragFrom(30f)
        assertEquals(1, mapTouches)
        dragFrom(190f)
        assertEquals(2, mapTouches)
    }
}

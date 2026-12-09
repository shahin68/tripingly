package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class MinePinTest {

    @Test
    fun `the point reaches a fifth of the radius below a pin and two fifths below a dot`() {
        // A 40 dp photo pin, a 32 dp stop and an 8 dp dot.
        assertEquals(4f, pinPointHeight(20f, isDot = false), 0.001f)
        assertEquals(3.2f, pinPointHeight(16f, isDot = false), 0.001f)
        assertEquals(1.6f, pinPointHeight(4f, isDot = true), 0.001f)
    }

    @Test
    fun `a pin's circle sits its radius and point above the tip`() {
        assertEquals(19.2f, pinLift(16f, isDot = false), 0.001f)
        assertEquals(5.6f, pinLift(4f, isDot = true), 0.001f)
        assertEquals(21.6f, pinLift(36.dp).value, 0.001f)
        // A card clears the pin's top: 21.6 + 18.
        assertEquals(39.6f, pinTop(36.dp).value, 0.001f)
    }

    @Test
    fun `the anchor is the tip, below the middle of an image grown by the point on every side`() {
        // A 36 px pin, its point 3.6 px: the image is 36 + 2 × 4 = 44 px; the tip 21.6 px below its middle.
        assertEquals(0.5f + 21.6f / 44f, tipAnchorY(18f, isDot = false, height = 44), 0.0001f)
    }
}

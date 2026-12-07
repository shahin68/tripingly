package com.falcon.tripingly.feature.map.presentation.component

import kotlin.test.Test
import kotlin.test.assertEquals

class MinePinTest {

    @Test
    fun `the point reaches a fifth of the radius below a pin and two fifths below a dot`() {
        // A 40 dp photo pin, a 32 dp stop and an 8 dp dot.
        assertEquals(4f, minePointHeight(20f, isDot = false), 0.001f)
        assertEquals(3.2f, minePointHeight(16f, isDot = false), 0.001f)
        assertEquals(1.6f, minePointHeight(4f, isDot = true), 0.001f)
    }
}

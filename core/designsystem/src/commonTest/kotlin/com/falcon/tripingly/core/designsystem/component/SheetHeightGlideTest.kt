package com.falcon.tripingly.core.designsystem.component

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SheetHeightGlideTest {

    private val clock = BroadcastFrameClock()
    private val scope = CoroutineScope(Dispatchers.Unconfined + clock)
    private val glide = SheetHeightGlide(scope)

    @AfterTest
    fun tearDown() = scope.cancel()

    private fun frame(millis: Long) = clock.sendFrame(millis * 1_000_000)

    @Test
    fun theFirstHeight_showsAtOnce() {
        assertEquals(300, glide.height(height = 300, room = 2000))
    }

    @Test
    fun newContent_glidesOnceFromTheOldHeightToTheNew() {
        glide.height(height = 200, room = 2000)

        assertEquals(200, glide.height(height = 600, room = 2000))
        frame(0)
        frame(150)
        val halfway = glide.height(height = 600, room = 2000)
        assertTrue(halfway in 201..599, "halfway: $halfway")
        frame(300)
        assertEquals(600, glide.height(height = 600, room = 2000))
    }

    @Test
    fun aChangeDuringAGlide_startsOneNewGlideFromWhereItIs() {
        glide.height(height = 200, room = 2000)
        glide.height(height = 600, room = 2000)
        frame(0)
        frame(100)
        val shown = glide.height(height = 600, room = 2000)

        assertEquals(shown, glide.height(height = 400, room = 2000))
        frame(120)
        frame(420)
        assertEquals(400, glide.height(height = 400, room = 2000))
    }

    @Test
    fun theKeyboardChangingTheRoom_isFollowedAtOnce() {
        glide.height(height = 900, room = 900)

        assertEquals(1100, glide.height(height = 1100, room = 1100))
        assertEquals(1400, glide.height(height = 1400, room = 1400))
    }

    @Test
    fun aRoomChangeDuringAGlide_endsTheGlide() {
        glide.height(height = 200, room = 2000)
        glide.height(height = 600, room = 2000)
        frame(0)
        frame(100)

        assertEquals(700, glide.height(height = 700, room = 1800))
    }

    @Test
    fun aPartGlidingItsOwnHeight_isFollowedFrameByFrame() {
        glide.height(height = 200, room = 2000)
        glide.partsGliding = 1

        assertEquals(220, glide.height(height = 220, room = 2000))
        assertEquals(260, glide.height(height = 260, room = 2000))
        glide.partsGliding = 0
        assertEquals(260, glide.height(height = 260, room = 2000))
    }
}

package com.falcon.tripingly.feature.map.presentation.map.ui

import com.falcon.tripingly.core.model.place.SpotState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The one line on a spot's card (board 4 and 5 of the Two worlds canvas, Shahin 2026-12-13). */
class SpotLineTest {

    @Test
    fun `everyone sees a new spot as new and its maker sees its days`() {
        assertEquals(SpotLine.New, spotLine(isNew = true))
        assertEquals(SpotLine.Promoted(9), spotLine(isNew = true, myDaysLeft = 9, myState = SpotState.NEW))
    }

    @Test
    fun `a hot spot says Hot spot for everyone and for its maker`() {
        assertEquals(SpotLine.Hot, spotLine(isNew = false, hot = true))
        assertEquals(SpotLine.Hot, spotLine(isNew = false, isOnMap = true, myState = SpotState.HOT))
    }

    @Test
    fun `a community spot says so before it says hot`() {
        assertEquals(SpotLine.Community, spotLine(isNew = false, hot = true, community = true))
    }

    @Test
    fun `only its maker sees approved and out of Spotlight`() {
        assertEquals(SpotLine.Approved, spotLine(isNew = false, isOnMap = true, myState = SpotState.APPROVED))
        assertEquals(SpotLine.Out, spotLine(isNew = false, myState = SpotState.OUT))
        // Someone else's approved spot that isn't hot: no line.
        assertNull(spotLine(isNew = false))
    }

    @Test
    fun `my spot on Spotlight on a stop of my trip says it is on Spotlight`() {
        assertEquals(SpotLine.OnTheMap, spotLine(isNew = false, isOnMap = true))
    }
}

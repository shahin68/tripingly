package com.falcon.tripingly.feature.social

import com.falcon.tripingly.core.model.place.ProfileSpot
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.feature.social.presentation.profile.SpotSection
import com.falcon.tripingly.feature.social.presentation.profile.previewSpots
import com.falcon.tripingly.feature.social.presentation.profile.section
import com.falcon.tripingly.feature.social.presentation.profile.sectionTitles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpotSectionsTest {

    private val hot = previewSpots.first { it.mySpot?.state == SpotState.HOT }
    private val new = previewSpots.first { it.mySpot?.state == SpotState.NEW }
    private val off = previewSpots.first { it.mySpot?.state == SpotState.OFF }
    private val hidden = previewSpots.first { it.mySpot?.state == SpotState.HIDDEN }
    private val priv = previewSpots.first { it.mySpot?.state == SpotState.PRIVATE }

    private fun titles(spots: List<ProfileSpot>) = sectionTitles(spots)

    @Test
    fun aTitleOnlyWhereTheStateChanges() {
        assertEquals(
            listOf(SpotSection.HOT, null, SpotSection.NEW, SpotSection.OFF, null, SpotSection.PRIVATE, null),
            titles(listOf(hot, hot, new, off, hidden, priv, priv)),
        )
    }

    @Test
    fun aNextPageOfTheSameStateGetsNoSecondTitle() {
        // Page 1 all hot, page 2 starts with more hot spots: the list just grows, the title stays where it was.
        val page1 = List(20) { hot }
        val page2 = List(4) { hot } + new + priv
        val all = titles(page1 + page2)
        assertEquals(SpotSection.HOT, all[0])
        assertEquals(List(23) { null }, all.subList(1, 24))
        assertEquals(listOf(SpotSection.NEW, SpotSection.PRIVATE), all.subList(24, 26))
    }

    @Test
    fun newSpotsInTheirLastDaysAndHiddenOnesJoinTheirSections() {
        val noticed = new.copy(mySpot = new.mySpot?.copy(state = SpotState.NOTICED))
        val almost = new.copy(mySpot = new.mySpot?.copy(state = SpotState.ALMOST))
        assertEquals(listOf(SpotSection.NEW, null, null), titles(listOf(new, noticed, almost)))
        // The server sorts a hidden spot with those off the map: no title of its own.
        assertEquals(listOf(SpotSection.OFF, null, null), titles(listOf(hidden, off, hidden)))
    }

    @Test
    fun aSpotChangedInPlaceNeverGivesASectionASecondTitle() {
        // Retry turns an off-the-map spot into a new one where it is, until the list loads again.
        val retried = off.copy(mySpot = off.mySpot?.copy(state = SpotState.NEW))
        assertEquals(listOf(SpotSection.HOT, SpotSection.NEW, SpotSection.OFF, null, null), titles(listOf(hot, new, off, retried, off)))
    }

    @Test
    fun someoneElsesSpotHasNoSection() {
        assertNull(hot.copy(mySpot = null).section())
        assertEquals(listOf(null, null), titles(listOf(hot.copy(mySpot = null), new.copy(mySpot = null))))
    }
}
